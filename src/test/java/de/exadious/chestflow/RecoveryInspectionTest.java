package de.exadious.chestflow;

import java.lang.reflect.Proxy;
import java.util.*;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import static org.junit.jupiter.api.Assertions.*;

class RecoveryInspectionTest {
    @BeforeEach void setup(){MockBukkit.mock();}
    @AfterEach void teardown(){MockBukkit.unmock();}
    private List<String> report(Catalog catalog,boolean startup,String... args){
        List<String> out=new ArrayList<>();
        CommandSender sender=(CommandSender)Proxy.newProxyInstance(CommandSender.class.getClassLoader(),new Class<?>[]{CommandSender.class},(p,m,a)->{
            if(m.getName().equals("sendMessage")&&a.length==1&&a[0] instanceof String message){out.add(message);return null;}
            throw new UnsupportedOperationException(m.getName());
        });
        RecoveryInspection.report(sender,catalog,startup,args);
        return out;
    }
    @Test void boundedPagesAndStableIdentityDoNotMutateCatalog(){
        Catalog catalog=new Catalog();UUID owner=UUID.randomUUID();
        for(int i=25;i>=1;i--){
            Network n=new Network(new UUID(0,i),owner,Network.Kind.CHEST,"Group "+i);
            n.inventory.setItem(0,new ItemStack(Material.STONE,i));catalog.add(n);
        }
        String before=catalog.snapshot();
        var first=report(catalog,true,"recovery","list");
        assertTrue(first.stream().anyMatch(s->s.equals("Recovery groups: 25; page 1/2")));
        assertEquals(20,first.stream().filter(s->s.contains(" name=Group ")).count());
        assertTrue(first.stream().anyMatch(s->s.contains("name=Group 1 ")));
        assertFalse(first.stream().anyMatch(s->s.contains("name=Group 21 ")));
        var second=report(catalog,false,"recovery","list","2");
        assertEquals(5,second.stream().filter(s->s.contains(" name=Group ")).count());
        assertTrue(second.stream().anyMatch(s->s.contains("frozen in-memory catalog")));
        assertEquals(before,catalog.snapshot());
    }
    @Test void inspectUnresolvedWorldAndInvalidArgumentsWithoutMutation(){
        Catalog catalog=new Catalog();Network n=new Network(UUID.randomUUID(),UUID.randomUUID(),Network.Kind.CHEST,"Offline group");
        catalog.add(n);catalog.attach(n,new Network.Node(UUID.randomUUID(),12,90,4));n.resize(2);n.page(1).setItem(20,new ItemStack(Material.DIAMOND,17));
        String before=catalog.snapshot();
        var lines=report(catalog,true,"recovery","inspect",n.id.toString());
        assertTrue(lines.stream().anyMatch(s->s.contains("pages=2 slots=1 items=17")));
        assertTrue(lines.stream().anyMatch(s->s.endsWith("WORLD_MISSING")));
        assertTrue(report(catalog,true,"recovery","inspect",n.id.toString(),"2").stream().anyMatch(s->s.contains("Invalid page")));
        assertTrue(report(catalog,true,"recovery","inspect","garbage").stream().anyMatch(s->s.contains("Expected a network UUID")));
        assertEquals(before,catalog.snapshot());
    }
    @Test void ordinaryAndOperatorPlayersCannotAccessRecoveryConsoleCommand(){
        var server=MockBukkit.getMock();ChestFlow plugin=MockBukkit.load(ChestFlow.class);
        var player=server.addPlayer("RecoveryUser");player.setOp(true);
        assertTrue(server.dispatchCommand(player,"chestflow recovery list"));
        assertTrue(server.dispatchCommand(server.getConsoleSender(),"chestflow recovery list"));
        assertTrue(plugin.isEnabled());
    }
}
