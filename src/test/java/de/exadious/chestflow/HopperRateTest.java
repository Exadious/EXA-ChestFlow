package de.exadious.chestflow;

import java.nio.file.Path;
import java.util.*;
import org.bukkit.Material;
import org.bukkit.inventory.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import static org.junit.jupiter.api.Assertions.*;

class HopperRateTest {
    @TempDir Path temp;
    @BeforeEach void setup(){MockBukkit.mock();}
    @AfterEach void teardown(){MockBukkit.unmock();}
    @Test void boundedPlanRespectsLaterPagesAndActualCapacity(){
        Network n=new Network(UUID.randomUUID(),UUID.randomUUID(),Network.Kind.CHEST,"Rate");n.resize(2);
        for(int i=0;i<54;i++)n.page(0).setItem(i,new ItemStack(Material.DIRT,64));
        n.page(1).setItem(0,new ItemStack(Material.IRON_INGOT,18));
        Inventory hopper=MockBukkit.getMock().createInventory(null,9);
        for(int i=0;i<9;i++)hopper.setItem(i,new ItemStack(Material.DIRT,64));hopper.setItem(0,new ItemStack(Material.IRON_INGOT,60));
        var plan=InventoryOps.planPages(n.pages(),List.of(hopper),8,x->x.getType()==Material.IRON_INGOT);
        assertNotNull(plan);assertSame(n.page(1),plan.source());assertEquals(4,plan.item().getAmount());assertEquals(18,n.page(1).getItem(0).getAmount());assertTrue(plan.commit());
        assertEquals(14,n.page(1).getItem(0).getAmount());assertEquals(64,hopper.getItem(0).getAmount());assertNull(InventoryOps.planPages(n.pages(),List.of(hopper),8,x->true));
    }
    @Test void inventoryMutationInvalidatesPlanWithoutLosingItems(){
        Inventory source=MockBukkit.getMock().createInventory(null,9),destination=MockBukkit.getMock().createInventory(null,9);
        source.setItem(0,new ItemStack(Material.STONE,16));var plan=InventoryOps.planPages(List.of(source),List.of(destination),8,x->true);
        source.setItem(1,new ItemStack(Material.DIAMOND));assertFalse(plan.commit());assertEquals(16,source.getItem(0).getAmount());assertTrue(destination.isEmpty());
        var next=InventoryOps.planPages(List.of(source),List.of(destination),8,x->x.getType()==Material.STONE);assertTrue(next.commit());assertEquals(8,source.getItem(0).getAmount());assertEquals(8,destination.getItem(0).getAmount());
    }
    @Test void ratePersistsWithStrictBoundsAndLegacyDefault()throws Exception{
        Catalog c=new Catalog();Network n=new Network(UUID.randomUUID(),UUID.randomUUID(),Network.Kind.CHEST,"Rate");c.add(n);assertEquals(1,n.hopperRate);
        n.hopperRate=Network.validateHopperRate(32);Path path=temp.resolve("state.yml");StateFile.write(path,c.snapshot());
        Catalog restored=new Catalog();restored.load(path);assertEquals(32,restored.groups.get(n.id).hopperRate);
        assertThrows(IllegalArgumentException.class,()->Network.validateHopperRate(0));assertThrows(IllegalArgumentException.class,()->Network.validateHopperRate(65));
        var yaml=new org.bukkit.configuration.file.YamlConfiguration();yaml.loadFromString(c.snapshot());yaml.set("networks."+n.id+".hopper-rate",null);
        StateFile.write(path,yaml.saveToString());Catalog legacy=new Catalog();legacy.load(path);assertEquals(1,legacy.groups.get(n.id).hopperRate);
        yaml.set("networks."+n.id+".hopper-rate",999);StateFile.write(path,yaml.saveToString());assertThrows(IllegalArgumentException.class,()->new Catalog().load(path));
    }
    @Test void ownerMaySetRateWhileOtherPlayerAndConfigLimitCannot()throws Exception{
        var server=MockBukkit.getMock();ChestFlow plugin=MockBukkit.load(ChestFlow.class);server.addSimpleWorld("test");
        var owner=server.addPlayer("Owner");var other=server.addPlayer("Other");owner.setOp(false);other.setOp(false);
        var field=ChestFlow.class.getDeclaredField("catalog");field.setAccessible(true);Catalog c=(Catalog)field.get(plugin);
        Network n=new Network(UUID.randomUUID(),owner.getUniqueId(),Network.Kind.CHEST,"Fast Ore");c.add(n);
        server.dispatchCommand(other,"chestlink hopper-rate 8 Owner:Fast Ore");assertEquals(1,n.hopperRate);
        server.dispatchCommand(owner,"chestlink hopper-rate 8 Fast Ore");assertEquals(8,n.hopperRate);
        plugin.getConfig().set("limits.hopper-rate",16);server.dispatchCommand(owner,"chestlink hopper-rate 32 Fast Ore");assertEquals(8,n.hopperRate);
        server.dispatchCommand(owner,"chestlink hopper-rate 1 Fast Ore");assertEquals(1,n.hopperRate);
    }
}
