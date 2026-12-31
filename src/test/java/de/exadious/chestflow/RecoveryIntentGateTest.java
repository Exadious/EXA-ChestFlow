package de.exadious.chestflow;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
class RecoveryIntentGateTest {
    @TempDir Path temp;
    @Test void absentAllowsButAnyExistingEvidenceBlocksWithoutChangingIt()throws Exception{
        assertFalse(RecoveryIntentGate.pending(temp));
        Path pending=temp.resolve(RecoveryIntentGate.PENDING_NAME);
        byte[] torn={1,2,3};Files.write(pending,torn);
        assertTrue(RecoveryIntentGate.pending(temp));
        assertArrayEquals(torn,Files.readAllBytes(pending));
    }
    @Test void unexpectedDirectoryBlocks(){
        assertDoesNotThrow(()->Files.createDirectory(temp.resolve(RecoveryIntentGate.PENDING_NAME)));
        assertTrue(RecoveryIntentGate.pending(temp));
    }
}
