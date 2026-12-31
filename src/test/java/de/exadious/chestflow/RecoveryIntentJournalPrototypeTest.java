package de.exadious.chestflow;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.security.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Test-only durable-intent envelope prototype, not a production journal.
 * Synthetic snapshot payloads exercise boundaries without accessing player data.
 * Deliberately no method to replay, acknowledge, overwrite or delete an intent.
 */
@EnabledOnOs(OS.LINUX) // Strict directory forcing has only been qualified on this local Linux filesystem.
class RecoveryIntentJournalPrototypeTest {
    @TempDir Path directory;
    private static final int MAGIC=0x45584154, VERSION=1, MAX_SNAPSHOT=1<<20, MAX_FRAME=4*MAX_SNAPSHOT+256;
    private static final UUID PLAYER=UUID.fromString("c0136c95-fd10-36b9-b14f-0d5454b95692"),
            GROUP=UUID.fromString("4259f351-4d15-445b-bccc-666666666662"),
            TX=UUID.fromString("e9ed110e-bf6c-4c3a-a9c2-62cc80fd7abe");

    private record Participant(UUID id,UUID priorMarker,byte[] before,byte[] after) {
        Participant {
            Objects.requireNonNull(id);Objects.requireNonNull(before);Objects.requireNonNull(after);
            if(before.length>MAX_SNAPSHOT||after.length>MAX_SNAPSHOT||Arrays.equals(before,after))
                throw new IllegalArgumentException("Unbounded or unchanged snapshot");
            before=before.clone();after=after.clone();
        }
        @Override public byte[] before(){return before.clone();}
        @Override public byte[] after(){return after.clone();}
    }
    private record Intent(UUID transaction,Participant player,Participant storage) {
        Intent {
            Objects.requireNonNull(transaction);Objects.requireNonNull(player);Objects.requireNonNull(storage);
            if(player.id().equals(storage.id())||transaction.equals(player.priorMarker())||transaction.equals(storage.priorMarker()))
                throw new IllegalArgumentException("Ambiguous participant or transaction identity");
        }
    }

