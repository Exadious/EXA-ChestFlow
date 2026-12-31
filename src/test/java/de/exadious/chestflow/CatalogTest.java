package de.exadious.chestflow;
import java.nio.file.*;
import java.util.*;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import static org.junit.jupiter.api.Assertions.*;

class CatalogTest {
    @TempDir Path temp;
    @BeforeEach void setup(){MockBukkit.mock();}
    @AfterEach void teardown(){MockBukkit.unmock();}
    @Test void ownerMemberPublicAndTrustAreIndependent(){
        var server=MockBukkit.getMock();var owner=server.addPlayer("Owner");var other=server.addPlayer("Other");
        owner.setOp(false);other.setOp(false);
        Network g=new Network(UUID.randomUUID(),owner.getUniqueId(),Network.Kind.CHEST,"Ore");
        Catalog catalog=new Catalog();catalog.add(g);
        assertTrue(g.accessible(owner,catalog.trust));assertFalse(g.accessible(other,catalog.trust));
        g.members.add(other.getUniqueId());assertTrue(g.accessible(other,catalog.trust));g.members.clear();
        catalog.trust.put(owner.getUniqueId(),Set.of(other.getUniqueId()));assertTrue(g.accessible(other,catalog.trust));catalog.trust.clear();
        g.publiclyAccessible=true;assertTrue(g.accessible(other,catalog.trust));assertFalse(g.own(other));
    }
    @Test void restoresContentsMembershipNodesAndSort() throws Exception{
        Catalog c=new Catalog();UUID owner=UUID.randomUUID(),member=UUID.randomUUID();
        Network n=new Network(UUID.randomUUID(),owner,Network.Kind.CHEST,"Iron Ore");c.add(n);
        n.members.add(member);n.publiclyAccessible=true;n.sort=Network.Sort.AMOUNT_DESC;n.inventory.setItem(2,new ItemStack(Material.IRON_INGOT,44));
        Network.Node node=new Network.Node(UUID.randomUUID(),-5,64,7);
        c.attach(n,node);c.trust.put(owner,Set.of(member));c.legacyFingerprint="sample-digest";
        Path state=temp.resolve("state.yml");StateFile.write(state,c.snapshot());
        Catalog restored=new Catalog();restored.load(state);Network r=restored.find(owner,Network.Kind.CHEST,"iron ore");
        assertNotNull(r);assertEquals(44,r.inventory.getItem(2).getAmount());assertEquals(Material.IRON_INGOT,r.inventory.getItem(2).getType());
        assertTrue(r.members.contains(member));assertTrue(r.publiclyAccessible);assertEquals(Network.Sort.AMOUNT_DESC,r.sort);
        assertSame(r,restored.blocks.get(node));assertEquals(Set.of(member),restored.trust.get(owner));assertEquals("sample-digest",restored.legacyFingerprint);
    }
    @Test void invalidAliasAndDuplicateNodeFailRatherThanSilentlyImport(){
        Catalog c=new Catalog();UUID owner=UUID.randomUUID();
        Network n=new Network(UUID.randomUUID(),owner,Network.Kind.CHEST,"A"),m=new Network(UUID.randomUUID(),owner,Network.Kind.CHEST,"B");c.add(n);c.add(m);
        Network.Node node=new Network.Node(UUID.randomUUID(),1,64,1);c.attach(n,node);
        assertThrows(IllegalArgumentException.class,()->c.attach(m,node));assertSame(n,c.blocks.get(node));
        assertThrows(IllegalArgumentException.class,()->LegacyImport.decodeItem(Map.of("==","unknown.Meta","type","STONE")));
    }
}
