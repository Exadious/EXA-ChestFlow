package de.exadious.chestflow;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import static org.junit.jupiter.api.Assertions.*;

class CartTransfersTest {
    @BeforeEach void setup(){MockBukkit.mock();}
    @AfterEach void teardown(){MockBukkit.unmock();}
    @Test void onlyExplicitModesAreRecognized(){
        assertEquals(CartTransfers.Mode.LOAD,CartTransfers.Mode.parse("load"));
        assertEquals(CartTransfers.Mode.UNLOAD,CartTransfers.Mode.parse("unload"));
        assertEquals(CartTransfers.Mode.OFF,CartTransfers.Mode.parse("unknown"));
        assertEquals(CartTransfers.Mode.OFF,CartTransfers.Mode.parse(null));
    }
    @Test void selectsLaterItemThatFitsWithoutRemovingAnything(){
        Inventory source=Bukkit.createInventory(null,9),destination=Bukkit.createInventory(null,9);
        source.setItem(0,new ItemStack(Material.DIRT,5));source.setItem(1,new ItemStack(Material.STONE,3));
        for(int i=0;i<9;i++)destination.setItem(i,new ItemStack(Material.STONE,64));
        destination.setItem(8,new ItemStack(Material.STONE,63));
        ItemStack candidate=CartTransfers.candidate(source,destination);
        assertNotNull(candidate);assertEquals(Material.STONE,candidate.getType());assertEquals(1,candidate.getAmount());
        assertEquals(5,source.getItem(0).getAmount());assertEquals(3,source.getItem(1).getAmount());
        assertEquals(63,destination.getItem(8).getAmount());
        assertEquals(1,InventoryOps.transfer(source,destination,1,x->true,candidate));
        assertEquals(2,source.getItem(1).getAmount());assertEquals(64,destination.getItem(8).getAmount());
        assertNull(CartTransfers.candidate(source,destination));
    }
    @Test void refusesIdentityAndEmptySource(){
        Inventory source=Bukkit.createInventory(null,9),destination=Bukkit.createInventory(null,9);
        assertNull(CartTransfers.candidate(source,destination));
        source.setItem(0,new ItemStack(Material.STONE,2));
        assertNull(CartTransfers.candidate(source,source));
    }
}
