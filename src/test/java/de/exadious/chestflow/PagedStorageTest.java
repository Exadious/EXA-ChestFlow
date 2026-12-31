package de.exadious.chestflow;

import java.nio.file.Path;
import java.util.*;
import org.bukkit.Material;
import org.bukkit.inventory.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import static org.junit.jupiter.api.Assertions.*;

class PagedStorageTest {
    @TempDir Path temp;
    @BeforeEach void setup(){MockBukkit.mock();}
    @AfterEach void teardown(){MockBukkit.unmock();}
    @Test void expandsRestoresAndRefusesLossyShrink()throws Exception{
        Catalog c=new Catalog();Network n=new Network(UUID.randomUUID(),UUID.randomUUID(),Network.Kind.CHEST,"Large");c.add(n);
        assertEquals(1,n.pageCount());n.inventory.setItem(0,new ItemStack(Material.IRON_INGOT,3));
        n.resize(8);assertEquals(432,n.contents().length);assertEquals(3,n.page(0).getItem(0).getAmount());
        n.page(7).setItem(53,new ItemStack(Material.DIAMOND,5));
        assertThrows(IllegalArgumentException.class,()->n.resize(7));assertThrows(IllegalArgumentException.class,()->n.resize(9));
        Path path=temp.resolve("state.yml");StateFile.write(path,c.snapshot());
        Catalog restored=new Catalog();restored.load(path);Network r=restored.groups.get(n.id);
        assertEquals(8,r.pageCount());assertEquals(5,r.page(7).getItem(53).getAmount());assertEquals(3,r.page(0).getItem(0).getAmount());
        Inventory old=r.page(7);old.clear();r.resize(7);assertFalse(r.containsPage(old));assertEquals(3,r.page(0).getItem(0).getAmount());
        r.resize(8);assertFalse(r.containsPage(old));assertTrue(r.page(7).isEmpty());
    }
    @Test void oldSnapshotKeepsOnePageAndRejectsBadLength()throws Exception{
        Catalog c=new Catalog();Network n=new Network(UUID.randomUUID(),UUID.randomUUID(),Network.Kind.CHEST,"Legacy");c.add(n);
        n.inventory.setItem(53,new ItemStack(Material.EMERALD,4));
        var y=new org.bukkit.configuration.file.YamlConfiguration();y.loadFromString(c.snapshot());
        y.set("networks."+n.id+".pages",null);
        Path path=temp.resolve("legacy.yml");StateFile.write(path,y.saveToString());
        Catalog restored=new Catalog();restored.load(path);assertEquals(1,restored.groups.get(n.id).pageCount());assertEquals(4,restored.groups.get(n.id).inventory.getItem(53).getAmount());
        y.set("networks."+n.id+".pages",2);StateFile.write(path,y.saveToString());
        assertThrows(IllegalArgumentException.class,()->new Catalog().load(path));
    }
    @Test void pageSelectionAndGlobalSortConserveItems(){
        Network n=new Network(UUID.randomUUID(),UUID.randomUUID(),Network.Kind.CHEST,"Paged");n.resize(2);
        for(int i=0;i<54;i++)n.page(0).setItem(i,new ItemStack(Material.DIRT,64));
        n.page(1).setItem(0,new ItemStack(Material.DIAMOND,4));
        Inventory machine=MockBukkit.getMock().createInventory(null,9);
        var choice=InventoryOps.choose(n.pages(),List.of(machine),x->x.getType()==Material.DIAMOND,null);
        assertSame(n.page(1),choice.source());assertEquals(1,InventoryOps.transferPages(n.pages(),List.of(machine),1,x->x.getType()==Material.DIAMOND,null));
        machine.setItem(1,new ItemStack(Material.EMERALD,3));assertEquals(3,InventoryOps.transferPages(List.of(machine),n.pages(),3,x->true,new ItemStack(Material.EMERALD)));
        assertEquals(3,n.page(1).getItem(0).getAmount());
        n.sort=Network.Sort.NAME;n.sortAll();
        assertEquals(3456,Arrays.stream(n.contents()).filter(x->x!=null&&x.getType()==Material.DIRT).mapToInt(ItemStack::getAmount).sum());
        assertEquals(3,Arrays.stream(n.contents()).filter(x->x!=null&&x.getType()==Material.EMERALD).mapToInt(ItemStack::getAmount).sum());
    }
    @Test void actualCommandsEnforceOwnerPageAccessAndNoLossRemoval()throws Exception{
        var server=MockBukkit.getMock();ChestFlow plugin=MockBukkit.load(ChestFlow.class);server.addSimpleWorld("test");
        var owner=server.addPlayer("Owner");var other=server.addPlayer("Other");owner.setOp(false);other.setOp(false);
        var field=ChestFlow.class.getDeclaredField("catalog");field.setAccessible(true);Catalog c=(Catalog)field.get(plugin);
        Network n=new Network(UUID.randomUUID(),owner.getUniqueId(),Network.Kind.CHEST,"Big Ore");c.add(n);
        server.dispatchCommand(other,"chestlink resize 2 Owner:Big Ore");assertEquals(1,n.pageCount());
        server.dispatchCommand(owner,"chestlink resize 2 Big Ore");assertEquals(2,n.pageCount());
        n.page(1).setItem(0,new ItemStack(Material.IRON_ORE,9));
        server.dispatchCommand(owner,"chestlink page 2 Big Ore");assertSame(n.page(1).getHolder(),owner.getOpenInventory().getTopInventory().getHolder());
        owner.closeInventory();
        server.dispatchCommand(owner,"chestlink resize 1 Big Ore");assertEquals(2,n.pageCount());
        server.dispatchCommand(owner,"chestlink remove Big Ore");assertTrue(c.groups.containsKey(n.id));
        server.dispatchCommand(owner,"chestlink public Big Ore true");
        server.dispatchCommand(other,"chestlink page 2 Owner:Big Ore");assertSame(n.page(1).getHolder(),other.getOpenInventory().getTopInventory().getHolder());
        other.closeInventory();n.page(1).clear();server.dispatchCommand(owner,"chestlink resize 1 Big Ore");assertEquals(1,n.pageCount());
    }
}
