package de.exadious.chestflow;

import java.lang.reflect.Field;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.*;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import static org.junit.jupiter.api.Assertions.*;

class OwnerManagementTest {
    @BeforeEach void setup(){MockBukkit.mock();}
    @AfterEach void teardown(){MockBukkit.unmock();}
    private ChestFlow.Editor editor(Player player){
        return assertInstanceOf(ChestFlow.Editor.class,player.getOpenInventory().getTopInventory().getHolder());
    }
    private boolean hasEditor(Player player){
        var top=player.getOpenInventory().getTopInventory();
        return top!=null&&top.getHolder() instanceof ChestFlow.Editor;
    }
    private void click(ChestFlow plugin,Player player,int slot,ClickType type){
        var e=new InventoryClickEvent(player.getOpenInventory(),InventoryType.SlotType.CONTAINER,slot,type,InventoryAction.PICKUP_ALL);
        plugin.inventoryClick(e);
        assertTrue(e.isCancelled());
        MockBukkit.getMock().getScheduler().performTicks(2);
    }
    @Test void ownerMenuPagesAndRevokesOfflineGrantsWithoutBlindToggles()throws Exception{
        var server=MockBukkit.getMock();var plugin=MockBukkit.load(ChestFlow.class);server.addSimpleWorld("owner-menu");
        var owner=server.addPlayer("Owner");var other=server.addPlayer("Other");owner.setOp(false);other.setOp(false);
        Field f=ChestFlow.class.getDeclaredField("catalog");f.setAccessible(true);Catalog c=(Catalog)f.get(plugin);
        Network n=new Network(UUID.randomUUID(),owner.getUniqueId(),Network.Kind.CHEST,"My Storage");c.add(n);
        for(int i=1;i<=46;i++)n.members.add(new UUID(0,i));
        assertTrue(server.dispatchCommand(owner,"cl manage My Storage"));
        assertEquals(ChestFlow.MenuType.MANAGE,editor(owner).type);
        click(plugin,owner,10,ClickType.LEFT);
        assertEquals(45,editor(owner).entries.size());assertEquals(0,editor(owner).page);
        assertFalse(editor(owner).entries.containsValue(owner.getUniqueId()));
        click(plugin,owner,53,ClickType.LEFT);
        var second=editor(owner);assertEquals(1,second.page);assertEquals(2,second.entries.size());
        UUID offline=second.entries.get(0);assertTrue(n.members.contains(offline));
        click(plugin,owner,0,ClickType.SHIFT_LEFT);assertTrue(n.members.contains(offline));
        click(plugin,owner,0,ClickType.LEFT);assertFalse(n.members.contains(offline));
        var refreshed=editor(owner);int otherSlot=refreshed.entries.entrySet().stream().filter(e->e.getValue().equals(other.getUniqueId())).findFirst().orElseThrow().getKey();
        // Another command has granted the access since this icon was rendered.
        assertTrue(server.dispatchCommand(owner,"cl members add My Storage Other"));
        click(plugin,owner,otherSlot,ClickType.LEFT);assertTrue(n.members.contains(other.getUniqueId()));
        assertTrue(server.dispatchCommand(other,"cl manage Owner:My Storage"));
        assertFalse(hasEditor(other));
        assertTrue(server.dispatchCommand(owner,"cl manage My Storage"));
        editor(owner);var e=new InventoryClickEvent(owner.getOpenInventory(),InventoryType.SlotType.CONTAINER,12,ClickType.LEFT,InventoryAction.PICKUP_ALL);
        plugin.inventoryClick(e);assertTrue(e.isCancelled());owner.closeInventory();
        server.getScheduler().performTicks(2);assertFalse(n.publiclyAccessible);
        assertFalse(hasEditor(owner));
        assertTrue(server.dispatchCommand(owner,"cl manage My Storage"));
        owner.addAttachment(plugin,"chestflow.chestlink.members",false);
        click(plugin,owner,12,ClickType.LEFT);
        assertFalse(n.publiclyAccessible);
        assertFalse(hasEditor(owner));

    }
}
