package de.exadious.chestflow;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import static org.junit.jupiter.api.Assertions.*;

class ReloadGenerationTest {
    @BeforeEach void setup(){MockBukkit.mock();}
    @AfterEach void teardown(){MockBukkit.unmock();}
    private Field field(String name)throws Exception{
        Field f=ChestFlow.class.getDeclaredField(name);f.setAccessible(true);return f;
    }
    private Method method(String name,Class<?>...types)throws Exception{
        Method m=ChestFlow.class.getDeclaredMethod(name,types);m.setAccessible(true);return m;
    }
    @SuppressWarnings("unchecked")
    @Test void reloadInvalidatesQueuedWorkAndPermitsFreshWork()throws Exception{
        var server=MockBukkit.getMock();var plugin=MockBukkit.load(ChestFlow.class);server.addSimpleWorld("reload");
        var player=server.addPlayer("Owner");AtomicInteger runs=new AtomicInteger();
        Method later=method("laterView",Player.class,Runnable.class);
        later.invoke(plugin,player,(Runnable)runs::incrementAndGet);
        var moves=(Set<String>)field("scheduledMoves").get(plugin);var golems=(Set<UUID>)field("golemTransfers").get(plugin);
        moves.add("queued-fallback");golems.add(UUID.randomUUID());
        long old=field("settingsGeneration").getLong(plugin);
        assertTrue(server.dispatchCommand(server.getConsoleSender(),"chestflow reload"));
        assertTrue(field("settingsGeneration").getLong(plugin)>old);assertTrue(moves.isEmpty());assertTrue(golems.isEmpty());
        server.getScheduler().performTicks(2);assertEquals(0,runs.get());
        later.invoke(plugin,player,(Runnable)runs::incrementAndGet);
        server.getScheduler().performTicks(2);assertEquals(1,runs.get());
    }
    @SuppressWarnings("unchecked")
    @Test void quarantineInvalidatesQueuedWorkAndBlocksNewViewTasks()throws Exception{
        var server=MockBukkit.getMock();var plugin=MockBukkit.load(ChestFlow.class);server.addSimpleWorld("quarantine");
        var player=server.addPlayer("Owner");AtomicInteger runs=new AtomicInteger();
        Method later=method("laterView",Player.class,Runnable.class);
        later.invoke(plugin,player,(Runnable)runs::incrementAndGet);
        var moves=(Set<String>)field("scheduledMoves").get(plugin);moves.add("queued-fallback");
        method("persistenceQuarantine",Throwable.class).invoke(plugin,new java.io.IOException("Test-only fault"));
        assertTrue(moves.isEmpty());assertFalse(field("ready").getBoolean(plugin));
        later.invoke(plugin,player,(Runnable)runs::incrementAndGet);
        server.getScheduler().performTicks(2);assertEquals(0,runs.get());
    }
}
