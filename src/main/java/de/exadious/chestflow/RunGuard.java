package de.exadious.chestflow;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.*;
import java.time.Instant;

/**
 * An exclusive process lock and persistent dirty-run marker. The marker is
 * cleared only after all plugin state has been flushed on normal shutdown.
 * It deliberately does not pretend to reconcile vanilla world/player saves.
 */
final class RunGuard implements AutoCloseable {
    private final Path marker;
    private final FileChannel channel;
    private final FileLock lock;
    private boolean started;

    private RunGuard(Path marker, FileChannel channel, FileLock lock) {
        this.marker=marker;
        this.channel=channel;
        this.lock=lock;
    }

    static RunGuard acquire(Path directory) throws IOException {
        Files.createDirectories(directory);
        FileChannel channel=FileChannel.open(directory.resolve("state.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        try {
            FileLock lock=channel.tryLock();
            if(lock==null)throw new IOException("ChestFlow data directory is already in use");
            return new RunGuard(directory.resolve("state.running"),channel,lock);
        } catch(OverlappingFileLockException e) {
            channel.close();
            throw new IOException("ChestFlow data directory is already in use",e);
        } catch(IOException|RuntimeException e) {
            channel.close();
            throw e;
        }
    }

    /** Existing marker is evidence of an unclean run; never overwrite it. */
    boolean begin() throws IOException {
        if(started)throw new IllegalStateException("Run already started");
        if(Files.exists(marker,LinkOption.NOFOLLOW_LINKS))return false;
        StateFile.write(marker,"ChestFlow active since "+Instant.now()+"\n"
            +"If this file remains after shutdown, keep the server offline, back up plugin and vanilla data, "
            +"and reconcile inventories before removing the marker.\n");
        started=true;
        return true;
    }

    /** Call only after all state writes have completed successfully. */
    void markClean() throws IOException {
        if(!started)throw new IllegalStateException("Cannot clear another run's marker");
        Files.delete(marker);
        StateFile.forceDirectory(marker.getParent());
        started=false;
    }

    boolean held(){return lock.isValid()&&channel.isOpen();}

    @Override public void close() throws IOException {
        try{lock.release();}finally{channel.close();}
    }
}
