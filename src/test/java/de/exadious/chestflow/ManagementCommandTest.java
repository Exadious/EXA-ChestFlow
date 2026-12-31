package de.exadious.chestflow;

import java.lang.reflect.Field;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import static org.junit.jupiter.api.Assertions.*;

class ManagementCommandTest {
    @BeforeEach void setup(){MockBukkit.mock();}
    @AfterEach void teardown(){MockBukkit.unmock();}
    @Test void actualCommandDispatchSupportsMultiwordNames() throws Exception{
        var server=MockBukkit.getMock();
        ChestFlow plugin=MockBukkit.load(ChestFlow.class);
        assertTrue(plugin.isEnabled());
        server.addSimpleWorld("test");
        var owner=server.addPlayer("Owner");
        var member=server.addPlayer("Member");
        owner.setOp(false);member.setOp(false);
        Field f=ChestFlow.class.getDeclaredField("catalog");f.setAccessible(true);Catalog c=(Catalog)f.get(plugin);
        Network shortName=new Network(UUID.randomUUID(),owner.getUniqueId(),Network.Kind.CHEST,"Building");
        Network longName=new Network(UUID.randomUUID(),owner.getUniqueId(),Network.Kind.CHEST,"Building Mats 1");
        Network craft=new Network(UUID.randomUUID(),owner.getUniqueId(),Network.Kind.CRAFT,"Iron Blocks");
        c.add(shortName);c.add(longName);c.add(craft);
        assertTrue(server.dispatchCommand(owner,"chestlink open Building Mats 1"));
        assertSame(longName.inventory.getHolder(),owner.getOpenInventory().getTopInventory().getHolder());owner.closeInventory();
        assertTrue(server.dispatchCommand(owner,"chestlink rename Building Mats 1 New Group"));
        assertEquals("Building",shortName.name);assertEquals("Building Mats 1",longName.name);
        assertTrue(server.dispatchCommand(owner,"chestlink rename Building Mats 1 -> New Group"));
        assertEquals("New Group",longName.name);
        assertTrue(server.dispatchCommand(owner,"chestlink open New Group"));
        assertSame(longName.inventory.getHolder(),owner.getOpenInventory().getTopInventory().getHolder());owner.closeInventory();
        assertTrue(server.dispatchCommand(owner,"chestlink public New Group true"));assertTrue(longName.publiclyAccessible);
        assertTrue(server.dispatchCommand(owner,"chestlink sort New Group name"));assertEquals(Network.Sort.NAME,longName.sort);
        assertTrue(server.dispatchCommand(owner,"chestlink members add New Group Member"));assertTrue(longName.members.contains(member.getUniqueId()));
        assertTrue(server.dispatchCommand(owner,"chestlink members remove New Group Member"));assertFalse(longName.members.contains(member.getUniqueId()));
        assertTrue(server.dispatchCommand(owner,"autocraft batch 64 Iron Blocks"));assertEquals(64,craft.minimumCraftOutput);
        assertTrue(server.dispatchCommand(member,"autocraft batch 1 Owner:Iron Blocks"));assertEquals(64,craft.minimumCraftOutput);
        assertTrue(server.dispatchCommand(owner,"autocraft remainders output Iron Blocks"));assertTrue(craft.remaindersToOutput);
        assertTrue(server.dispatchCommand(member,"autocraft remainders input Owner:Iron Blocks"));assertTrue(craft.remaindersToOutput);
        assertTrue(server.dispatchCommand(owner,"autocraft remainders invalid Iron Blocks"));assertTrue(craft.remaindersToOutput);
        assertTrue(server.dispatchCommand(owner,"autocraft remainders input Iron Blocks"));assertFalse(craft.remaindersToOutput);

        assertTrue(server.dispatchCommand(owner,"chestlink remove New Group"));assertFalse(c.groups.containsKey(longName.id));assertTrue(c.groups.containsKey(shortName.id));
        var folder=plugin.getDataFolder().toPath();server.getPluginManager().disablePlugin(plugin);
        assertTrue(java.nio.file.Files.isRegularFile(folder.resolve("state.yml")));
        assertFalse(java.nio.file.Files.exists(folder.resolve("state.running")));
    }
}
