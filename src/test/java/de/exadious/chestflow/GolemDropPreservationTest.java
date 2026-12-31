package de.exadious.chestflow;

import java.lang.reflect.Proxy;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.EntityEquipment;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import static org.junit.jupiter.api.Assertions.*;

class GolemDropPreservationTest {
    private static final class Equipment {
        ItemStack held=new ItemStack(Material.AIR);
        float chance=.085f;
        boolean rejectNextHandWrite;
        EntityEquipment api=(EntityEquipment)Proxy.newProxyInstance(EntityEquipment.class.getClassLoader(),new Class<?>[]{EntityEquipment.class},(p,m,a)->switch(m.getName()){
            case "getItemInMainHand" -> held.clone();
            case "getItemInMainHandDropChance" -> chance;
            case "setItemInMainHandDropChance" -> {chance=(Float)a[0];yield null;}
            case "setItemInMainHand" -> {
                if(rejectNextHandWrite){rejectNextHandWrite=false;throw new IllegalStateException("Injected equipment write failure");}
                held=((ItemStack)a[0]).clone();yield null;
            }
            default -> throw new UnsupportedOperationException(m.getName());
        });
    }
    @BeforeEach void setup(){MockBukkit.mock();}
    @AfterEach void teardown(){MockBukkit.unmock();}
    @Test void nativePreservedHandOnVirtualPickupAndDelivery(){
        Inventory source=Bukkit.createInventory(null,9),destination=Bukkit.createInventory(null,9);
        source.setItem(0,new ItemStack(Material.EMERALD,20));Equipment e=new Equipment();
        assertTrue(GolemTransfers.transfer(source,e.api,true));
        assertEquals(4,source.getItem(0).getAmount());assertEquals(new ItemStack(Material.EMERALD,16),e.held);assertTrue(e.chance>1);
        assertTrue(GolemTransfers.transfer(destination,e.api,false));
        assertEquals(new ItemStack(Material.EMERALD,16),destination.getItem(0));assertTrue(InventoryOps.empty(e.held));
    }
    @Test void failedPickupRestoresInventoryHandAndPreviousDropChance(){
        Inventory source=Bukkit.createInventory(null,9);source.setItem(0,new ItemStack(Material.DIAMOND,16));
        Equipment e=new Equipment();e.rejectNextHandWrite=true;
        assertThrows(IllegalStateException.class,()->GolemTransfers.transfer(source,e.api,true));
        assertEquals(new ItemStack(Material.DIAMOND,16),source.getItem(0));assertTrue(InventoryOps.empty(e.held));assertEquals(.085f,e.chance);
    }
    @Test void legacyCarrierRepairAndAlreadyPreservedChance(){
        Equipment e=new Equipment();e.chance=0f;GolemTransfers.preserveCarriedItem(e.api);assertEquals(2f,e.chance);
        e.chance=2.5f;GolemTransfers.preserveCarriedItem(e.api);assertEquals(2.5f,e.chance);
    }
}
