package de.exadious.chestflow;

import java.util.*;
import java.nio.file.Path;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import static org.junit.jupiter.api.Assertions.*;

class ScopedPartyAliasTest {
    @TempDir Path temp;
    @BeforeEach void setup(){MockBukkit.mock();}
    @AfterEach void teardown(){MockBukkit.unmock();}
    @Test void scopeDoesNotGrantForeignNetworksAndPersistsIds()throws Exception{
        Catalog c=new Catalog();UUID owner=UUID.randomUUID(),member=UUID.randomUUID();
        Network a=network(c,owner,"Iron Farm"),b=network(c,owner,"Gold Farm"),foreign=network(c,UUID.randomUUID(),"Foreign");
        Party party=new Party(UUID.randomUUID(),owner,"Farm Workers");c.parties.put(party.id,party);party.members.add(member);
        assertTrue(c.partyAccess(a,member));assertTrue(c.partyAccess(b,member));assertFalse(c.partyAccess(foreign,member));
        party.scope=Party.Scope.SELECTED;
        assertFalse(c.partyAccess(a,member));assertFalse(c.partyAccess(b,member));
        assertThrows(IllegalArgumentException.class,()->c.partyGrant(party,foreign,true));
        c.partyGrant(party,a,true);assertTrue(c.partyAccess(a,member));assertFalse(c.partyAccess(b,member));
        a.name="Iron Renamed";assertTrue(c.partyAccess(a,member));
        Path path=temp.resolve("state.yml");StateFile.write(path,c.snapshot());
        Catalog restored=new Catalog();restored.load(path);
        assertTrue(restored.partyAccess(restored.groups.get(a.id),member));assertFalse(restored.partyAccess(restored.groups.get(b.id),member));
        restored.delete(restored.groups.get(a.id));assertTrue(restored.parties.get(party.id).networks.isEmpty());
    }
    @Test void legacyPartyWithoutScopePreservesOwnerWideAccess()throws Exception{
        Catalog c=new Catalog();UUID owner=UUID.randomUUID(),member=UUID.randomUUID();
        Network a=network(c,owner,"Existing"),b=network(c,owner,"Other");
        Party party=new Party(UUID.randomUUID(),owner,"Legacy");party.members.add(member);c.parties.put(party.id,party);
        var y=new org.bukkit.configuration.file.YamlConfiguration();y.loadFromString(c.snapshot());
        y.set("parties."+party.id+".scope",null);y.set("parties."+party.id+".networks",null);
        Path path=temp.resolve("legacy.yml");StateFile.write(path,y.saveToString());
        Catalog restored=new Catalog();restored.load(path);
        assertEquals(Party.Scope.ALL,restored.parties.get(party.id).scope);
        assertTrue(restored.partyAccess(restored.groups.get(a.id),member));assertTrue(restored.partyAccess(restored.groups.get(b.id),member));
    }
    @Test void realCommandDispatchSelectivelySharesAndRevokes()throws Exception{
        var server=MockBukkit.getMock();ChestFlow plugin=MockBukkit.load(ChestFlow.class);server.addSimpleWorld("test");
        var owner=server.addPlayer("Owner");var member=server.addPlayer("Member");var stranger=server.addPlayer("Stranger");
        owner.setOp(false);member.setOp(false);stranger.setOp(false);
        var f=ChestFlow.class.getDeclaredField("catalog");f.setAccessible(true);Catalog c=(Catalog)f.get(plugin);
        Network iron=network(c,owner.getUniqueId(),"Iron Farm"),gold=network(c,owner.getUniqueId(),"Gold Farm");
        server.dispatchCommand(owner,"chestflow party create Farm Workers");
        server.dispatchCommand(owner,"chestflow party invite Farm Workers Member");
        assertFalse(c.partyAccess(iron,member.getUniqueId()));
        server.dispatchCommand(member,"chestflow party accept Owner:Farm Workers");
        assertTrue(c.partyAccess(iron,member.getUniqueId()));assertTrue(c.partyAccess(gold,member.getUniqueId()));
        server.dispatchCommand(owner,"chestflow party scope Farm Workers selected");
        assertFalse(c.partyAccess(iron,member.getUniqueId()));
        server.dispatchCommand(owner,"chestflow party grant Farm Workers -> chest Iron Farm");
        assertTrue(c.partyAccess(iron,member.getUniqueId()));assertFalse(c.partyAccess(gold,member.getUniqueId()));assertFalse(c.partyAccess(iron,stranger.getUniqueId()));
        server.dispatchCommand(member,"chestlink open Owner:Iron Farm");
        assertSame(iron.inventory.getHolder(),member.getOpenInventory().getTopInventory().getHolder());
        server.dispatchCommand(stranger,"chestflow party revoke Farm Workers -> chest Owner:Iron Farm");
        assertTrue(c.partyAccess(iron,member.getUniqueId()));
        server.dispatchCommand(owner,"chestflow party revoke Farm Workers -> chest Iron Farm");
        assertFalse(c.partyAccess(iron,member.getUniqueId()));
        server.dispatchCommand(owner,"chestflow party scope Farm Workers all");
        assertTrue(c.partyAccess(gold,member.getUniqueId()));
        member.closeInventory();
    }
    @Test void aliasRemovalLeavesOtherPluginsAndCanonicalCommandUntouched(){
        var plugin=MockBukkit.load(ChestFlow.class);var command=plugin.getCommand("autocraft");assertNotNull(command);
        Command other=new Command("ac"){@Override public boolean execute(CommandSender sender,String label,String[] args){return true;}};
        Map<String,Command> known=new HashMap<>();known.put("ac",other);known.put("exachestflow:ac",command);known.put("autocraft",command);
        LegacyAliases.remove(known,command,"ac","exachestflow");
        assertSame(other,known.get("ac"));assertSame(command,known.get("autocraft"));assertFalse(known.containsKey("exachestflow:ac"));
        known.put("ac",command);LegacyAliases.remove(known,command,"ac","exachestflow");assertFalse(known.containsKey("ac"));
    }
    private Network network(Catalog c,UUID owner,String name){Network n=new Network(UUID.randomUUID(),owner,Network.Kind.CHEST,name);c.add(n);return n;}
}
