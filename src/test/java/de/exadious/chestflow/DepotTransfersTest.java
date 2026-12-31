package de.exadious.chestflow;

import java.util.List;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import net.kyori.adventure.text.Component;
import static org.junit.jupiter.api.Assertions.*;

class DepotTransfersTest {
    @BeforeEach void setup(){MockBukkit.mock();}
    @AfterEach void teardown(){MockBukkit.unmock();}
    @Test void strictBindingAndEdge(){
        var rail=new Network.Node(UUID.randomUUID(),10,11,12);
        var binding=new DepotTransfers.Binding(DepotTransfers.Mode.DISPENSE,rail);
        assertEquals(binding,DepotTransfers.Binding.decode(binding.encode()));
        assertNull(DepotTransfers.Binding.decode("off;"+rail.encode()));
        assertNull(DepotTransfers.Binding.decode("dispense;broken"));
        var low=new DepotTransfers.Edge(binding,false);var high=new DepotTransfers.Edge(binding,true);
        assertTrue(low.rising(binding,true));assertFalse(low.rising(binding,false));assertFalse(high.rising(binding,true));
        assertFalse(low.rising(new DepotTransfers.Binding(DepotTransfers.Mode.DISPENSE,new Network.Node(rail.world(),11,11,12)),true));
    }
    @Test void collectionPlansOnlyOneSlotOnLaterPage(){
        Inventory first=Bukkit.createInventory(null,9),second=Bukkit.createInventory(null,9);
        for(int i=0;i<9;i++){first.setItem(i,new ItemStack(Material.DIRT,64));second.setItem(i,new ItemStack(Material.DIRT,64));}
        assertNull(DepotTransfers.plan(List.of(first,second),true));second.setItem(8,null);
        var plan=DepotTransfers.plan(List.of(first,second),true);assertNotNull(plan);assertEquals(second,plan.inventory());assertEquals(8,plan.index());assertTrue(plan.unchanged());
        plan.apply();assertEquals(new ItemStack(Material.MINECART),second.getItem(8));assertTrue(plan.applied());plan.undo();assertTrue(InventoryOps.empty(second.getItem(8)));
    }
    @Test void dispensingSkipsCustomItemAndRefusesChangedSlot(){
        Inventory page=Bukkit.createInventory(null,9);
        var custom=new ItemStack(Material.MINECART);var meta=custom.getItemMeta();meta.displayName(Component.text("My cart"));custom.setItemMeta(meta);
        page.setItem(0,custom);assertNull(DepotTransfers.plan(List.of(page),false));
        page.setItem(1,new ItemStack(Material.MINECART));var plan=DepotTransfers.plan(List.of(page),false);assertNotNull(plan);assertEquals(1,plan.index());
        page.setItem(1,new ItemStack(Material.DIRT));assertFalse(plan.unchanged());assertEquals(custom,page.getItem(0));
    }
}
