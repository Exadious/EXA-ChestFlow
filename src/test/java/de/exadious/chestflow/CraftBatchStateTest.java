package de.exadious.chestflow;

import java.nio.file.*;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import static org.junit.jupiter.api.Assertions.*;

class CraftBatchStateTest {
    @TempDir Path temp;
    @BeforeEach void setup(){MockBukkit.mock();}
    @AfterEach void teardown(){MockBukkit.unmock();}
    @Test void configuredBatchPersistsAndLegacyDefaultIsOne() throws Exception{
        Catalog catalog=new Catalog();
        Network group=new Network(UUID.randomUUID(),UUID.randomUUID(),Network.Kind.CRAFT,"Craft Batch");
        assertEquals(1,group.minimumCraftOutput);
        group.minimumCraftOutput=64;catalog.add(group);
        Path state=temp.resolve("state.yml");StateFile.write(state,catalog.snapshot());
        Catalog restored=new Catalog();restored.load(state);assertEquals(64,restored.groups.get(group.id).minimumCraftOutput);
        String legacy=Files.readString(state).replaceAll("(?m)^\\s+min-craft-output: 64\\r?\\n","");
        StateFile.write(state,legacy);
        Catalog previous=new Catalog();previous.load(state);assertEquals(1,previous.groups.get(group.id).minimumCraftOutput);
    }
    @Test void rangeAndInvalidPersistedThresholdFailClosed() throws Exception{
        assertEquals(1,Network.validateMinimumCraftOutput(1));assertEquals(64,Network.validateMinimumCraftOutput(64));
        assertThrows(IllegalArgumentException.class,()->Network.validateMinimumCraftOutput(0));assertThrows(IllegalArgumentException.class,()->Network.validateMinimumCraftOutput(65));
        Catalog catalog=new Catalog();Network group=new Network(UUID.randomUUID(),UUID.randomUUID(),Network.Kind.CRAFT,"Batch");
        catalog.add(group);Path state=temp.resolve("invalid.yml");
        StateFile.write(state,catalog.snapshot().replace("min-craft-output: 1","min-craft-output: 100"));
        assertThrows(IllegalArgumentException.class,()->new Catalog().load(state));
    }
}
