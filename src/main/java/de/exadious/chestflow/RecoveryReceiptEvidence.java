package de.exadious.chestflow;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Strictly versioned latest receipt reader. The resolution form is not an ordinary completion proof. */
final class RecoveryReceiptEvidence {
    static final int MAX_BYTES=RecoveryResolutionWitness.MAX_BYTES;
    record Evidence(RecoveryCompletionReceipt.Receipt ordinary,RecoveryResolutionWitness.Receipt resolved){
        Evidence{if((ordinary==null)==(resolved==null))throw new IllegalArgumentException("Expected exactly one receipt kind");}
        UUID transaction(){return ordinary==null?resolved.transaction():ordinary.transaction();}
        String kind(){return ordinary==null?"aligned-"+resolved.alignment().name().toLowerCase(Locale.ROOT):"ordinary-completion";}
        boolean isOrdinaryCompletion(UUID transaction,String journalSha,String stateSha,String playerSha){
            return ordinary!=null&&ordinary.transaction().equals(transaction)&&ordinary.journalSha256().equals(journalSha)
                    &&ordinary.stateSha256().equals(stateSha)&&ordinary.playerSha256().equals(playerSha);
        }
    }
    private RecoveryReceiptEvidence(){}
    static Evidence decode(byte[] bytes)throws IOException{
        if(bytes.length>MAX_BYTES)throw new IOException("Oversized latest receipt");
        // Both strict decoders independently validate all canonical bytes,
        // frame version, fields and checksum. No fallback to a loose parser.
        try{return new Evidence(RecoveryCompletionReceipt.decode(bytes),null);}
        catch(IOException v1){return new Evidence(null,RecoveryResolutionWitness.decode(bytes));}
    }
    static byte[] readOptional(Path dir)throws IOException{
        Path file=dir.resolve(RecoveryCompletionReceipt.NAME).toAbsolutePath().normalize();
        if(Files.notExists(file,LinkOption.NOFOLLOW_LINKS))return null;
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||!file.toRealPath().equals(file)||Files.size(file)>MAX_BYTES)
            throw new IOException("Missing, symlinked or oversized latest receipt");
        try(InputStream in=Files.newInputStream(file,LinkOption.NOFOLLOW_LINKS)){
            byte[] data=in.readNBytes(MAX_BYTES+1);if(data.length>MAX_BYTES)throw new IOException("Oversized latest receipt");return data;
        }
    }
    static Evidence load(Path dir)throws IOException{
        byte[] raw=readOptional(dir);return raw==null?null:decode(raw);
    }
    static void requireMarker(Path dir,UUID marker)throws IOException{
        Evidence actual=load(dir);
        if(!Objects.equals(actual==null?null:actual.transaction(),marker))
            throw new IOException("Latest receipt and storage marker disagree");
    }
}
