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
    private String pending;
    private boolean running;
    private volatile boolean failed;
    boolean failed(){return failed;}
    StateFile(Path file,Logger log){this.file=file;this.log=log;}
    synchronized void enqueue(String snapshot){
        pending=snapshot;
        if(!running){running=true;worker.execute(this::drain);}
    }
    private void drain(){
        while(true){
            String work;
            synchronized(this){work=pending;pending=null;if(work==null){running=false;return;}}
            try{write(file,work);failed=false;}catch(IOException e){failed=true;log.severe("Cannot persist ChestFlow state: "+e);}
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
        worker.shutdown();
        try { if(!worker.awaitTermination(30,TimeUnit.SECONDS)) {worker.shutdownNow();throw new IllegalStateException("ChestFlow persistence shutdown timeout");} }
        catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException(e);}
    }
}
