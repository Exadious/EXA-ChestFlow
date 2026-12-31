package de.exadious.chestflow;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/** Quarantined read-only exact inspection. No restoration or marker changes. */
final class RecoveryExactInspection {
    private RecoveryExactInspection(){}
    private static byte[] read(Path path,int max)throws IOException{
        Path absolute=path.toAbsolutePath().normalize();
        if(!Files.isRegularFile(absolute,LinkOption.NOFOLLOW_LINKS)||!absolute.toRealPath().equals(absolute)||Files.size(absolute)>max)
            throw new IOException("Missing, symlinked or oversized selected evidence");
        try(InputStream in=Files.newInputStream(absolute,LinkOption.NOFOLLOW_LINKS)){
            byte[] data=in.readNBytes(max+1);if(data.length>max)throw new IOException("Oversized selected evidence");return data;
        }
    }
    private static byte[] optional(Path path,int max)throws IOException{
        return Files.notExists(path,LinkOption.NOFOLLOW_LINKS)?null:read(path,max);
    }
    private static String text(byte[] bytes)throws CharacterCodingException{
        return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString();
    }
    private static Path selectedPlayer(Path root,RecoveryIntentJournal.Intent intent,String requested)throws IOException{
        String relative;
        if(intent.binding()!=null){
            relative=intent.binding().relativePlayerFile();
            if(requested!=null&&!requested.equals(relative))throw new IOException("Explicit path disagrees with bound intent");
        }else{
            if(requested==null)throw new IOException("Legacy V1 intent has no bound player path; explicitly select a relative UUID.dat copy for diagnosis only");
            relative=requested;
        }
        Path raw=Path.of(relative);
        if(raw.isAbsolute())throw new IOException("Select a relative player file under the server root");
        Path result=root.resolve(raw).normalize();
        if(!result.startsWith(root)||!result.getFileName().toString().equals(intent.player().id()+".dat"))
            throw new IOException("Selected path escapes the server root or has a different player UUID");
        if(intent.binding()!=null&&!root.relativize(result).toString().replace('\\','/').equals(relative))
            throw new IOException("Bound player path is not canonical");
        return result;
    }
    static void report(CommandSender sender,Catalog loaded,Path data,boolean startupSnapshot,String requestedPlayerFile){
        sender.sendMessage("ChestFlow exact review: READ ONLY; no replay, no unlock, no inventory changes.");
        try{
            if(!startupSnapshot||!Bukkit.getOnlinePlayers().isEmpty())throw new IOException("Use a quarantined startup snapshot with no online players");
            Path root=Path.of("").toRealPath(),directory=data.toAbsolutePath().normalize().getParent();
            Path pending=directory.resolve(RecoveryIntentGate.PENDING_NAME);
            byte[] frame=read(pending,RecoveryIntentJournal.MAX_FRAME);
            RecoveryIntentJournal.Intent intent=RecoveryIntentJournal.decode(frame);
            Path playerPath=selectedPlayer(root,intent,requestedPlayerFile);
            Path receiptFile=directory.resolve(RecoveryCompletionReceipt.NAME);
            byte[] receipt=optional(receiptFile,512);
            byte[] state=read(data,RecoveryPlayerEvidence.MAX_NBT),player=read(playerPath,RecoveryPlayerEvidence.MAX_NBT);
            Catalog independent=new Catalog();independent.loadSnapshot(text(state));
            if(!loaded.sameState(independent))throw new IOException("Loaded catalog differs from selected on-disk snapshot");
            Network network=independent.groups.get(intent.storage().id());
            RecoveryExactClassification.Storage storage=null;
            if(network!=null&&network.kind==Network.Kind.CHEST&&network.owner.equals(intent.player().id())
                    &&network.pageCount()==1&&network.sort==Network.Sort.OFF&&network.overflow==null
                    &&independent.groups.values().stream().noneMatch(n->network.id.equals(n.overflow))
                    &&network.page(intent.page())!=null){
                storage=new RecoveryExactClassification.Storage(network.id,intent.page(),independent.lastRecoveryTransaction(),
                        RecoveryPlayerEvidence.paperSlots(RecoveryTransferPlan.encode(network.page(intent.page()).getStorageContents()),54));
            }
            var playerProof=RecoveryPlayerEvidence.player(player,intent.player().id(),"exa-chestflow:transfer-marker");
            var result=RecoveryExactClassification.classify(intent,playerProof,storage);
            boolean priorReceiptMatches=false,completionReceiptMatches=false;
            if(intent.binding()!=null){
                String stateHash=RecoveryCompletionReceipt.sha256(state),playerHash=RecoveryCompletionReceipt.sha256(player);
                String actualReceiptHash=receipt==null?null:RecoveryCompletionReceipt.sha256(receipt);
                priorReceiptMatches=Objects.equals(actualReceiptHash,intent.binding().priorReceiptSha256());
                if(receipt!=null){
                    try{
                        var witness=RecoveryCompletionReceipt.decode(receipt);
                        if(priorReceiptMatches&&!Objects.equals(witness.transaction(),intent.storage().priorMarker()))priorReceiptMatches=false;
                        completionReceiptMatches=witness.transaction().equals(intent.transaction())
                                &&witness.journalSha256().equals(RecoveryCompletionReceipt.sha256(frame))
                                &&witness.stateSha256().equals(stateHash)&&witness.playerSha256().equals(playerHash);
                    }catch(IOException invalid){priorReceiptMatches=false;}
                }
                boolean playerBeforeInvalid=result.player()==RecoveryExactClassification.Side.BEFORE&&!intent.binding().beforePlayerSha256().equals(playerHash);
                boolean storageBeforeInvalid=result.storage()==RecoveryExactClassification.Side.BEFORE&&!intent.binding().beforeStateSha256().equals(stateHash);
                // V2 binds exact before-file and prior-witness evidence; a
                // typed match alone cannot override changed bound bytes.
                if(!priorReceiptMatches&&!completionReceiptMatches){playerBeforeInvalid=true;storageBeforeInvalid=true;}
                if(playerBeforeInvalid||storageBeforeInvalid)
                    result=RecoveryExactClassification.classify(intent,playerBeforeInvalid?null:playerProof,storageBeforeInvalid?null:storage);
            }
            // The console is not a storage lock for the vanilla data file.
            // Re-read every explicitly chosen input, and fail closed on change.
            if(!Bukkit.getOnlinePlayers().isEmpty()||!loaded.sameState(independent)
                    ||!MessageDigest.isEqual(frame,read(pending,RecoveryIntentJournal.MAX_FRAME))
                    ||!MessageDigest.isEqual(state,read(data,RecoveryPlayerEvidence.MAX_NBT))
                    ||!MessageDigest.isEqual(player,read(playerPath,RecoveryPlayerEvidence.MAX_NBT))
                    ||!Arrays.equals(receipt,optional(receiptFile,512)))
                throw new IOException("Selected evidence changed during review");
            sender.sendMessage("Exact controlled intent "+result.transaction()+": player="+result.player()+" storage="+result.storage()+" assessment="+result.assessment());
            sender.sendMessage("Player path: "+(intent.binding()==null?"legacy explicitly selected; not bound to journal":"bound relative path"));
            if(intent.binding()!=null){
                sender.sendMessage("Before file hashes: storage="+intent.binding().beforeStateSha256().equals(RecoveryCompletionReceipt.sha256(state))
                        +" player="+intent.binding().beforePlayerSha256().equals(RecoveryCompletionReceipt.sha256(player)));
                sender.sendMessage("Bound prior receipt matches="+priorReceiptMatches+"; current completion receipt and exact hashes match="+completionReceiptMatches+".");
            }
            sender.sendMessage("Review concerns exact selected main inventory and one virtual page only, NOT whole-world consistency. Preserve evidence and keep server offline if uncertain.");
        }catch(Exception e){
            sender.sendMessage("Exact review: UNKNOWN_RETAIN; evidence absent, unsupported, changed or ambiguous. No files written.");
        }
    }
}
