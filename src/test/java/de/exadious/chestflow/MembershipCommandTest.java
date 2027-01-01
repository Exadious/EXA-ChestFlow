package de.exadious.chestflow;

import java.util.*;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.*;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import static org.junit.jupiter.api.Assertions.*;

class MembershipCommandTest {
    @BeforeEach void setup(){MockBukkit.mock();}
    @AfterEach void teardown(){MockBukkit.unmock();}
    private Catalog catalog(ChestFlow plugin)throws Exception{var f=ChestFlow.class.getDeclaredField("catalog");f.setAccessible(true);return (Catalog)f.get(plugin);}
    private Network network(Catalog c,Player p,Network.Kind k,String name){var n=new Network(UUID.randomUUID(),p.getUniqueId(),k,name);c.add(n);return n;}
    private int slot(Player p,UUID id){var ed=assertInstanceOf(ChestFlow.Editor.class,p.getOpenInventory().getTopInventory().getHolder());return ed.entries.entrySet().stream().filter(e->e.getValue().equals(id)).findFirst().orElseThrow().getKey();}
    private void click(ChestFlow plugin,Player p,int slot){var e=new InventoryClickEvent(p.getOpenInventory(),InventoryType.SlotType.CONTAINER,slot,ClickType.LEFT,InventoryAction.PICKUP_ALL);plugin.inventoryClick(e);assertTrue(e.isCancelled());MockBukkit.getMock().getScheduler().performTicks(2);}
    @Test void allOwnedScopeAndMultiwordBatchAreNotOwnerWideTrust()throws Exception{
        var server=MockBukkit.getMock();var plugin=MockBukkit.load(ChestFlow.class);server.addSimpleWorld("membership-batch");
        var owner=server.addPlayer("Owner");var a=server.addPlayer("First");var b=server.addPlayer("Second");owner.setOp(false);a.setOp(false);b.setOp(false);
        var c=catalog(plugin);var one=network(c,owner,Network.Kind.CHEST,"Bulk Vault");var two=network(c,owner,Network.Kind.CHEST,"Other");var craft=network(c,owner,Network.Kind.CRAFT,"Craft");var foreign=network(c,b,Network.Kind.CHEST,"Foreign");
        server.dispatchCommand(owner,"cl members add-many Bulk Vault -> First Second");assertEquals(Set.of(a.getUniqueId(),b.getUniqueId()),one.members);assertTrue(two.members.isEmpty());
        server.dispatchCommand(owner,"cl members remove-many Bulk Vault -> First "+UUID.randomUUID());assertEquals(Set.of(a.getUniqueId(),b.getUniqueId()),one.members);
        // A canonical admin bypass can manage an explicitly named foreign group,
        // but the new owner-wide command must never silently affect foreign groups.
        var admin=owner.addAttachment(plugin,"chestflow.admin.bypass",true);assertTrue(owner.hasPermission("chestflow.admin.bypass"));
        server.dispatchCommand(owner,"cl member add-to-all First");assertEquals(Set.of(a.getUniqueId()),two.members);assertTrue(craft.members.isEmpty());assertTrue(foreign.members.isEmpty());
        owner.removeAttachment(admin);
        var future=network(c,owner,Network.Kind.CHEST,"Future");assertTrue(future.members.isEmpty());assertTrue(c.trust.getOrDefault(owner.getUniqueId(),Set.of()).isEmpty());
        server.dispatchCommand(owner,"ac member add-to-all First");assertEquals(Set.of(a.getUniqueId()),craft.members);
        foreign.members.add(a.getUniqueId());admin=owner.addAttachment(plugin,"chestflow.admin.bypass",true);assertTrue(owner.hasPermission("chestflow.admin.bypass"));
        server.dispatchCommand(owner,"cl member remove-from-all First");assertEquals(Set.of(b.getUniqueId()),one.members);assertTrue(two.members.isEmpty());assertEquals(Set.of(a.getUniqueId()),craft.members);assertEquals(Set.of(a.getUniqueId()),foreign.members);
        owner.removeAttachment(admin);
        server.dispatchCommand(owner,"chestflow trust add-many First Second");assertEquals(Set.of(a.getUniqueId(),b.getUniqueId()),c.trust.get(owner.getUniqueId()));
        server.dispatchCommand(owner,"chestflow trust remove-many First Second");assertTrue(c.trust.getOrDefault(owner.getUniqueId(),Set.of()).isEmpty());assertEquals(Set.of(b.getUniqueId()),one.members);
    }
    @Test void legacyPartyDenyRecheckedAtDeferredGuiClick()throws Exception{
        var server=MockBukkit.getMock();var plugin=MockBukkit.load(ChestFlow.class);server.addSimpleWorld("legacy-party");
        var owner=server.addPlayer("Owner");var other=server.addPlayer("Other");owner.setOp(false);other.setOp(false);
        var c=catalog(plugin);var party=new Party(UUID.randomUUID(),owner.getUniqueId(),"Legacy");c.parties.put(party.id,party);
        plugin.getConfig().set("compatibility.legacy-permission-denials",true);
        server.dispatchCommand(owner,"chestflow party menu");click(plugin,owner,slot(owner,party.id));click(plugin,owner,10);
        int target=slot(owner,other.getUniqueId());var deny=owner.addAttachment(plugin,"chestlink.party.invite",false);
        click(plugin,owner,target);assertFalse(party.invites.contains(other.getUniqueId()));
        owner.removeAttachment(deny);click(plugin,owner,target);assertTrue(party.invites.contains(other.getUniqueId()));
        server.dispatchCommand(other,"chestflow party menu");int invite=slot(other,party.id);var acceptDeny=other.addAttachment(plugin,"chestlink.party.accept_invite",false);
        click(plugin,other,invite);assertFalse(party.members.contains(other.getUniqueId()));assertTrue(party.invites.contains(other.getUniqueId()));
        other.removeAttachment(acceptDeny);click(plugin,other,invite);assertTrue(party.members.contains(other.getUniqueId()));assertFalse(party.invites.contains(other.getUniqueId()));
    }
}
