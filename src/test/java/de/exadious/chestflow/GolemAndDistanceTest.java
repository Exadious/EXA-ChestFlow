package de.exadious.chestflow;

import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import static org.junit.jupiter.api.Assertions.*;

class GolemAndDistanceTest {
    @BeforeEach void setup(){MockBukkit.mock();}
    @AfterEach void teardown(){MockBukkit.unmock();}

    @Test void allCopperChestVariantsAreRecognized(){
        for(Material material:Material.values()){
            if(material.name().endsWith("COPPER_CHEST"))assertTrue(GolemTransfers.copperChest(material),material.name());
        }
        assertFalse(GolemTransfers.copperChest(Material.CHEST));
        assertFalse(GolemTransfers.copperChest(Material.COPPER_BLOCK));
    }
    @Test void golemSortingRequiresEmptyOrMatchingAndFullCapacity(){
        Inventory inventory=Bukkit.createInventory(null,9);
        ItemStack held=new ItemStack(Material.EMERALD,16);
        assertTrue(GolemTransfers.canDeposit(inventory,held));
        inventory.setItem(0,new ItemStack(Material.STONE,1));
        assertFalse(GolemTransfers.canDeposit(inventory,held));
        inventory.setItem(0,new ItemStack(Material.EMERALD,1));
        assertTrue(GolemTransfers.canDeposit(inventory,held));
        for(int i=1;i<9;i++)inventory.setItem(i,new ItemStack(Material.STONE,64));
        inventory.setItem(0,new ItemStack(Material.EMERALD,60));
        assertFalse(GolemTransfers.canDeposit(inventory,held));
        assertEquals(60,inventory.getItem(0).getAmount());
        assertEquals(16,held.getAmount());
    }
    @Test void limitChecksEveryNodeAndDoesNotRequireLoadedWorld(){
        Network n=new Network(UUID.randomUUID(),UUID.randomUUID(),Network.Kind.CHEST,"Distance");
        UUID world=UUID.randomUUID(),other=UUID.randomUUID();
        n.nodes.add(new Network.Node(world,0,64,0));
        n.nodes.add(new Network.Node(world,5,64,0));
        assertTrue(n.withinLinkDistance(new Network.Node(world,3,68,0),5));
        assertFalse(n.withinLinkDistance(new Network.Node(world,10,64,0),5));
        assertFalse(n.withinLinkDistance(new Network.Node(other,0,64,0),100));
        assertTrue(n.withinLinkDistance(new Network.Node(other,0,64,0),-1));
        assertFalse(n.withinLinkDistance(new Network.Node(world,Integer.MAX_VALUE,64,Integer.MIN_VALUE),100));
    }
}
