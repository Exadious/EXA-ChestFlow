package de.exadious.chestflow;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.*;
import java.util.*;

/**
 * Immutable, bounded write-ahead evidence for a future controlled player/page transfer.
 * Linux/POSIX local-filesystem prerequisite only. No replay, completion or removal API.
 * A failed create can leave partial evidence intentionally; never retry over an existing file.
 */
final class RecoveryIntentJournal {
    private static final int MAGIC=0x45584154, LEGACY_VERSION=1, BOUND_VERSION=2;
    static final int MAX_SNAPSHOT=1<<20, MAX_FRAME=4*MAX_SNAPSHOT+1024;
    enum Direction { DEPOSIT, WITHDRAW }
    record Participant(UUID id,UUID priorMarker,byte[] before,byte[] after) {
        Participant {
            Objects.requireNonNull(id);Objects.requireNonNull(before);Objects.requireNonNull(after);
            if(before.length==0||after.length==0||before.length>MAX_SNAPSHOT||after.length>MAX_SNAPSHOT||Arrays.equals(before,after))
                throw new IllegalArgumentException("Unbounded, missing or unchanged snapshot");
            before=before.clone();after=after.clone();
        }
        @Override public byte[] before(){return before.clone();}
        @Override public byte[] after(){return after.clone();}
    }
    /** Bound relative path and exact independent before-file bytes captured
     * only after the actual player save-path nonce has passed. V1 is diagnostic. */
    record Binding(String relativePlayerFile,String beforeStateSha256,String beforePlayerSha256,String priorReceiptSha256) {
        Binding {
            if(!validRelativePlayerPath(relativePlayerFile)
                    ||!hash(beforeStateSha256)||!hash(beforePlayerSha256)||priorReceiptSha256!=null&&!hash(priorReceiptSha256))
                throw new IllegalArgumentException("Invalid bounded player-path or before-file hash evidence");
        }
        private static boolean hash(String s){return s!=null&&s.matches("[0-9a-f]{64}");}
        static boolean validRelativePlayerPath(String s){
            if(s==null||s.length()>256||!s.matches("[A-Za-z0-9_. /-]+"))return false;
            String[] parts=s.split("/",-1);
            if(parts.length<2)return false;
            for(String part:parts)if(part.isBlank()||part.equals(".")||part.equals(".."))return false;
            return true;
        }
    }
    record Intent(UUID transaction,String codec,Direction direction,int page,Participant player,Participant storage,Binding binding) {
        Intent(UUID transaction,String codec,Direction direction,int page,Participant player,Participant storage){
            this(transaction,codec,direction,page,player,storage,null);
        }
        Intent {
            Objects.requireNonNull(transaction);Objects.requireNonNull(direction);Objects.requireNonNull(player);Objects.requireNonNull(storage);
            if(codec==null||!codec.matches("[A-Za-z0-9._+:-]{1,128}")||page<0||page>=Network.MAX_PAGES
                    ||player.id().equals(storage.id())||transaction.equals(player.priorMarker())||transaction.equals(storage.priorMarker()))
                throw new IllegalArgumentException("Invalid codec, page or transaction identity");
            if(binding!=null&&(!binding.relativePlayerFile().endsWith("/"+player.id()+".dat")
                    ||(binding.priorReceiptSha256()==null)!=(storage.priorMarker()==null)))
                throw new IllegalArgumentException("Bound file name and prior receipt must match exact participant/marker");
        }
    }

