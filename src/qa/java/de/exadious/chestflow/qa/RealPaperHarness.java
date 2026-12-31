package de.exadious.chestflow.qa;

import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.inventory.*;
import org.bukkit.entity.CopperGolem;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.event.*;
import org.bukkit.event.world.GenericGameEvent;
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
            if(phase.equals("golem")){golemPhase(w);return;}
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
    private void grantGolem(Block block,UUID id,boolean yes){
        TileState tile=(TileState)block.getState();NamespacedKey k=new NamespacedKey(plugin,"golem-"+id);
        if(yes)tile.getPersistentDataContainer().set(k,PersistentDataType.BYTE,(byte)1);else tile.getPersistentDataContainer().remove(k);
        tile.update();
    }
    private void golemPhase(World w)throws Exception{
        UUID srcId=UUID.fromString("4259f351-4d15-445b-bccc-777777777777");
        UUID dstId=UUID.fromString("4259f351-4d15-445b-bccc-888888888888");
        for(int x=78;x<=94;x++)for(int z=78;z<=88;z++){
            w.setChunkForceLoaded(x>>4,z>>4,true);
            w.getBlockAt(x,79,z).setType(Material.STONE);
            for(int y=80;y<=83;y++)w.getBlockAt(x,y,z).setType(Material.AIR);
        }
        Block copper=w.getBlockAt(80,80,82),wood=w.getBlockAt(82,80,85),destination=w.getBlockAt(89,80,82);
        copper.setType(Material.WAXED_COPPER_CHEST);wood.setType(Material.CHEST);destination.setType(Material.CHEST);
        Object source=make(srcId,"CHEST","QA Golem Source"),target=make(dstId,"CHEST","QA Golem Destination");
        Object chestKind=field(source,"kind");
        check((boolean)call(plugin,"validLink",new Class<?>[]{Block.class,kind},copper,chestKind),"Copper chest is accepted as a linked node");
        attach(source,copper);attach(source,wood);attach(target,destination);
        plugin.getConfig().set("limits.chestlink-distance",5);
        check(!(boolean)call(plugin,"linkDistanceAllowed",new Class<?>[]{network,Block.class},source,destination),"Configured distance refuses far linking");
        check((boolean)call(plugin,"linkDistanceAllowed",new Class<?>[]{network,Block.class},source,wood),"Configured distance accepts nearby node");
        plugin.getConfig().set("limits.chestlink-distance",-1);
        virtual(source).setItem(0,new ItemStack(Material.EMERALD,16));
        virtual(target).setItem(0,new ItemStack(Material.EMERALD,1));
        grantGolem(wood,srcId,true);grantGolem(destination,dstId,true);
        call(plugin,"structural",new Class<?>[0]);
        CopperGolem first=w.spawn(new Location(w,81.5,80,82.5),CopperGolem.class);
        first.setRemoveWhenFarAway(false);
        var probe=new io.papermc.paper.event.entity.ItemTransportingEntityValidateTargetEvent(first,copper);
        Bukkit.getPluginManager().callEvent(probe);
        check(!probe.isAllowed(),"Unapproved private copper node is denied");
        grantGolem(copper,srcId,true);
        var allowed=new io.papermc.paper.event.entity.ItemTransportingEntityValidateTargetEvent(first,copper);
        Bukkit.getPluginManager().callEvent(allowed);
        check(allowed.isAllowed(),"Explicit node grant permits native lookup");
        grantGolem(copper,srcId,false);
        var revoked=new io.papermc.paper.event.entity.ItemTransportingEntityValidateTargetEvent(first,copper);
        Bukkit.getPluginManager().callEvent(revoked);
        check(!revoked.isAllowed(),"Revocation immediately denies target");
        grantGolem(copper,srcId,true);
        final boolean[] revokedOnOpen={false};
        Bukkit.getPluginManager().registerEvents(new Listener(){
            @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
            public void opened(GenericGameEvent event){
                if(revokedOnOpen[0]||event.getEvent()!=GameEvent.CONTAINER_OPEN||!first.equals(event.getEntity())||!event.getLocation().getBlock().equals(copper))return;
                revokedOnOpen[0]=true;
                grantGolem(copper,srcId,false);
                Bukkit.getScheduler().runTaskLater(RealPaperHarness.this,()->{
                    try{
                        check(count(virtual(source),Material.EMERALD)==16&&first.getEquipment().getItemInMainHand().isEmpty(),"Revocation after actual chest opening prevents deferred pickup");
                        grantGolem(copper,srcId,true);
                        first.setMemory(org.bukkit.entity.memory.MemoryKey.TRANSPORT_ITEMS_COOLDOWN_TICKS,0);
                    }catch(Throwable ex){fail(ex);}
                },10);
            }
        },this);
        final int[] ticks={0};final boolean[] picked={false};
        final BukkitTask[] task={null};
        task[0]=Bukkit.getScheduler().runTaskTimer(this,()->{
            try{
                ticks[0]+=2;
                int from=count(virtual(source),Material.EMERALD),to=count(virtual(target),Material.EMERALD);
                ItemStack held=first.getEquipment().getItemInMainHand();
                int hand=held.getType()==Material.EMERALD?held.getAmount():0;
                if(from+to+hand!=17)throw new IllegalStateException("Golem conservation: "+from+"/"+to+"/"+hand);
                if(!inv(copper).isEmpty()||!inv(wood).isEmpty()||!inv(destination).isEmpty())throw new IllegalStateException("Linked physical inventory must stay empty");
                if(!picked[0]&&hand==16){picked[0]=true;check(from==0&&to==1,"Actual golem takes 16 emeralds from virtual copper chest");}
                if(picked[0]&&to==17&&hand==0){
                    task[0].cancel();check(from==0,"Actual golem sorts into separate virtual wooden chest without returning to source");
                    check(inv(copper).isEmpty()&&inv(destination).isEmpty()&&inv(wood).isEmpty(),"No physical staging or residual items");
                    check(from+to+hand==17,"All 17 emeralds conserved");
                    first.remove();call(plugin,"structural",new Class<?>[0]);
                    getLogger().info("QA COMPLETE GOLEM "+passes);Bukkit.shutdown();
                }else if(ticks[0]>=2400){throw new IllegalStateException("Golem timeout: source="+from+" destination="+to+" hand="+hand+" state="+first.getGolemState()+" loc="+first.getLocation());}
            }catch(Throwable e){task[0].cancel();fail(e);}
        },2,2);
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
            plugin.getConfig().set("autocraft-result-blacklist",List.of("minecraft:oak_planks"));
            call(plugin,"structural",new Class<?>[0]);
            Bukkit.getScheduler().runTaskLater(this,()->{
                try{
                    check(count(inv(input),Material.OAK_LOG)==3&&count(inv(output),Material.OAK_PLANKS)==0,"Blacklisted recipe consumes no ingredients and produces nothing");
                    plugin.getConfig().set("autocraft-result-blacklist",List.of());
                    Bukkit.getScheduler().runTaskLater(this,this::phaseComplete,100);
                }catch(Throwable error){fail(error);}
            },40);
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
