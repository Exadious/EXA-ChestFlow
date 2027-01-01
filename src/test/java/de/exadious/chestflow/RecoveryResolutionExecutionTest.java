package de.exadious.chestflow;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static de.exadious.chestflow.RecoveryResolutionPhases.Phase.*;

class RecoveryResolutionExecutionTest {
    @TempDir Path dir;
    private static final UUID PLAYER=UUID.randomUUID(),GROUP=UUID.randomUUID(),TX=UUID.randomUUID(),RES=UUID.randomUUID();
    private static final byte[] DIRTY={1,2,3},PLAYER_FILE={4,5,6},SOURCE={7,8,9},TARGET={10,11,12};
    private static final String REL="world/players/data/"+PLAYER+".dat";
    private static String sha(byte[] b){return RecoveryCompletionReceipt.sha256(b);}
    private RecoveryIntentJournal.Intent intent(UUID prior,byte[] receipt){
        return new RecoveryIntentJournal.Intent(TX,"synthetic-opaque-v1",RecoveryIntentJournal.Direction.DEPOSIT,0,
                new RecoveryIntentJournal.Participant(PLAYER,null,new byte[]{1},new byte[]{2}),
                new RecoveryIntentJournal.Participant(GROUP,prior,new byte[]{3},new byte[]{4}),
                new RecoveryIntentJournal.Binding(REL,sha(SOURCE),sha(PLAYER_FILE),receipt==null?null:sha(receipt)));
    }
    private RecoveryResolutionExecutionEnvelope.Bound bound(byte[] target,byte[] prior)throws Exception{
        UUID priorId=prior==null?null:RecoveryReceiptEvidence.decode(prior).transaction();
        byte[] frame=RecoveryIntentJournal.encode(intent(priorId,prior));
        var plan=new RecoveryResolutionJournal.Plan(RES,TX,PLAYER,GROUP,RecoveryResolutionJournal.Alignment.BEFORE,REL,sha(frame),prior==null?null:sha(prior),
                sha(PLAYER_FILE),sha(SOURCE),sha(target),target);
        return new RecoveryResolutionExecutionEnvelope.Bound(plan,sha(DIRTY),frame,SOURCE,prior);
    }
    private byte[] witness(RecoveryResolutionExecutionEnvelope.Bound bound,byte[] frame)throws Exception{
        return RecoveryResolutionWitness.encode(RecoveryResolutionExecutionEnvelope.receipt(bound,frame));
    }
    @Test void canonicalOuterRoundTripRetainsFullOriginalEvidence()throws Exception{
        byte[] prior=RecoveryCompletionReceipt.encode(new RecoveryCompletionReceipt.Receipt(UUID.randomUUID(),sha(new byte[]{1}),sha(SOURCE),sha(PLAYER_FILE)));
        var b=bound(TARGET,prior);byte[] frame=RecoveryResolutionExecutionEnvelope.encode(b);
        var decoded=RecoveryResolutionExecutionEnvelope.decode(frame);
        assertArrayEquals(frame,RecoveryResolutionExecutionEnvelope.encode(decoded));assertArrayEquals(b.originalIntent(),decoded.originalIntent());
        assertArrayEquals(SOURCE,decoded.originalCatalog());assertArrayEquals(prior,decoded.priorReceipt());assertEquals(sha(DIRTY),decoded.dirtySha256());
        byte[] copy=decoded.originalCatalog();copy[0]^=1;assertArrayEquals(SOURCE,decoded.originalCatalog());
        copy=decoded.priorReceipt();copy[0]^=1;assertArrayEquals(prior,decoded.priorReceipt());
    }
    @Test void absentPriorRoundTripAndReceiptBindsOuterNotInner()throws Exception{
        var b=bound(TARGET,null);byte[] frame=RecoveryResolutionExecutionEnvelope.encode(b);
        assertNull(RecoveryResolutionExecutionEnvelope.decode(frame).priorReceipt());
        var done=RecoveryResolutionExecutionEnvelope.receipt(b,frame);assertEquals(sha(frame),done.resolutionSha256());
        assertNotEquals(sha(RecoveryResolutionJournal.encode(b.plan())),done.resolutionSha256());
        byte[] altered=frame.clone();altered[0]^=1;assertThrows(IOException.class,()->RecoveryResolutionExecutionEnvelope.receipt(b,altered));
    }
    @Test void mismatchedOriginalEvidenceCannotBind()throws Exception{
        var b=bound(TARGET,null);var plan=b.plan();byte[] wrong=b.originalIntent();wrong[wrong.length-1]^=1;
        assertThrows(IllegalArgumentException.class,()->new RecoveryResolutionExecutionEnvelope.Bound(plan,sha(DIRTY),wrong,SOURCE,null));
        assertThrows(IllegalArgumentException.class,()->new RecoveryResolutionExecutionEnvelope.Bound(plan,sha(DIRTY),b.originalIntent(),TARGET,null));
        assertThrows(IllegalArgumentException.class,()->new RecoveryResolutionExecutionEnvelope.Bound(plan,"bad",b.originalIntent(),SOURCE,null));
        assertThrows(IllegalArgumentException.class,()->new RecoveryResolutionExecutionEnvelope.Bound(plan,sha(DIRTY),b.originalIntent(),SOURCE,new byte[]{1}));
    }
    @Test void corruptedTornOversizedOuterRefused()throws Exception{
        byte[] frame=RecoveryResolutionExecutionEnvelope.encode(bound(TARGET,null)),bad=frame.clone();bad[bad.length-1]^=1;
        assertThrows(IOException.class,()->RecoveryResolutionExecutionEnvelope.decode(bad));
        assertThrows(IOException.class,()->RecoveryResolutionExecutionEnvelope.decode(Arrays.copyOf(frame,frame.length-1)));
        assertThrows(IOException.class,()->RecoveryResolutionExecutionEnvelope.decode(new byte[RecoveryResolutionExecutionEnvelope.MAX_FRAME+1]));
    }
    @Test void expectedStrictResolutionPhases()throws Exception{
        var b=bound(TARGET,null);byte[] frame=RecoveryResolutionExecutionEnvelope.encode(b),done=witness(b,frame),i=b.originalIntent();
        assertEquals(ORIGINAL_CATALOG,RecoveryResolutionExecutionPhases.inspect(b,frame,DIRTY,PLAYER_FILE,SOURCE,i,null));
        assertEquals(TARGET_CATALOG,RecoveryResolutionExecutionPhases.inspect(b,frame,DIRTY,PLAYER_FILE,TARGET,i,null));
        assertEquals(RESOLUTION_RECEIPT_WITH_INTENT,RecoveryResolutionExecutionPhases.inspect(b,frame,DIRTY,PLAYER_FILE,TARGET,i,done));
        assertEquals(RESOLUTION_RECEIPT_AFTER_INTENT_REMOVAL,RecoveryResolutionExecutionPhases.inspect(b,frame,DIRTY,PLAYER_FILE,TARGET,null,done));
        assertEquals(UNKNOWN_RETAIN,RecoveryResolutionExecutionPhases.inspect(b,frame,DIRTY,PLAYER_FILE,SOURCE,i,done));
        assertEquals(UNKNOWN_RETAIN,RecoveryResolutionExecutionPhases.inspect(b,frame,DIRTY,PLAYER_FILE,TARGET,null,null));
    }
    @Test void mismatchingEvidenceNeverGivesExecutionPhase()throws Exception{
        var b=bound(TARGET,null);byte[] frame=RecoveryResolutionExecutionEnvelope.encode(b),done=witness(b,frame),i=b.originalIntent();
        assertEquals(UNKNOWN_RETAIN,RecoveryResolutionExecutionPhases.inspect(b,frame,new byte[]{1},PLAYER_FILE,TARGET,i,done));
        assertEquals(UNKNOWN_RETAIN,RecoveryResolutionExecutionPhases.inspect(b,frame,DIRTY,new byte[]{1},TARGET,i,done));
        assertEquals(UNKNOWN_RETAIN,RecoveryResolutionExecutionPhases.inspect(b,frame,DIRTY,PLAYER_FILE,new byte[]{1},i,done));
        assertEquals(UNKNOWN_RETAIN,RecoveryResolutionExecutionPhases.inspect(b,frame,DIRTY,PLAYER_FILE,TARGET,new byte[]{1},done));
        byte[] changed=frame.clone();changed[0]^=1;
        assertEquals(UNKNOWN_RETAIN,RecoveryResolutionExecutionPhases.inspect(b,changed,DIRTY,PLAYER_FILE,TARGET,i,done));
        byte[] inner=RecoveryResolutionWitness.encode(RecoveryResolutionWitness.forPlan(b.plan(),RecoveryResolutionJournal.encode(b.plan())));
        assertEquals(UNKNOWN_RETAIN,RecoveryResolutionExecutionPhases.inspect(b,frame,DIRTY,PLAYER_FILE,TARGET,i,inner));
    }
    @Test void exactNoOpIsAlreadyTarget()throws Exception{
        var b=bound(SOURCE,null);byte[] frame=RecoveryResolutionExecutionEnvelope.encode(b);
        assertEquals(TARGET_CATALOG,RecoveryResolutionExecutionPhases.inspect(b,frame,DIRTY,PLAYER_FILE,SOURCE,b.originalIntent(),null));
    }
    @Test @EnabledOnOs(OS.LINUX) void normalCompletionCanReplaceExactDistinctPriorButNotAlteredPrior()throws Exception{
        UUID prior=UUID.randomUUID();var resolved=new RecoveryResolutionWitness.Receipt(prior,UUID.randomUUID(),RecoveryResolutionJournal.Alignment.BEFORE,
                sha(new byte[]{1}),sha(new byte[]{2}),sha(SOURCE),sha(PLAYER_FILE));
        byte[] raw=RecoveryResolutionWitness.encode(resolved);Path receipt=dir.resolve(RecoveryCompletionReceipt.NAME);
        Files.write(receipt,raw);RecoveryCompletionReceipt.requireMarker(dir,prior);
        assertThrows(IOException.class,()->RecoveryCompletionReceipt.decode(raw));
        var i=intent(prior,raw);RecoveryIntentJournal.create(dir,i);byte[] pending=RecoveryIntentJournal.encode(i);
        var changed=new RecoveryResolutionWitness.Receipt(prior,resolved.resolution(),resolved.alignment(),resolved.journalSha256(),resolved.resolutionSha256(),sha(TARGET),sha(PLAYER_FILE));
        byte[] other=RecoveryResolutionWitness.encode(changed);Files.write(receipt,other);RecoveryCompletionReceipt.requireMarker(dir,prior);
        assertThrows(IOException.class,()->RecoveryCompletionReceipt.complete(dir,i,pending,sha(TARGET),sha(PLAYER_FILE),prior,()->{}));
        assertArrayEquals(other,Files.readAllBytes(receipt));assertArrayEquals(pending,Files.readAllBytes(dir.resolve(RecoveryIntentGate.PENDING_NAME)));
        Files.write(receipt,raw);RecoveryCompletionReceipt.complete(dir,i,pending,sha(TARGET),sha(PLAYER_FILE),prior,()->{});
        assertTrue(RecoveryReceiptEvidence.load(dir).isOrdinaryCompletion(TX,sha(pending),sha(TARGET),sha(PLAYER_FILE)));
        assertFalse(Files.exists(dir.resolve(RecoveryIntentGate.PENDING_NAME)));
    }
}
