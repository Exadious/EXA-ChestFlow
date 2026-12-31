package de.exadious.chestflow;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.security.*;
import java.util.*;

/** Detached bounded preview envelope. No file write, application or replay API. */
final class RecoveryResolutionJournal {
    static final String NAME="transfer-resolution.pending";
    private static final int MAGIC=0x45584152, VERSION=1;
    static final int MAX_CATALOG=16<<20, MAX_FRAME=MAX_CATALOG+1024;
    enum Alignment { BEFORE, AFTER }
    record Plan(UUID resolution,UUID transaction,UUID player,UUID group,Alignment alignment,
                String relativePlayerFile,String originalIntentSha256,String priorReceiptSha256,
                String playerFileSha256,String originalCatalogSha256,String targetCatalogSha256,
                byte[] targetCatalog){
        Plan {
            Objects.requireNonNull(resolution);Objects.requireNonNull(transaction);Objects.requireNonNull(player);
            Objects.requireNonNull(group);Objects.requireNonNull(alignment);Objects.requireNonNull(targetCatalog);
            if(resolution.equals(transaction)||player.equals(group)
                    ||!RecoveryIntentJournal.Binding.validRelativePlayerPath(relativePlayerFile)
                    ||!relativePlayerFile.endsWith("/"+player+".dat")
                    ||!hash(originalIntentSha256)||priorReceiptSha256!=null&&!hash(priorReceiptSha256)
                    ||!hash(playerFileSha256)||!hash(originalCatalogSha256)||!hash(targetCatalogSha256)
                    ||targetCatalog.length<1||targetCatalog.length>MAX_CATALOG
                    ||!targetCatalogSha256.equals(RecoveryCompletionReceipt.sha256(targetCatalog)))
                throw new IllegalArgumentException("Invalid bounded resolution evidence");
            targetCatalog=targetCatalog.clone();
        }
        @Override public byte[] targetCatalog(){return targetCatalog.clone();}
    }
    private RecoveryResolutionJournal(){}
    private static boolean hash(String s){return s!=null&&s.matches("[0-9a-f]{64}");}
    private static void id(DataOutputStream out,UUID v)throws IOException{out.writeLong(v.getMostSignificantBits());out.writeLong(v.getLeastSignificantBits());}
    private static UUID id(DataInputStream in)throws IOException{return new UUID(in.readLong(),in.readLong());}
    private static void digest(DataOutputStream out,String v)throws IOException{out.write(HexFormat.of().parseHex(v));}
    private static String digest(DataInputStream in)throws IOException{
        byte[] raw=in.readNBytes(32);if(raw.length!=32)throw new EOFException("Incomplete resolution hash");return HexFormat.of().formatHex(raw);
    }
    private static byte[] sha(byte[] b){
        try{return MessageDigest.getInstance("SHA-256").digest(b);}
        catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    static byte[] encode(Plan p)throws IOException{
        ByteArrayOutputStream body=new ByteArrayOutputStream();
        try(DataOutputStream out=new DataOutputStream(body)){
            out.writeInt(MAGIC);out.writeInt(VERSION);
            id(out,p.resolution());id(out,p.transaction());id(out,p.player());id(out,p.group());
            out.writeByte(p.alignment()==Alignment.BEFORE?1:2);
            out.writeUTF(p.relativePlayerFile());digest(out,p.originalIntentSha256());
            out.writeBoolean(p.priorReceiptSha256()!=null);if(p.priorReceiptSha256()!=null)digest(out,p.priorReceiptSha256());
            digest(out,p.playerFileSha256());digest(out,p.originalCatalogSha256());digest(out,p.targetCatalogSha256());
            out.writeInt(p.targetCatalog.length);out.write(p.targetCatalog);
        }
        byte[] payload=body.toByteArray();return ByteBuffer.allocate(4+payload.length+32).putInt(payload.length).put(payload).put(sha(payload)).array();
    }
    static Plan decode(byte[] frame)throws IOException{
        if(frame.length<4+8+64+32||frame.length>MAX_FRAME)throw new IOException("Incomplete or oversized resolution intent");
        ByteBuffer b=ByteBuffer.wrap(frame);int size=b.getInt();
        if(size<72||size!=b.remaining()-32)throw new IOException("Invalid resolution frame length");
        byte[] body=new byte[size],checksum=new byte[32];b.get(body);b.get(checksum);
        if(!MessageDigest.isEqual(checksum,sha(body)))throw new IOException("Resolution checksum mismatch");
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(body))){
            if(in.readInt()!=MAGIC||in.readInt()!=VERSION)throw new IOException("Unknown resolution format");
            UUID resolution=id(in),transaction=id(in),player=id(in),group=id(in);
            int kind=in.readUnsignedByte();if(kind!=1&&kind!=2)throw new IOException("Unknown resolution alignment");
            String path=in.readUTF(),intent=digest(in);
            int prior=in.readUnsignedByte();if(prior>1)throw new IOException("Invalid prior receipt flag");
            String old=prior==0?null:digest(in),personal=digest(in),before=digest(in),after=digest(in);
            int bytes=in.readInt();if(bytes<1||bytes>MAX_CATALOG)throw new IOException("Invalid target catalog length");
            byte[] target=in.readNBytes(bytes);if(target.length!=bytes||in.read()!=-1)throw new IOException("Incomplete or trailing resolution payload");
            return new Plan(resolution,transaction,player,group,kind==1?Alignment.BEFORE:Alignment.AFTER,
                    path,intent,old,personal,before,after,target);
        }catch(IllegalArgumentException ex){throw new IOException("Invalid resolution plan",ex);}
    }
    static boolean pending(Path directory){return !Files.notExists(directory.resolve(NAME),LinkOption.NOFOLLOW_LINKS);}
}
