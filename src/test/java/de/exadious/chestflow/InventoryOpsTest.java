package de.exadious.chestflow;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.*;
import static org.junit.jupiter.api.Assertions.*;

class InventoryOpsTest {
    @BeforeEach void setup(){MockBukkit.mock();}
    @AfterEach void teardown(){MockBukkit.unmock();}
    @Test void fullDestinationDoesNotConsumeSource(){
        Inventory a=Bukkit.createInventory(null,9),b=Bukkit.createInventory(null,9);
        a.setItem(0,new ItemStack(Material.STONE,20));
        for(int i=0;i<b.getSize();i++)b.setItem(i,new ItemStack(Material.DIRT,64));
        assertEquals(0,InventoryOps.transfer(a,b,8,x->true,null));
        assertEquals(20,a.getItem(0).getAmount());
        assertEquals(Material.DIRT,b.getItem(0).getType());
    }
    @Test void partialDestinationOnlyConsumesAcceptedItems(){
        Inventory a=Bukkit.createInventory(null,9),b=Bukkit.createInventory(null,9);
        a.setItem(0,new ItemStack(Material.STONE,20));
        for(int i=0;i<b.getSize();i++)b.setItem(i,new ItemStack(Material.DIRT,64));
        b.setItem(0,new ItemStack(Material.STONE,62));
        assertEquals(2,InventoryOps.transfer(a,b,8,x->true,null));
        assertEquals(18,a.getItem(0).getAmount());assertEquals(64,b.getItem(0).getAmount());
    }
    @Test void rejectedSlotDoesNotStallLaterAcceptedSlot(){
        Inventory a=Bukkit.createInventory(null,9),b=Bukkit.createInventory(null,9);
        a.setItem(0,new ItemStack(Material.DIRT,64));a.setItem(1,new ItemStack(Material.STONE,5));
        assertEquals(3,InventoryOps.transfer(a,b,3,x->x.getType()==Material.STONE,null));
        assertEquals(64,a.getItem(0).getAmount());assertEquals(2,a.getItem(1).getAmount());assertEquals(3,b.getItem(0).getAmount());
    }
    @Test void cannotMoveWithinSameVirtualInventory(){
        Inventory a=Bukkit.createInventory(null,9);a.setItem(0,new ItemStack(Material.STONE,20));
        assertEquals(0,InventoryOps.transfer(a,a,8,x->true,null));assertEquals(20,a.getItem(0).getAmount());
    }
    @Test void respectsItemSpecificStackLimit(){
        Inventory a=Bukkit.createInventory(null,9),b=Bukkit.createInventory(null,9);
        a.setItem(0,new ItemStack(Material.BUCKET,15));b.setItem(0,new ItemStack(Material.BUCKET,15));
        assertEquals(4,InventoryOps.transfer(a,b,4,x->true,null));
        assertEquals(11,a.getItem(0).getAmount());assertEquals(16,b.getItem(0).getAmount());assertEquals(3,b.getItem(1).getAmount());
    }
    @Test void filterDenyOverridesAllow(){
        var x=new ItemStack(Material.STONE);
        var rules=java.util.List.of(new Filters.Rule(x,false,false),new Filters.Rule(x,true,false));
        assertFalse(Filters.accepts(rules,x));
        assertFalse(Filters.accepts(rules,new ItemStack(Material.DIRT)));
    }
}
