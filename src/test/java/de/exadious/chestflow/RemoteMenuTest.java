package de.exadious.chestflow;

import java.lang.reflect.Field;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.*;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import static org.junit.jupiter.api.Assertions.*;

class RemoteMenuTest {
    @BeforeEach void setup(){MockBukkit.mock();}
    @AfterEach void teardown(){MockBukkit.unmock();}
    private ChestFlow.Editor editor(Player player){
        return assertInstanceOf(ChestFlow.Editor.class,player.getOpenInventory().getTopInventory().getHolder());
    }
    private void click(ChestFlow plugin,Player p,int slot){
        var e=new InventoryClickEvent(p.getOpenInventory(),InventoryType.SlotType.CONTAINER,slot,ClickType.LEFT,InventoryAction.PICKUP_ALL);
        plugin.inventoryClick(e);assertTrue(e.isCancelled());MockBukkit.getMock().getScheduler().performTicks(2);
    }
    @Test void browseDoesNotBypassRemotePermission()throws Exception{
        var server=MockBukkit.getMock();var plugin=MockBukkit.load(ChestFlow.class);server.addSimpleWorld("remote");
        var owner=server.addPlayer("Owner");owner.setOp(false);
        var f=ChestFlow.class.getDeclaredField("catalog");f.setAccessible(true);Catalog c=(Catalog)f.get(plugin);
        Network n=new Network(UUID.randomUUID(),owner.getUniqueId(),Network.Kind.CHEST,"Storage");c.add(n);
        owner.addAttachment(plugin,"chestflow.chestlink.remote",false);
        server.dispatchCommand(owner,"cl menu");assertEquals(ChestFlow.MenuType.HUB,editor(owner).type);
        click(plugin,owner,0);
        assertEquals(ChestFlow.MenuType.HUB,editor(owner).type,"Browsing must not open remote storage without remote permission");
        owner.addAttachment(plugin,"chestflow.chestlink.remote",true);
        click(plugin,owner,0);
        assertSame(n.inventory.getHolder(),owner.getOpenInventory().getTopInventory().getHolder());
        owner.addAttachment(plugin,"chestflow.chestlink.remote",false);
        var invalid=new InventoryClickEvent(owner.getOpenInventory(),InventoryType.SlotType.CONTAINER,0,ClickType.LEFT,InventoryAction.PICKUP_ALL);
        plugin.inventoryClick(invalid);assertTrue(invalid.isCancelled(),"A revoked remote view cannot extract even before scheduled close");
        server.getScheduler().performTicks(2);
        var top=owner.getOpenInventory().getTopInventory();
        assertTrue(top==null||top.getHolder()!=n.inventory.getHolder());
        owner.addAttachment(plugin,"chestflow.chestlink.remote",true);
        server.dispatchCommand(owner,"cl menu");
        var queued=new InventoryClickEvent(owner.getOpenInventory(),InventoryType.SlotType.CONTAINER,0,ClickType.LEFT,InventoryAction.PICKUP_ALL);
        plugin.inventoryClick(queued);assertTrue(queued.isCancelled());owner.closeInventory();
        server.getScheduler().performTicks(2);
        top=owner.getOpenInventory().getTopInventory();assertTrue(top==null||top.getHolder()!=n.inventory.getHolder(),"Closed browse cannot reopen storage through deferred click");

    }
}