    private RecoveryIntentJournal(){}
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
        if(size<1||size>MAX_SNAPSHOT)throw new IOException("Invalid snapshot length");
        byte[] value=in.readNBytes(size);
        if(value.length!=size)throw new EOFException("Incomplete snapshot");
        return value;
    }
    private static void writeParticipant(DataOutputStream out,Participant part)throws IOException{
        writeId(out,part.id());out.writeBoolean(part.priorMarker()!=null);
        if(part.priorMarker()!=null)writeId(out,part.priorMarker());
        writeBlob(out,part.before);writeBlob(out,part.after);
    }
    private static Participant readParticipant(DataInputStream in)throws IOException{
        UUID id=readId(in);int marker=in.readUnsignedByte();
        if(marker>1)throw new IOException("Invalid prior marker flag");
        return new Participant(id,marker==1?readId(in):null,readBlob(in),readBlob(in));
    }
    static byte[] encode(Intent intent)throws IOException{
        ByteArrayOutputStream body=new ByteArrayOutputStream();
        try(DataOutputStream out=new DataOutputStream(body)){
            out.writeInt(MAGIC);out.writeInt(intent.binding()==null?LEGACY_VERSION:BOUND_VERSION);writeId(out,intent.transaction());
            out.writeUTF(intent.codec());out.writeByte(intent.direction()==Direction.DEPOSIT?1:2);out.writeByte(intent.page());
            writeParticipant(out,intent.player());writeParticipant(out,intent.storage());
            if(intent.binding()!=null){
                out.writeUTF(intent.binding().relativePlayerFile());
                out.write(HexFormat.of().parseHex(intent.binding().beforeStateSha256()));
                out.write(HexFormat.of().parseHex(intent.binding().beforePlayerSha256()));
                out.writeBoolean(intent.binding().priorReceiptSha256()!=null);
                if(intent.binding().priorReceiptSha256()!=null)out.write(HexFormat.of().parseHex(intent.binding().priorReceiptSha256()));
            }
        }
        byte[] data=body.toByteArray();
        return ByteBuffer.allocate(4+data.length+32).putInt(data.length).put(data).put(sha(data)).array();
    }
    static Intent decode(byte[] frame)throws IOException{
        if(frame.length<4+8+16+32||frame.length>MAX_FRAME)throw new IOException("Incomplete or oversized intent");
        ByteBuffer b=ByteBuffer.wrap(frame);int size=b.getInt();
        if(size<24||size!=b.remaining()-32)throw new IOException("Invalid intent envelope size");
        byte[] data=new byte[size],digest=new byte[32];b.get(data);b.get(digest);
        if(!MessageDigest.isEqual(digest,sha(data)))throw new IOException("Intent checksum mismatch");
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(data))){
            if(in.readInt()!=MAGIC)throw new IOException("Unknown intent magic");
            int version=in.readInt();
            if(version!=LEGACY_VERSION&&version!=BOUND_VERSION)throw new IOException("Unknown intent format");
            if(version==LEGACY_VERSION&&frame.length>4*MAX_SNAPSHOT+512)throw new IOException("Oversized legacy intent");
            UUID tx=readId(in);String codec=in.readUTF();int direction=in.readUnsignedByte(),page=in.readUnsignedByte();
            if(direction!=1&&direction!=2)throw new IOException("Invalid direction");
            Participant player=readParticipant(in),storage=readParticipant(in);
            Binding binding=null;
            if(version==BOUND_VERSION){
                String path=in.readUTF();byte[] state=in.readNBytes(32),personal=in.readNBytes(32);
                if(state.length!=32||personal.length!=32)throw new EOFException("Incomplete bound before hashes");
                int prior=in.readUnsignedByte();if(prior>1)throw new IOException("Invalid prior receipt presence flag");
                byte[] receipt=prior==0?null:in.readNBytes(32);
                if(receipt!=null&&receipt.length!=32)throw new EOFException("Incomplete bound receipt hash");
                binding=new Binding(path,HexFormat.of().formatHex(state),HexFormat.of().formatHex(personal),
                        receipt==null?null:HexFormat.of().formatHex(receipt));
            }
            Intent intent=new Intent(tx,codec,direction==1?Direction.DEPOSIT:Direction.WITHDRAW,page,player,storage,binding);
            if(in.read()!=-1)throw new IOException("Trailing intent payload");
            return intent;
        }catch(IllegalArgumentException ex){throw new IOException("Invalid intent participant",ex);}
    }
    static void forceDirectory(Path directory)throws IOException{
        try(FileChannel d=FileChannel.open(directory,StandardOpenOption.READ,LinkOption.NOFOLLOW_LINKS)){d.force(true);}
    }

    /** Caller must hold the exclusive process lock and freeze participant mutation.
     * This is a prerequisite, not proof that the payload itself conserves items. */
    static void create(Path directory,Intent intent)throws IOException{
        if(!System.getProperty("os.name","").equalsIgnoreCase("Linux")
                ||!Files.isDirectory(directory,LinkOption.NOFOLLOW_LINKS)
                ||!Files.getFileStore(directory).supportsFileAttributeView("posix"))
            throw new IOException("Intent writing requires qualified Linux POSIX storage");
        Path pending=directory.resolve(RecoveryIntentGate.PENDING_NAME);
        byte[] bytes=encode(intent);
        try(FileChannel out=FileChannel.open(pending,Set.of(StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS),
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))){
            ByteBuffer b=ByteBuffer.wrap(bytes);while(b.hasRemaining())out.write(b);
            out.force(true);
        }
        forceDirectory(directory);
        if(!MessageDigest.isEqual(bytes,readFrame(directory)))throw new IOException("Pending intent readback differs");
    }
    private static byte[] readFrame(Path directory)throws IOException{
        Path pending=directory.resolve(RecoveryIntentGate.PENDING_NAME);
        if(!Files.isRegularFile(pending,LinkOption.NOFOLLOW_LINKS)||Files.size(pending)>MAX_FRAME)
            throw new IOException("Missing or unsupported pending intent");
        try(InputStream in=Files.newInputStream(pending,LinkOption.NOFOLLOW_LINKS)){
            byte[] data=in.readNBytes(MAX_FRAME+1);
            if(data.length>MAX_FRAME)throw new IOException("Oversized pending intent");
            return data;
        }
    }
    static Intent load(Path directory)throws IOException{return decode(readFrame(directory));}
}
