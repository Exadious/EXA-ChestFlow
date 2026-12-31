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
}