    private static byte[] sha(byte[] data){
        try{return MessageDigest.getInstance("SHA-256").digest(data);}
        catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    private static void writeId(DataOutputStream out,UUID value)throws IOException{
        out.writeLong(value.getMostSignificantBits());out.writeLong(value.getLeastSignificantBits());
    }
    private static UUID readId(DataInputStream in)throws IOException{return new UUID(in.readLong(),in.readLong());}
    private static void writeBlob(DataOutputStream out,byte[] value)throws IOException{
        out.writeInt(value.length);out.write(value);
    }
    private static byte[] readBlob(DataInputStream in)throws IOException{
        int size=in.readInt();
        if(size<0||size>MAX_SNAPSHOT)throw new IOException("Invalid snapshot length");
        byte[] value=in.readNBytes(size);
        if(value.length!=size)throw new EOFException("Incomplete snapshot");
        return value;
    }
    private static void writeParticipant(DataOutputStream out,Participant part)throws IOException{
        writeId(out,part.id());out.writeBoolean(part.priorMarker()!=null);
        if(part.priorMarker()!=null)writeId(out,part.priorMarker());
        writeBlob(out,part.before());writeBlob(out,part.after());
    }
    private static Participant readParticipant(DataInputStream in)throws IOException{
        UUID id=readId(in);
        int markerFlag=in.readUnsignedByte();
        if(markerFlag>1)throw new IOException("Invalid prior marker flag");
        return new Participant(id,markerFlag==1?readId(in):null,readBlob(in),readBlob(in));
    }
    private static byte[] encode(Intent intent)throws IOException{
        ByteArrayOutputStream body=new ByteArrayOutputStream();
        try(DataOutputStream out=new DataOutputStream(body)){
            out.writeInt(MAGIC);out.writeInt(VERSION);writeId(out,intent.transaction());
            writeParticipant(out,intent.player());writeParticipant(out,intent.storage());
        }
        byte[] data=body.toByteArray();ByteBuffer frame=ByteBuffer.allocate(4+data.length+32);
        return frame.putInt(data.length).put(data).put(sha(data)).array();
    }
    private static Intent decode(byte[] frame)throws IOException{
        if(frame.length<4+8+16+32||frame.length>MAX_FRAME)throw new IOException("Incomplete or oversized intent");
        ByteBuffer b=ByteBuffer.wrap(frame);int size=b.getInt();
        if(size<24||size!=b.remaining()-32)throw new IOException("Invalid intent envelope size");
        byte[] data=new byte[size],digest=new byte[32];b.get(data);b.get(digest);
        if(!MessageDigest.isEqual(digest,sha(data)))throw new IOException("Intent checksum mismatch");
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(data))){
            if(in.readInt()!=MAGIC||in.readInt()!=VERSION)throw new IOException("Unknown intent format");
            Intent intent=new Intent(readId(in),readParticipant(in),readParticipant(in));
            if(in.read()!=-1)throw new IOException("Trailing intent payload");
            return intent;
        }catch(IllegalArgumentException ex){throw new IOException("Invalid intent participant",ex);}
    }
    private static Path create(Path directory,Intent intent)throws IOException{
        // Pinned local filesystem test only; a partial file is left in place
        // after any error. CREATE_NEW must never overwrite pending evidence.
        Path pending=directory.resolve("intent.pending");
        byte[] bytes=encode(intent);
        try(FileChannel out=FileChannel.open(pending,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS)){
            ByteBuffer b=ByteBuffer.wrap(bytes);while(b.hasRemaining())out.write(b);
            out.force(true);
        }
        // Strict, not best effort: unsupported directory force is an error,
        // and the caller must remain fail-closed. No Windows claim.
        try(FileChannel d=FileChannel.open(directory,StandardOpenOption.READ,LinkOption.NOFOLLOW_LINKS)){d.force(true);}
        return pending;
    }
    private static Intent load(Path pending)throws IOException{
        if(!Files.isRegularFile(pending,LinkOption.NOFOLLOW_LINKS)||Files.size(pending)>MAX_FRAME)
            throw new IOException("Missing or unsupported pending intent");
        try(InputStream in=Files.newInputStream(pending,LinkOption.NOFOLLOW_LINKS)){
            byte[] data=in.readNBytes(MAX_FRAME+1);
            return decode(data);
        }
    }
    private static Intent intent(UUID tx){
        return new Intent(tx,new Participant(PLAYER,null,new byte[]{1,2},new byte[]{3,4}),
                new Participant(GROUP,UUID.fromString("2a11410f-2ac0-49f7-8abc-5af200c4937f"),new byte[]{5,6},new byte[]{7,8}));
    }
    private static void assertParticipant(Participant expected,Participant actual){
        assertEquals(expected.id(),actual.id());assertEquals(expected.priorMarker(),actual.priorMarker());
        assertArrayEquals(expected.before(),actual.before());assertArrayEquals(expected.after(),actual.after());
    }
    @Test void exactEnvelopeRoundTripOnDisposableFilesystem()throws IOException{
        Intent expected=intent(TX);Path pending=create(directory,expected);byte[] evidence=Files.readAllBytes(pending);
        Intent actual=load(pending);
        assertEquals(expected.transaction(),actual.transaction());
        assertParticipant(expected.player(),actual.player());assertParticipant(expected.storage(),actual.storage());
        assertArrayEquals(evidence,Files.readAllBytes(pending));
    }
    @Test void secondIntentCannotOverwriteExistingEvidence()throws IOException{
        Path pending=create(directory,intent(TX));byte[] evidence=Files.readAllBytes(pending);
        assertThrows(FileAlreadyExistsException.class,()->create(directory,intent(UUID.randomUUID())));
        assertArrayEquals(evidence,Files.readAllBytes(pending));
    }
    @Test void tornIntentRefusedAndPreserved()throws IOException{
        byte[] partial=Arrays.copyOf(encode(intent(TX)),31);
        Path pending=directory.resolve("intent.pending");Files.write(pending,partial,StandardOpenOption.CREATE_NEW);
        assertThrows(IOException.class,()->load(pending));
        assertThrows(FileAlreadyExistsException.class,()->create(directory,intent(UUID.randomUUID())));
        assertArrayEquals(partial,Files.readAllBytes(pending));
    }
    @Test void bitFlipOrTrailingBytesCannotDecode()throws IOException{
        byte[] original=encode(intent(TX));byte[] corrupt=original.clone();corrupt[25]^=1;
        assertThrows(IOException.class,()->decode(corrupt));
        assertThrows(IOException.class,()->decode(Arrays.copyOf(original,original.length+1)));
    }
    @Test void unknownFormatRefusedEvenWithRecomputedChecksum()throws IOException{
        byte[] original=encode(intent(TX));ByteBuffer frame=ByteBuffer.wrap(original);
        int size=frame.getInt();byte[] payload=new byte[size];frame.get(payload);
        ByteBuffer.wrap(payload).putInt(4,VERSION+1);
        byte[] changed=ByteBuffer.allocate(4+size+32).putInt(size).put(payload).put(sha(payload)).array();
        assertThrows(IOException.class,()->decode(changed));
    }
    @Test void invalidNoOpAndOversizedSnapshotRefusedBeforeCreate(){
        assertThrows(IllegalArgumentException.class,()->new Participant(PLAYER,null,new byte[]{1},new byte[]{1}));
        assertThrows(IllegalArgumentException.class,()->new Participant(PLAYER,null,new byte[MAX_SNAPSHOT+1],new byte[]{1}));
        assertFalse(Files.exists(directory.resolve("intent.pending")));
    }
    @Test void mutableCallerArraysCannotChangeIntentEvidence()throws IOException{
        byte[] before={1},after={2};
        Participant participant=new Participant(PLAYER,null,before,after);
        Intent expected=new Intent(TX,participant,intent(TX).storage());
        before[0]=33;after[0]=44;participant.before()[0]=55;participant.after()[0]=66;
        Intent actual=load(create(directory,expected));
        assertArrayEquals(new byte[]{1},actual.player().before());
        assertArrayEquals(new byte[]{2},actual.player().after());
    }
    @Test void unexpectedParticipantAndReusedMarkerRejected(){
        Participant player=intent(TX).player(),group=intent(TX).storage();
        assertThrows(IllegalArgumentException.class,()->new Intent(TX,player,player));
        assertThrows(IllegalArgumentException.class,()->new Intent(TX,new Participant(PLAYER,TX,new byte[]{1},new byte[]{2}),group));
    }
}
