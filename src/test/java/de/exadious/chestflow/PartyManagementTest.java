package de.exadious.chestflow;

import java.lang.reflect.Field;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.*;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import static org.junit.jupiter.api.Assertions.*;

class PartyManagementTest {
    @BeforeEach void setup(){MockBukkit.mock();}
    @AfterEach void teardown(){MockBukkit.unmock();}
    private ChestFlow.Editor editor(Player player){
        return assertInstanceOf(ChestFlow.Editor.class,player.getOpenInventory().getTopInventory().getHolder());
    }
    private int slot(Player player,UUID id){
        return editor(player).entries.entrySet().stream().filter(e->e.getValue().equals(id)).findFirst().orElseThrow().getKey();
    }
    private void click(ChestFlow plugin,Player player,int slot,ClickType type){
        var e=new InventoryClickEvent(player.getOpenInventory(),InventoryType.SlotType.CONTAINER,slot,type,InventoryAction.PICKUP_ALL);
        plugin.inventoryClick(e);assertTrue(e.isCancelled());MockBukkit.getMock().getScheduler().performTicks(2);
    }
    private void click(ChestFlow plugin,Player player,int slot){click(plugin,player,slot,ClickType.LEFT);}
    @Test void ownerPartyPagingAndDeferredPermissionsAreGuarded()throws Exception{
        var server=MockBukkit.getMock();var plugin=MockBukkit.load(ChestFlow.class);server.addSimpleWorld("party-menu");
        var owner=server.addPlayer("Owner");var other=server.addPlayer("Other");var stranger=server.addPlayer("Stranger");
        owner.setOp(false);other.setOp(false);stranger.setOp(false);
        var f=ChestFlow.class.getDeclaredField("catalog");f.setAccessible(true);Catalog c=(Catalog)f.get(plugin);
        Party party=new Party(UUID.randomUUID(),owner.getUniqueId(),"00 Target");c.parties.put(party.id,party);
        for(int i=1;i<=46;i++){Party extra=new Party(UUID.randomUUID(),owner.getUniqueId(),String.format("%02d Extra",i));c.parties.put(extra.id,extra);}
        Network a=new Network(UUID.randomUUID(),owner.getUniqueId(),Network.Kind.CHEST,"Storage");
        Network craft=new Network(UUID.randomUUID(),owner.getUniqueId(),Network.Kind.CRAFT,"Crafting");
        Network foreign=new Network(UUID.randomUUID(),stranger.getUniqueId(),Network.Kind.CHEST,"Foreign");
        c.add(a);c.add(craft);c.add(foreign);
        server.dispatchCommand(owner,"chestflow party menu");
        assertEquals(45,editor(owner).entries.size());click(plugin,owner,53);assertEquals(2,editor(owner).entries.size());
        click(plugin,owner,45);click(plugin,owner,slot(owner,party.id));assertEquals(ChestFlow.MenuType.PARTY_DETAIL,editor(owner).type);
        click(plugin,owner,10);click(plugin,owner,slot(owner,other.getUniqueId()));assertTrue(party.invites.contains(other.getUniqueId()));
        server.dispatchCommand(other,"chestflow party menu");
        int invite=slot(other,party.id);click(plugin,other,invite,ClickType.SHIFT_LEFT);assertFalse(party.members.contains(other.getUniqueId()));
        var permission=other.addAttachment(plugin,"chestflow.party",false);
        click(plugin,other,invite);assertFalse(party.members.contains(other.getUniqueId()));assertTrue(party.invites.contains(other.getUniqueId()));
        other.removeAttachment(permission);server.dispatchCommand(other,"chestflow party menu");
        click(plugin,other,slot(other,party.id));assertTrue(party.members.contains(other.getUniqueId()));
        // The outdated cancel-invitation icon must refresh, not kick the member.
        click(plugin,owner,slot(owner,other.getUniqueId()));assertTrue(party.members.contains(other.getUniqueId()));
        click(plugin,owner,49);click(plugin,owner,12);assertEquals(Party.Scope.SELECTED,party.scope);
        click(plugin,owner,16);assertEquals(2,editor(owner).entries.size());assertFalse(editor(owner).entries.containsValue(foreign.id));
        click(plugin,owner,slot(owner,craft.id));assertTrue(c.partyAccess(craft,other.getUniqueId()));assertFalse(c.partyAccess(a,other.getUniqueId()));
        // Changing permission between render and click must not grant the chest.
        owner.addAttachment(plugin,"chestflow.chestlink.members",false);
        click(plugin,owner,slot(owner,a.id));assertFalse(c.partyAccess(a,other.getUniqueId()));
        server.dispatchCommand(other,"chestflow party menu");click(plugin,other,slot(other,party.id));
        assertEquals(ChestFlow.PartyRole.MEMBER,editor(other).partyRole);assertNull(editor(other).inv.getItem(10));
        click(plugin,other,22);assertFalse(party.members.contains(other.getUniqueId()));assertFalse(c.partyAccess(craft,other.getUniqueId()));
    }
}
