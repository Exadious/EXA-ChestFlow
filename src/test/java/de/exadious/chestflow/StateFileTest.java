package de.exadious.chestflow;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.logging.Logger;
import static org.junit.jupiter.api.Assertions.*;

class StateFileTest {
    @TempDir Path temp;
    @Test void writesAndReplacesOnlyWholeSnapshots() throws Exception {
        Path file=temp.resolve("state.yml");
        StateFile.write(file,"format: 1\nvalue: before\n");
        assertEquals("format: 1\nvalue: before\n",Files.readString(file));
        StateFile.write(file,"format: 1\nvalue: after\n");
        assertEquals("format: 1\nvalue: after\n",Files.readString(file));
        try(var list=Files.list(temp)){assertEquals(1,list.count());}
    }
    @Test void serializedWorkerFlushesLastSnapshotAtShutdown() throws Exception {
        Path file=temp.resolve("state.yml");StateFile s=new StateFile(file, Logger.getAnonymousLogger());
        for(int i=0;i<100;i++)s.enqueue("value: "+i+"\n");
        s.close();assertEquals("value: 99\n",Files.readString(file));
    }
    @Test void rejectsPathThatIsNotAFileWithoutDestroyingIt() throws Exception {
        Path file=temp.resolve("existing"); Files.createDirectory(file);
        Files.writeString(file.resolve("sentinel"),"untouched");
        assertThrows(java.io.IOException.class,()->StateFile.write(file,"new"));
        assertEquals("untouched",Files.readString(file.resolve("sentinel")));
    }
    @Test void validatesGroupNames(){
        assertEquals("Iron Ore",Network.validName(" Iron Ore "));
        assertThrows(IllegalArgumentException.class,()->Network.validName("../other"));
        assertThrows(IllegalArgumentException.class,()->Network.validName("Owner:Name"));
        assertThrows(IllegalArgumentException.class,()->Network.validName("a".repeat(33)));
        assertThrows(IllegalArgumentException.class,()->Network.validName(""));
    }
    @Test void structuralBarrierCommitsExactStateBeforeReturning()throws Exception{
        Path file=temp.resolve("state.yml");
        try(StateFile s=new StateFile(file,Logger.getAnonymousLogger())){
            for(int i=0;i<100;i++)s.enqueue("queued: "+i+"\n");
            s.flush("structural: new\n");
            assertEquals("structural: new\n",Files.readString(file));
            assertFalse(s.failed());
            s.enqueue("periodic: newer\n");
        }
        assertEquals("periodic: newer\n",Files.readString(file));
    }
    @Test void structuralFailureIsStickyAndDoesNotReplaceExistingDirectory()throws Exception{
        Path file=temp.resolve("existing");Files.createDirectory(file);Files.writeString(file.resolve("sentinel"),"untouched");
        try(StateFile s=new StateFile(file,Logger.getAnonymousLogger())){
            assertThrows(java.io.IOException.class,()->s.flush("not committed"));
            assertTrue(s.failed());assertThrows(IllegalStateException.class,()->s.enqueue("later"));
            assertThrows(java.io.IOException.class,()->s.flush("retry"));
            assertEquals("untouched",Files.readString(file.resolve("sentinel")));
        }
    }
    @Test void asynchronousFailureRemainsObservableAfterWorkerShutdown()throws Exception{
        Path blocker=temp.resolve("blocker");Files.writeString(blocker,"unchanged");
        StateFile s=new StateFile(blocker.resolve("state.yml"),Logger.getAnonymousLogger());
        s.enqueue("cannot write");s.close();
        assertTrue(s.failed());assertTrue(s.terminated());assertEquals("unchanged",Files.readString(blocker));
    }
}
