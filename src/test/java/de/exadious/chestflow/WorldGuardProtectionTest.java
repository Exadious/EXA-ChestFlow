package de.exadious.chestflow;

import org.bukkit.Material;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import static org.junit.jupiter.api.Assertions.*;

class WorldGuardProtectionTest {
    @BeforeEach void setup(){MockBukkit.mock();}
    @AfterEach void teardown(){MockBukkit.unmock();}

    @Test void worldGuardAbsentLeavesNormalRegistrationAvailable(){
        var server=MockBukkit.getMock();
        var plugin=MockBukkit.load(ChestFlow.class);
        var world=server.addSimpleWorld("test");
        var player=server.addPlayer("Owner");
        var block=world.getBlockAt(0,64,0);block.setType(Material.CHEST);
        assertTrue(new WorldGuardProtection(plugin).canModify(player,block));
    }

    @Test void installedButIncompatibleWorldGuardFailsClosedEvenForOperator(){
        var server=MockBukkit.getMock();
        var guard=MockBukkit.createMockPlugin("WorldGuard");
        var plugin=MockBukkit.load(ChestFlow.class);
        var world=server.addSimpleWorld("test");
        var player=server.addPlayer("Owner");player.setOp(true);
        var block=world.getBlockAt(0,64,0);block.setType(Material.CHEST);
        var protection=new WorldGuardProtection(plugin);
        assertFalse(protection.canModify(player,block));
        server.getPluginManager().disablePlugin(guard);
        assertFalse(protection.canModify(player,block));
    }
}
