package de.exadious.chestflow;

import org.bukkit.inventory.ItemStack;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.security.MessageDigest;
import java.util.*;

/** Pure-in-memory resolution planning on independently loaded snapshots.
 * Caller must prove server/player path, login lockdown/no post-crash activity,
 * exclusive lock and explicit stopped-backup confirmation. No file writes. */
final class RecoveryResolutionPlanner {
    private RecoveryResolutionPlanner(){}
    private static String text(byte[] bytes)throws IOException{
        if(bytes.length>RecoveryResolutionJournal.MAX_CATALOG)throw new IOException("Catalog size limit");
        return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString();
    }
    private static byte[] snapshot(Catalog c,UUID marker){return c.snapshotWithRecoveryMarker(marker).getBytes(StandardCharsets.UTF_8);}
    private static Catalog read(byte[] raw)throws Exception{
        Catalog c=new Catalog();c.loadSnapshot(text(raw));return c;
    }
    private static Network network(Catalog c,RecoveryIntentJournal.Intent i)throws IOException{
        Network n=c.groups.get(i.storage().id());
        if(n==null||n.kind!=Network.Kind.CHEST||!n.owner.equals(i.player().id())||n.pageCount()!=1||n.sort!=Network.Sort.OFF
                ||n.overflow!=null||c.groups.values().stream().anyMatch(g->n.id.equals(g.overflow)))
            throw new IOException("Owned narrow storage group no longer qualifies");
        return n;
    }
    private static ItemStack[] page(byte[] encoded,List<String> expected)throws IOException{
        ItemStack[] items=ItemStack.deserializeItemsFromBytes(encoded);
        if(items.length!=54||!expected.equals(RecoveryPlayerEvidence.paperSlots(RecoveryTransferPlan.encode(items),54)))
            throw new IOException("Exact storage page is not reversibly decodable");
        return items;
    }
    private static String sha(byte[] b){return RecoveryCompletionReceipt.sha256(b);}
    static RecoveryResolutionJournal.Plan plan(RecoveryIntentJournal.Intent i,byte[] frame,byte[] state,byte[] player,byte[] receipt)throws Exception{
        if(i.binding()==null||!MessageDigest.isEqual(frame,RecoveryIntentJournal.encode(i)))
            throw new IOException("Resolution requires exact V2 bound intent (legacy diagnostic only)");
        var expected=RecoveryExactClassification.expected(i);
        Catalog selected=read(state);Network target=network(selected,i);
        if(!MessageDigest.isEqual(state,snapshot(selected,selected.lastRecoveryTransaction())))
            throw new IOException("Selected catalog cannot round-trip to its exact original bytes; refuse");
        var proof=RecoveryPlayerEvidence.player(player,i.player().id(),"exa-chestflow:transfer-marker");
        var storage=new RecoveryExactClassification.Storage(target.id,0,selected.lastRecoveryTransaction(),
                RecoveryPlayerEvidence.paperSlots(RecoveryTransferPlan.encode(target.page(0).getStorageContents()),54));
        var classification=RecoveryExactClassification.classify(i,proof,storage);
        if(classification.assessment()==RecoveryExactClassification.Assessment.UNKNOWN_RETAIN
                ||classification.player()==RecoveryExactClassification.Side.AFTER&&classification.storage()==RecoveryExactClassification.Side.BEFORE)
            throw new IOException("Unknown or unexpected player-first state; retain for manual analysis");
        // Reconstruct the *entire* exact catalog before snapshot using the
        // detached target page plus the previously recorded catalog marker.
        // If any unrelated content changed or encoding differs, refuse.
        Catalog reconstructed=read(state);network(reconstructed,i).page(0).setStorageContents(page(i.storage().before(),expected.storageBefore()));
        if(!i.binding().beforeStateSha256().equals(sha(snapshot(reconstructed,i.storage().priorMarker()))))
            throw new IOException("Entire exact before catalog cannot be proved");
        if(classification.player()==RecoveryExactClassification.Side.BEFORE&&!i.binding().beforePlayerSha256().equals(sha(player)))
            throw new IOException("Exact prior player file changed after acknowledgement");
        String receiptHash=receipt==null?null:sha(receipt);
        if(Objects.equals(receiptHash,i.binding().priorReceiptSha256())){
            if(receipt!=null&& !RecoveryCompletionReceipt.decode(receipt).transaction().equals(i.storage().priorMarker()))
                throw new IOException("Bound previous receipt marker disagrees");
        }else{
            // The only other qualified witness is actual ordinary completion
            // of this exact transaction and the exact still unchanged files.
            if(receipt==null||classification.assessment()!=RecoveryExactClassification.Assessment.BOTH_AFTER)
                throw new IOException("Completion witness changed outside expected order");
            var done=RecoveryCompletionReceipt.decode(receipt);
            if(!done.transaction().equals(i.transaction())||!done.journalSha256().equals(sha(frame))
                    ||!done.stateSha256().equals(sha(state))||!done.playerSha256().equals(sha(player)))
                throw new IOException("New completion witness does not bind exact observed participants");
        }
        var alignment=classification.player()==RecoveryExactClassification.Side.BEFORE
                ?RecoveryResolutionJournal.Alignment.BEFORE:RecoveryResolutionJournal.Alignment.AFTER;
        byte[] wanted;
        if(alignment==RecoveryResolutionJournal.Alignment.BEFORE){
            target.page(0).setStorageContents(page(i.storage().before(),expected.storageBefore()));
            wanted=snapshot(selected,i.transaction());
        }else{
            // Both actual after snapshots already match; no catalog rewrite.
            wanted=state.clone();
        }
        Catalog verify=read(wanted);
        if(!i.transaction().equals(verify.lastRecoveryTransaction())||!MessageDigest.isEqual(wanted,snapshot(verify,i.transaction())))
            throw new IOException("Target resolution catalog cannot round-trip exactly");
        List<String> wantedSlots=alignment==RecoveryResolutionJournal.Alignment.BEFORE?expected.storageBefore():expected.storageAfter();
        if(!wantedSlots.equals(RecoveryPlayerEvidence.paperSlots(RecoveryTransferPlan.encode(network(verify,i).page(0).getStorageContents()),54)))
            throw new IOException("Target exact page does not match chosen player side");
        return new RecoveryResolutionJournal.Plan(UUID.randomUUID(),i.transaction(),i.player().id(),i.storage().id(),alignment,
                i.binding().relativePlayerFile(),sha(frame),receiptHash,sha(player),sha(state),sha(wanted),wanted);
    }
}
