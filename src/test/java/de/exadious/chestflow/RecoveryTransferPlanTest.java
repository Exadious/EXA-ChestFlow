package de.exadious.chestflow;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import static org.junit.jupiter.api.Assertions.*;

class RecoveryTransferPlanTest {
    @BeforeEach void setup(){MockBukkit.mock();}
    @AfterEach void teardown(){MockBukkit.unmock();}
    @Test void explicitDepositEvidenceDetachedAndExact(){
        ItemStack[] player=new ItemStack[36],storage=new ItemStack[54];
        player[0]=new ItemStack(Material.DIAMOND,17);storage[6]=new ItemStack(Material.IRON_INGOT,4);
        var p=RecoveryTransferPlan.plan(RecoveryTransferPlan.Direction.DEPOSIT,0,53,player,storage);
        assertTrue(p.stillBefore(player,storage));assertNull(p.playerAfter()[0]);
        assertEquals(17,p.storageAfter()[53].getAmount());assertEquals(4,p.storageAfter()[6].getAmount());
        p.storageAfter()[53].setAmount(1);assertEquals(17,p.storageAfter()[53].getAmount());
        player[0].setAmount(15);assertFalse(p.stillBefore(player,storage));
    }
    @Test void reverseAndIntermediateExactlyOnlyDeclaredSlots(){
        ItemStack[] player=new ItemStack[36],storage=new ItemStack[54];storage[3]=new ItemStack(Material.DIAMOND,16);
        var p=RecoveryTransferPlan.plan(RecoveryTransferPlan.Direction.WITHDRAW,35,3,player,storage);
        assertTrue(p.storageAfterPlayerBefore(player,p.storageAfter()));
        assertFalse(p.exactAfter(player,storage));
        assertTrue(p.exactAfter(p.playerAfter(),p.storageAfter()));
        assertNull(p.storageAfter()[3]);assertEquals(16,p.playerAfter()[35].getAmount());
        var back=RecoveryTransferPlan.plan(RecoveryTransferPlan.Direction.DEPOSIT,35,3,p.playerAfter(),p.storageAfter());
        assertTrue(back.exactAfter(player,storage));
    }
    @Test void invalidSlotShapeEmptySourceAndOccupiedTargetRefused(){
        ItemStack[] p=new ItemStack[36],s=new ItemStack[54];
        assertThrows(IllegalArgumentException.class,()->RecoveryTransferPlan.plan(RecoveryTransferPlan.Direction.DEPOSIT,0,0,p,s));
        p[0]=new ItemStack(Material.DIAMOND,16);s[0]=new ItemStack(Material.DIAMOND,1);
        assertThrows(IllegalArgumentException.class,()->RecoveryTransferPlan.plan(RecoveryTransferPlan.Direction.DEPOSIT,0,0,p,s));
        assertThrows(IllegalArgumentException.class,()->RecoveryTransferPlan.plan(RecoveryTransferPlan.Direction.DEPOSIT,-1,1,p,s));
        assertThrows(IllegalArgumentException.class,()->RecoveryTransferPlan.plan(RecoveryTransferPlan.Direction.DEPOSIT,0,54,p,s));
        assertThrows(IllegalArgumentException.class,()->RecoveryTransferPlan.plan(RecoveryTransferPlan.Direction.DEPOSIT,0,1,new ItemStack[35],s));
    }
}
