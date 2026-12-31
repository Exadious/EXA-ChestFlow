package de.exadious.chestflow;
import java.nio.file.*;
import java.util.*;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import static org.junit.jupiter.api.Assertions.*;

class PartyMigrationTest {
    @TempDir Path temp;
    @BeforeEach void setup(){MockBukkit.mock();}
    @AfterEach void teardown(){MockBukkit.unmock();}
    @Test void invitationDoesNotGrantAccessUntilMemberAccepts() throws Exception{
        Catalog catalog=new Catalog();UUID owner=UUID.randomUUID(),visitor=UUID.randomUUID();
        Network network=new Network(UUID.randomUUID(),owner,Network.Kind.CHEST,"Ore");catalog.add(network);
        Party party=new Party(UUID.randomUUID(),owner,"Farm");catalog.parties.put(party.id,party);party.invites.add(visitor);
        assertFalse(catalog.partyAccess(network,visitor));
        party.invites.remove(visitor);party.members.add(visitor);assertTrue(catalog.partyAccess(network,visitor));
        Path f=temp.resolve("state.yml");StateFile.write(f,catalog.snapshot());Catalog loaded=new Catalog();loaded.load(f);
        assertTrue(loaded.partyAccess(loaded.groups.get(network.id),visitor));assertTrue(loaded.parties.get(party.id).invites.isEmpty());
        loaded.parties.get(party.id).members.remove(visitor);assertFalse(loaded.partyAccess(loaded.groups.get(network.id),visitor));
    }
    @Test void migrationOfSyntheticV2EmptyChestPreservesOwnerWorldAndSource() throws Exception{
        var w=MockBukkit.getMock().addSimpleWorld("world");UUID owner=UUID.randomUUID(),member=UUID.randomUUID();
        String yaml="chests++:\n  chests:\n    "+owner+":\n      Warehouse:\n        playerUUID: "+owner+"\n        isPublic: false\n        members: ["+member+"]\n        inventory: []\n        locationInfo:\n        - Location: {world: world, x: -1.0, y: 64.0, z: 3.0}\n  autocraftingtables: {}\n  parties: {}\n";
        Path f=temp.resolve("storage.yml");Files.writeString(f,yaml);
        LegacyImport.Plan plan=LegacyImport.read(f);assertEquals(1,plan.catalog().groups.size());Network n=plan.catalog().find(owner,Network.Kind.CHEST,"Warehouse");
        assertNotNull(n);assertTrue(n.members.contains(member));assertTrue(n.nodes.contains(new Network.Node(w.getUID(),-1,64,3)));
        assertEquals(yaml,Files.readString(f));assertEquals(64,plan.fingerprint().length());
    }
    @Test void rejectsMigrationWhenWorldUnknownAndLeavesOriginalDataUntouched() throws Exception{
        UUID owner=UUID.randomUUID();String yaml="chests++:\n  chests:\n    "+owner+":\n      Lost:\n        playerUUID: "+owner+"\n        inventory: []\n        locations:\n        - {world: missing_world, x: 1, y: 64, z: 3}\n";
        Path f=temp.resolve("missing.yml");Files.writeString(f,yaml);
        assertThrows(IllegalArgumentException.class,()->LegacyImport.read(f));assertEquals(yaml,Files.readString(f));
    }
}
