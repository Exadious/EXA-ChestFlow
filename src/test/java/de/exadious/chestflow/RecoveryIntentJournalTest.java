package de.exadious.chestflow;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.util.*;
import static de.exadious.chestflow.RecoveryIntentJournal.*;
import static org.junit.jupiter.api.Assertions.*;

class RecoveryIntentJournalTest {
    @TempDir Path directory;
    private static final UUID PLAYER=UUID.randomUUID(), GROUP=UUID.randomUUID(), TX=UUID.randomUUID(), PRIOR=UUID.randomUUID();
    private static Intent intent(UUID transaction) {
        return new Intent(transaction,"paper-26.3-item-bytes-v1",Direction.DEPOSIT,2,
                new Participant(PLAYER,null,new byte[]{1,2},new byte[]{3,4}),
                new Participant(GROUP,PRIOR,new byte[]{5,6},new byte[]{7,8}));
    }
    private static void assertParticipant(Participant expected,Participant actual){
        assertEquals(expected.id(),actual.id());assertEquals(expected.priorMarker(),actual.priorMarker());
        assertArrayEquals(expected.before(),actual.before());assertArrayEquals(expected.after(),actual.after());
    }
    private Path pending(){return directory.resolve(RecoveryIntentGate.PENDING_NAME);}
    @Test void exactEnvelopeRoundTrip()throws IOException {
        Intent expected=intent(TX),actual=decode(encode(expected));
        assertEquals(expected.transaction(),actual.transaction());assertEquals(expected.codec(),actual.codec());
        assertEquals(expected.direction(),actual.direction());assertEquals(expected.page(),actual.page());
        assertParticipant(expected.player(),actual.player());assertParticipant(expected.storage(),actual.storage());
    }
    @Test void legacyOneRoundTripsWithoutInventingPathOrBeforeHashes()throws IOException {
        byte[] frame=encode(intent(TX));
        Intent decoded=decode(frame);
        assertNull(decoded.binding());
        assertArrayEquals(frame,encode(decoded));
        assertEquals(1,ByteBuffer.wrap(frame).getInt(8));
    }
    @Test void boundV2RoundTripAndExactPriorReceiptBinding()throws IOException{
        Intent old=intent(TX);
        Binding binding=new Binding("world/players/data/"+PLAYER+".dat","1".repeat(64),"2".repeat(64),"3".repeat(64));
        Intent bound=new Intent(old.transaction(),old.codec(),old.direction(),old.page(),old.player(),old.storage(),binding);
        byte[] frame=encode(bound);Intent decoded=decode(frame);
        assertEquals(2,ByteBuffer.wrap(frame).getInt(8));
        assertEquals(binding,decoded.binding());assertArrayEquals(frame,encode(decoded));
        assertParticipant(old.player(),decoded.player());assertParticipant(old.storage(),decoded.storage());
    }
    @Test void boundRelativePathRefusesEscapesAndWrongParticipant(){
        Intent old=intent(TX);String path="world/players/data/"+PLAYER+".dat";
        for(String invalid:List.of("../world/p.dat","/world/p.dat","world/../p.dat","world//p.dat","C:/world/p.dat","world\\p.dat","world/./p.dat","world/ ","x".repeat(257)))
            assertThrows(IllegalArgumentException.class,()->new Binding(invalid,"1".repeat(64),"2".repeat(64),"3".repeat(64)),invalid);
        assertThrows(IllegalArgumentException.class,()->new Binding(path,"A".repeat(64),"2".repeat(64),"3".repeat(64)));
        assertThrows(IllegalArgumentException.class,()->new Intent(TX,old.codec(),old.direction(),0,old.player(),old.storage(),
                new Binding("world/players/data/"+UUID.randomUUID()+".dat","1".repeat(64),"2".repeat(64),"3".repeat(64))));
        assertThrows(IllegalArgumentException.class,()->new Intent(TX,old.codec(),old.direction(),0,old.player(),old.storage(),
                new Binding(path,"1".repeat(64),"2".repeat(64),null)));
    }
    @Test void absentPriorReceiptMustMatchAbsentStorageMarker()throws IOException{
        Intent old=intent(TX);Participant initial=new Participant(GROUP,null,new byte[]{5,6},new byte[]{7,8});
        String path="world/players/data/"+PLAYER+".dat";
        var binding=new Binding(path,"1".repeat(64),"2".repeat(64),null);
        Intent b=new Intent(TX,old.codec(),old.direction(),0,old.player(),initial,binding);
        assertEquals(binding,decode(encode(b)).binding());
        assertThrows(IllegalArgumentException.class,()->new Intent(TX,old.codec(),old.direction(),0,old.player(),initial,
                new Binding(path,"1".repeat(64),"2".repeat(64),"3".repeat(64))));
    }
    @Test @EnabledOnOs(OS.LINUX) void exactV2WritesAndReadbacksBoundFields()throws IOException{
        Intent old=intent(TX);
        var binding=new Binding("world/players/data/"+PLAYER+".dat","1".repeat(64),"2".repeat(64),"3".repeat(64));
        var b=new Intent(TX,old.codec(),old.direction(),0,old.player(),old.storage(),binding);
        create(directory,b);
        assertArrayEquals(encode(b),Files.readAllBytes(pending()));assertEquals(binding,load(directory).binding());
    }
    @Test void invalidPageCodecMarkerAndSnapshotRefused(){
        Intent i=intent(TX);
        assertThrows(IllegalArgumentException.class,()->new Intent(TX,i.codec(),i.direction(),8,i.player(),i.storage()));
        assertThrows(IllegalArgumentException.class,()->new Intent(TX,"non ascii ö",i.direction(),0,i.player(),i.storage()));
        assertThrows(IllegalArgumentException.class,()->intent(PRIOR));
        assertThrows(IllegalArgumentException.class,()->new Participant(PLAYER,null,new byte[0],new byte[]{1}));
        assertThrows(IllegalArgumentException.class,()->new Participant(PLAYER,null,new byte[]{1},new byte[]{1}));
        assertThrows(IllegalArgumentException.class,()->new Participant(PLAYER,null,new byte[MAX_SNAPSHOT+1],new byte[]{1}));
    }
    @Test void checksumUnknownFormatAndTrailingBytesRefused()throws Exception{
        byte[] frame=encode(intent(TX)),corrupt=frame.clone();corrupt[25]^=1;
        assertThrows(IOException.class,()->decode(corrupt));
        assertThrows(IOException.class,()->decode(Arrays.copyOf(frame,frame.length+1)));
        ByteBuffer b=ByteBuffer.wrap(frame);int size=b.getInt();byte[] payload=new byte[size];b.get(payload);
        ByteBuffer.wrap(payload).putInt(4,99);
        byte[] future=ByteBuffer.allocate(4+size+32).putInt(size).put(payload).put(MessageDigest.getInstance("SHA-256").digest(payload)).array();
        assertThrows(IOException.class,()->decode(future));
    }
    @Test void immutableSnapshotEvidence()throws IOException {
        byte[] before={1},after={2};Participant p=new Participant(PLAYER,null,before,after);
        before[0]=4;after[0]=5;p.before()[0]=6;p.after()[0]=7;
        Intent original=intent(TX);
        Intent actual=decode(encode(new Intent(TX,original.codec(),Direction.WITHDRAW,0,p,original.storage())));
        assertArrayEquals(new byte[]{1},actual.player().before());assertArrayEquals(new byte[]{2},actual.player().after());
        assertEquals(Direction.WITHDRAW,actual.direction());
    }
    @Test void tornAndOversizeEvidenceNotChanged()throws IOException{
        byte[] torn=Arrays.copyOf(encode(intent(TX)),31);
        Files.write(pending(),torn,StandardOpenOption.CREATE_NEW);
        assertTrue(RecoveryIntentGate.pending(directory));
        assertThrows(IOException.class,()->load(directory));
        assertArrayEquals(torn,Files.readAllBytes(pending()));
        Files.write(pending(),new byte[MAX_FRAME+1],StandardOpenOption.TRUNCATE_EXISTING);
        assertThrows(IOException.class,()->load(directory));assertEquals(MAX_FRAME+1,Files.size(pending()));
    }
    @Test @EnabledOnOs(OS.LINUX) void strictCreateReadbackAndExclusiveEvidence()throws IOException{
        Intent expected=intent(TX);create(directory,expected);byte[] evidence=Files.readAllBytes(pending());
        assertEquals(PosixFilePermissions.fromString("rw-------"),Files.getPosixFilePermissions(pending()));
        assertTrue(RecoveryIntentGate.pending(directory));assertEquals(TX,load(directory).transaction());
        assertThrows(FileAlreadyExistsException.class,()->create(directory,intent(UUID.randomUUID())));
        assertArrayEquals(evidence,Files.readAllBytes(pending()));
    }
    @Test @EnabledOnOs(OS.LINUX) void symbolicLinkNeverReadOrOverwritten()throws IOException{
        Path target=directory.resolve("other");byte[] evidence=encode(intent(TX));Files.write(target,evidence);
        Files.createSymbolicLink(pending(),target);
        assertTrue(RecoveryIntentGate.pending(directory));
        assertThrows(IOException.class,()->load(directory));
        assertThrows(IOException.class,()->create(directory,intent(UUID.randomUUID())));
        assertArrayEquals(evidence,Files.readAllBytes(target));assertTrue(Files.isSymbolicLink(pending()));
    }
}
