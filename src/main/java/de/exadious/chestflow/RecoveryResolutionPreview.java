package de.exadious.chestflow;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/** Detached read-only operator preview. No application or recovery write API.
 * The caller must enforce local console, exclusive startup quarantine, actual
 * login lockdown with no join activity, and the qualified runtime. */
final class RecoveryResolutionPreview {
    @FunctionalInterface interface Guard {void validate()throws IOException;}
    record Preview(RecoveryResolutionJournal.Plan plan,String dirtySha256,String challenge,long expiresNanos){
        Preview{Objects.requireNonNull(plan);Objects.requireNonNull(dirtySha256);Objects.requireNonNull(challenge);}
    }
    private RecoveryResolutionPreview(){}
    private static Path directory(Path p)throws IOException{
        Path absolute=p.toAbsolutePath().normalize();
        if(!Files.isDirectory(absolute,LinkOption.NOFOLLOW_LINKS)||!absolute.equals(absolute.toRealPath())
                ||!Files.getFileStore(absolute).type().equals("ext4")||!Files.getFileStore(absolute).supportsFileAttributeView("posix"))
            throw new IOException("Unqualified local directory");
        return absolute;
    }
    private static byte[] read(Path path,int max)throws IOException{
        Path file=path.toAbsolutePath().normalize();
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||!file.equals(file.toRealPath())||Files.size(file)>max)
            throw new IOException("Missing, symlinked or oversized selected evidence");
        try(InputStream in=Files.newInputStream(file,LinkOption.NOFOLLOW_LINKS)){
            byte[] data=in.readNBytes(max+1);if(data.length>max)throw new IOException("Oversized selected evidence");return data;
        }
    }
    private static String hash(byte[] raw){return RecoveryCompletionReceipt.sha256(raw);}
    private static boolean same(byte[] a,byte[] b){return Arrays.equals(a,b);}
    static Preview capture(Path serverRoot,Path state,Guard guard)throws Exception{
        guard.validate();
        Path root=directory(serverRoot),dir=directory(state.toAbsolutePath().normalize().getParent());
        Path catalog=dir.resolve("state.yml");
        if(!catalog.equals(state.toAbsolutePath().normalize())||!dir.startsWith(root)||RecoveryResolutionJournal.pending(dir))
            throw new IOException("Existing resolution evidence or unexpected catalog");
        Path dirty=dir.resolve("state.running"),pending=dir.resolve(RecoveryIntentGate.PENDING_NAME);
        byte[] dirtyRaw=read(dirty,8192),frame=read(pending,RecoveryIntentJournal.MAX_FRAME);
        var intent=RecoveryIntentJournal.decode(frame);
        if(intent.binding()==null)throw new IOException("Legacy V1 is diagnostic only");
        String relative=intent.binding().relativePlayerFile();
        Path player=root.resolve(relative).normalize();
        if(!player.startsWith(root)||!root.relativize(player).toString().replace('\\','/').equals(relative)
                ||!player.getFileName().toString().equals(intent.player().id()+".dat"))throw new IOException("Player path escapes bound directory");
        directory(player.getParent());
        byte[] before=read(catalog,RecoveryResolutionJournal.MAX_CATALOG),personal=read(player,RecoveryPlayerEvidence.MAX_NBT),
                receipt=RecoveryReceiptEvidence.readOptional(dir);
        var plan=RecoveryResolutionPlanner.plan(intent,frame,before,personal,receipt);
        guard.validate();
        if(RecoveryResolutionJournal.pending(dir)||!same(dirtyRaw,read(dirty,8192))||!same(frame,read(pending,RecoveryIntentJournal.MAX_FRAME))
                ||!same(before,read(catalog,RecoveryResolutionJournal.MAX_CATALOG))||!same(personal,read(player,RecoveryPlayerEvidence.MAX_NBT))
                ||!same(receipt,RecoveryReceiptEvidence.readOptional(dir)))throw new IOException("Selected evidence changed during preview");
        byte[] exactPlan=RecoveryResolutionJournal.encode(plan);
        // Full digest covers exact selected bytes, alignment and fresh plan ID.
        // This is a confirmation challenge, not authentication.
        String dirtyHash=hash(dirtyRaw);
        byte[] confirmation=java.nio.ByteBuffer.allocate(exactPlan.length+32).put(exactPlan).put(HexFormat.of().parseHex(dirtyHash)).array();
        return new Preview(plan,dirtyHash,hash(confirmation),System.nanoTime()+120_000_000_000L);
    }
    static boolean challengeMatches(Preview preview,String supplied,long nowNanos){
        return supplied!=null&&supplied.matches("[0-9a-f]{64}")&&nowNanos-preview.expiresNanos()<=0
                &&MessageDigest.isEqual(supplied.getBytes(java.nio.charset.StandardCharsets.US_ASCII),
                    preview.challenge().getBytes(java.nio.charset.StandardCharsets.US_ASCII));
    }
}
