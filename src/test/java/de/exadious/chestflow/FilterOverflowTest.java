package de.exadious.chestflow;

import java.nio.file.Path;
import java.util.*;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import static org.junit.jupiter.api.Assertions.*;

class FilterOverflowTest {
    @TempDir Path temp;
    @BeforeEach void setup(){MockBukkit.mock();}
    @AfterEach void teardown(){MockBukkit.unmock();}
    @Test void ownerGroupBindingsAreLiveAndFailClosed(){
        Catalog c=new Catalog();UUID owner=UUID.randomUUID();
        FilterGroup g=new FilterGroup(UUID.randomUUID(),owner,"Iron Items");c.addFilterGroup(g);
        var allow=new Filters.Binding(g.id,owner,false);
        assertEquals(allow,Filters.Binding.decode(allow.encode()));
        ItemStack ingot=new ItemStack(Material.IRON_INGOT),ore=new ItemStack(Material.IRON_ORE),stone=new ItemStack(Material.STONE);
        assertFalse(Filters.accepts(Filters.groupRules(allow,c),ingot));
        g.add(Material.IRON_INGOT);g.add(Material.IRON_ORE);
        assertTrue(Filters.accepts(Filters.groupRules(allow,c),ingot));assertTrue(Filters.accepts(Filters.groupRules(allow,c),ore));assertFalse(Filters.accepts(Filters.groupRules(allow,c),stone));
        var deny=new Filters.Binding(g.id,owner,true);
        assertFalse(Filters.accepts(Filters.groupRules(deny,c),ore));assertTrue(Filters.accepts(Filters.groupRules(deny,c),stone));
        List<Filters.Rule> combined=new ArrayList<>(Filters.groupRules(allow,c));combined.add(new Filters.Rule(ingot,true,false));assertFalse(Filters.accepts(combined,ingot));
        g.materials.remove(Material.IRON_ORE);assertFalse(Filters.accepts(Filters.groupRules(allow,c),ore));
        assertFalse(Filters.accepts(Filters.groupRules(new Filters.Binding(g.id,UUID.randomUUID(),false),c),ingot));
        c.filterGroups.remove(g.id);assertFalse(Filters.accepts(Filters.groupRules(deny,c),stone));
        assertThrows(IllegalArgumentException.class,()->Filters.Binding.decode("invalid"));
    }
    @Test void groupAndOverflowPersistAndRejectCrossOwnerAndCycles()throws Exception{
        Catalog c=new Catalog();UUID owner=UUID.randomUUID();
        FilterGroup g=new FilterGroup(UUID.randomUUID(),owner,"Fuels");g.add(Material.COAL);g.add(Material.CHARCOAL);c.addFilterGroup(g);
        assertThrows(IllegalArgumentException.class,()->c.addFilterGroup(new FilterGroup(UUID.randomUUID(),owner,"fuels")));
        assertThrows(IllegalArgumentException.class,()->FilterGroup.material("AIR"));
        Network a=network(c,owner,"A"),b=network(c,owner,"B"),d=network(c,owner,"D"),foreign=network(c,UUID.randomUUID(),"F");
        c.setOverflow(a,b);c.setOverflow(b,d);assertThrows(IllegalArgumentException.class,()->c.setOverflow(d,a));assertThrows(IllegalArgumentException.class,()->c.setOverflow(a,foreign));assertEquals(b.id,a.overflow);
        Path path=temp.resolve("state.yml");StateFile.write(path,c.snapshot());
        Catalog restored=new Catalog();restored.load(path);
        assertEquals(Set.of(Material.COAL,Material.CHARCOAL),restored.filterGroup(owner,"fuels").materials);
        assertEquals(g.id,restored.filterGroup(owner,"fuels").id);
        assertEquals(b.id,restored.groups.get(a.id).overflow);
        restored.delete(restored.groups.get(b.id));assertNull(restored.groups.get(a.id).overflow);
    }
    @Test void overflowConservesFullSourceAndRespectsCapacity(){
        Catalog c=new Catalog();UUID owner=UUID.randomUUID();
        Network a=network(c,owner,"A"),b=network(c,owner,"B");
        for(int i=0;i<54;i++)a.inventory.setItem(i,new ItemStack(Material.STONE,64));
        a.inventory.setItem(0,new ItemStack(Material.STONE,63));assertEquals(0,Overflow.transfer(a.inventory,b.inventory));
        a.inventory.setItem(0,new ItemStack(Material.STONE,64));
        for(int i=0;i<54;i++)b.inventory.setItem(i,new ItemStack(Material.DIRT,64));
        assertEquals(0,Overflow.transfer(a.inventory,b.inventory));assertTrue(Overflow.full(a.inventory));
        b.inventory.setItem(0,null);assertEquals(64,Overflow.transfer(a.inventory,b.inventory));assertNull(a.inventory.getItem(0));assertEquals(64,b.inventory.getItem(0).getAmount());
        assertEquals(0,Overflow.transfer(a.inventory,b.inventory));
    }
    @Test void commandsUseOwnGroupAndExplicitOverflowTarget()throws Exception{
        var server=MockBukkit.getMock();ChestFlow plugin=MockBukkit.load(ChestFlow.class);server.addSimpleWorld("test");
        var owner=server.addPlayer("Owner");var other=server.addPlayer("Other");owner.setOp(false);other.setOp(false);
        var f=ChestFlow.class.getDeclaredField("catalog");f.setAccessible(true);Catalog c=(Catalog)f.get(plugin);
        Network a=network(c,owner.getUniqueId(),"Source Ore"),b=network(c,owner.getUniqueId(),"Overflow Ore");
        assertTrue(server.dispatchCommand(owner,"chestflow filter create Iron Items"));
        assertTrue(server.dispatchCommand(owner,"chestflow filter add Iron Items IRON_INGOT"));
        assertTrue(server.dispatchCommand(other,"chestflow filter remove Iron Items IRON_INGOT"));
        assertEquals(Set.of(Material.IRON_INGOT),c.filterGroup(owner.getUniqueId(),"Iron Items").materials);
        var pending=ChestFlow.class.getDeclaredField("pendingFilters");pending.setAccessible(true);
        assertTrue(server.dispatchCommand(other,"chestflow filter apply allow Iron Items"));
        assertFalse(((Map<?,?>)pending.get(plugin)).containsKey(other.getUniqueId()));
        assertTrue(server.dispatchCommand(owner,"chestflow filter apply allow Iron Items"));
        assertTrue(((Map<?,?>)pending.get(plugin)).containsKey(owner.getUniqueId()));
        assertTrue(server.dispatchCommand(owner,"chestlink overflow Source Ore -> Overflow Ore"));assertEquals(b.id,a.overflow);
        assertTrue(server.dispatchCommand(other,"chestlink overflow off Owner:Source Ore"));assertEquals(b.id,a.overflow);
        assertTrue(server.dispatchCommand(owner,"chestlink overflow off Source Ore"));assertNull(a.overflow);
    }
    private Network network(Catalog c,UUID owner,String name){Network n=new Network(UUID.randomUUID(),owner,Network.Kind.CHEST,name);c.add(n);return n;}
}
