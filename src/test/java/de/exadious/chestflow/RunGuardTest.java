package de.exadious.chestflow;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.io.IOException;
import static org.junit.jupiter.api.Assertions.*;

class RunGuardTest {
    @TempDir Path temp;
    @Test void refusesConcurrentWritersWithoutChangingFirstMarker() throws Exception {
        try(RunGuard first=RunGuard.acquire(temp)){
            assertTrue(first.begin());
            byte[] marker=Files.readAllBytes(temp.resolve("state.running"));
            assertThrows(IOException.class,()->RunGuard.acquire(temp));
            assertArrayEquals(marker,Files.readAllBytes(temp.resolve("state.running")));
            first.markClean();
        }
        try(RunGuard next=RunGuard.acquire(temp)){assertTrue(next.begin());next.markClean();}
    }
    @Test void dirtyMarkerSurvivesProcessLeaseAndCannotBeClearedByQuarantine() throws Exception {
        try(RunGuard first=RunGuard.acquire(temp)){assertTrue(first.begin());}
        Path marker=temp.resolve("state.running");
        byte[] before=Files.readAllBytes(marker);
        try(RunGuard next=RunGuard.acquire(temp)){
            assertFalse(next.begin());
            assertThrows(IllegalStateException.class,next::markClean);
            assertArrayEquals(before,Files.readAllBytes(marker));
        }
        assertArrayEquals(before,Files.readAllBytes(marker));
    }
    @Test void cleanShutdownAllowsNextSession() throws Exception {
        Path state=temp.resolve("state.yml");
        try(RunGuard first=RunGuard.acquire(temp)){
            assertTrue(first.begin()); StateFile.write(state,"snapshot: 42\n"); first.markClean();
        }
        assertFalse(Files.exists(temp.resolve("state.running")));
        try(RunGuard next=RunGuard.acquire(temp)){
            assertTrue(next.begin()); assertEquals("snapshot: 42\n",Files.readString(state));next.markClean();
        }
    }
    @Test void dirtyEvidenceDoesNotOverwriteSnapshot() throws Exception {
        Path state=temp.resolve("state.yml");StateFile.write(state,"previous: complete\n");
        try(RunGuard first=RunGuard.acquire(temp)){assertTrue(first.begin());}
        try(RunGuard next=RunGuard.acquire(temp)){
            assertFalse(next.begin());assertEquals("previous: complete\n",Files.readString(state));
        }
    }
}
