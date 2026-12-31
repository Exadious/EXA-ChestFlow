package de.exadious.chestflow;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.concurrent.*;
import java.util.logging.Logger;

/** Serialized writes; a failed write leaves the previous complete snapshot in place. */
final class StateFile implements AutoCloseable {
    private final Path file;
    private final Logger log;
    private final ExecutorService worker=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"chestflow-save");t.setDaemon(true);return t;});
    private final Object submissions=new Object();
    private String pending;
    private boolean running;
    private volatile boolean failed;
    boolean failed(){return failed;}
    StateFile(Path file,Logger log){this.file=file;this.log=log;}
    void enqueue(String snapshot){
        synchronized(submissions){
            if(failed)throw new IllegalStateException("ChestFlow persistence is faulted");
            synchronized(this){
                pending=snapshot;
                if(!running){running=true;worker.execute(this::drain);}
            }
        }
    }
    private void drain(){
        while(true){
            String work;
            synchronized(this){work=pending;pending=null;if(work==null){running=false;return;}}
            if(!writeHealthy(work)){
                synchronized(this){pending=null;running=false;}
                return;
            }
        }
    }
    private boolean writeHealthy(String snapshot){
        if(failed)return false;
        try{write(file,snapshot);return true;}
        catch(IOException|RuntimeException e){failed=true;log.severe("Cannot persist ChestFlow state: "+e);return false;}
    }
    /** Structural changes are acknowledged only after the ordered writer commits
     * the exact newer snapshot. An earlier or timed-out failure is sticky.
     */
    void flush(String snapshot)throws IOException{
        synchronized(submissions){
            if(failed)throw new IOException("ChestFlow persistence is faulted");
            Future<Boolean> result;
            synchronized(this){
                // Discard only an older, not-yet-started coalesced snapshot.
                // A write already running completes before this queued barrier.
                pending=null;
                result=worker.submit(()->writeHealthy(snapshot));
            }
            try{
                if(!result.get(30,TimeUnit.SECONDS))throw new IOException("ChestFlow snapshot could not be committed");
            }catch(InterruptedException e){failed=true;result.cancel(true);Thread.currentThread().interrupt();throw new IOException("ChestFlow snapshot wait interrupted",e);}
            catch(TimeoutException|ExecutionException e){failed=true;result.cancel(true);throw new IOException("ChestFlow snapshot commit uncertain",e);}
        }
    }
    static void write(Path file,String text) throws IOException {
        Files.createDirectories(file.getParent());
        Path temp=Files.createTempFile(file.getParent(),".chestflow-",".tmp");
        try {
            try(FileChannel c=FileChannel.open(temp,StandardOpenOption.WRITE)){
                ByteBuffer b=StandardCharsets.UTF_8.encode(text);while(b.hasRemaining())c.write(b);c.force(true);
            }
            Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
            forceDirectory(file.getParent());
        } finally {Files.deleteIfExists(temp);}
    }
    static void forceDirectory(Path directory) {
        try(FileChannel dir=FileChannel.open(directory,StandardOpenOption.READ)){dir.force(true);}catch(IOException|UnsupportedOperationException ignored){}
    }
    @Override public void close(){
        synchronized(submissions){
            worker.shutdown();
            try {
                if(!worker.awaitTermination(30,TimeUnit.SECONDS)){
                    failed=true;worker.shutdownNow();
                    if(!worker.awaitTermination(5,TimeUnit.SECONDS))throw new IllegalStateException("ChestFlow persistence worker did not terminate");
                    throw new IllegalStateException("ChestFlow persistence shutdown timed out");
                }
            }catch(InterruptedException e){failed=true;worker.shutdownNow();Thread.currentThread().interrupt();throw new IllegalStateException(e);}
        }
    }
    boolean terminated(){return worker.isTerminated();}

}
