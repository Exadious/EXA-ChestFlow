package de.exadious.chestflow;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.util.*;
import static de.exadious.chestflow.RecoveryResolutionPhases.Phase.*;

/** Experimental explicit controlled-resolution executor. No automatic replay.
 * Caller must prove exclusive qualified maintenance, a stopped backup, no player
 * activity after the crash, local console and explicit operator approval.
 * Writes only catalog/receipt/resolution/original-intent under the selected
 * plugin directory. Never writes the player file or dirty marker. */
final class RecoveryResolutionExecutor {
    @FunctionalInterface interface Guard {void validate()throws IOException;}
    record Result(UUID transaction,UUID resolution,RecoveryResolutionJournal.Alignment alignment,boolean catalogRewriteNeeded){}
    record Status(UUID transaction,UUID resolution,RecoveryResolutionJournal.Alignment alignment,RecoveryResolutionPhases.Phase phase,String envelopeSha256){}
    private record Paths(Path root,Path dir,Path state,Path dirty,Path player,Path intent,Path receipt,Path resolution){}
    private record Selected(byte[] dirty,byte[] player,byte[] state,byte[] intent,byte[] receipt,byte[] resolution){}
    private RecoveryResolutionExecutor(){}
    private static String sha(byte[] b){return RecoveryCompletionReceipt.sha256(b);}
    private static Path qualifiedDirectory(Path raw)throws IOException{
        Path p=raw.toAbsolutePath().normalize();
        if(!System.getProperty("os.name","").equalsIgnoreCase("Linux")||!Files.isDirectory(p,LinkOption.NOFOLLOW_LINKS)||!p.equals(p.toRealPath())
                ||!Files.getFileStore(p).type().equals("ext4")||!Files.getFileStore(p).supportsFileAttributeView("posix"))
            throw new IOException("Unqualified recovery directory");
        return p;
    }
    private static byte[] read(Path raw,int limit)throws IOException{
        Path p=raw.toAbsolutePath().normalize();
        if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)||!p.equals(p.toRealPath())||Files.size(p)>limit)
            throw new IOException("Missing, symlinked or oversized selected recovery evidence");
        try(InputStream in=Files.newInputStream(p,LinkOption.NOFOLLOW_LINKS)){
            byte[] b=in.readNBytes(limit+1);if(b.length>limit)throw new IOException("Oversized recovery evidence");return b;
        }
    }
    private static byte[] optional(Path p,int limit)throws IOException{
        return Files.notExists(p,LinkOption.NOFOLLOW_LINKS)?null:read(p,limit);
    }
    private static Paths paths(Path root,Path state,RecoveryResolutionJournal.Plan p)throws IOException{
        root=qualifiedDirectory(root);Path dir=qualifiedDirectory(state.toAbsolutePath().normalize().getParent());
        if(!dir.startsWith(root)||!dir.resolve("state.yml").equals(state.toAbsolutePath().normalize()))throw new IOException("Unexpected recovery catalog");
        Path player=root.resolve(p.relativePlayerFile()).normalize();
        if(!player.startsWith(root)||!root.relativize(player).toString().replace('\\','/').equals(p.relativePlayerFile())
                ||!player.getFileName().toString().equals(p.player()+".dat"))throw new IOException("Unexpected bound player file");
        qualifiedDirectory(player.getParent());
        return new Paths(root,dir,dir.resolve("state.yml"),dir.resolve("state.running"),player,dir.resolve(RecoveryIntentGate.PENDING_NAME),
                dir.resolve(RecoveryCompletionReceipt.NAME),dir.resolve(RecoveryResolutionJournal.NAME));
    }
    private static Selected select(Paths p)throws IOException{
        qualifiedDirectory(p.dir());qualifiedDirectory(p.player().getParent());
        return new Selected(read(p.dirty(),8192),read(p.player(),RecoveryPlayerEvidence.MAX_NBT),read(p.state(),RecoveryResolutionJournal.MAX_CATALOG),
                optional(p.intent(),RecoveryIntentJournal.MAX_FRAME),optional(p.receipt(),RecoveryReceiptEvidence.MAX_BYTES),
                optional(p.resolution(),RecoveryResolutionExecutionEnvelope.MAX_FRAME));
    }
    private static boolean same(Selected a,Selected b){
        return Arrays.equals(a.dirty(),b.dirty())&&Arrays.equals(a.player(),b.player())&&Arrays.equals(a.state(),b.state())
                &&Arrays.equals(a.intent(),b.intent())&&Arrays.equals(a.receipt(),b.receipt())&&Arrays.equals(a.resolution(),b.resolution());
    }
    private static Selected stable(Paths p,Guard guard)throws IOException{
        guard.validate();Selected a=select(p);guard.validate();Selected b=select(p);
        if(!same(a,b))throw new IOException("Selected recovery evidence changed during revalidation");
        return b;
    }
    private static RecoveryResolutionJournal.Plan reidentify(RecoveryResolutionJournal.Plan p,UUID id){
        return new RecoveryResolutionJournal.Plan(id,p.transaction(),p.player(),p.group(),p.alignment(),p.relativePlayerFile(),
                p.originalIntentSha256(),p.priorReceiptSha256(),p.playerFileSha256(),p.originalCatalogSha256(),p.targetCatalogSha256(),p.targetCatalog());
    }
    private static boolean samePlan(RecoveryResolutionJournal.Plan expected,RecoveryResolutionJournal.Plan recomputed)throws IOException{
        return MessageDigest.isEqual(RecoveryResolutionJournal.encode(expected),RecoveryResolutionJournal.encode(reidentify(recomputed,expected.resolution())));
    }
    private static void verifySemantics(RecoveryResolutionExecutionEnvelope.Bound b,byte[] player)throws Exception{
        var intent=RecoveryIntentJournal.decode(b.originalIntent());
        var recomputed=RecoveryResolutionPlanner.plan(intent,b.originalIntent(),b.originalCatalog(),player,b.priorReceipt());
        if(!samePlan(b.plan(),recomputed))throw new IOException("Reconstructed resolution semantics differ from confirmed plan");
    }
    private static void strictWriteNew(Path file,byte[] bytes)throws IOException{
        qualifiedDirectory(file.getParent());
        try(FileChannel c=FileChannel.open(file,Set.of(StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS),
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))){
            ByteBuffer data=ByteBuffer.wrap(bytes);while(data.hasRemaining())c.write(data);c.force(true);
        }
        RecoveryIntentJournal.forceDirectory(file.getParent());
        if(!Arrays.equals(bytes,read(file,RecoveryResolutionExecutionEnvelope.MAX_FRAME)))throw new IOException("Resolution envelope readback differs");
    }
    private static void strictReplace(Path file,byte[] expected,byte[] bytes,int limit)throws IOException{
        qualifiedDirectory(file.getParent());
        if(!Arrays.equals(expected,optional(file,limit)))throw new IOException("Selected replacement source changed");
        Path temporary=Files.createTempFile(file.getParent(),".resolution-",".tmp",
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        try{
            try(FileChannel c=FileChannel.open(temporary,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS)){
                ByteBuffer data=ByteBuffer.wrap(bytes);while(data.hasRemaining())c.write(data);c.force(true);
            }
            if(!Arrays.equals(expected,optional(file,limit)))throw new IOException("Selected replacement source changed before atomic move");
            Files.move(temporary,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            RecoveryIntentJournal.forceDirectory(file.getParent());
            if(!Arrays.equals(bytes,read(file,limit)))throw new IOException("Selected replacement readback differs");
        }finally{Files.deleteIfExists(temporary);}
    }
    private static void strictDelete(Path file,byte[] expected,int limit)throws IOException{
        qualifiedDirectory(file.getParent());
        if(expected==null||!Arrays.equals(expected,read(file,limit)))throw new IOException("Selected file differs before removal");
        Files.delete(file);RecoveryIntentJournal.forceDirectory(file.getParent());
        if(!Files.notExists(file,LinkOption.NOFOLLOW_LINKS))throw new IOException("Selected removal uncertain");
    }
    private static RecoveryResolutionPhases.Phase phase(RecoveryResolutionExecutionEnvelope.Bound b,byte[] frame,Selected selected)throws IOException{
        if(!Arrays.equals(frame,selected.resolution()))throw new IOException("Resolution envelope differs");
        var phase=RecoveryResolutionExecutionPhases.inspect(b,frame,selected.dirty(),selected.player(),selected.state(),selected.intent(),selected.receipt());
        if(phase==UNKNOWN_RETAIN)throw new IOException("Unknown recovery phase; preserve all evidence");
        return phase;
    }
    /** Exact read-only status of a previously staged envelope. */
    static Status inspect(Path root,Path state,Guard guard)throws Exception{
        guard.validate();Path canonicalRoot=qualifiedDirectory(root),dir=qualifiedDirectory(state.toAbsolutePath().normalize().getParent());
        if(!dir.startsWith(canonicalRoot)||!dir.resolve("state.yml").equals(state.toAbsolutePath().normalize()))throw new IOException("Unexpected status catalog");
        byte[] frame=read(dir.resolve(RecoveryResolutionJournal.NAME),RecoveryResolutionExecutionEnvelope.MAX_FRAME);
        var bound=RecoveryResolutionExecutionEnvelope.decode(frame);var plan=bound.plan();Paths p=paths(root,state,plan);
        Selected selected=stable(p,guard);var phase=phase(bound,frame,selected);verifySemantics(bound,selected.player());
        Selected after=stable(p,guard);
        if(!same(selected,after)||phase!=phase(bound,frame,after))throw new IOException("Status evidence changed");
        return new Status(plan.transaction(),plan.resolution(),plan.alignment(),phase,sha(frame));
    }
    /** Explicit confirmation of the already displayed, unexpired plan.
     * Stage only: no participant or completion receipt is changed. */
    static void stage(Path root,Path state,RecoveryResolutionPreview.Preview confirmed,String challenge,Guard guard)throws Exception{
        guard.validate();
        if(!RecoveryResolutionPreview.challengeMatches(confirmed,challenge,System.nanoTime()))throw new IOException("Wrong or expired resolution confirmation");
        var fresh=RecoveryResolutionPreview.capture(root,state,guard::validate);
        if(!samePlan(confirmed.plan(),fresh.plan())||!confirmed.dirtySha256().equals(fresh.dirtySha256()))throw new IOException("Preview changed; require new confirmation");
        Paths paths=paths(root,state,confirmed.plan());Selected selected=stable(paths,guard);
        if(selected.intent()==null||selected.resolution()!=null)throw new IOException("Existing resolution evidence or absent original intent");
        var bound=new RecoveryResolutionExecutionEnvelope.Bound(confirmed.plan(),confirmed.dirtySha256(),selected.intent(),selected.state(),selected.receipt());
        if(!bound.dirtySha256().equals(sha(selected.dirty()))||!bound.plan().playerFileSha256().equals(sha(selected.player())))throw new IOException("Selected original evidence changed");
        verifySemantics(bound,selected.player());
        byte[] frame=RecoveryResolutionExecutionEnvelope.encode(bound);
        if(!same(selected,stable(paths,guard))||!RecoveryResolutionPreview.challengeMatches(confirmed,challenge,System.nanoTime()))throw new IOException("Evidence changed or confirmation expired immediately before stage");
        strictWriteNew(paths.resolution(),frame);
        var staged=phase(bound,frame,stable(paths,guard));
        if(staged!=ORIGINAL_CATALOG&&staged!=TARGET_CATALOG)throw new IOException("Unexpected initial staged phase");
    }
    /** Explicit resume of the already staged envelope. No automatic startup call.
     * Any exception means quarantine remains, and no uncertain call is retried
     * implicitly. Every durable transition is separately revalidated. */
    static Result resume(Path root,Path state,String expectedEnvelopeSha,Guard guard)throws Exception{
        guard.validate();Path canonicalRoot=qualifiedDirectory(root),dir=qualifiedDirectory(state.toAbsolutePath().normalize().getParent());
        if(!dir.startsWith(canonicalRoot)||!dir.resolve("state.yml").equals(state.toAbsolutePath().normalize()))throw new IOException("Unexpected resume catalog");
        byte[] frame=read(dir.resolve(RecoveryResolutionJournal.NAME),RecoveryResolutionExecutionEnvelope.MAX_FRAME);
        if(expectedEnvelopeSha==null||!sha(frame).equals(expectedEnvelopeSha))throw new IOException("Explicit resume envelope hash differs");
        var bound=RecoveryResolutionExecutionEnvelope.decode(frame);var plan=bound.plan();Paths p=paths(root,state,plan);
        Selected selected=stable(p,guard);
        var phase=phase(bound,frame,selected);
        verifySemantics(bound,selected.player());
        selected=stable(p,guard);phase=phase(bound,frame,selected);
        byte[] target=plan.targetCatalog(),witness=RecoveryResolutionWitness.encode(RecoveryResolutionExecutionEnvelope.receipt(bound,frame));
        if(phase==ORIGINAL_CATALOG){
            strictReplace(p.state(),selected.state(),target,RecoveryResolutionJournal.MAX_CATALOG);
            selected=stable(p,guard);phase=phase(bound,frame,selected);
        }
        if(phase==TARGET_CATALOG){
            strictReplace(p.receipt(),selected.receipt(),witness,RecoveryReceiptEvidence.MAX_BYTES);
            selected=stable(p,guard);phase=phase(bound,frame,selected);
        }
        if(phase==RESOLUTION_RECEIPT_WITH_INTENT){
            strictDelete(p.intent(),bound.originalIntent(),RecoveryIntentJournal.MAX_FRAME);
            selected=stable(p,guard);phase=phase(bound,frame,selected);
        }
        if(phase!=RESOLUTION_RECEIPT_AFTER_INTENT_REMOVAL)throw new IOException("Unexpected final resolution phase");
        strictDelete(p.resolution(),frame,RecoveryResolutionExecutionEnvelope.MAX_FRAME);
        Selected done=stable(p,guard);
        if(done.intent()!=null||done.resolution()!=null||!bound.dirtySha256().equals(sha(done.dirty()))
                ||!plan.playerFileSha256().equals(sha(done.player()))||!Arrays.equals(target,done.state())||!Arrays.equals(witness,done.receipt()))
            throw new IOException("Final exact resolution state uncertain; retain quarantine");
        return new Result(plan.transaction(),plan.resolution(),plan.alignment(),!plan.originalCatalogSha256().equals(plan.targetCatalogSha256()));
    }
}
