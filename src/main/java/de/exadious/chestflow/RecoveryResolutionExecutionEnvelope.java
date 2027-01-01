package de.exadious.chestflow;

import java.io.*;
import java.nio.ByteBuffer;
import java.security.*;
import java.util.*;

/** Bounded immutable executable resolution envelope. Preserves exact original V2 intent,
 * observed source catalog and latest receipt bytes in addition to the inner
 * plan and exact dirty-marker hash. No file write or replay API. */
final class RecoveryResolutionExecutionEnvelope {
    private static final int MAGIC=0x45584145,VERSION=2;
    static final int MAX_FRAME=RecoveryResolutionJournal.MAX_FRAME+RecoveryIntentJournal.MAX_FRAME
            +RecoveryResolutionJournal.MAX_CATALOG+RecoveryReceiptEvidence.MAX_BYTES+256;
    record Bound(RecoveryResolutionJournal.Plan plan,String dirtySha256,byte[] originalIntent,
                 byte[] originalCatalog,byte[] priorReceipt){
        Bound{
            Objects.requireNonNull(plan);Objects.requireNonNull(originalIntent);Objects.requireNonNull(originalCatalog);
            if(dirtySha256==null||!dirtySha256.matches("[0-9a-f]{64}")||originalIntent.length<1
                    ||originalIntent.length>RecoveryIntentJournal.MAX_FRAME||originalCatalog.length<1
                    ||originalCatalog.length>RecoveryResolutionJournal.MAX_CATALOG
                    ||priorReceipt!=null&&(priorReceipt.length<1||priorReceipt.length>RecoveryReceiptEvidence.MAX_BYTES)
                    ||!plan.originalIntentSha256().equals(RecoveryCompletionReceipt.sha256(originalIntent))
                    ||!plan.originalCatalogSha256().equals(RecoveryCompletionReceipt.sha256(originalCatalog))
                    ||!Objects.equals(plan.priorReceiptSha256(),priorReceipt==null?null:RecoveryCompletionReceipt.sha256(priorReceipt)))
                throw new IllegalArgumentException("Invalid bound executable evidence");
            try{
                var intent=RecoveryIntentJournal.decode(originalIntent);
                if(intent.binding()==null||!intent.transaction().equals(plan.transaction())
                        ||!intent.player().id().equals(plan.player())||!intent.storage().id().equals(plan.group())
                        ||!intent.binding().relativePlayerFile().equals(plan.relativePlayerFile())
                        ||!Arrays.equals(originalIntent,RecoveryIntentJournal.encode(intent)))
                    throw new IllegalArgumentException("Original bound intent disagrees with resolution plan");
            }catch(IOException ex){throw new IllegalArgumentException("Invalid original intent frame",ex);}
            originalIntent=originalIntent.clone();originalCatalog=originalCatalog.clone();priorReceipt=priorReceipt==null?null:priorReceipt.clone();
        }
        @Override public byte[] originalIntent(){return originalIntent.clone();}
        @Override public byte[] originalCatalog(){return originalCatalog.clone();}
        @Override public byte[] priorReceipt(){return priorReceipt==null?null:priorReceipt.clone();}
    }
    private RecoveryResolutionExecutionEnvelope(){}
    private static byte[] hash(byte[] b){try{return MessageDigest.getInstance("SHA-256").digest(b);}catch(NoSuchAlgorithmException ex){throw new AssertionError(ex);}}
    private static void blob(DataOutputStream out,byte[] b)throws IOException{out.writeInt(b.length);out.write(b);}
    private static byte[] blob(DataInputStream in,int max)throws IOException{
        int size=in.readInt();if(size<1||size>max)throw new IOException("Invalid executable evidence length");
        byte[] raw=in.readNBytes(size);if(raw.length!=size)throw new IOException("Incomplete executable evidence");return raw;
    }
    static byte[] encode(Bound bound)throws IOException{
        byte[] plan=RecoveryResolutionJournal.encode(bound.plan()),intent=bound.originalIntent(),catalog=bound.originalCatalog(),prior=bound.priorReceipt();
        ByteArrayOutputStream body=new ByteArrayOutputStream();
        try(DataOutputStream out=new DataOutputStream(body)){
            out.writeInt(MAGIC);out.writeInt(VERSION);out.write(HexFormat.of().parseHex(bound.dirtySha256()));
            blob(out,plan);blob(out,intent);blob(out,catalog);out.writeBoolean(prior!=null);if(prior!=null)blob(out,prior);
        }
        byte[] payload=body.toByteArray();return ByteBuffer.allocate(4+payload.length+32).putInt(payload.length).put(payload).put(hash(payload)).array();
    }
    static Bound decode(byte[] frame)throws IOException{
        if(frame.length<4+8+32+12+32||frame.length>MAX_FRAME)throw new IOException("Incomplete or oversized execution envelope");
        ByteBuffer b=ByteBuffer.wrap(frame);int size=b.getInt();if(size!=b.remaining()-32)throw new IOException("Invalid execution length");
        byte[] raw=new byte[size],digest=new byte[32];b.get(raw);b.get(digest);
        if(!MessageDigest.isEqual(digest,hash(raw)))throw new IOException("Invalid execution checksum");
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(raw))){
            if(in.readInt()!=MAGIC||in.readInt()!=VERSION)throw new IOException("Unqualified execution format");
            byte[] dirty=in.readNBytes(32);if(dirty.length!=32)throw new IOException("Missing dirty marker hash");
            byte[] plan=blob(in,RecoveryResolutionJournal.MAX_FRAME),intent=blob(in,RecoveryIntentJournal.MAX_FRAME),catalog=blob(in,RecoveryResolutionJournal.MAX_CATALOG);
            int hasReceipt=in.readUnsignedByte();if(hasReceipt>1)throw new IOException("Invalid prior receipt presence");
            byte[] prior=hasReceipt==0?null:blob(in,RecoveryReceiptEvidence.MAX_BYTES);
            if(in.read()!=-1)throw new IOException("Trailing execution fields");
            Bound result=new Bound(RecoveryResolutionJournal.decode(plan),HexFormat.of().formatHex(dirty),intent,catalog,prior);
            if(!MessageDigest.isEqual(frame,encode(result)))throw new IOException("Noncanonical execution evidence");
            return result;
        }catch(IllegalArgumentException ex){throw new IOException("Invalid bound executable evidence",ex);}
    }
    static RecoveryResolutionWitness.Receipt receipt(Bound envelope,byte[] frame)throws IOException{
        if(!MessageDigest.isEqual(frame,encode(envelope)))throw new IOException("Executable envelope bytes differ");
        var plan=envelope.plan();
        return new RecoveryResolutionWitness.Receipt(plan.transaction(),plan.resolution(),plan.alignment(),plan.originalIntentSha256(),
                RecoveryCompletionReceipt.sha256(frame),plan.targetCatalogSha256(),plan.playerFileSha256());
    }
}
