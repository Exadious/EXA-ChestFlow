package de.exadious.chestflow;

import java.lang.reflect.Array;
import java.lang.reflect.Method;
import java.util.logging.Level;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

/** Optional WorldGuard public-API bridge; no dependency is bundled in ChestFlow. */
final class WorldGuardProtection {
    private final JavaPlugin plugin;
    private Plugin resolvedGuard;
    private Bridge bridge;
    private boolean warned;

    WorldGuardProtection(JavaPlugin plugin){this.plugin=plugin;}

    boolean canModify(Player player,Block block){
        var manager=plugin.getServer().getPluginManager();
        Plugin guard=manager.getPlugin("WorldGuard");
        if(guard==null){resolvedGuard=null;bridge=null;warned=false;return true;}
        if(!guard.isEnabled()){warn("Installed WorldGuard is not enabled; blocking physical configuration.",null);return false;}
        try{
            if(resolvedGuard!=guard||bridge==null){bridge=new Bridge(guard);resolvedGuard=guard;}
            boolean allowed=bridge.canModify(player,block);
            warned=false;return allowed;
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ex){
            bridge=null;warn("WorldGuard protection check failed; blocking physical configuration.",ex);return false;
        }
    }

    private void warn(String message,Throwable cause){
        if(warned)return;
        warned=true;
        if(cause==null)plugin.getLogger().warning(message);
        else plugin.getLogger().log(Level.WARNING,message,cause);
    }

    private static final class Bridge {
        private final Object worldGuard;
        private final Object guardPlugin;
        private final Method platform,regionContainer,sessionManager,query,wrapPlayer,adaptLocation,adaptWorld,testState,hasBypass;
        private final Object buildFlags;
        Bridge(Plugin guard)throws ReflectiveOperationException{
            ClassLoader loader=guard.getClass().getClassLoader();
            Class<?> wg=Class.forName("com.sk89q.worldguard.WorldGuard",false,loader);
            Class<?> lp=Class.forName("com.sk89q.worldguard.LocalPlayer",false,loader);
            Class<?> adapter=Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter",false,loader);
            Class<?> location=Class.forName("com.sk89q.worldedit.util.Location",false,loader);
            Class<?> world=Class.forName("com.sk89q.worldedit.world.World",false,loader);
            Class<?> flag=Class.forName("com.sk89q.worldguard.protection.flags.StateFlag",false,loader);
            Class<?> flags=Class.forName("com.sk89q.worldguard.protection.flags.Flags",false,loader);
            worldGuard=wg.getMethod("getInstance").invoke(null);guardPlugin=guard;
            platform=wg.getMethod("getPlatform");
            regionContainer=platform.getReturnType().getMethod("getRegionContainer");
            sessionManager=platform.getReturnType().getMethod("getSessionManager");
            query=regionContainer.getReturnType().getMethod("createQuery");
            wrapPlayer=guard.getClass().getMethod("wrapPlayer",Player.class);
            adaptLocation=adapter.getMethod("adapt",Location.class);
            adaptWorld=adapter.getMethod("adapt",World.class);
            buildFlags=Array.newInstance(flag,1);Array.set(buildFlags,0,flags.getField("BUILD").get(null));
            testState=query.getReturnType().getMethod("testState",location,lp,buildFlags.getClass());
            hasBypass=sessionManager.getReturnType().getMethod("hasBypass",lp,world);
        }
        boolean canModify(Player player,Block block)throws ReflectiveOperationException{
            Object p=wrapPlayer.invoke(guardPlugin,player),plat=platform.invoke(worldGuard);
            Object w=adaptWorld.invoke(null,block.getWorld());
            if(Boolean.TRUE.equals(hasBypass.invoke(sessionManager.invoke(plat),p,w)))return true;
            Object at=adaptLocation.invoke(null,block.getLocation());
            return Boolean.TRUE.equals(testState.invoke(query.invoke(regionContainer.invoke(plat)),at,p,buildFlags));
        }
    }
}
