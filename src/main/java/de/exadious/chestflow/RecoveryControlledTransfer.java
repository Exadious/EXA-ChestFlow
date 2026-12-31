package de.exadious.chestflow;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.*;

/**
 * Narrowly controlled write-ahead operation. Caller must hold
 * the run lock and freeze all normal ChestFlow mutation, use the same server
 * thread, and revalidate actor/group/page/settings at each boundary.
 * No normal GUI/hopper/world path and no automatic replay.
 */
final class RecoveryControlledTransfer {
    interface Guard {void validate() throws IOException;}
    interface CatalogAck {void acknowledged(String exactSnapshot);}
    record Result(UUID transaction,String stateSha256,String playerSha256){}
    private final Path directory,state,playerFile;
    private final StateFile store;
    private final Catalog catalog;
    private final Network network;
    private final Inventory page;
    private final Player player;
    private final int pageIndex;
    private final RecoveryTransferPlan plan;
    private final Guard guard;
    private final CatalogAck ack;
    private final NamespacedKey marker,probe;
    private final UUID tx,oldStorageMarker,oldPlayerMarker;
    private final RecoveryIntentJournal.Participant pe,se;
    private final String boundRelativePlayerPath,oldReceiptHash;

    /** Read-only preflight and detached plan; no files or inventories changed. */
    RecoveryControlledTransfer(Plugin plugin,Path state,Path playerFile,StateFile store,Catalog catalog,Network network,
                                int pageIndex,Player player,RecoveryTransferPlan plan,Guard guard,CatalogAck ack)throws IOException{
        Objects.requireNonNull(plugin);this.state=state.toAbsolutePath().normalize();directory=this.state.getParent();
        this.playerFile=playerFile.toAbsolutePath().normalize();this.store=store;this.catalog=catalog;this.network=network;this.pageIndex=pageIndex;
        this.player=player;this.plan=plan;this.guard=guard;this.ack=ack;
        marker=new NamespacedKey(plugin,"transfer-marker");probe=new NamespacedKey(plugin,"transfer-save-probe");
        page=Objects.requireNonNull(network.page(pageIndex));
        if(!System.getProperty("os.name","").equalsIgnoreCase("Linux")||!Bukkit.getMinecraftVersion().equals("26.3")
                ||!Bukkit.getVersion().startsWith("26.3-278-")||!Bukkit.isPrimaryThread())throw new IOException("Unqualified runtime");
        qualifyDirectory(directory);qualifyDirectory(this.playerFile.getParent());
        if(!this.playerFile.getFileName().toString().equals(player.getUniqueId()+".dat")
                ||Files.exists(this.playerFile,LinkOption.NOFOLLOW_LINKS)&&!Files.isRegularFile(this.playerFile,LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Unexpected player data file");
        Path serverRoot=Path.of("").toRealPath();
        if(!this.playerFile.startsWith(serverRoot))throw new IOException("Player file escapes server root");
        boundRelativePlayerPath=serverRoot.relativize(this.playerFile).toString().replace('\\','/');
        if(!RecoveryIntentJournal.Binding.validRelativePlayerPath(boundRelativePlayerPath))
            throw new IOException("Unqualified bounded canonical relative player-data path");
        guard.validate();
        if(store.failed()||RecoveryIntentGate.pending(directory)||RecoveryResolutionJournal.pending(directory)||player.getPersistentDataContainer().has(probe))
            throw new IOException("Existing uncertain state or save probe");
        oldStorageMarker=catalog.lastRecoveryTransaction();oldPlayerMarker=marker();
        RecoveryCompletionReceipt.requireMarker(directory,oldStorageMarker);
        oldReceiptHash=receiptHash();
        if(!plan.stillBefore(player.getInventory().getStorageContents(),page.getStorageContents()))
            throw new IOException("Detached before state no longer matches");
        tx=UUID.randomUUID();
        pe=new RecoveryIntentJournal.Participant(player.getUniqueId(),oldPlayerMarker,
                RecoveryTransferPlan.encode(plan.playerBefore()),RecoveryTransferPlan.encode(plan.playerAfter()));
        se=new RecoveryIntentJournal.Participant(network.id,oldStorageMarker,
                RecoveryTransferPlan.encode(plan.storageBefore()),RecoveryTransferPlan.encode(plan.storageAfter()));

    }
    private static void qualifyDirectory(Path dir)throws IOException{
        if(!Files.isDirectory(dir,LinkOption.NOFOLLOW_LINKS)||!dir.toRealPath().equals(dir.toAbsolutePath().normalize())
                ||!Files.getFileStore(dir).supportsFileAttributeView("posix")||!Files.getFileStore(dir).type().equals("ext4"))
            throw new IOException("Expected qualified local ext4/POSIX directory without symlinks");
    }
    private UUID marker()throws IOException{
        String raw=player.getPersistentDataContainer().get(marker,PersistentDataType.STRING);
        if(raw==null){if(player.getPersistentDataContainer().has(marker))throw new IOException("Unexpected marker type");return null;}
        try{UUID id=UUID.fromString(raw);if(!id.toString().equals(raw))throw new IllegalArgumentException();return id;}
        catch(IllegalArgumentException ex){throw new IOException("Noncanonical player marker",ex);}
    }
    private static byte[] read(Path file,int limit)throws IOException{
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||!file.toRealPath().equals(file.toAbsolutePath().normalize())||Files.size(file)>limit)
            throw new IOException("Missing or unsupported durable file");
        try(InputStream in=Files.newInputStream(file,LinkOption.NOFOLLOW_LINKS)){
            byte[] data=in.readNBytes(limit+1);if(data.length>limit)throw new IOException("Durable file too large");return data;
        }
    }
    private static byte[] forceRead(Path file,int limit)throws IOException{
        qualifyDirectory(file.getParent());read(file,limit);
        try(FileChannel c=FileChannel.open(file,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS)){c.force(true);}
        RecoveryIntentJournal.forceDirectory(file.getParent());
        return read(file,limit);
    }
    private String saveCatalog()throws Exception{
        String snapshot=catalog.snapshot();
        byte[] expected=snapshot.getBytes(StandardCharsets.UTF_8);
        if(expected.length>RecoveryPlayerEvidence.MAX_NBT)throw new IOException("Catalog snapshot too large for controlled verification");
        store.flush(snapshot);
        byte[] actual=forceRead(state,RecoveryPlayerEvidence.MAX_NBT);
        if(!Arrays.equals(actual,expected))throw new IOException("Durable catalog bytes differ");
        Catalog verification=new Catalog();verification.loadSnapshot(snapshot);
        if(!catalog.sameState(verification))throw new IOException("Durable catalog cannot be round-tripped exactly");
        ack.acknowledged(snapshot);
        return RecoveryCompletionReceipt.sha256(actual);
    }
    private String savePlayer(UUID expectedMarker,ItemStack[] expected)throws IOException{
        player.saveData();
        byte[] actual=forceRead(playerFile,RecoveryPlayerEvidence.MAX_NBT);
        var proof=RecoveryPlayerEvidence.player(actual,player.getUniqueId(),marker.toString());
        if(RecoveryPlayerEvidence.player(actual,player.getUniqueId(),probe.toString()).marker()!=null
                ||!Objects.equals(expectedMarker,proof.marker())||!proof.slots().equals(RecoveryPlayerEvidence.paperBytes(RecoveryTransferPlan.encode(expected))))
            throw new IOException("Durable player marker or exact main inventory differs");
        return RecoveryCompletionReceipt.sha256(actual);
    }
    private void verifyActualSavePath()throws IOException{
        UUID nonce=UUID.randomUUID();
        player.getPersistentDataContainer().set(probe,PersistentDataType.STRING,nonce.toString());
        try{
            player.saveData();
            var evidence=RecoveryPlayerEvidence.player(forceRead(playerFile,RecoveryPlayerEvidence.MAX_NBT),player.getUniqueId(),probe.toString());
            if(!nonce.equals(evidence.marker())||!evidence.slots().equals(RecoveryPlayerEvidence.paperBytes(RecoveryTransferPlan.encode(plan.playerBefore()))))
                throw new IOException("Configured player file did not receive this exact save");
        }finally{player.getPersistentDataContainer().remove(probe);}
    }
    private String receiptHash()throws IOException{
        Path receipt=directory.resolve(RecoveryCompletionReceipt.NAME);
        return Files.notExists(receipt,LinkOption.NOFOLLOW_LINKS)?null:RecoveryCompletionReceipt.sha256(read(receipt,512));
    }
    private void verifyHashes(String stateHash,String playerHash)throws IOException{
        if(!stateHash.equals(RecoveryCompletionReceipt.sha256(read(state,RecoveryPlayerEvidence.MAX_NBT)))
                ||!playerHash.equals(RecoveryCompletionReceipt.sha256(read(playerFile,RecoveryPlayerEvidence.MAX_NBT))))
            throw new IOException("Exact durable participant evidence changed or is uncertain");
    }
    private void verifyBefore(String stateHash,String playerHash)throws IOException{
        guard.validate();
        if(!plan.stillBefore(player.getInventory().getStorageContents(),page.getStorageContents())
                ||!Objects.equals(oldStorageMarker,catalog.lastRecoveryTransaction())||!Objects.equals(oldPlayerMarker,marker()))
            throw new IOException("Before evidence changed");
        verifyHashes(stateHash,playerHash);
    }
    private void verifyAfter(String stateHash,String playerHash)throws IOException{
        guard.validate();
        if(!plan.exactAfter(player.getInventory().getStorageContents(),page.getStorageContents())
                ||!tx.equals(marker())||!tx.equals(catalog.lastRecoveryTransaction()))
            throw new IOException("Final exact participant evidence changed or is uncertain");
        verifyHashes(stateHash,playerHash);
    }
    /** Run only under global participant freeze. Any exception means uncertain
     * persistence and must cause sticky quarantine; never blindly retry. */
    Result execute()throws Exception{
        guard.validate();
        verifyActualSavePath();
        String beforePlayerHash=savePlayer(oldPlayerMarker,plan.playerBefore());
        String beforeStateHash=saveCatalog();
        verifyBefore(beforeStateHash,beforePlayerHash);
        // Bind the previously proved relative save path and the exact durable
        // before files only after both acknowledged baseline writes.
        if(!Objects.equals(oldReceiptHash,receiptHash()))throw new IOException("Prior receipt changed before intent");
        var binding=new RecoveryIntentJournal.Binding(boundRelativePlayerPath,beforeStateHash,beforePlayerHash,oldReceiptHash);
        var intent=new RecoveryIntentJournal.Intent(tx,"paper-26.3-item-bytes-v1",
                plan.direction()==RecoveryTransferPlan.Direction.DEPOSIT?RecoveryIntentJournal.Direction.DEPOSIT:RecoveryIntentJournal.Direction.WITHDRAW,
                pageIndex,pe,se,binding);
        byte[] exactIntent=RecoveryIntentJournal.encode(intent);
        RecoveryIntentJournal.create(directory,intent);
        verifyBefore(beforeStateHash,beforePlayerHash);
        page.setStorageContents(plan.storageAfter());
        catalog.recordRecoveryTransaction(tx);
        String stateHash=saveCatalog();
        guard.validate();
        if(!plan.storageAfterPlayerBefore(player.getInventory().getStorageContents(),page.getStorageContents())
                ||!tx.equals(catalog.lastRecoveryTransaction())||!Objects.equals(oldPlayerMarker,marker()))
            throw new IOException("Intermediate participant evidence changed");
        verifyHashes(stateHash,beforePlayerHash);
        player.getInventory().setStorageContents(plan.playerAfter());
        player.getPersistentDataContainer().set(marker,PersistentDataType.STRING,tx.toString());
        String playerHash=savePlayer(tx,plan.playerAfter());
        verifyAfter(stateHash,playerHash);
        RecoveryCompletionReceipt.complete(directory,intent,exactIntent,stateHash,playerHash,oldStorageMarker,
                ()->verifyAfter(stateHash,playerHash));
        return new Result(tx,stateHash,playerHash);
    }
}
