package de.exadious.chestflow;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Detached distinct resolution receipt encoding; no file-write API and never ordinary completion. */
final class RecoveryResolutionWitness {
    static final int MAX_BYTES=1024;
    record Receipt(UUID transaction,UUID resolution,RecoveryResolutionJournal.Alignment alignment,
                   String journalSha256,String resolutionSha256,String stateSha256,String playerSha256){
        Receipt {
            Objects.requireNonNull(transaction);Objects.requireNonNull(resolution);Objects.requireNonNull(alignment);
            if(transaction.equals(resolution)||!hash(journalSha256)||!hash(resolutionSha256)||!hash(stateSha256)||!hash(playerSha256))
                throw new IllegalArgumentException("Invalid resolution receipt");
        }
    }
    private RecoveryResolutionWitness(){}
    private static boolean hash(String s){return s!=null&&s.matches("[0-9a-f]{64}");}
    static byte[] encode(Receipt r){
        String body="version=2\ntransaction="+r.transaction()+"\nresolution="+r.resolution()
                +"\nalignment="+r.alignment().name().toLowerCase(Locale.ROOT)+"\njournal-sha256="+r.journalSha256()
                +"\nresolution-sha256="+r.resolutionSha256()+"\nstate-sha256="+r.stateSha256()+"\nplayer-sha256="+r.playerSha256()+"\n";
        return (body+"receipt-sha256="+RecoveryCompletionReceipt.sha256(body.getBytes(StandardCharsets.US_ASCII))+"\n").getBytes(StandardCharsets.US_ASCII);
    }
    private static String value(String[] lines,int index,String key)throws IOException{
        if(!lines[index].startsWith(key+"="))throw new IOException("Malformed resolution receipt field");
        return lines[index].substring(key.length()+1);
    }
    private static UUID canonical(String raw)throws IOException{
        try{UUID id=UUID.fromString(raw);if(!id.toString().equals(raw))throw new IllegalArgumentException();return id;}
        catch(IllegalArgumentException ex){throw new IOException("Malformed resolution UUID",ex);}
    }
    static Receipt decode(byte[] bytes)throws IOException{
        if(bytes.length>MAX_BYTES)throw new IOException("Oversized resolution receipt");
        String[] parts=new String(bytes,StandardCharsets.US_ASCII).split("\n",-1);
        if(parts.length!=10||!parts[0].equals("version=2")||!parts[9].isEmpty())throw new IOException("Malformed resolution receipt");
        try{
            String alignment=value(parts,3,"alignment");if(!Set.of("before","after").contains(alignment))throw new IOException("Unknown resolution alignment");
            Receipt r=new Receipt(canonical(value(parts,1,"transaction")),canonical(value(parts,2,"resolution")),
                    RecoveryResolutionJournal.Alignment.valueOf(alignment.toUpperCase(Locale.ROOT)),value(parts,4,"journal-sha256"),
                    value(parts,5,"resolution-sha256"),value(parts,6,"state-sha256"),value(parts,7,"player-sha256"));
            if(!MessageDigest.isEqual(bytes,encode(r)))throw new IOException("Resolution receipt checksum mismatch");
            return r;
        }catch(IllegalArgumentException ex){throw new IOException("Invalid resolution receipt",ex);}
    }
    static Receipt forPlan(RecoveryResolutionJournal.Plan plan,byte[] planBytes)throws IOException{
        if(!MessageDigest.isEqual(RecoveryResolutionJournal.encode(plan),planBytes))throw new IOException("Resolution plan bytes differ");
        return new Receipt(plan.transaction(),plan.resolution(),plan.alignment(),plan.originalIntentSha256(),
                RecoveryCompletionReceipt.sha256(planBytes),plan.targetCatalogSha256(),plan.playerFileSha256());
    }
}
