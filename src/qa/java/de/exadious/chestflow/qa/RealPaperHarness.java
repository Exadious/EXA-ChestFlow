package de.exadious.chestflow.qa;

import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

/** Test-only harness; not shipped in the distributable plugin JAR. */
public final class RealPaperHarness extends JavaPlugin {
    private static final UUID CHEST=UUID.fromString("4259f351-4d15-445b-bccc-444444444444");
    private static final UUID CRAFT=UUID.fromString("4259f351-4d15-445b-bccc-555555555555");
    private static final UUID OWNER=UUID.fromString("4259f351-4d15-445b-bccc-111111111111");
    private Plugin plugin;
    private Object catalog;
    private Class<?> network,kind,node;
    private Object chest,craft;
    private Block hopper,input,output,incoming;
    private int passes;
    @Override public void onEnable(){getServer().getScheduler().runTaskLater(this,this::begin,20);}
    private Object field(Object o,String name)throws Exception{Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);}
    private void set(Object o,String name,Object v)throws Exception{Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);f.set(o,v);}
    private Object call(Object o,String method,Class<?>[] args,Object... vals)throws Exception{Method m=o.getClass().getDeclaredMethod(method,args);m.setAccessible(true);return m.invoke(o,vals);}
    private void check(boolean ok,String name){if(!ok)throw new IllegalStateException(name);passes++;getLogger().info("QA PASS "+name);}
    private void fail(Throwable ex){getLogger().log(java.util.logging.Level.SEVERE,"QA FAIL",ex);Bukkit.shutdown();}
    private int count(Inventory i,Material m){int total=0;for(ItemStack s:i.getStorageContents())if(s!=null&&s.getType()==m)total+=s.getAmount();return total;}
    private Inventory inv(Block b){return ((Container)b.getState()).getInventory();}
    private Inventory virtual(Object n)throws Exception{return (Inventory)field(n,"inventory");}
    @SuppressWarnings({"unchecked","rawtypes"})
    private Object make(UUID id,String type,String name)throws Exception{
        Object value=Enum.valueOf((Class<? extends Enum>)kind,type);
        Constructor<?> c=network.getDeclaredConstructor(UUID.class,UUID.class,kind,String.class);c.setAccessible(true);
        var g=c.newInstance(id,OWNER,value,name);
        call(catalog,"add",new Class<?>[]{network},g);return g;
    }
    private void attach(Object n,Block b)throws Exception{
        Method m=node.getDeclaredMethod("of",Block.class);m.setAccessible(true);
        call(catalog,"attach",new Class<?>[]{network,node},n,m.invoke(null,b));
    }
    private void grant(Block block,UUID id,boolean yes){
        TileState tile=(TileState)block.getState();NamespacedKey k=new NamespacedKey(plugin,"port-"+id);
        if(yes)tile.getPersistentDataContainer().set(k,PersistentDataType.BYTE,(byte)1);else tile.getPersistentDataContainer().remove(k);
        tile.update();
    }
    private Path marker(){return getDataFolder().toPath().resolve("phase1");}
    @SuppressWarnings("unchecked")
    private void begin(){
        try{
            plugin=Bukkit.getPluginManager().getPlugin("EXA-ChestFlow");
            check(plugin!=null&&plugin.isEnabled(),"Plugin initialized on Paper");
            catalog=field(plugin,"catalog");ClassLoader cl=plugin.getClass().getClassLoader();
            network=cl.loadClass("de.exadious.chestflow.Network");kind=cl.loadClass("de.exadious.chestflow.Network$Kind");node=cl.loadClass("de.exadious.chestflow.Network$Node");
            World w=Bukkit.getWorlds().getFirst();w.setChunkForceLoaded(0,0,true);
            String phase=System.getProperty("chestflow.qa.phase","");
            if(phase.equals("abrupt-stop")||phase.equals("quarantine")){
                Map<UUID,Object> groups=(Map<UUID,Object>)field(catalog,"groups");chest=groups.get(CHEST);
                check(chest!=null,"Known network loaded");
                check(Files.isRegularFile(plugin.getDataFolder().toPath().resolve("state.running")),"Persistent dirty-session marker present");
                if(phase.equals("abrupt-stop")){
                    check((boolean)field(plugin,"ready")&&!(boolean)field(plugin,"quarantined"),"Clean predecessor allows normal start");
                    // The launcher alone sends SIGKILL to this isolated process.
                    getLogger().info("QA READY FOR ABRUPT STOP");
                    return;
                }
                check((boolean)field(plugin,"quarantined")&&!(boolean)field(plugin,"ready"),"Unclean predecessor enters quarantine");
                incoming=w.getBlockAt(2,80,1);
                check(incoming.getType()==Material.HOPPER,"Known physical hopper restored");
                grant(incoming,CHEST,true);inv(incoming).setItem(0,new ItemStack(Material.EMERALD,5));
                int before=count(virtual(chest),Material.EMERALD);
                Bukkit.getScheduler().runTaskLater(this,()->{
                    try{
                        check(count(inv(incoming),Material.EMERALD)==5,"Authorized native hopper cannot insert during quarantine");
                        check(count(virtual(chest),Material.EMERALD)==before,"Virtual inventory unchanged in quarantine");
                        check(count(inv(w.getBlockAt(1,80,1)),Material.EMERALD)==0,"No fallback to physical chest");
                        check(Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"chestflow version"),"Version command remains available in quarantine");
                        getLogger().info("QA COMPLETE QUARANTINE "+passes);
                        Bukkit.shutdown();
                    }catch(Throwable e){fail(e);}
                },60);
                return;
            }
            if(Files.exists(marker())){
                Map<UUID,Object> groups=(Map<UUID,Object>)field(catalog,"groups");chest=groups.get(CHEST);
                check(chest!=null&&groups.get(CRAFT)!=null,"Networks restored on restart");
                int saved=Integer.parseInt(Files.readString(marker()).trim());
                check(count(virtual(chest),Material.STONE)==saved,"Virtual item snapshot restored exactly");
                check(((Set<?>)field(chest,"nodes")).size()==2,"Cross-world virtual nodes restored");
                check(count(inv(w.getBlockAt(1,79,1)),Material.STONE)+saved==15,"Total stone conservation after restart");
                check(Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"chestflow version"),"Console version command");
                getLogger().info("QA COMPLETE PHASE2 "+passes);
                Bukkit.shutdown();return;
            }
            chest=make(CHEST,"CHEST","QA Chest");
            Block a=w.getBlockAt(1,80,1);a.setType(Material.CHEST);attach(chest,a);
            World second=Bukkit.getWorlds().size()>1?Bukkit.getWorlds().get(1):w;
            second.setChunkForceLoaded(0,0,true);Block remote=second.getBlockAt(2,80,2);remote.setType(Material.BARREL);attach(chest,remote);
            check(((Set<?>)field(chest,"nodes")).size()==2,"Two linked nodes share one physical virtual inventory");
            virtual(chest).setItem(0,new ItemStack(Material.STONE,10));
            hopper=w.getBlockAt(1,79,1);hopper.setType(Material.HOPPER);w.getBlockAt(1,78,1).setType(Material.STONE);
            call(plugin,"structural",new Class<?>[0]);
            Bukkit.getScheduler().runTaskLater(this,this::phaseGrant,30);
        }catch(Throwable e){fail(e);}
    }
    private void phaseGrant(){
        try{
            check(count(virtual(chest),Material.STONE)==10&&count(inv(hopper),Material.STONE)==0,"Unauthorized hopper cannot drain private network");
            grant(hopper,CHEST,true);
            World w=hopper.getWorld();
            incoming=w.getBlockAt(2,80,1);incoming.setType(Material.HOPPER);var dir=(org.bukkit.block.data.Directional)incoming.getBlockData();dir.setFacing(BlockFace.WEST);incoming.setBlockData(dir);inv(incoming).setItem(0,new ItemStack(Material.STONE,5));grant(incoming,CHEST,true);craft=make(CRAFT,"CRAFT","QA Craft");
            Block table=w.getBlockAt(5,80,5);table.setType(Material.CRAFTING_TABLE);attach(craft,table);
            input=w.getBlockAt(5,81,5);input.setType(Material.CHEST);inv(input).setItem(0,new ItemStack(Material.OAK_LOG,3));grant(input,CRAFT,true);
            output=w.getBlockAt(5,79,5);output.setType(Material.HOPPER);w.getBlockAt(5,78,5).setType(Material.STONE);grant(output,CRAFT,true);
            ItemStack[] recipe=new ItemStack[9];recipe[0]=new ItemStack(Material.OAK_LOG,1);set(craft,"recipe",recipe);
            call(plugin,"structural",new Class<?>[0]);
            Bukkit.getScheduler().runTaskLater(this,this::phaseComplete,100);
        }catch(Throwable e){fail(e);}
    }
    private void phaseComplete(){
        try{
            int left=count(virtual(chest),Material.STONE),moved=count(inv(hopper),Material.STONE);
            check(count(inv(incoming),Material.STONE)==0,"Actual native hopper moves into virtual network");
            check(moved>0&&left+moved==15,"Authorized hopper transfers without loss or duplication");
            check(count(inv(input),Material.OAK_LOG)==0&&count(inv(output),Material.OAK_PLANKS)==12,"Real Paper recipe converts three logs to twelve planks");
            grant(hopper,CHEST,false);grant(incoming,CHEST,false);
            long start=System.nanoTime();Inventory a=Bukkit.createInventory(null,54),b=Bukkit.createInventory(null,54);a.setItem(0,new ItemStack(Material.STONE,64));
            Class<?> ops=plugin.getClass().getClassLoader().loadClass("de.exadious.chestflow.InventoryOps");Method transfer=ops.getDeclaredMethod("transfer",Inventory.class,Inventory.class,int.class,java.util.function.Predicate.class,ItemStack.class);transfer.setAccessible(true);java.util.function.Predicate<ItemStack> all=x->true;
            for(int i=0;i<1000;i++){transfer.invoke(null,a,b,1,all,null);transfer.invoke(null,b,a,1,all,null);}
            check(count(a,Material.STONE)+count(b,Material.STONE)==64,"2000 real inventory moves conserve total items");getLogger().info("QA BENCHMARK 2000 transfers ms="+(System.nanoTime()-start)/1_000_000.0);
            int after=count(virtual(chest),Material.STONE);
            Files.createDirectories(marker().getParent());Files.writeString(marker(),Integer.toString(after));
            call(plugin,"structural",new Class<?>[0]);
            getLogger().info("QA COMPLETE PHASE1 "+passes);
            Bukkit.shutdown();
        }catch(Throwable e){fail(e);}
    }
}
