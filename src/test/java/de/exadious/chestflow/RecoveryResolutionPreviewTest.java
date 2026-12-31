package de.exadious.chestflow;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class RecoveryResolutionPreviewTest {
    @TempDir Path dir;
    private static final UUID RESOLUTION=UUID.randomUUID(),TX=UUID.randomUUID(),PLAYER=UUID.randomUUID(),GROUP=UUID.randomUUID();
    private static final String INTENT="a".repeat(64),PRIOR="b".repeat(64),PERSON="c".repeat(64),CATALOG="d".repeat(64);
    private static final String PATH="world/players/data/"+PLAYER+".dat";
    private static final byte[] TARGET="catalog target\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
    private static final String TARGET_SHA=RecoveryCompletionReceipt.sha256(TARGET);
    private RecoveryResolutionJournal.Plan plan(RecoveryResolutionJournal.Alignment a,String prior){
        return new RecoveryResolutionJournal.Plan(RESOLUTION,TX,PLAYER,GROUP,a,PATH,INTENT,prior,PERSON,CATALOG,TARGET_SHA,TARGET);
    }
    @Test void boundedEnvelopeCanonicalRoundTripBothAlignments()throws Exception{
        for(var a:RecoveryResolutionJournal.Alignment.values())for(String prior:new String[]{null,PRIOR}){
            var original=plan(a,prior);byte[] encoded=RecoveryResolutionJournal.encode(original);var decoded=RecoveryResolutionJournal.decode(encoded);
            assertArrayEquals(encoded,RecoveryResolutionJournal.encode(decoded));assertEquals(a,decoded.alignment());assertEquals(prior,decoded.priorReceiptSha256());
            assertEquals(PLAYER,decoded.player());assertEquals(PATH,decoded.relativePlayerFile());assertEquals(TARGET_SHA,decoded.targetCatalogSha256());
            assertArrayEquals(TARGET,decoded.targetCatalog());
        }
    }
    @Test void targetBytesDefensivelyCopiedAndHashBound(){
        byte[] raw=TARGET.clone();var p=new RecoveryResolutionJournal.Plan(RESOLUTION,TX,PLAYER,GROUP,RecoveryResolutionJournal.Alignment.AFTER,PATH,INTENT,null,PERSON,CATALOG,TARGET_SHA,raw);
        raw[0]^=1;byte[] from=p.targetCatalog();from[0]^=1;assertArrayEquals(TARGET,p.targetCatalog());
        assertThrows(IllegalArgumentException.class,()->new RecoveryResolutionJournal.Plan(RESOLUTION,TX,PLAYER,GROUP,RecoveryResolutionJournal.Alignment.AFTER,PATH,INTENT,null,PERSON,CATALOG,TARGET_SHA,raw));
    }
    @Test void invalidIdentityPathOrHashRefused(){
        var a=RecoveryResolutionJournal.Alignment.BEFORE;
        assertThrows(IllegalArgumentException.class,()->new RecoveryResolutionJournal.Plan(TX,TX,PLAYER,GROUP,a,PATH,INTENT,null,PERSON,CATALOG,TARGET_SHA,TARGET));
        assertThrows(IllegalArgumentException.class,()->new RecoveryResolutionJournal.Plan(RESOLUTION,TX,PLAYER,PLAYER,a,PATH,INTENT,null,PERSON,CATALOG,TARGET_SHA,TARGET));
        assertThrows(IllegalArgumentException.class,()->new RecoveryResolutionJournal.Plan(RESOLUTION,TX,PLAYER,GROUP,a,"../"+PLAYER+".dat",INTENT,null,PERSON,CATALOG,TARGET_SHA,TARGET));
        assertThrows(IllegalArgumentException.class,()->new RecoveryResolutionJournal.Plan(RESOLUTION,TX,PLAYER,GROUP,a,"world/players/data/"+GROUP+".dat",INTENT,null,PERSON,CATALOG,TARGET_SHA,TARGET));
        assertThrows(IllegalArgumentException.class,()->new RecoveryResolutionJournal.Plan(RESOLUTION,TX,PLAYER,GROUP,a,PATH,INTENT,"invalid",PERSON,CATALOG,TARGET_SHA,TARGET));
    }
    @Test void corruptedTornAndOversizedFramesRefused()throws Exception{
        byte[] encoded=RecoveryResolutionJournal.encode(plan(RecoveryResolutionJournal.Alignment.AFTER,PRIOR)),bad=encoded.clone();bad[bad.length-1]^=1;
        assertThrows(IOException.class,()->RecoveryResolutionJournal.decode(bad));
        assertThrows(IOException.class,()->RecoveryResolutionJournal.decode(Arrays.copyOf(encoded,encoded.length-1)));
        assertThrows(IOException.class,()->RecoveryResolutionJournal.decode(new byte[RecoveryResolutionJournal.MAX_FRAME+1]));
    }
    @Test void existingMalformedResolutionEvidenceFailsClosed()throws Exception{
        assertFalse(RecoveryResolutionJournal.pending(dir));Path file=dir.resolve(RecoveryResolutionJournal.NAME);Files.writeString(file,"unknown");
        assertTrue(RecoveryResolutionJournal.pending(dir));assertEquals("unknown",Files.readString(file));
    }
    @Test @EnabledOnOs(OS.LINUX) void danglingResolutionSymlinkFailsClosed()throws Exception{
        Files.createSymbolicLink(dir.resolve(RecoveryResolutionJournal.NAME),dir.resolve("missing"));assertTrue(RecoveryResolutionJournal.pending(dir));
    }
    @Test void receiptKindsNeverConfused()throws Exception{
        var p=plan(RecoveryResolutionJournal.Alignment.BEFORE,null);byte[] frame=RecoveryResolutionJournal.encode(p);
        var resolved=RecoveryResolutionWitness.forPlan(p,frame);byte[] bytes=RecoveryResolutionWitness.encode(resolved);
        assertEquals(resolved,RecoveryResolutionWitness.decode(bytes));assertThrows(IOException.class,()->RecoveryCompletionReceipt.decode(bytes));
        var parsed=RecoveryReceiptEvidence.decode(bytes);assertEquals("aligned-before",parsed.kind());assertEquals(TX,parsed.transaction());
        assertFalse(parsed.isOrdinaryCompletion(TX,INTENT,TARGET_SHA,PERSON));
        byte[] ordinary=RecoveryCompletionReceipt.encode(new RecoveryCompletionReceipt.Receipt(TX,INTENT,TARGET_SHA,PERSON));
        var o=RecoveryReceiptEvidence.decode(ordinary);assertEquals("ordinary-completion",o.kind());assertTrue(o.isOrdinaryCompletion(TX,INTENT,TARGET_SHA,PERSON));
        assertFalse(o.isOrdinaryCompletion(TX,INTENT,CATALOG,PERSON));
        bytes[bytes.length-2]^=1;assertThrows(IOException.class,()->RecoveryReceiptEvidence.decode(bytes));
    }
    @Test void noResolutionReceiptMayUseDifferentPlanFrame()throws Exception{
        var p=plan(RecoveryResolutionJournal.Alignment.AFTER,null);byte[] encoded=RecoveryResolutionJournal.encode(p);encoded[encoded.length-1]^=1;
        assertThrows(IOException.class,()->RecoveryResolutionWitness.forPlan(p,encoded));
    }
    @Test void exactExpiryAndWrongChallengeRefused(){
        var p=plan(RecoveryResolutionJournal.Alignment.BEFORE,null);String challenge="e".repeat(64);
        var preview=new RecoveryResolutionPreview.Preview(p,"f".repeat(64),challenge,1234);
        assertTrue(RecoveryResolutionPreview.challengeMatches(preview,challenge,1234));
        assertFalse(RecoveryResolutionPreview.challengeMatches(preview,challenge,1235));
        assertFalse(RecoveryResolutionPreview.challengeMatches(preview,"0".repeat(64),1233));
        assertFalse(RecoveryResolutionPreview.challengeMatches(preview,null,1233));
    }
    @Test void initialGuardRefusalDoesNotReadOrWriteFiles()throws Exception{
        assertThrows(IOException.class,()->RecoveryResolutionPreview.capture(dir,dir.resolve("state.yml"),()->{throw new IOException("guard refused");}));
        try(var files=Files.list(dir)){assertEquals(0,files.count());}
    }
    @Test @EnabledOnOs(OS.LINUX) void receiptReaderRefusesSymlinkAndOversize()throws Exception{
        Path receipt=dir.resolve(RecoveryCompletionReceipt.NAME);Path elsewhere=dir.resolve("elsewhere");Files.writeString(elsewhere,"unrelated");Files.createSymbolicLink(receipt,elsewhere);
        assertThrows(IOException.class,()->RecoveryReceiptEvidence.readOptional(dir));assertEquals("unrelated",Files.readString(elsewhere));
        Files.delete(receipt);Files.write(receipt,new byte[RecoveryReceiptEvidence.MAX_BYTES+1]);
        assertThrows(IOException.class,()->RecoveryReceiptEvidence.readOptional(dir));
    }
}
