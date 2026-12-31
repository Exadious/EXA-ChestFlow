package de.exadious.chestflow;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class RecoveryCompletionReceiptTest {
    @TempDir Path dir;
    private static final UUID PLAYER=UUID.randomUUID(), GROUP=UUID.randomUUID();
    private static final String STATE="1".repeat(64), PERSON="2".repeat(64);
    private Path pending(){return dir.resolve(RecoveryIntentGate.PENDING_NAME);}
    private Path receipt(){return dir.resolve(RecoveryCompletionReceipt.NAME);}
    private RecoveryIntentJournal.Intent intent(UUID prior){
        return new RecoveryIntentJournal.Intent(UUID.randomUUID(),"synthetic-opaque-v1",RecoveryIntentJournal.Direction.DEPOSIT,0,
                new RecoveryIntentJournal.Participant(PLAYER,prior,new byte[]{1},new byte[]{2}),
                new RecoveryIntentJournal.Participant(GROUP,prior,new byte[]{3},new byte[]{4}));
    }
    private void complete(RecoveryIntentJournal.Intent i,UUID prior,RecoveryCompletionReceipt.Verification v)throws IOException{
        RecoveryCompletionReceipt.complete(dir,i,RecoveryIntentJournal.encode(i),STATE,PERSON,prior,v);
    }
    @Test void receiptRoundTripAndChecksum()throws IOException{
        var original=new RecoveryCompletionReceipt.Receipt(UUID.randomUUID(),"0".repeat(64),STATE,PERSON);
        byte[] encoded=RecoveryCompletionReceipt.encode(original);
        assertEquals(original,RecoveryCompletionReceipt.decode(encoded));
        encoded[15]^=1;assertThrows(IOException.class,()->RecoveryCompletionReceipt.decode(encoded));
        assertThrows(IllegalArgumentException.class,()->new RecoveryCompletionReceipt.Receipt(UUID.randomUUID(),"1",STATE,PERSON));
    }
    @Test void absentMarkerAndReceiptAreOnlyHealthyPairWithoutReceipt()throws IOException{
        assertNull(RecoveryCompletionReceipt.load(dir));
        RecoveryCompletionReceipt.requireMarker(dir,null);
        assertThrows(IOException.class,()->RecoveryCompletionReceipt.requireMarker(dir,UUID.randomUUID()));
        Files.writeString(receipt(),"malformed");
        assertThrows(IOException.class,()->RecoveryCompletionReceipt.requireMarker(dir,null));
    }
    @Test @EnabledOnOs(OS.LINUX) void verifiedReceiptPrecedesRemovalAndIsOwnerOnly()throws Exception{
        var i=intent(null);RecoveryIntentJournal.create(dir,i);
        var calls=new java.util.ArrayList<Boolean>();
        complete(i,null,()->{calls.add(Files.exists(pending()));assertEquals(i.transaction(),RecoveryCompletionReceipt.load(dir).transaction());});
        assertEquals(java.util.List.of(true,false),calls);
        assertFalse(Files.exists(pending()));
        assertEquals(i.transaction(),RecoveryCompletionReceipt.load(dir).transaction());
        assertEquals(RecoveryCompletionReceipt.sha256(RecoveryIntentJournal.encode(i)),RecoveryCompletionReceipt.load(dir).journalSha256());
        assertEquals(PosixFilePermissions.fromString("rw-------"),Files.getPosixFilePermissions(receipt()));
        RecoveryCompletionReceipt.requireMarker(dir,i.transaction());
    }
    @Test @EnabledOnOs(OS.LINUX) void secondReceiptReplacesExactPriorAndRemainsBounded()throws Exception{
        var first=intent(null);RecoveryIntentJournal.create(dir,first);complete(first,null,()->{});
        byte[] before=Files.readAllBytes(receipt());
        var second=intent(first.transaction());RecoveryIntentJournal.create(dir,second);complete(second,first.transaction(),()->{});
        assertFalse(Files.exists(pending()));assertFalse(java.util.Arrays.equals(before,Files.readAllBytes(receipt())));
        assertEquals(second.transaction(),RecoveryCompletionReceipt.load(dir).transaction());
        assertThrows(IOException.class,()->RecoveryCompletionReceipt.requireMarker(dir,first.transaction()));
        try(var files=Files.list(dir)){assertEquals(1,files.count());}
    }
    @Test @EnabledOnOs(OS.LINUX) void boundPriorReceiptHashCannotBeReplacedEvenWithSameTransactionMarker()throws Exception{
        var first=intent(null);RecoveryIntentJournal.create(dir,first);complete(first,null,()->{});
        byte[] exactFirst=Files.readAllBytes(receipt());
        var next=intent(first.transaction());
        var bound=new RecoveryIntentJournal.Intent(next.transaction(),next.codec(),next.direction(),next.page(),next.player(),next.storage(),
                new RecoveryIntentJournal.Binding("world/players/data/"+PLAYER+".dat",STATE,PERSON,RecoveryCompletionReceipt.sha256(exactFirst)));
        RecoveryIntentJournal.create(dir,bound);byte[] evidence=Files.readAllBytes(pending());
        var changed=new RecoveryCompletionReceipt.Receipt(first.transaction(),"4".repeat(64),STATE,PERSON);
        Files.write(receipt(),RecoveryCompletionReceipt.encode(changed));
        RecoveryCompletionReceipt.requireMarker(dir,first.transaction());
        assertThrows(IOException.class,()->complete(bound,first.transaction(),()->{}));
        assertArrayEquals(evidence,Files.readAllBytes(pending()));assertEquals(changed,RecoveryCompletionReceipt.load(dir));
        Files.write(receipt(),exactFirst);complete(bound,first.transaction(),()->{});
        assertFalse(Files.exists(pending()));assertEquals(bound.transaction(),RecoveryCompletionReceipt.load(dir).transaction());
    }
    @Test @EnabledOnOs(OS.LINUX) void priorMismatchPreservesBothWitnesses()throws Exception{
        var first=intent(null);RecoveryIntentJournal.create(dir,first);complete(first,null,()->{});
        var wrong=intent(null);RecoveryIntentJournal.create(dir,wrong);
        byte[] p=Files.readAllBytes(pending()),r=Files.readAllBytes(receipt());
        assertThrows(IOException.class,()->complete(wrong,null,()->{}));
        assertArrayEquals(p,Files.readAllBytes(pending()));assertArrayEquals(r,Files.readAllBytes(receipt()));
    }
    @Test @EnabledOnOs(OS.LINUX) void changedIntentRefusesWithoutCreatingReceipt()throws Exception{
        var i=intent(null);RecoveryIntentJournal.create(dir,i);
        byte[] corrupt=Files.readAllBytes(pending());corrupt[25]^=1;Files.write(pending(),corrupt);
        assertThrows(IOException.class,()->complete(i,null,()->{}));
        assertArrayEquals(corrupt,Files.readAllBytes(pending()));assertFalse(Files.exists(receipt()));
    }
    @Test @EnabledOnOs(OS.LINUX) void symlinkReceiptNeverFollowedOrOverwritten()throws Exception{
        Path other=dir.resolve("other");Files.writeString(other,"unrelated");Files.createSymbolicLink(receipt(),other);
        var i=intent(null);RecoveryIntentJournal.create(dir,i);
        assertThrows(IOException.class,()->complete(i,null,()->{}));
        assertEquals("unrelated",Files.readString(other));assertTrue(Files.isSymbolicLink(receipt()));assertTrue(Files.exists(pending()));
    }
    @Test @EnabledOnOs(OS.LINUX) void verificationFailureAfterReceiptPreservesPending()throws Exception{
        var i=intent(null);RecoveryIntentJournal.create(dir,i);byte[] evidence=Files.readAllBytes(pending());
        assertThrows(IOException.class,()->complete(i,null,()->{throw new IOException("changed participant");}));
        assertArrayEquals(evidence,Files.readAllBytes(pending()));assertEquals(i.transaction(),RecoveryCompletionReceipt.load(dir).transaction());
        assertThrows(IOException.class,()->complete(i,null,()->{}));
    }
    @Test @EnabledOnOs(OS.LINUX) void verificationFailureAfterRemovalCannotAcknowledge()throws Exception{
        var i=intent(null);RecoveryIntentJournal.create(dir,i);
        assertThrows(IOException.class,()->complete(i,null,()->{if(!Files.exists(pending()))throw new IOException("post-removal changed participant");}));
        assertFalse(Files.exists(pending()));assertEquals(i.transaction(),RecoveryCompletionReceipt.load(dir).transaction());
    }
    @Test @EnabledOnOs(OS.LINUX) void changedPendingDuringVerificationIsNotRemoved()throws Exception{
        var i=intent(null);RecoveryIntentJournal.create(dir,i);byte[] changed=Files.readAllBytes(pending());changed[20]^=1;
        assertThrows(IOException.class,()->complete(i,null,()->Files.write(pending(),changed)));
        assertArrayEquals(changed,Files.readAllBytes(pending()));
    }
}
