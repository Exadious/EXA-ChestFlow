package de.exadious.chestflow;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.*;
import java.util.*;

/** One bounded latest completion witness; no replay, no receipt-based recovery. */
final class RecoveryCompletionReceipt {
    static final String NAME="transfer-completion.last";
    private static final int MAX_BYTES=512;
    private static final String SHA="[0-9a-f]{64}";
    record Receipt(UUID transaction,String journalSha256,String stateSha256,String playerSha256) {
        Receipt {
            Objects.requireNonNull(transaction);
            if(!isHash(journalSha256)||!isHash(stateSha256)||!isHash(playerSha256))
                throw new IllegalArgumentException("Invalid completion hash");
        }
    }
    @FunctionalInterface interface Verification {void verify() throws IOException;}
    private RecoveryCompletionReceipt(){}
    private static boolean isHash(String s){return s!=null&&s.matches(SHA);}
    static String sha256(byte[] b){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));}
        catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    static byte[] encode(Receipt r){
        String body="version=1\ntransaction="+r.transaction()+"\njournal-sha256="+r.journalSha256()+"\nstate-sha256="+r.stateSha256()+"\nplayer-sha256="+r.playerSha256()+"\n";
        return (body+"receipt-sha256="+sha256(body.getBytes(StandardCharsets.US_ASCII))+"\n").getBytes(StandardCharsets.US_ASCII);
    }
    static Receipt decode(byte[] bytes)throws IOException{
        if(bytes.length>MAX_BYTES)throw new IOException("Oversized completion witness");
        String text=new String(bytes,StandardCharsets.US_ASCII);
        String[] parts=text.split("\n",-1);
        if(parts.length!=7||!parts[0].equals("version=1")||!parts[1].startsWith("transaction=")
                ||!parts[2].startsWith("journal-sha256=")||!parts[3].startsWith("state-sha256=")
                ||!parts[4].startsWith("player-sha256=")||!parts[5].startsWith("receipt-sha256=")||!parts[6].isEmpty())
            throw new IOException("Malformed completion witness");
        try{
            String id=parts[1].substring("transaction=".length());UUID tx=UUID.fromString(id);
            if(!tx.toString().equals(id))throw new IllegalArgumentException("Noncanonical transaction");
            Receipt r=new Receipt(tx,parts[2].substring("journal-sha256=".length()),
                    parts[3].substring("state-sha256=".length()),parts[4].substring("player-sha256=".length()));
            if(!MessageDigest.isEqual(bytes,encode(r)))throw new IOException("Completion witness checksum mismatch");
            return r;
        }catch(IllegalArgumentException ex){throw new IOException("Malformed completion witness",ex);}
    }
    private static byte[] read(Path path,int bound)throws IOException{
        if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)>bound)throw new IOException("Missing or unsupported evidence");
        try(InputStream in=Files.newInputStream(path,LinkOption.NOFOLLOW_LINKS)){
            byte[] data=in.readNBytes(bound+1);
            if(data.length>bound)throw new IOException("Oversized evidence");
            return data;
        }
    }
    static Receipt load(Path dir)throws IOException{
        Path file=dir.resolve(NAME);
        return Files.notExists(file,LinkOption.NOFOLLOW_LINKS)?null:decode(read(file,MAX_BYTES));
    }
    static void requireMarker(Path dir,UUID storageMarker)throws IOException{
        // A distinct resolved witness can bind the latest catalog marker,
        // never establish ordinary completion of a subsequent transaction.
        RecoveryReceiptEvidence.requireMarker(dir,storageMarker);
    }
    /** Preconditions: exclusive process/mutation guard, actual exact BEFORE/AFTER
     * evidence from both namespaces, verified durable state and player bytes.
     * The receipt is explicitly not evidence that any later save is consistent. */
    static void complete(Path dir,RecoveryIntentJournal.Intent intent,byte[] exactIntent,
                         String stateSha,String playerSha,UUID previousStorageMarker,Verification reverify)throws IOException{
        if(!System.getProperty("os.name","").equalsIgnoreCase("Linux")||!Files.isDirectory(dir,LinkOption.NOFOLLOW_LINKS)
                ||!Files.getFileStore(dir).supportsFileAttributeView("posix"))throw new IOException("Unsupported completion host");
        requireMarker(dir,previousStorageMarker);
        Objects.requireNonNull(reverify);
        if(!Objects.equals(intent.storage().priorMarker(),previousStorageMarker))
            throw new IOException("Previous completion and storage marker disagree");
        Path pending=dir.resolve(RecoveryIntentGate.PENDING_NAME),receipt=dir.resolve(NAME);
        if(intent.binding()!=null){
            byte[] raw=RecoveryReceiptEvidence.readOptional(dir);
            String actual=raw==null?null:sha256(raw);
            if(!Objects.equals(intent.binding().priorReceiptSha256(),actual))throw new IOException("Bound prior receipt bytes changed");
        }
        if(!MessageDigest.isEqual(exactIntent,RecoveryIntentJournal.encode(intent))
                ||!MessageDigest.isEqual(exactIntent,read(pending,RecoveryIntentJournal.MAX_FRAME)))
            throw new IOException("Pending evidence differs from exact verified intent");
        Receipt result=new Receipt(intent.transaction(),sha256(exactIntent),stateSha,playerSha);
        byte[] bytes=encode(result);
        Path temp=Files.createTempFile(dir,".transfer-receipt-",".tmp",
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        try{
            try(FileChannel c=FileChannel.open(temp,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS)){
                ByteBuffer b=ByteBuffer.wrap(bytes);while(b.hasRemaining())c.write(b);c.force(true);
            }
            Files.move(temp,receipt,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            RecoveryIntentJournal.forceDirectory(dir);
            if(!MessageDigest.isEqual(bytes,read(receipt,MAX_BYTES))
                    ||!MessageDigest.isEqual(exactIntent,read(pending,RecoveryIntentJournal.MAX_FRAME)))
                throw new IOException("Completion evidence changed before removal");
            // The caller must revalidate both actual independently durable
            // participants after the receipt publication but before removing
            // the pending witness. A failure leaves it preserved.
            reverify.verify();
            if(!MessageDigest.isEqual(bytes,read(receipt,MAX_BYTES))
                    ||!MessageDigest.isEqual(exactIntent,read(pending,RecoveryIntentJournal.MAX_FRAME)))
                throw new IOException("Completion evidence changed during participant verification");
            Files.delete(pending);
            RecoveryIntentJournal.forceDirectory(dir);
            if(!Files.notExists(pending,LinkOption.NOFOLLOW_LINKS)||!MessageDigest.isEqual(bytes,read(receipt,MAX_BYTES)))
                throw new IOException("Completion status uncertain");
            reverify.verify();
        }finally{Files.deleteIfExists(temp);}
    }
}
