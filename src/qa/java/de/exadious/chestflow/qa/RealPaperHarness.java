package de.exadious.chestflow.qa;

import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.inventory.*;
import org.bukkit.entity.CopperGolem;
import org.bukkit.entity.Entity;
import org.bukkit.entity.minecart.StorageMinecart;
import org.bukkit.entity.minecart.HopperMinecart;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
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
    private static final UUID BATCH=UUID.fromString("4259f351-4d15-445b-bccc-555555555556");
    private static final UUID FILTER_GROUP=UUID.fromString("4259f351-4d15-445b-bccc-666666666661");
    private static final UUID OVERFLOW_SRC=UUID.fromString("4259f351-4d15-445b-bccc-666666666662");
    private static final UUID OVERFLOW_DST=UUID.fromString("4259f351-4d15-445b-bccc-666666666663");
    private static final UUID PARTY=UUID.fromString("4259f351-4d15-445b-bccc-666666666666");
    private static final UUID PARTY_MEMBER=UUID.fromString("4259f351-4d15-445b-bccc-666666666667");
    private static final UUID FURNACE_INPUT=UUID.fromString("4259f351-4d15-445b-bccc-666666666668");
    private static final UUID FURNACE_FUEL=UUID.fromString("4259f351-4d15-445b-bccc-666666666669");
    private static final UUID FURNACE_OUTPUT=UUID.fromString("4259f351-4d15-445b-bccc-666666666670");
    private static final UUID PAGES=UUID.fromString("4259f351-4d15-445b-bccc-666666666671");
    private static final UUID PAGES_CRAFT_INPUT=UUID.fromString("4259f351-4d15-445b-bccc-666666666672");
    private static final UUID PAGES_CRAFT_OUTPUT=UUID.fromString("4259f351-4d15-445b-bccc-666666666673");
    private static final UUID VARIANTS=UUID.fromString("4259f351-4d15-445b-bccc-666666666675");
    private static final UUID VARIANTS_SHAPELESS=UUID.fromString("4259f351-4d15-445b-bccc-666666666676");
    private static final UUID STRUCTURAL=UUID.fromString("4259f351-4d15-445b-bccc-666666666677");
    private static final UUID BOOST=UUID.fromString("4259f351-4d15-445b-bccc-666666666674");
    private static final UUID OWNER=UUID.fromString("4259f351-4d15-445b-bccc-111111111111");
    private static final UUID RECOVERY=UUID.fromString("4259f351-4d15-445b-bccc-666666666690");
    private static final UUID RECOVERY_MISSING=UUID.fromString("4259f351-4d15-445b-bccc-666666666691");
    private record MixedPort(Object group,UUID id,Block link,Block input,Block output,int expected,boolean boosted){}
    private record MixedCraft(Object source,Object output,Block table,boolean blocked){}
    private final List<MixedPort> mixedPorts=new ArrayList<>();
    private final List<MixedCraft> mixedCrafters=new ArrayList<>();
    private Object mixedShared;private boolean mixedStarted,mixedUnblocked;
    private Plugin plugin;
    private Object catalog;
    private Class<?> network,kind,node;
    private Object chest,craft;
    private Block hopper,input,output,incoming;
    private int passes;
    private String overflowMode="veto";
    private int overflowEvents;
    private final Map<UUID,org.bukkit.permissions.PermissionAttachment> qaPermissions=new HashMap<>();
    @Override public boolean onCommand(org.bukkit.command.CommandSender sender,org.bukkit.command.Command command,String label,String[] args){
        String probePhase=System.getProperty("chestflow.qa.phase","");
        if(Set.of("controlled-executor-probe","controlled-executor-restart").contains(probePhase)
                &&sender==Bukkit.getConsoleSender()&&Set.of("qa-controlled-execute","qa-controlled-state").contains(command.getName())){
            try{
                org.bukkit.entity.Player player=Bukkit.getPlayerExact("QAOwning");
                Object vault=qaOverflowGroup("CrashVault");
                if(player==null||vault==null)return false;
                if(command.getName().equals("qa-controlled-state")&&args.length==0&&probePhase.equals("controlled-executor-restart")){
                    ItemStack sample=qaMarkerItem(1);int exactPlayer=0,allPlayer=0,exactVirtual=0,allVirtual=0;
                    for(ItemStack item:player.getInventory().getStorageContents())if(item!=null&&item.getType()==Material.DIAMOND){
                        allPlayer+=item.getAmount();if(item.isSimilar(sample))exactPlayer+=item.getAmount();
                    }
                    for(ItemStack item:virtual(vault).getStorageContents())if(item!=null&&item.getType()==Material.DIAMOND){
                        allVirtual+=item.getAmount();if(item.isSimilar(sample))exactVirtual+=item.getAmount();
                    }
                    String marker=player.getPersistentDataContainer().get(new NamespacedKey(plugin,"transfer-marker"),PersistentDataType.STRING);
                    String stateMarker=Objects.toString(call(catalog,"lastRecoveryTransaction",new Class<?>[0]),"none");
                    // Production bounded typed parser, read-only on the isolated save.
                    Path dataFile=Path.of("").toRealPath().resolve("world/players/data").resolve(player.getUniqueId()+".dat");
                    Class<?> evidence=plugin.getClass().getClassLoader().loadClass("de.exadious.chestflow.RecoveryPlayerEvidence");
                    Method read=evidence.getDeclaredMethod("player",byte[].class,UUID.class,String.class);read.setAccessible(true);
                    Object proof=read.invoke(null,Files.readAllBytes(dataFile),player.getUniqueId(),new NamespacedKey(plugin,"transfer-marker").toString());
                    Method slots=evidence.getDeclaredMethod("paperBytes",byte[].class);slots.setAccessible(true);
                    Object expected=slots.invoke(null,(Object)ItemStack.serializeItemsAsBytes(player.getInventory().getStorageContents()));
                    if(!Objects.equals(expected,call(proof,"slots",new Class<?>[0]))
                            ||!Objects.equals(Objects.toString(call(proof,"marker",new Class<?>[0]),"none"),Objects.toString(marker,"none")))
                        throw new IllegalStateException("QA actual reload differs from typed saved evidence");
                    getLogger().info("QA EXECUTOR STATE "+exactPlayer+" "+allPlayer+" "+exactVirtual+" "+allVirtual+" "+Objects.toString(marker,"none")+" "+stateMarker);
                    return true;
                }
                if(!probePhase.equals("controlled-executor-probe")||!command.getName().equals("qa-controlled-execute")||args.length!=2)return false;
                qaExecuteAtBarrier(player,vault,args[0],args[1]);return true;
            }catch(Throwable failure){fail(failure);return true;}
        }
        if(Set.of("player-marker-probe","player-marker-restart").contains(probePhase)&&sender==Bukkit.getConsoleSender()
                &&Set.of("qa-marker-fixture","qa-marker-set","qa-marker-save","qa-marker-state","qa-storage-marker","qa-intent-create").contains(command.getName())){
            try{
                org.bukkit.entity.Player player=Bukkit.getPlayerExact("QAOwning");
                if(player==null)return false;
                String operation=command.getName();
                NamespacedKey key=new NamespacedKey(this,"transfer-marker");
                // The restart phase is read-only. This entire command family
                // belongs to the separately packaged disposable QA harness.
                if(operation.equals("qa-marker-state")&&args.length==0){
                    Object vault=qaOverflowGroup("CrashVault");
                    if(vault==null)return false;
                    int exactPlayer=0,allPlayer=0,exactVirtual=0,allVirtual=0;
                    ItemStack sample=qaMarkerItem(1);
                    for(ItemStack item:player.getInventory().getStorageContents())if(item!=null&&item.getType()==Material.DIAMOND){
                        allPlayer+=item.getAmount();if(item.isSimilar(sample))exactPlayer+=item.getAmount();
                    }
                    for(Object page:(List<?>)call(vault,"pages",new Class<?>[0]))for(ItemStack item:((Inventory)page).getStorageContents())
                        if(item!=null&&item.getType()==Material.DIAMOND){allVirtual+=item.getAmount();if(item.isSimilar(sample))exactVirtual+=item.getAmount();}
                    String marker=player.getPersistentDataContainer().get(key,PersistentDataType.STRING);
                    String playerFingerprint=qaInventoryFingerprint(player.getInventory().getStorageContents());
                    String virtualFingerprint=qaInventoryFingerprint(virtual(vault).getStorageContents());
                    getLogger().info("QA MARKER STATE "+(marker==null?"none":marker)+" "+exactPlayer+" "+allPlayer+" "+exactVirtual+" "+allVirtual+" "+playerFingerprint+" "+virtualFingerprint);return true;
                }
                if(!probePhase.equals("player-marker-probe"))return false;
                if(operation.equals("qa-marker-fixture")&&args.length==0){
                    if(!player.getInventory().isEmpty())throw new IllegalStateException("QA player must start empty");
                    player.getInventory().setItem(0,qaMarkerItem(16));getLogger().info("QA MARKER FIXTURE");return true;
                }
                if(operation.equals("qa-marker-set")&&args.length==1){
                    String marker=UUID.fromString(args[0]).toString();
                    player.getPersistentDataContainer().set(key,PersistentDataType.STRING,marker);
                    getLogger().info("QA MARKER SET "+marker);return true;
                }
                if(operation.equals("qa-intent-create")&&args.length==1){
                    // Actual immutable journal with actual Paper player/page codec bytes.
                    // This QA-only path never applies the proposed transfer.
                    UUID tx=UUID.fromString(args[0]);Object vault=qaOverflowGroup("CrashVault");
                    if(vault==null||!player.getInventory().isEmpty()||!virtual(vault).getViewers().isEmpty())
                        throw new IllegalStateException("Unexpected QA participants");
                    ItemStack[] playerBefore=player.getInventory().getStorageContents();
                    ItemStack[] storageBefore=virtual(vault).getStorageContents();
                    if(storageBefore[0]==null||storageBefore[0].getType()!=Material.DIAMOND||storageBefore[0].getAmount()!=16)
                        throw new IllegalStateException("Unexpected QA stock");
                    ItemStack[] playerAfter=playerBefore.clone(),storageAfter=storageBefore.clone();
                    playerAfter[0]=storageBefore[0].clone();storageAfter[0]=null;
                    for(ItemStack[] a:List.of(playerBefore,playerAfter,storageBefore,storageAfter))qaInventoryFingerprint(a);
                    ClassLoader loader=plugin.getClass().getClassLoader();
                    Class<?> journal=loader.loadClass("de.exadious.chestflow.RecoveryIntentJournal");
                    Class<?> participant=loader.loadClass(journal.getName()+"$Participant");
                    Class<?> direction=loader.loadClass(journal.getName()+"$Direction");
                    Class<?> intentType=loader.loadClass(journal.getName()+"$Intent");
                    var part=participant.getDeclaredConstructor(UUID.class,UUID.class,byte[].class,byte[].class);part.setAccessible(true);
                    var constructor=intentType.getDeclaredConstructor(UUID.class,String.class,direction,int.class,participant,participant);constructor.setAccessible(true);
                    Object pe=part.newInstance(player.getUniqueId(),null,ItemStack.serializeItemsAsBytes(playerBefore),ItemStack.serializeItemsAsBytes(playerAfter));
                    Object se=part.newInstance(field(vault,"id"),call(catalog,"lastRecoveryTransaction",new Class<?>[0]),ItemStack.serializeItemsAsBytes(storageBefore),ItemStack.serializeItemsAsBytes(storageAfter));
                    Object withdraw=Arrays.stream(direction.getEnumConstants()).filter(d->d.toString().equals("WITHDRAW")).findFirst().orElseThrow();
                    Object intent=constructor.newInstance(tx,"paper-26.3-item-bytes-v1",withdraw,0,pe,se);
                    Method create=journal.getDeclaredMethod("create",Path.class,intentType);create.setAccessible(true);
                    create.invoke(null,plugin.getDataFolder().toPath(),intent);
                    // Immediately contain the test before any other mutation; no replay.
                    call(plugin,"persistenceQuarantine",new Class<?>[]{Throwable.class},new IllegalStateException("QA planned transfer intentionally not applied"));
                    if(!Arrays.equals(playerBefore,player.getInventory().getStorageContents())||!Arrays.equals(storageBefore,virtual(vault).getStorageContents()))
                        throw new IllegalStateException("QA journal creation changed participant items");
                    getLogger().info("QA INTENT CREATED "+tx);return true;
                }
                if(operation.equals("qa-storage-marker")&&args.length==1){
                    UUID id=UUID.fromString(args[0]);call(catalog,"recordRecoveryTransaction",new Class<?>[]{UUID.class},id);
                    call(plugin,"structural",new Class<?>[0]);
                    // Synthetic schema-only witness for this legacy marker fixture.
                    // Actual production controlled commands are tested separately.
                    ClassLoader loader=plugin.getClass().getClassLoader();
                    Class<?> receipt=loader.loadClass("de.exadious.chestflow.RecoveryCompletionReceipt");
                    Class<?> value=loader.loadClass(receipt.getName()+"$Receipt");
                    var constructor=value.getDeclaredConstructor(UUID.class,String.class,String.class,String.class);constructor.setAccessible(true);
                    var synthetic=constructor.newInstance(id,"0".repeat(64),"1".repeat(64),"2".repeat(64));
                    var encode=receipt.getDeclaredMethod("encode",value);encode.setAccessible(true);
                    Path receiptPath=plugin.getDataFolder().toPath().resolve("transfer-completion.last");
                    if(Files.exists(receiptPath,LinkOption.NOFOLLOW_LINKS))throw new IllegalStateException("QA fixture refuses to overwrite a receipt");
                    try(var channel=java.nio.channels.FileChannel.open(receiptPath,Set.of(StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE),
                            java.nio.file.attribute.PosixFilePermissions.asFileAttribute(java.nio.file.attribute.PosixFilePermissions.fromString("rw-------")))){
                        var content=java.nio.ByteBuffer.wrap((byte[])encode.invoke(null,synthetic));while(content.hasRemaining())channel.write(content);channel.force(true);
                    }
                    getLogger().info("QA STORAGE MARKER "+id);return true;
                }
                if(operation.equals("qa-marker-save")&&args.length==0){
                    player.saveData();
                    // Pinned Paper 26.3 test worlds only. No path argument and
                    // no arbitrary discovery or production save/force promise.
                    Path root=Path.of("").toRealPath();
                    Path directory=root.resolve("world/players/data");
                    Path file=directory.resolve(player.getUniqueId()+".dat");
                    if(!directory.toRealPath().equals(directory)||!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)
                            ||!file.toRealPath().equals(file)||Files.size(file)>16L*1024*1024)
                        throw new IllegalStateException("Unexpected disposable player data path");
                    try(var channel=java.nio.channels.FileChannel.open(file,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS)){channel.force(true);}
                    try(var channel=java.nio.channels.FileChannel.open(directory,StandardOpenOption.READ,LinkOption.NOFOLLOW_LINKS)){channel.force(true);}
                    String digest=HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
                    getLogger().info("QA MARKER SAVED "+digest);return true;
                }
            }catch(Throwable failure){fail(failure);return true;}
            return false;
        }

        if("mixed-client".equals(System.getProperty("chestflow.qa.phase"))&&sender==Bukkit.getConsoleSender()&&args.length==0&&Set.of("qa-mixed-setup","qa-mixed-start","qa-mixed-state","qa-mixed-unblock","qa-mixed-finish","qa-mixed-sample").contains(command.getName())){
            try{
                World w=Bukkit.getWorlds().getFirst();
                switch(command.getName()){
                    case "qa-mixed-setup" -> {mixedSetup(w);getLogger().info("QA MIXED SETUP");}
                    case "qa-mixed-start" -> {mixedStart();getLogger().info("QA MIXED START");}
                    case "qa-mixed-state" -> mixedState();
                    case "qa-mixed-sample" -> {mixedState();logScaleTimes("MIXED_LOADED");getLogger().info("QA MIXED SAMPLE");}
                    case "qa-mixed-unblock" -> {mixedUnblock();getLogger().info("QA MIXED UNBLOCK");}
                    case "qa-mixed-finish" -> {logScaleTimes("MIXED_END");call(plugin,"structural",new Class<?>[0]);getLogger().info("QA MIXED FINISH");}
                }
            }catch(Throwable e){fail(e);}return true;
        }
        if("lockdown-client".equals(System.getProperty("chestflow.qa.phase"))&&sender==Bukkit.getConsoleSender()&&args.length==0&&Set.of("qa-lockdown-seed","qa-lockdown-fault").contains(command.getName())){
            try{
                if(command.getName().equals("qa-lockdown-seed")){
                    playerFixtureLockdownSeed();
                }else{
                    Object original=field(plugin,"store");call(original,"close",new Class<?>[0]);
                    Path blocker=plugin.getDataFolder().toPath().resolve("qa-write-blocker");Files.writeString(blocker,"untouched blocker");
                    var constructor=original.getClass().getDeclaredConstructor(Path.class,java.util.logging.Logger.class);constructor.setAccessible(true);
                    Object failing=constructor.newInstance(blocker.resolve("state.yml"),plugin.getLogger());set(plugin,"store",failing);
                    boolean failed=false;try{call(failing,"flush",new Class<?>[]{String.class},"format: 1\n");}catch(InvocationTargetException expected){failed=true;}
                    if(!failed||!(boolean)call(failing,"failed",new Class<?>[0]))throw new IllegalStateException("Writer did not fail");
                    call(plugin,"observePersistenceFault",new Class<?>[0]);
                    if(!(boolean)field(plugin,"quarantined"))throw new IllegalStateException("Quarantine did not activate");
                    getLogger().info("QA LOCKDOWN FAULT OBSERVED");
                }
            }catch(Throwable failure){fail(failure);}return true;
        }
        if(command.getName().equals("qa-recovery-state")&&"recovery-inspect".equals(System.getProperty("chestflow.qa.phase"))&&sender==Bukkit.getConsoleSender()&&args.length==0){
            try{
                World w=Bukkit.getWorlds().getFirst();
                Object n=((Map<?,?>)field(catalog,"groups")).get(RECOVERY);
                Chest loot=(Chest)w.getBlockAt(6,90,2).getState();
                getLogger().info("QA RECOVERY STATE "+field(plugin,"quarantined")+" "+w.isChunkLoaded(2000,2000)+" "+(loot.getLootTable()!=null)+" "+count(inv(w.getBlockAt(2,90,2)),Material.DIAMOND)+" "+countAll(n,Material.EMERALD));
            }catch(Exception e){fail(e);}return true;
        }
        if("overflow-client".equals(System.getProperty("chestflow.qa.phase"))&&sender==Bukkit.getConsoleSender()){
            try{
                if(command.getName().equals("qa-overflow-seed")&&args.length==0){
                    Object source=qaOverflowGroup("OverflowSource");if(source==null||!virtual(source).isEmpty())return false;
                    for(int i=0;i<54;i++)virtual(source).setItem(i,new ItemStack(Material.DIAMOND,i==0?63:64));
                    call(plugin,"structural",new Class<?>[0]);getLogger().info("QA OVERFLOW SEEDED");return true;
                }
                if(command.getName().equals("qa-overflow-mode")&&args.length==1&&Set.of("veto","rewrite","target-change","raw-target","reload","resize","revoke","allow").contains(args[0])){
                    overflowMode=args[0];getLogger().info("QA OVERFLOW MODE "+overflowMode);return true;
                }
                if(command.getName().equals("qa-overflow-state")&&args.length==0){
                    Object source=qaOverflowGroup("OverflowSource"),target=source==null?null:((Map<?,?>)field(catalog,"groups")).get(field(source,"overflow"));
                    getLogger().info("QA OVERFLOW STATE "+(target==null?"none":field(target,"name"))+" "+overflowEvents+" "+overflowMode);return true;
                }
            }catch(Exception e){fail(e);return true;}
        }
        if(!command.getName().equals("qa-perm")&&Set.of("double-client","sign-client","editor-client","furnace-client","furnace-sign-client","browse-client","overflow-client").contains(System.getProperty("chestflow.qa.phase",""))&&sender instanceof org.bukkit.command.ConsoleCommandSender){
            try{
                World world=Bukkit.getWorlds().getFirst();
                if("browse-client".equals(System.getProperty("chestflow.qa.phase"))&&command.getName().equals("qa-browse-seed")&&args.length==0){
                    var a=Bukkit.getPlayerExact("QAOwning");var b=Bukkit.getPlayerExact("QAVisitor");
                    if(a==null||b==null||!((Map<?,?>)field(catalog,"groups")).isEmpty())return false;
                    for(int i=46;i>=0;i--)qaBrowseNetwork(a.getUniqueId(),"CHEST",String.format(Locale.ROOT,"Paged Rack %02d",i),false);
                    qaBrowseNetwork(a.getUniqueId(),"CHEST","Unrelated",false);
                    qaBrowseNetwork(a.getUniqueId(),"CRAFT","Paged Rack Craft",false);
                    qaBrowseNetwork(b.getUniqueId(),"CHEST","Paged Rack Private",false);
                    qaBrowseNetwork(b.getUniqueId(),"CHEST","Paged Rack Public",true);
                    call(plugin,"structural",new Class<?>[0]);getLogger().info("QA BROWSE SEEDED");return true;
                }
                if(Set.of("furnace-client","furnace-sign-client").contains(System.getProperty("chestflow.qa.phase"))){
                    if(command.getName().equals("qa-furnace")&&args.length==3){
                        int x=Integer.parseInt(args[0]),y=Integer.parseInt(args[1]),z=Integer.parseInt(args[2]);
                        if(!world.isChunkLoaded(x>>4,z>>4)||!(world.getBlockAt(x,y,z).getState() instanceof Furnace f))return false;
                        var pdc=f.getPersistentDataContainer();int grants=0;
                        for(String role:List.of("input","fuel","output"))if(pdc.has(new NamespacedKey(plugin,"furnace-"+role)))grants++;
                        int recipes=f.getRecipesUsed().values().stream().mapToInt(Integer::intValue).sum();
                        var i=f.getInventory();
                        getLogger().info("QA FURNACE "+x+" "+y+" "+z+" "+grants+" "+recipes+" "+count(i,Material.RAW_GOLD)+" "+count(i,Material.GOLD_INGOT)+" "+count(i,Material.COAL));return true;
                    }
                    if(command.getName().equals("qa-xp")&&args.length==1&&Set.of("QAOwning","QAVisitor").contains(args[0])){
                        var p=Bukkit.getPlayerExact(args[0]);if(p==null)return false;
                        getLogger().info("QA XP "+args[0]+" "+p.calculateTotalExperiencePoints()+" "+count(p.getInventory(),Material.GOLD_INGOT));return true;
                    }
                }
                if("editor-client".equals(System.getProperty("chestflow.qa.phase"))){
                    if(command.getName().equals("qa-item")&&args.length==5&&Set.of("QAOwning","QAVisitor").contains(args[0])){
                        var player=Bukkit.getPlayerExact(args[0]);int slot=Integer.parseInt(args[1]),amount=Integer.parseInt(args[3]);
                        Material material=Material.matchMaterial(args[2]);if(player==null||material==null||slot<0||slot>=36||amount<1||amount>64)return false;
                        player.getInventory().setItem(slot,qaItem(material,amount,args[4]));getLogger().info("QA ITEM "+args[0]+" "+slot);return true;
                    }
                    if(command.getName().equals("qa-view")&&args.length==3&&Set.of("QAOwning","QAVisitor").contains(args[0])){
                        var player=Bukkit.getPlayerExact(args[0]);Material m=Material.matchMaterial(args[1]);int slot=Integer.parseInt(args[2]);
                        if(player==null||m==null||slot<0)return false;var view=player.getOpenInventory();
                        ItemStack cursor=view.getCursor(),ghost=slot<view.getTopInventory().getSize()?view.getTopInventory().getItem(slot):null;
                        getLogger().info("QA VIEW "+args[0]+" "+m.name()+" "+(cursor!=null&&cursor.getType()==m?cursor.getAmount():0)+" "+count(player.getInventory(),m)+" "+(ghost!=null&&ghost.getType()==m?ghost.getAmount():0));return true;
                    }
                    if(command.getName().equals("qa-rawitem")&&args.length==7){
                        int x=Integer.parseInt(args[0]),y=Integer.parseInt(args[1]),z=Integer.parseInt(args[2]),slot=Integer.parseInt(args[3]),amount=Integer.parseInt(args[5]);
                        Material m=Material.matchMaterial(args[4]);if(m==null||amount<1||amount>64||!world.isChunkLoaded(x>>4,z>>4))return false;
                        Inventory i=inv(world.getBlockAt(x,y,z));if(slot<0||slot>=i.getSize())return false;
                        i.setItem(slot,qaItem(m,amount,args[6]));getLogger().info("QA RAWITEM "+x+" "+y+" "+z+" "+slot);return true;
                    }
                    if(command.getName().equals("qa-stockname")&&args.length==5){
                        int x=Integer.parseInt(args[0]),y=Integer.parseInt(args[1]),z=Integer.parseInt(args[2]);Material m=Material.matchMaterial(args[3]);
                        if(m==null||!world.isChunkLoaded(x>>4,z>>4))return false;
                        getLogger().info("QA STOCKNAME "+x+" "+y+" "+z+" "+m.name()+" "+args[4]+" "+qaCountNamed(inv(world.getBlockAt(x,y,z)),m,args[4]));return true;
                    }
                    if(command.getName().equals("qa-networkname")&&args.length==3){
                        Material m=Material.matchMaterial(args[1]);if(m==null)return false;
                        for(Object n:((Map<?,?>)field(catalog,"groups")).values())if(field(n,"name").equals(args[0])){
                            int total=0;for(Object page:(List<?>)call(n,"pages",new Class<?>[0]))total+=qaCountNamed((Inventory)page,m,args[2]);
                            getLogger().info("QA NETWORKNAME "+args[0]+" "+m.name()+" "+args[2]+" "+total);return true;
                        }return false;
                    }
                    if(command.getName().equals("qa-filter")&&args.length==3){
                        int x=Integer.parseInt(args[0]),y=Integer.parseInt(args[1]),z=Integer.parseInt(args[2]);
                        if(!world.isChunkLoaded(x>>4,z>>4))return false;
                        Class<?> f=plugin.getClass().getClassLoader().loadClass("de.exadious.chestflow.Filters");
                        Method read=f.getDeclaredMethod("readStored",Block.class);read.setAccessible(true);
                        List<?> rules=(List<?>)read.invoke(null,world.getBlockAt(x,y,z));StringBuilder info=new StringBuilder("QA FILTER "+x+" "+y+" "+z+" "+rules.size());
                        for(Object r:rules){ItemStack sample=(ItemStack)call(r,"sample",new Class<?>[0]);info.append(" ").append(sample.getType()).append(":").append(qaName(sample)).append(":").append(call(r,"deny",new Class<?>[0])).append(":").append(call(r,"family",new Class<?>[0]));}
                        getLogger().info(info.toString());return true;
                    }
                    if(command.getName().equals("qa-recipe")&&args.length==1){
                        for(Object n:((Map<?,?>)field(catalog,"groups")).values())if(field(n,"name").equals(args[0])){
                            ItemStack[] matrix=(ItemStack[])field(n,"recipe");
                            StringJoiner line=new StringJoiner(",");for(ItemStack stack:matrix)if(stack!=null&&!stack.getType().isAir())line.add(stack.getType()+":"+stack.getAmount());
                            getLogger().info("QA RECIPE "+args[0]+" "+line);return true;
                        }return false;
                    }
                }
                if("sign-client".equals(System.getProperty("chestflow.qa.phase"))&&command.getName().equals("qa-tag")&&args.length==2&&Set.of("QAOwning","QAVisitor").contains(args[0])){
                    var player=Bukkit.getPlayerExact(args[0]);if(player==null)return false;
                    ItemStack tag=new ItemStack(Material.NAME_TAG,2);var meta=tag.getItemMeta();
                    meta.displayName(net.kyori.adventure.text.Component.text(args[1]));tag.setItemMeta(meta);
                    player.getInventory().setItemInMainHand(tag);
                    getLogger().info("QA TAG "+args[0]+" "+args[1]);return true;
                }
                if("sign-client".equals(System.getProperty("chestflow.qa.phase"))&&command.getName().equals("qa-sign")&&args.length==3){
                    int x=Integer.parseInt(args[0]),y=Integer.parseInt(args[1]),z=Integer.parseInt(args[2]);
                    if(!world.isChunkLoaded(x>>4,z>>4)||!(world.getBlockAt(x,y,z).getState() instanceof Sign sign))return false;
                    var plain=net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
                    getLogger().info("QA SIGN "+x+" "+y+" "+z+" "+plain.serialize(sign.getSide(org.bukkit.block.sign.Side.FRONT).line(0))+"|"+plain.serialize(sign.getSide(org.bukkit.block.sign.Side.FRONT).line(1)));return true;
                }
                if(command.getName().equals("qa-stock")&&args.length==4){
                    int x=Integer.parseInt(args[0]),y=Integer.parseInt(args[1]),z=Integer.parseInt(args[2]);
                    if(!world.isChunkLoaded(x>>4,z>>4))return false;
                    Block block=world.getBlockAt(x,y,z);Material material=Material.matchMaterial(args[3]);if(material==null)return false;
                    Inventory inventory=block.getState() instanceof Chest chest?chest.getBlockInventory():inv(block);
                    getLogger().info("QA STOCK "+x+" "+y+" "+z+" "+material.name()+" "+count(inventory,material));return true;
                }
                if(command.getName().equals("qa-network")&&args.length==2){
                    Material material=Material.matchMaterial(args[1]);if(material==null)return false;
                    for(Object n:((Map<?,?>)field(catalog,"groups")).values())if(field(n,"name").equals(args[0])){
                        getLogger().info("QA NETWORK "+args[0]+" "+((Set<?>)field(n,"nodes")).size()+" "+material.name()+" "+countAll(n,material));return true;
                    }
                    getLogger().info("QA NETWORK "+args[0]+" missing");return true;
                }
                if(command.getName().equals("qa-break")&&args.length==4&&Set.of("QAOwning","QAVisitor").contains(args[0])){
                    var player=Bukkit.getPlayerExact(args[0]);int x=Integer.parseInt(args[1]),y=Integer.parseInt(args[2]),z=Integer.parseInt(args[3]);
                    if(player==null||!world.isChunkLoaded(x>>4,z>>4))return false;
                    boolean broken=player.breakBlock(world.getBlockAt(x,y,z));getLogger().info("QA BREAK "+args[0]+" "+x+" "+y+" "+z+" "+broken);return true;
                }
            }catch(Exception e){fail(e);return true;}
            return false;
        }
        if(!Set.of("permission-client","editor-client").contains(System.getProperty("chestflow.qa.phase",""))||!(sender instanceof org.bukkit.command.ConsoleCommandSender)
                ||args.length!=3||!Set.of("QAOwning","QAVisitor").contains(args[0])||!args[1].matches("chestflow[.][a-z0-9.]+")
                ||!Set.of("true","false","unset").contains(args[2]))return false;
        org.bukkit.entity.Player player=Bukkit.getPlayerExact(args[0]);if(player==null)return false;
        var attachment=qaPermissions.computeIfAbsent(player.getUniqueId(),id->player.addAttachment(this));
        if(args[2].equals("unset"))attachment.unsetPermission(args[1]);else attachment.setPermission(args[1],Boolean.parseBoolean(args[2]));
        getLogger().info("QA PERMISSION "+args[0]+" "+args[1]+" "+args[2]+" effective="+player.hasPermission(args[1]));
        return true;
    }
    @Override public void onEnable(){getServer().getScheduler().runTaskLater(this,this::begin,20);}
    private Object field(Object o,String name)throws Exception{Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);}
    private void set(Object o,String name,Object v)throws Exception{Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);f.set(o,v);}
    private Object call(Object o,String method,Class<?>[] args,Object... vals)throws Exception{Method m=o.getClass().getDeclaredMethod(method,args);m.setAccessible(true);return m.invoke(o,vals);}
    /** QA-only deterministic external process-kill barrier. No test hooks in the production JAR;
     * this invokes the actual executor with its ordinary validating callback interface. */
    private void qaExecuteAtBarrier(org.bukkit.entity.Player player,Object vault,String direction,String barrier)throws Exception{
        if(!Set.of("deposit","withdraw").contains(direction)||!Bukkit.isPrimaryThread()||Bukkit.getOnlinePlayers().size()!=1
                ||!player.getInventory().isEmpty()||!virtual(vault).isEmpty()||!virtual(vault).getViewers().isEmpty())
            throw new IllegalStateException("Unexpected disposable executor participants");
        int stopAt=switch(barrier){case "baseline"->3;case "intent"->4;case "storage"->5;case "both"->6;case "receipt"->7;case "removed"->8;default->throw new IllegalArgumentException("Unknown QA barrier");};
        if(direction.equals("deposit"))player.getInventory().setItem(0,qaMarkerItem(16));else virtual(vault).setItem(0,qaMarkerItem(16));
        ClassLoader loader=plugin.getClass().getClassLoader();
        Class<?> planType=loader.loadClass("de.exadious.chestflow.RecoveryTransferPlan");
        Class<?> planDirection=loader.loadClass(planType.getName()+"$Direction");
        Object enumDirection=Arrays.stream(planDirection.getEnumConstants()).filter(x->x.toString().equalsIgnoreCase(direction)).findFirst().orElseThrow();
        Method factory=planType.getDeclaredMethod("plan",planDirection,int.class,int.class,ItemStack[].class,ItemStack[].class);factory.setAccessible(true);
        Object plan=factory.invoke(null,enumDirection,0,0,player.getInventory().getStorageContents(),virtual(vault).getStorageContents());
        Class<?> executor=loader.loadClass("de.exadious.chestflow.RecoveryControlledTransfer");
        Class<?> guardType=loader.loadClass(executor.getName()+"$Guard"),ackType=loader.loadClass(executor.getName()+"$CatalogAck");
        Object[] operation={null};int[] calls={0};
        Object guard=Proxy.newProxyInstance(loader,new Class<?>[]{guardType},(proxy,method,values)->{
            if(!method.getName().equals("validate"))throw new IllegalStateException("Unexpected QA callback");
            if(!Bukkit.isPrimaryThread()||!player.isOnline()||Bukkit.getOnlinePlayers().size()!=1||!virtual(vault).getViewers().isEmpty())
                throw new java.io.IOException("QA participant guard changed");
            if(++calls[0]==stopAt){
                Object tx=field(operation[0],"tx");
                getLogger().info("QA EXECUTOR BARRIER "+direction+" "+barrier+" "+tx);
                // Only this test-only process is killed externally by the QA launcher.
                new java.util.concurrent.CountDownLatch(1).await();
                throw new IllegalStateException("QA barrier unexpectedly resumed");
            }
            return null;
        });
        Object ack=Proxy.newProxyInstance(loader,new Class<?>[]{ackType},(proxy,method,values)->{
            if(!method.getName().equals("acknowledged"))throw new IllegalStateException("Unexpected QA ack");
            set(plugin,"previous",values[0]);set(plugin,"dirty",false);return null;
        });
        Object store=field(plugin,"store");Path data=(Path)field(plugin,"data");
        Path playerFile=Path.of("").toRealPath().resolve("world/players/data").resolve(player.getUniqueId()+".dat");
        var constructor=executor.getDeclaredConstructor(Plugin.class,Path.class,Path.class,store.getClass(),catalog.getClass(),vault.getClass(),int.class,
                org.bukkit.entity.Player.class,planType,guardType,ackType);constructor.setAccessible(true);
        operation[0]=constructor.newInstance(plugin,data,playerFile,store,catalog,vault,0,player,plan,guard,ack);
        set(plugin,"controlledTransferActive",true);set(plugin,"ready",false);set(plugin,"quarantined",true);
        call(operation[0],"execute",new Class<?>[0]);
        throw new IllegalStateException("QA process passed its requested crash barrier");
    }
    private void check(boolean ok,String name){if(!ok)throw new IllegalStateException(name);passes++;getLogger().info("QA PASS "+name);}
    private void fail(Throwable ex){getLogger().log(java.util.logging.Level.SEVERE,"QA FAIL",ex);Bukkit.shutdown();}
    private int count(Inventory i,Material m){int total=0;for(ItemStack s:i.getStorageContents())if(s!=null&&s.getType()==m)total+=s.getAmount();return total;}
    private Inventory inv(Block b){return ((Container)b.getState()).getInventory();}
    private Inventory virtual(Object n)throws Exception{return (Inventory)field(n,"inventory");}
    private Inventory page(Object n,int index)throws Exception{return (Inventory)call(n,"page",new Class<?>[]{int.class},index);}
    private void resize(Object n,int pages)throws Exception{call(n,"resize",new Class<?>[]{int.class},pages);}
    @SuppressWarnings("unchecked") private int countAll(Object n,Material m)throws Exception{
        int total=0;for(Inventory page:(List<Inventory>)call(n,"pages",new Class<?>[0]))total+=count(page,m);return total;
    }
    @SuppressWarnings({"unchecked","rawtypes"})
    private Object make(UUID id,String type,String name)throws Exception{
        Object value=Enum.valueOf((Class<? extends Enum>)kind,type);
        Constructor<?> c=network.getDeclaredConstructor(UUID.class,UUID.class,kind,String.class);c.setAccessible(true);
        var g=c.newInstance(id,OWNER,value,name);
        call(catalog,"add",new Class<?>[]{network},g);return g;
    }
    @SuppressWarnings("unchecked")
    private void qaBrowseNetwork(UUID owner,String type,String name,boolean publiclyAccessible)throws Exception{
        Object value=Enum.valueOf((Class<? extends Enum>)kind,type);
        Constructor<?> c=network.getDeclaredConstructor(UUID.class,UUID.class,kind,String.class);c.setAccessible(true);
        var g=c.newInstance(UUID.randomUUID(),owner,value,name);set(g,"publiclyAccessible",publiclyAccessible);
        call(catalog,"add",new Class<?>[]{network},g);
    }
    @SuppressWarnings("unchecked")
    private void playerFixtureLockdownSeed()throws Exception{
        var a=Bukkit.getPlayerExact("QAOwning");var b=Bukkit.getPlayerExact("QAVisitor");
        if(a==null||b==null||!((Map<?,?>)field(catalog,"groups")).isEmpty())throw new IllegalStateException("Unexpected lockdown fixture");
        World w=Bukkit.getWorlds().getFirst();Block node=w.getBlockAt(10,80,2);node.setType(Material.BARREL);
        Object n=makeOwned(RECOVERY,a.getUniqueId(),"CHEST","LockdownVault");attach(n,node);
        ((Set<UUID>)field(n,"members")).add(b.getUniqueId());virtual(n).setItem(0,new ItemStack(Material.DIAMOND,16));
        call(plugin,"structural",new Class<?>[0]);w.save();
        getLogger().info("QA LOCKDOWN SEEDED");
    }
    private void recoverySeed(World w)throws Exception{
        Object n=make(RECOVERY,"CHEST","Recovery Fixture");
        resize(n,2);page(n,1).setItem(0,new ItemStack(Material.EMERALD,13));
        for(int x=2;x<=6;x++){
            Block b=w.getBlockAt(x,90,2);b.setType(x==4||x==6?Material.CHEST:Material.BARREL);attach(n,b);
        }
        inv(w.getBlockAt(2,90,2)).setItem(0,new ItemStack(Material.DIAMOND,5));
        Chest locked=(Chest)w.getBlockAt(4,90,2).getState();locked.setLock("QA lock");locked.update();
        w.getBlockAt(5,90,2).setType(Material.STONE);
        Chest loot=(Chest)w.getBlockAt(6,90,2).getState();
        loot.setLootTable(Objects.requireNonNull(Bukkit.getLootTable(NamespacedKey.minecraft("chests/simple_dungeon"))));loot.update();
        for(int z=3;z<=4;z++)for(int x=2;x<=13;x++){
            Block b=w.getBlockAt(x,90,z);b.setType(Material.BARREL);attach(n,b);
        }
        Constructor<?> nc=node.getDeclaredConstructor(UUID.class,int.class,int.class,int.class);nc.setAccessible(true);
        call(catalog,"attach",new Class<?>[]{network,node},n,nc.newInstance(w.getUID(),32000,90,32000));
        call(catalog,"attach",new Class<?>[]{network,node},n,nc.newInstance(RECOVERY_MISSING,0,90,0));
        call(catalog,"attach",new Class<?>[]{network,node},n,nc.newInstance(w.getUID(),2,1000,2));
        Object crafted=make(UUID.fromString("4259f351-4d15-445b-bccc-666666666692"),"CRAFT","Recovery Craft");
        Block table=w.getBlockAt(2,90,5);table.setType(Material.CRAFTING_TABLE);attach(crafted,table);
        call(plugin,"structural",new Class<?>[0]);
        w.save();
        check(!w.isChunkLoaded(2000,2000),"Unloaded recovery fixture is not forced into memory");
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"chestflow recovery list");
        getLogger().info("QA READY RECOVERY_SEED");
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
    private String qaInventoryFingerprint(ItemStack[] contents)throws Exception{
        ItemStack[] normalized=new ItemStack[contents.length];
        for(int i=0;i<contents.length;i++)if(contents[i]!=null&&!contents[i].getType().isAir())normalized[i]=contents[i].clone();
        byte[] serialized=ItemStack.serializeItemsAsBytes(normalized);
        ItemStack[] decoded=ItemStack.deserializeItemsFromBytes(serialized);
        if(decoded.length!=normalized.length)throw new IllegalStateException("Inventory codec changed slot count");
        for(int i=0;i<decoded.length;i++){
            ItemStack item=decoded[i];if(item!=null&&item.getType().isAir())item=null;
            if(!Objects.equals(normalized[i],item))throw new IllegalStateException("Inventory codec changed exact stack at "+i);
        }
        // Candidate fingerprint only: stable serialization on this fixture
        // does not establish a canonical codec for all components/versions.
        return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(serialized));
    }
    private ItemStack qaMarkerItem(int count){
        ItemStack item=new ItemStack(Material.DIAMOND,count);var meta=item.getItemMeta();
        meta.displayName(net.kyori.adventure.text.Component.text("QA Recovery Witness"));
        meta.lore(List.of(net.kyori.adventure.text.Component.text("Exact metadata fixture")));
        meta.getPersistentDataContainer().set(new NamespacedKey(this,"transfer-item"),PersistentDataType.STRING,"fixture");
        item.setItemMeta(meta);return item;
    }
    private ItemStack qaItem(Material m,int count,String name){
        ItemStack item=new ItemStack(m,count);if(!name.equals("-")){var meta=item.getItemMeta();meta.displayName(net.kyori.adventure.text.Component.text(name));item.setItemMeta(meta);}return item;
    }
    private String qaName(ItemStack item){
        if(!item.hasItemMeta()||!item.getItemMeta().hasDisplayName())return "-";
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(item.getItemMeta().displayName());
    }
    private int qaCountNamed(Inventory i,Material m,String name){
        int total=0;for(ItemStack item:i.getStorageContents())if(item!=null&&item.getType()==m&&qaName(item).equals(name))total+=item.getAmount();return total;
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
            if(phase.equals("mixed-client")){getLogger().info("QA READY MIXED_CLIENT");return;}
            if(phase.equals("recovery-seed")){recoverySeed(w);return;}
            if(phase.equals("recovery-inspect")){getLogger().info("QA READY RECOVERY_INSPECT");return;}
            if(phase.equals("lockdown-client")){getLogger().info("QA READY LOCKDOWN_CLIENT");return;}
            if(phase.equals("golem")){golemPhase(w);return;}
            if(phase.equals("golem-life")){golemLifePhase(w,false);return;}
            if(phase.equals("golem-life-restart")){golemLifePhase(w,true);return;}
            if(phase.equals("cart")){cartPhase(w);return;}
            if(phase.equals("boosted")){boostedPhase(w);return;}
            if(phase.equals("scale")){scalePhase(w);return;}
            if(phase.equals("depot")){depotPhase(w,false);return;}
            if(phase.equals("depot-restart")){depotPhase(w,true);return;}
            if(phase.equals("variants")){variantsPhase(w);return;}
            if(phase.equals("migration")){migrationPhase(w,false);return;}
            if(phase.equals("migration-restart")){migrationPhase(w,true);return;}
            if(phase.equals("migration-pair")){migrationPairPhase(w,false);return;}
            if(phase.equals("migration-pair-restart")){migrationPairPhase(w,true);return;}
            if(phase.equals("structural-failure")){persistenceFailurePhase(w,false);return;}
            if(phase.equals("periodic-failure")){persistenceFailurePhase(w,true);return;}
            if(phase.equals("fallback-failure")){fallbackFailurePhase(w);return;}
            if(phase.equals("feature-lifecycle")){featurePhase(w);return;}
            if(phase.equals("block-protection")){blockProtectionPhase(w);return;}
            if(phase.equals("silk-life")){silkLifePhase(w);return;}
            if(phase.equals("permission-client")){getLogger().info("QA READY PERMISSION_CLIENT");return;}
            if(phase.equals("double-client")){getLogger().info("QA READY DOUBLE_CLIENT");return;}
            if(phase.equals("editor-client")){getLogger().info("QA READY EDITOR_CLIENT");return;}
            if(phase.equals("furnace-client")){getLogger().info("QA READY FURNACE_CLIENT");return;}
            if(phase.equals("browse-client")){getLogger().info("QA READY BROWSE_CLIENT");return;}
            if(phase.equals("overflow-client")){overflowClientPhase(w);getLogger().info("QA READY OVERFLOW_CLIENT");return;}
            if(phase.equals("player-marker-probe")||phase.equals("player-marker-restart")||phase.equals("controlled-executor-probe")||phase.equals("controlled-executor-restart")){
                getLogger().info("QA READY PLAYER_MARKER");return;
            }
            if(phase.equals("sign-client")||phase.equals("furnace-sign-client")){
                // A late protection/plugin veto or rewrite must invalidate an already queued sign action.
                // Registered after production listeners; no normal production data or events use this harness.
                getServer().getPluginManager().registerEvents(new Listener(){
                    @EventHandler(priority=EventPriority.LOWEST,ignoreCancelled=true)
                    public void deferredSignChange(org.bukkit.event.block.SignChangeEvent event){
                        if(!Set.of("QAOwning","QAVisitor").contains(event.getPlayer().getName()))return;
                        var plain=net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
                        String name=plain.serialize(event.line(1));
                        if(plain.serialize(event.line(0)).equals("[FurnaceLink]"))name=plain.serialize(event.line(2));
                        final String editedName=name;
                        if(name.equals("SignLateRemoved")||name.equals("FurnaceRemoved"))getServer().getScheduler().runTask(RealPaperHarness.this,()->{
                            event.getBlock().setType(Material.AIR);getLogger().info("QA SIGN REMOVED "+editedName);
                        });
                        if(name.equals("SignLateTeleport")||name.equals("FurnaceTeleport"))getServer().getScheduler().runTask(RealPaperHarness.this,()->{
                            var player=event.getPlayer();player.teleport(player.getLocation().add(16,0,0));getLogger().info("QA SIGN TELEPORTED "+editedName);
                        });
                    }
                    @EventHandler(priority=EventPriority.MONITOR)
                    public void lateSign(org.bukkit.event.block.SignChangeEvent event){
                        if(!Set.of("QAOwning","QAVisitor").contains(event.getPlayer().getName()))return;
                        var plain=net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
                        String name=plain.serialize(event.line(1));
                        if(plain.serialize(event.line(0)).equals("[FurnaceLink]")){
                            String furnaceName=plain.serialize(event.line(2));
                            if(furnaceName.equals("FurnaceVeto")){event.setCancelled(true);getLogger().info("QA LATE VETO "+furnaceName);}
                            if(furnaceName.equals("FurnaceRewrite")){event.line(2,net.kyori.adventure.text.Component.text("ChangedByPlugin"));getLogger().info("QA LATE REWRITE "+furnaceName);}
                            return;
                        }
                        if(name.equals("SignLateVeto")){event.setCancelled(true);getLogger().info("QA LATE VETO "+name);}
                        if(name.equals("SignLateRewrite")){event.line(1,net.kyori.adventure.text.Component.text("ChangedByPlugin"));getLogger().info("QA LATE REWRITE "+name);}
                    }
                },this);
                getLogger().info(phase.equals("furnace-sign-client")?"QA READY FURNACE_SIGN_CLIENT":"QA READY SIGN_CLIENT");return;
            }

            if(phase.equals("remainders")){remainderPhase(w,false);return;}
            if(phase.equals("remainders-restart")){remainderPhase(w,true);return;}
            if(phase.equals("filter-conveyor")){conveyorPhase(w);return;}
            if(phase.equals("craft-profile")){craftProfilePhase(w);return;}
            if(phase.equals("pages")){pagesPhase(w);return;}
            if(phase.equals("furnace")){furnacePhase(w);return;}
            if(phase.equals("filter-overflow")){filterOverflowPhase(w);return;}
            if(phase.equals("batch")){batchPhase(w);return;}
            if(phase.equals("golem-multi")){multiGolemPhase(w);return;}
            if(phase.equals("abrupt-stop")||phase.equals("quarantine")){
                Map<UUID,Object> groups=(Map<UUID,Object>)field(catalog,"groups");chest=groups.get(CHEST);
                check(chest!=null,"Known network loaded");
                Object persistedBatch=groups.get(BATCH);check(persistedBatch!=null&&(int)field(persistedBatch,"minimumCraftOutput")==5,"Craft batch output threshold restored on restart");
                Object source=groups.get(OVERFLOW_SRC);
                Object variant=groups.get(VARIANTS);Object savedVariant=field(variant,"recipeVariants");
                check(savedVariant!=null&&call(savedVariant,"key",new Class<?>[0]).equals(new NamespacedKey(this,"variant_shaped"))&&call(savedVariant,"result",new Class<?>[0]).equals(new ItemStack(Material.QUARTZ,2)),"Custom recipe variant key and exact result persisted without requiring recipe registered at startup");
                Object boosted=groups.get(BOOST);
                check(boosted!=null&&(int)field(boosted,"hopperRate")==8&&countAll(boosted,Material.IRON_INGOT)==2,"Boosted hopper rate and items restored");
                Object paged=groups.get(PAGES);
                check(paged!=null&&(int)call(paged,"pageCount",new Class<?>[0])==3&&count(page(paged,2),Material.EMERALD)==7&&count(page(paged,2),Material.DIAMOND)==5,"Three storage pages and last-page contents restored exactly");
                check(countAll(paged,Material.DIRT)==108*64,"More than 54 occupied stacks restored intact");
                Object pagedCraft=groups.get(PAGES_CRAFT_OUTPUT);
                check(pagedCraft!=null&&count(page(pagedCraft,0),Material.OAK_PLANKS)==64&&count(page(pagedCraft,1),Material.OAK_PLANKS)==64,"Atomic multi-page craft outputs restored");
                w.setChunkForceLoaded(1,1,true);
                Block persistedFurnace=w.getBlockAt(20,85,20);
                check(persistedFurnace.getState() instanceof Furnace && (OWNER+":"+FURNACE_INPUT).equals(((TileState)persistedFurnace.getState()).getPersistentDataContainer().get(new NamespacedKey(plugin,"furnace-input"),PersistentDataType.STRING)),"Furnace input grant restored from persistent block data");
                check(groups.containsKey(FURNACE_OUTPUT)&&count(virtual(groups.get(FURNACE_OUTPUT)),Material.IRON_INGOT)==1&&count(virtual(groups.get(FURNACE_OUTPUT)),Material.BUCKET)==1,"Smelted output and fuel bucket restored exactly");
                check((boolean)call(catalog,"partyAccess",new Class<?>[]{network,UUID.class},source,PARTY_MEMBER)&&!(boolean)call(catalog,"partyAccess",new Class<?>[]{network,UUID.class},groups.get(OVERFLOW_DST),PARTY_MEMBER),"Persisted scoped party grants only the selected network");
                var known=Bukkit.getServer().getCommandMap().getKnownCommands();
                check(known.get("ac")!=plugin.getServer().getPluginCommand("autocraft")&&!known.containsKey(plugin.getName().toLowerCase(Locale.ROOT)+":ac"),"Disabled /ac alias and its namespaced form are absent after restart");
                check(known.get("autocraft")==plugin.getServer().getPluginCommand("autocraft")&&Bukkit.getServer().getPluginCommand("autocraft")!=null,"Canonical autocraft remains registered");
                check(source!=null&&OVERFLOW_DST.equals(field(source,"overflow")),"Overflow target restored using stable network ID");
                Map<UUID,Object> filterGroups=(Map<UUID,Object>)field(catalog,"filterGroups");
                check(filterGroups.containsKey(FILTER_GROUP)&&((Set<?>)field(filterGroups.get(FILTER_GROUP),"materials")).contains(Material.IRON_INGOT),"Named group ID and material set restored");
                TileState persistedHopper=(TileState)w.getBlockAt(4,84,11).getState();
                check((FILTER_GROUP+":"+OWNER+":allow").equals(persistedHopper.getPersistentDataContainer().get(Objects.requireNonNull(NamespacedKey.fromString("exadious_chestflow:filter-group")),PersistentDataType.STRING)),"Hopper group binding restored from physical block state");
                check(Files.isRegularFile(plugin.getDataFolder().toPath().resolve("state.running")),"Persistent dirty-session marker present");
                if(phase.equals("abrupt-stop")){
                    check((boolean)field(plugin,"ready")&&!(boolean)field(plugin,"quarantined"),"Clean predecessor allows normal start");
                    Block fresh=w.getBlockAt(14,90,14);fresh.setType(Material.BARREL);
                    Object newlyLinked=make(STRUCTURAL,"CHEST","QA Immediately Durable");attach(newlyLinked,fresh);
                    virtual(newlyLinked).setItem(0,new ItemStack(Material.EMERALD,9));
                    call(plugin,"structural",new Class<?>[0]);
                    Constructor<?> constructor=catalog.getClass().getDeclaredConstructor();constructor.setAccessible(true);Object disk=constructor.newInstance();
                    call(disk,"load",new Class<?>[]{Path.class},plugin.getDataFolder().toPath().resolve("state.yml"));
                    Object restored=((Map<?,?>)field(disk,"groups")).get(STRUCTURAL);
                    check(restored!=null&&count(virtual(restored),Material.EMERALD)==9&&((Set<?>)field(restored,"nodes")).size()==1,"Structural change and its contained items durable immediately before returning, without async wait");
                    // The launcher alone sends SIGKILL to this isolated process.
                    getLogger().info("QA READY FOR ABRUPT STOP");
                    return;
                }
                check((boolean)field(plugin,"quarantined")&&!(boolean)field(plugin,"ready"),"Unclean predecessor enters quarantine");
                Object restoredImmediately=groups.get(STRUCTURAL);check(restoredImmediately!=null&&count(virtual(restoredImmediately),Material.EMERALD)==9&&((Set<?>)field(restoredImmediately,"nodes")).size()==1,"Immediately committed new node and its items known after SIGKILL");
                incoming=w.getBlockAt(2,80,1);
                check(incoming.getType()==Material.HOPPER,"Known physical hopper restored");
                grant(incoming,CHEST,true);inv(incoming).setItem(0,new ItemStack(Material.EMERALD,5));
                int before=count(virtual(chest),Material.EMERALD);
                Block standaloneHopper=w.getBlockAt(12,84,11),standaloneSource=w.getBlockAt(12,85,11);
                standaloneHopper.setType(Material.HOPPER);standaloneSource.setType(Material.CHEST);w.getBlockAt(12,83,11).setType(Material.STONE);
                TileState standalone=(TileState)standaloneHopper.getState();standalone.getPersistentDataContainer().set(Objects.requireNonNull(NamespacedKey.fromString("exadious_chestflow:filter-group")),PersistentDataType.STRING,FILTER_GROUP+":"+OWNER+":allow");standalone.update();
                inv(standaloneSource).setItem(0,new ItemStack(Material.IRON_INGOT,3));
                Bukkit.getScheduler().runTaskLater(this,()->{
                    try{
                        check(count(inv(incoming),Material.EMERALD)==5,"Authorized native hopper cannot insert during quarantine");
                        check(count(inv(standaloneSource),Material.IRON_INGOT)==3&&count(inv(standaloneHopper),Material.IRON_INGOT)==0,"Standalone named-filter hopper stays closed during quarantine");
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
                check(count(virtual(chest),Material.OAK_SIGN)==12,"All twelve hopper-inserted signs survive actual clean restart");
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
    /** Same 128-node synthetic scenario used against the published Alpha 14. */
    private void mixedSetup(World w)throws Exception{
        if(mixedShared!=null)throw new IllegalStateException("Mixed fixture already seeded");
        var a=Bukkit.getPlayerExact("QAOwning");var b=Bukkit.getPlayerExact("QAVisitor");
        if(a==null||b==null)throw new IllegalStateException("Mixed fixture requires both native clients");
        plugin.getConfig().set("work-per-tick",64);
        plugin.getConfig().set("automation-interval-ticks",8);
        for(int i=0;i<64;i++){
            int x=4+(i%8)*4,z=4+(i/8)*4;w.setChunkForceLoaded(x>>4,z>>4,true);w.setChunkForceLoaded((x+1)>>4,z>>4,true);
            boolean boost=i>=32;int amount=boost?320:128;
            UUID id=new UUID(0x6d6978L,i+1L);Object n=make(id,"CHEST","Mixed Conveyor "+i);set(n,"hopperRate",boost?8:1);
            Block link=w.getBlockAt(x,85,z),in=w.getBlockAt(x+1,85,z),out=w.getBlockAt(x,84,z);
            link.setType(Material.BARREL);attach(n,link);in.setType(Material.HOPPER);out.setType(Material.HOPPER);w.getBlockAt(x,83,z).setType(Material.STONE);
            var direction=(org.bukkit.block.data.Directional)in.getBlockData();direction.setFacing(BlockFace.WEST);in.setBlockData(direction);
            for(int j=0;j<amount/64;j++)inv(in).setItem(j,new ItemStack(Material.IRON_INGOT,64));
            mixedPorts.add(new MixedPort(n,id,link,in,out,amount,boost));
        }
        for(int i=0;i<6;i++){
            int x=2+i*4,z=3;
            Object source=make(UUID.randomUUID(),"CHEST","Mixed Source "+i),out=make(UUID.randomUUID(),"CHEST","Mixed Result "+i),craft=make(UUID.randomUUID(),"CRAFT","Mixed Crafter "+i);
            resize(source,2);resize(out,2);boolean blocked=i>=3;
            Block table=w.getBlockAt(x,90,z),input=w.getBlockAt(x,91,z),output=w.getBlockAt(x,89,z);
            table.setType(Material.CRAFTING_TABLE);input.setType(Material.BARREL);output.setType(Material.BARREL);
            attach(source,input);attach(out,output);attach(craft,table);w.getBlockAt(x+1,90,z).setType(Material.AIR);
            page(source,1).setItem(53,new ItemStack(Material.OAK_LOG,64));
            if(blocked)for(int p=0;p<2;p++)for(int slot=0;slot<54;slot++)page(out,p).setItem(slot,new ItemStack(Material.DIRT,64));
            ItemStack[] recipe=new ItemStack[9];recipe[0]=new ItemStack(Material.OAK_LOG);set(craft,"recipe",recipe);
            mixedCrafters.add(new MixedCraft(source,out,table,blocked));
        }
        mixedShared=makeOwned(UUID.randomUUID(),a.getUniqueId(),"CHEST","MixedShared");resize(mixedShared,2);
        Block shared=w.getBlockAt(2,80,2);shared.setType(Material.BARREL);attach(mixedShared,shared);
        for(int i=0;i<12;i++)page(mixedShared,1).setItem(i,new ItemStack(Material.DIAMOND,16));
        call(plugin,"structural",new Class<?>[0]);
    }
    private void mixedStart()throws Exception{
        if(mixedShared==null||mixedStarted)throw new IllegalStateException("Invalid mixed start");
        mixedState();logScaleTimes("MIXED_BASELINE");
        for(MixedPort p:mixedPorts){grant(p.input(),p.id(),true);grant(p.output(),p.id(),true);}
        for(MixedCraft c:mixedCrafters){Block table=c.table();table.getRelative(BlockFace.EAST).setType(Material.REDSTONE_BLOCK);}
        mixedStarted=true;
        for(MixedCraft c:mixedCrafters){
            Block t=c.table();getLogger().info("QA MIXED POWER "+t.getLocation()+" "+(t.isBlockPowered()||t.isBlockIndirectlyPowered())+" INPUT "+t.getRelative(BlockFace.UP).getType()+" OUTPUT "+t.getRelative(BlockFace.DOWN).getType());
        }
    }
    private void mixedUnblock(){
        if(!mixedStarted||mixedUnblocked)throw new IllegalStateException("Invalid mixed unblock");
        for(MixedCraft c:mixedCrafters)if(c.blocked())try{page(c.output(),0).setItem(0,new ItemStack(Material.OAK_PLANKS,60));}catch(Exception e){throw new IllegalStateException(e);}
        mixedUnblocked=true;
    }
    private void mixedState()throws Exception{
        if(mixedShared==null)throw new IllegalStateException("Mixed fixture missing");
        int nativeOut=0,boostOut=0,activeOut=0,blockedOut=0;
        for(MixedPort p:mixedPorts){
            int input=count(inv(p.input()),Material.IRON_INGOT),storage=countAll(p.group(),Material.IRON_INGOT),output=count(inv(p.output()),Material.IRON_INGOT);
            if(input+storage+output!=p.expected()||!inv(p.link()).isEmpty())throw new IllegalStateException("Mixed port conservation failed "+p.id()+" "+input+"/"+storage+"/"+output);
            if(p.boosted())boostOut+=output;else nativeOut+=output;
        }
        for(MixedCraft c:mixedCrafters){
            int logs=countAll(c.source(),Material.OAK_LOG),planks=countAll(c.output(),Material.OAK_PLANKS),dirt=countAll(c.output(),Material.DIRT);
            if(c.blocked()){
                if(!mixedUnblocked){if(logs!=64||planks!=0||dirt!=108*64)throw new IllegalStateException("Blocked mixed crafter changed stock");}
                else if((logs!=64||planks!=60)&&(logs!=63||planks!=64)||dirt!=107*64)throw new IllegalStateException("Unblocked mixed crafter exceeded exactly one recipe");
                blockedOut+=planks;
            }else{
                if(logs*4+planks!=256||dirt!=0)throw new IllegalStateException("Mixed active craft conservation failed");
                activeOut+=planks;
            }
        }
        var a=Bukkit.getPlayerExact("QAOwning");var b=Bukkit.getPlayerExact("QAVisitor");if(a==null||b==null)throw new IllegalStateException("Mixed player disconnected");
        int av=count(a.getInventory(),Material.DIAMOND),bv=count(b.getInventory(),Material.DIAMOND),sv=countAll(mixedShared,Material.DIAMOND);
        // No cursor interaction in this phase: only native shift-clicks.
        if(av+bv+sv!=192)throw new IllegalStateException("Shared diamond conservation failed "+av+"/"+bv+"/"+sv);
        getLogger().info("QA MIXED STATE "+nativeOut+" "+boostOut+" "+activeOut+" "+blockedOut+" "+av+" "+bv+" "+sv);
    }
    private void scalePhase(World w)throws Exception{
        int groups=128,rounds=8;
        List<Object> networks=new ArrayList<>();
        List<Block> links=new ArrayList<>(),inputs=new ArrayList<>(),outputs=new ArrayList<>();
        List<UUID> ids=new ArrayList<>();
        plugin.getConfig().set("work-per-tick",64);
        plugin.getConfig().set("automation-interval-ticks",8);
        for(int i=0;i<groups;i++){
            int x=4+(i%16)*4,z=4+(i/16)*4;
            w.setChunkForceLoaded(x>>4,z>>4,true);w.setChunkForceLoaded((x+1)>>4,z>>4,true);
            UUID id=new UUID(0x5ca1eL,i+1L);ids.add(id);
            Object n=make(id,"CHEST","Scale "+i);networks.add(n);set(n,"hopperRate",8);
            Block link=w.getBlockAt(x,85,z),in=w.getBlockAt(x+1,85,z),out=w.getBlockAt(x,84,z);
            links.add(link);inputs.add(in);outputs.add(out);
            link.setType(Material.BARREL);attach(n,link);in.setType(Material.HOPPER);out.setType(Material.HOPPER);
            w.getBlockAt(x,83,z).setType(Material.STONE);
            var direction=(org.bukkit.block.data.Directional)in.getBlockData();
            direction.setFacing(BlockFace.WEST);in.setBlockData(direction);
            inv(in).setItem(0,new ItemStack(Material.IRON_INGOT,16));
        }
        call(plugin,"structural",new Class<?>[0]);
        check(((Map<?,?>)field(catalog,"blocks")).size()==groups,"128 linked nodes exceed configured 64-node per-tick budget");
        Bukkit.getScheduler().runTaskLater(this,()->{
            try{
                for(int i=0;i<groups;i++)if(count(inv(inputs.get(i)),Material.IRON_INGOT)!=16||countAll(networks.get(i),Material.IRON_INGOT)!=0||count(inv(outputs.get(i)),Material.IRON_INGOT)!=0)
                    throw new IllegalStateException("Unauthorized transfer at node "+i);
                check(true,"All 128 ungranted ports retain their items");
                logScaleTimes("BASELINE");
                for(int i=0;i<groups;i++){grant(inputs.get(i),ids.get(i),true);grant(outputs.get(i),ids.get(i),true);}
                final int[] round={0};final BukkitTask[] task={null};
                task[0]=Bukkit.getScheduler().runTaskTimer(this,()->{
                    try{
                        for(int i=0;i<groups;i++){
                            int a=count(inv(inputs.get(i)),Material.IRON_INGOT),
                                b=countAll(networks.get(i),Material.IRON_INGOT),
                                c=count(inv(outputs.get(i)),Material.IRON_INGOT);
                            if(a!=0||b!=0||c!=16||!inv(links.get(i)).isEmpty())throw new IllegalStateException("Scale round "+round[0]+", node "+i+": "+a+"/"+b+"/"+c);
                        }
                        check(true,"Scale round "+(round[0]+1)+": every network transferred 16 items, no starvation or physical fallback");
                        if(++round[0]>=rounds){
                            logScaleTimes("LOADED");
                            check(true,"Exact conservation across "+(groups*rounds*16)+" input/output items over "+rounds+" rounds");
                            task[0].cancel();getLogger().info("QA COMPLETE SCALE "+passes);Bukkit.shutdown();return;
                        }
                        for(int i=0;i<groups;i++){inv(outputs.get(i)).clear();inv(inputs.get(i)).setItem(0,new ItemStack(Material.IRON_INGOT,16));}
                    }catch(Throwable failure){task[0].cancel();fail(failure);}
                },32,32);
            }catch(Throwable failure){fail(failure);}
        },220);
    }
    private void logScaleTimes(String phase){
        long[] times=Arrays.stream(Bukkit.getServer().getTickTimes()).filter(x->x>0).sorted().toArray();
        if(times.length<100)throw new IllegalStateException("Insufficient tick samples: "+times.length);
        double p50=times[(int)Math.ceil(times.length*.50)-1]/1_000_000.0;
        double p95=times[(int)Math.ceil(times.length*.95)-1]/1_000_000.0;
        double p99=times[(int)Math.ceil(times.length*.99)-1]/1_000_000.0;
        getLogger().info(String.format(Locale.ROOT,"QA BENCHMARK SCALE %s n=%d p50=%.3fms p95=%.3fms p99=%.3fms average=%.3fms",phase,times.length,p50,p95,p99,Bukkit.getServer().getAverageTickTime()));
    }
    private static final UUID DEPOT=UUID.fromString("4259f351-4d15-445b-bccc-666666666679");
    private void depotGrant(Block node,Block rail,String mode){
        TileState tile=(TileState)node.getState();NamespacedKey key=new NamespacedKey(plugin,"depot-"+DEPOT);
        if(mode==null)tile.getPersistentDataContainer().remove(key);
        else tile.getPersistentDataContainer().set(key,PersistentDataType.STRING,mode+";"+rail.getWorld().getUID()+":"+rail.getX()+":"+rail.getY()+":"+rail.getZ());
        if(!tile.update())throw new IllegalStateException("test depot binding not saved");
    }
    private org.bukkit.entity.minecart.RideableMinecart plainCart(Block rail){
        return rail.getWorld().spawn(rail.getLocation().add(.5,.1,.5),org.bukkit.entity.minecart.RideableMinecart.class);
    }
    private List<org.bukkit.entity.minecart.RideableMinecart> depotCarts(Block rail){
        return rail.getWorld().getNearbyEntities(rail.getLocation().add(.5,.4,.5),2,1.2,2).stream()
            .filter(e->e instanceof org.bukkit.entity.minecart.RideableMinecart&&e.isValid())
            .map(e->(org.bukkit.entity.minecart.RideableMinecart)e).toList();
    }
    @SuppressWarnings("unchecked")
    private void depotPhase(World w,boolean restart)throws Exception{
        Block link=w.getBlockAt(5,85,5),rail=w.getBlockAt(6,85,5),power=w.getBlockAt(7,85,5);
        if(restart){
            Object restored=((Map<UUID,Object>)field(catalog,"groups")).get(DEPOT);
            check(restored!=null&&countAll(restored,Material.MINECART)==2,"Depot virtual plain and custom carts restored");
            check("DISPENSE".equals(((TileState)link.getState()).getPersistentDataContainer().get(new NamespacedKey(plugin,"depot-"+DEPOT),PersistentDataType.STRING).split(";")[0]),"Exact depot rail binding persisted");
            Bukkit.getScheduler().runTaskLater(this,()->{
                try{
                    check(countAll(restored,Material.MINECART)==2&&depotCarts(rail).isEmpty(),"Already-powered restart never dispenses without a fresh low/high edge");
                    getLogger().info("QA COMPLETE DEPOT_RESTART "+passes);Bukkit.shutdown();
                }catch(Throwable failure){fail(failure);}
            },40);return;
        }
        Object n=make(DEPOT,"CHEST","QA Rail Depot");resize(n,2);
        link.setType(Material.BARREL);attach(n,link);w.getBlockAt(6,84,5).setType(Material.STONE);rail.setType(Material.RAIL);
        var data=(org.bukkit.block.data.Rail)rail.getBlockData();data.setShape(org.bukkit.block.data.Rail.Shape.NORTH_SOUTH);rail.setBlockData(data);
        power.setType(Material.AIR);call(plugin,"structural",new Class<?>[0]);
        Inventory first=virtual(n),second=page(n,1);
        ItemStack namedItem=new ItemStack(Material.MINECART);var meta=namedItem.getItemMeta();meta.displayName(net.kyori.adventure.text.Component.text("Personal cart"));namedItem.setItemMeta(meta);
        final int[] stage={0},mode={0};final BukkitTask[] task={null};
        final org.bukkit.entity.minecart.RideableMinecart[] cart={plainCart(rail)};
        Listener listener=new Listener(){};
        var eventType=(Class<? extends Event>)plugin.getClass().getClassLoader().loadClass("de.exadious.chestflow.MinecartDepotEvent");
        Bukkit.getPluginManager().registerEvent(eventType,listener,EventPriority.NORMAL,(ignored,event)->{
            if(mode[0]==1)((Cancellable)event).setCancelled(true);
            if(mode[0]==2)depotGrant(link,rail,null);
        },this);
        Listener spawnListener=new Listener(){
            @EventHandler(priority=EventPriority.NORMAL)
            public void spawning(org.bukkit.event.vehicle.VehicleCreateEvent e){
                if(mode[0]==3&&e.getVehicle() instanceof org.bukkit.entity.minecart.RideableMinecart)e.setCancelled(true);
            }
        };
        Bukkit.getPluginManager().registerEvents(spawnListener,this);
        task[0]=Bukkit.getScheduler().runTaskTimer(this,()->{
            try{
                int total=countAll(n,Material.MINECART);
                switch(stage[0]++){
                    case 0 -> {check(cart[0].isValid()&&total==0,"Ungranted depot cannot collect a real minecart");depotGrant(link,rail,"COLLECT");}
                    case 1 -> {check(!cart[0].isValid()&&total==1,"Authorized ordinary cart converted to exactly one virtual item");cart[0]=plainCart(rail);cart[0].customName(net.kyori.adventure.text.Component.text("Named"));}
                    case 2 -> {check(cart[0].isValid()&&total==1,"Named entity refused");cart[0].remove();cart[0]=plainCart(rail);cart[0].getPersistentDataContainer().set(new NamespacedKey(this,"custom"),PersistentDataType.STRING,"preserve");}
                    case 3 -> {check(cart[0].isValid()&&total==1,"Entity with custom persistent data refused");cart[0].remove();first.clear();for(int i=0;i<54;i++){first.setItem(i,new ItemStack(Material.DIRT,64));second.setItem(i,new ItemStack(Material.DIRT,64));}cart[0]=plainCart(rail);}
                    case 4 -> {check(cart[0].isValid()&&total==0,"Completely full virtual network refuses collection without deleting entity");second.setItem(53,null);mode[0]=1;}
                    case 5 -> {check(cart[0].isValid()&&total==0,"Cancellable collection veto preserves real entity");mode[0]=2;}
                    case 6 -> {check(cart[0].isValid()&&total==0,"Grant revoked in callback prevents conversion");mode[0]=0;depotGrant(link,rail,"COLLECT");}
                    case 7 -> {check(!cart[0].isValid()&&total==1&&count(second,Material.MINECART)==1,"Collection selects later page and exact free slot");first.clear();second.clear();first.setItem(0,namedItem);first.setItem(1,new ItemStack(Material.MINECART));first.setItem(2,new ItemStack(Material.MINECART));first.setItem(3,new ItemStack(Material.MINECART));depotGrant(link,rail,"DISPENSE");}
                    case 8 -> {check(total==4&&depotCarts(rail).isEmpty(),"Unpowered dispense station leaves stock intact");power.setType(Material.REDSTONE_BLOCK);}
                    case 9 -> {check(total==3&&depotCarts(rail).size()==1&&first.getItem(0).equals(namedItem),"Fresh redstone edge spawns exactly one ordinary cart, custom item retained");}
                    case 10 -> {check(total==3&&depotCarts(rail).size()==1,"Held high does not repeatedly spawn");power.setType(Material.AIR);}
                    case 11 -> {power.setType(Material.REDSTONE_BLOCK);}
                    case 12 -> {check(total==3&&depotCarts(rail).size()==1,"Occupied rail rejects second rising edge");power.setType(Material.AIR);depotCarts(rail).forEach(e->e.remove());mode[0]=1;}
                    case 13 -> {power.setType(Material.REDSTONE_BLOCK);}
                    case 14 -> {check(total==3&&depotCarts(rail).isEmpty(),"Cancellable dispense veto preserves exact virtual stock");power.setType(Material.AIR);mode[0]=3;}
                    case 15 -> {power.setType(Material.REDSTONE_BLOCK);}
                    case 16 -> {check(total==3&&depotCarts(rail).isEmpty(),"Actual VehicleCreateEvent cancellation spends no minecart "+total+"/"+depotCarts(rail).size());power.setType(Material.AIR);mode[0]=0;}
                    case 17 -> {power.setType(Material.REDSTONE_BLOCK);}
                    case 18 -> {
                        check(total==2&&depotCarts(rail).size()==1&&first.getItem(0).equals(namedItem),"Second legitimate low/high pulse spends exactly one plain cart");
                        depotCarts(rail).forEach(e->e.remove());power.setType(Material.AIR);depotGrant(link,rail,"COLLECT");
                        Block approach=w.getBlockAt(6,85,4);w.getBlockAt(6,84,4).setType(Material.STONE);approach.setType(Material.RAIL);
                        var shape=(org.bukkit.block.data.Rail)approach.getBlockData();shape.setShape(org.bukkit.block.data.Rail.Shape.NORTH_SOUTH);approach.setBlockData(shape);
                        cart[0]=plainCart(approach);cart[0].setVelocity(new org.bukkit.util.Vector(0,0,.3));
                    }
                    case 19 -> {
                        check(total==3&&!cart[0].isValid(),"Moving subway arrival collected on its bound rail: "+total);
                        cart[0]=plainCart(rail);var passenger=w.spawn(rail.getLocation().add(.5,.2,.5),org.bukkit.entity.Pig.class);
                        check(cart[0].addPassenger(passenger),"Real passenger boards rideable cart");
                    }
                    case 20 -> {
                        check(cart[0].isValid()&&total==3&&!cart[0].getPassengers().isEmpty(),"Occupied passenger cart refused");
                        cart[0].getPassengers().forEach(e->e.remove());cart[0].remove();
                        Block signBlock=w.getBlockAt(6,83,5);w.getBlockAt(6,82,5).setType(Material.STONE);signBlock.setType(Material.OAK_SIGN);
                        var sign=(Sign)signBlock.getState();sign.getSide(org.bukkit.block.sign.Side.FRONT).line(1,net.kyori.adventure.text.Component.text("[Dispenser]"));sign.update();
                        cart[0]=plainCart(rail);
                    }
                    case 21 -> {
                        check(cart[0].isValid()&&total==3,"CraftBook dispenser sign blocks native conversion");
                        plugin.getConfig().set("features.minecart-depots",false);w.getBlockAt(6,83,5).setType(Material.AIR);
                    }
                    case 22 -> {
                        check(cart[0].isValid()&&total==3,"Disabled depot leaves entities and virtual items unchanged");
                        Block extra=w.getBlockAt(4,85,5);w.getBlockAt(4,84,5).setType(Material.STONE);extra.setType(Material.RAIL);
                        plugin.getConfig().set("features.minecart-depots",true);
                    }
                    case 23 -> {
                        check(cart[0].isValid()&&total==3,"Second adjacent rail is ambiguous, no automatic rebind");
                        w.getBlockAt(4,85,5).setType(Material.AIR);
                    }
                    case 24 -> {
                        check(!cart[0].isValid()&&total==4,"Removing ambiguity restores original binding");
                        // Preserve the known two-item restart fixture; remove only test-created plain items.
                        int removed=0;for(int slot=0;slot<first.getSize()&&removed<2;slot++){
                            ItemStack item=first.getItem(slot);if(item!=null&&item.isSimilar(new ItemStack(Material.MINECART))){first.setItem(slot,null);removed++;}
                        }
                        check(removed==2&&countAll(n,Material.MINECART)==2&&first.getItem(0).equals(namedItem),"Exact two-cart restart fixture retains custom item");
                        check(inv(link).isEmpty(),"Raw physical linked barrel remains empty");
                        depotGrant(link,rail,"DISPENSE");power.setType(Material.REDSTONE_BLOCK);
                        call(plugin,"structural",new Class<?>[0]);task[0].cancel();getLogger().info("QA COMPLETE DEPOT "+passes);Bukkit.shutdown();
                    }
                    default -> throw new IllegalStateException("Unexpected depot stage");
                }
            }catch(Throwable failure){task[0].cancel();fail(failure);}
        },24,24);
    }

    private void boostedPhase(World w)throws Exception{
        w.setChunkForceLoaded(3,1,true);
        Object n=make(BOOST,"CHEST","QA Boosted Storage");resize(n,2);set(n,"hopperRate",8);
        Block linked=w.getBlockAt(52,85,20),input=w.getBlockAt(53,85,20),output=w.getBlockAt(52,84,20);
        linked.setType(Material.BARREL);attach(n,linked);input.setType(Material.HOPPER);output.setType(Material.HOPPER);w.getBlockAt(52,83,20).setType(Material.STONE);
        var dir=(org.bukkit.block.data.Directional)input.getBlockData();dir.setFacing(BlockFace.WEST);input.setBlockData(dir);
        for(int i=0;i<54;i++)page(n,0).setItem(i,new ItemStack(Material.DIRT,64));
        inv(input).setItem(0,new ItemStack(Material.IRON_INGOT,16));
        for(int i=0;i<5;i++)inv(output).setItem(i,new ItemStack(Material.DIRT,64));inv(output).setItem(0,new ItemStack(Material.IRON_INGOT,60));
        if(!((Map<?,?>)field(catalog,"filterGroups")).containsKey(FILTER_GROUP)){
            Class<?> type=plugin.getClass().getClassLoader().loadClass("de.exadious.chestflow.FilterGroup");
            var constructor=type.getDeclaredConstructor(UUID.class,UUID.class,String.class);constructor.setAccessible(true);
            Object group=constructor.newInstance(FILTER_GROUP,OWNER,"Iron Set");call(group,"add",new Class<?>[]{Material.class},Material.IRON_INGOT);call(catalog,"addFilterGroup",new Class<?>[]{type},group);
        }
        TileState tile=(TileState)output.getState();tile.getPersistentDataContainer().set(Objects.requireNonNull(NamespacedKey.fromString("exadious_chestflow:filter-group")),PersistentDataType.STRING,FILTER_GROUP+":"+OWNER+":allow");tile.update();
        Inventory later=page(n,1);
        final int[] stage={0},time={0},mode={0};final BukkitTask[] task={null};
        List<Integer> inputAmounts=new ArrayList<>(),outputAmounts=new ArrayList<>();
        Listener events=new Listener(){
            @EventHandler(priority=EventPriority.NORMAL,ignoreCancelled=true)
            public void moving(InventoryMoveItemEvent e){
                if(e.getSource().equals(inv(input))&&e.getDestination().equals(later)){
                    inputAmounts.add(e.getItem().getAmount());
                    if(mode[0]==1)e.setCancelled(true);
                    if(mode[0]==2)grant(input,BOOST,false);
                    if(mode[0]==3)e.setItem(new ItemStack(Material.IRON_INGOT,1));
                }else if(e.getSource().equals(later)&&e.getDestination().equals(inv(output)))outputAmounts.add(e.getItem().getAmount());
            }
        };
        Bukkit.getPluginManager().registerEvents(events,this);call(plugin,"structural",new Class<?>[0]);
        task[0]=Bukkit.getScheduler().runTaskTimer(this,()->{
            try{
                time[0]+=2;int incoming=count(inv(input),Material.IRON_INGOT),stored=countAll(n,Material.IRON_INGOT),out=count(inv(output),Material.IRON_INGOT);
                switch(stage[0]){
                    case 0 -> {if(time[0]>=24){
                        check(incoming==16&&stored==0,"Boosted hopper without explicit grant cannot transfer");
                        grant(input,BOOST,true);mode[0]=1;stage[0]++;time[0]=0;
                    }}
                    case 1 -> {if(time[0]>=24){
                        check(incoming==16&&stored==0&&!inputAmounts.isEmpty()&&inputAmounts.stream().allMatch(x->x==8),"Boosted exact eight-item event veto leaves all items unchanged");
                        mode[0]=2;stage[0]++;time[0]=0;
                    }}
                    case 2 -> {if(time[0]>=24){
                        check(incoming==16&&stored==0,"Boosted port revoked during event transfers nothing");
                        grant(input,BOOST,true);mode[0]=3;stage[0]++;time[0]=0;
                    }}
                    case 3 -> {if(time[0]>=24){
                        check(incoming==16&&stored==0,"Mutated event item refuses complete boosted transfer");
                        inputAmounts.clear();mode[0]=0;stage[0]++;time[0]=0;
                    }}
                    case 4 -> {
                        if(stored==16){
                            check(incoming==0&&inputAmounts.equals(List.of(8,8))&&count(later,Material.IRON_INGOT)==16,"Boosted input uses two batches of eight into later page, no native double transfer");
                            grant(input,BOOST,false);grant(output,BOOST,true);stage[0]++;time[0]=0;
                        }else if(time[0]>80)throw new IllegalStateException("Boosted input timeout "+stored+"/"+incoming);
                    }
                    case 5 -> {if(time[0]>=24){
                        check(stored==12&&out==64&&outputAmounts.equals(List.of(4)),"Output moves only available capacity of four and then stops");
                        plugin.getConfig().set("features.boosted-hoppers",false);inv(output).setItem(1,null);stage[0]++;time[0]=0;
                    }}
                    case 6 -> {if(time[0]>=24){
                        check(stored==12&&out==64,"Disabled boosted mode does not silently revert to native transfers");
                        plugin.getConfig().set("features.boosted-hoppers",true);stage[0]++;time[0]=0;
                    }}
                    case 7 -> {if(time[0]>=32){
                        check(stored==0&&out==76&&outputAmounts.equals(List.of(4,8,4)),"Boosted output respects filters, exact capacity and conservation");
                        check(count(page(n,0),Material.DIRT)==54*64&&inv(linked).isEmpty(),"Rejected first-page dirt and physical chest state preserved");
                        grant(output,BOOST,false);set(n,"hopperRate",1);inputAmounts.clear();inv(input).setItem(0,new ItemStack(Material.IRON_INGOT,2));grant(input,BOOST,true);stage[0]++;time[0]=0;
                    }}
                    case 8 -> {
                        if(stored==2){
                            check(inputAmounts.equals(List.of(1,1))&&incoming==0,"Rate one restores actual native hopper movement");
                            grant(input,BOOST,false);set(n,"hopperRate",8);
                            Class<?> filters=plugin.getClass().getClassLoader().loadClass("de.exadious.chestflow.Filters");
                            Method names=filters.getDeclaredMethod("familyNames");names.setAccessible(true);
                            Method members=filters.getDeclaredMethod("familyMembers",String.class);members.setAccessible(true);
                            check(((List<?>)names.invoke(null)).contains("minecraft:logs")&&((List<?>)members.invoke(null,"logs")).contains("minecraft:oak_log"),"Supported filter family catalogue lists exact Paper material members");
                            task[0].cancel();HandlerList.unregisterAll(events);call(plugin,"structural",new Class<?>[0]);getLogger().info("QA COMPLETE BOOSTED "+passes);Bukkit.shutdown();
                        }else if(time[0]>100)throw new IllegalStateException("Native rate fallback timeout "+stored);
                    }
                    default -> throw new IllegalStateException("Unexpected boosted stage");
                }
            }catch(Throwable ex){task[0].cancel();HandlerList.unregisterAll(events);fail(ex);}
        },2,2);
    }
    private void pagesPhase(World w)throws Exception{
        w.setChunkForceLoaded(2,1,true);
        // The standalone probe may not have run the prior filter phase; use the same test-only material set.
        if(!((Map<?,?>)field(catalog,"filterGroups")).containsKey(FILTER_GROUP)){
            Class<?> type=plugin.getClass().getClassLoader().loadClass("de.exadious.chestflow.FilterGroup");
            var constructor=type.getDeclaredConstructor(UUID.class,UUID.class,String.class);constructor.setAccessible(true);
            Object group=constructor.newInstance(FILTER_GROUP,OWNER,"Iron Set");call(group,"add",new Class<?>[]{Material.class},Material.IRON_INGOT);call(catalog,"addFilterGroup",new Class<?>[]{type},group);
        }
        Object paged=make(PAGES,"CHEST","QA Large Storage");resize(paged,3);
        Block linked=w.getBlockAt(36,85,20),extract=w.getBlockAt(36,84,20),insert=w.getBlockAt(37,85,20);
        linked.setType(Material.BARREL);attach(paged,linked);extract.setType(Material.HOPPER);w.getBlockAt(36,83,20).setType(Material.STONE);
        insert.setType(Material.HOPPER);var dir=(org.bukkit.block.data.Directional)insert.getBlockData();dir.setFacing(BlockFace.WEST);insert.setBlockData(dir);
        for(int p=0;p<2;p++)for(int i=0;i<54;i++)page(paged,p).setItem(i,new ItemStack(Material.DIRT,64));
        page(paged,1).setItem(0,new ItemStack(Material.IRON_INGOT,3));page(paged,2).setItem(53,new ItemStack(Material.EMERALD,7));
        TileState tile=(TileState)extract.getState();tile.getPersistentDataContainer().set(Objects.requireNonNull(NamespacedKey.fromString("exadious_chestflow:filter-group")),PersistentDataType.STRING,FILTER_GROUP+":"+OWNER+":allow");tile.update();
        grant(extract,PAGES,true);call(plugin,"structural",new Class<?>[0]);
        Bukkit.getScheduler().runTaskLater(this,()->{
            try{
                check(count(inv(extract),Material.IRON_INGOT)==3&&countAll(paged,Material.IRON_INGOT)==0,"Native filtered hopper finds eligible item on later page");
                check(count(page(paged,0),Material.DIRT)==54*64&&count(inv(extract),Material.DIRT)==0,"First page rejected materials preserved");
                grant(extract,PAGES,false);page(paged,1).setItem(0,new ItemStack(Material.DIRT,64));inv(insert).setItem(0,new ItemStack(Material.DIAMOND,5));grant(insert,PAGES,true);
                Bukkit.getScheduler().runTaskLater(this,()->{
                    try{
                        check(count(inv(insert),Material.DIAMOND)==0&&count(page(paged,2),Material.DIAMOND)==5,"Native insertion selects third page when first two are full");
                        check(countAll(paged,Material.DIRT)==108*64&&count(page(paged,2),Material.EMERALD)==7,"More than 108 stacks preserved");
                        boolean refused=false;try{resize(paged,2);}catch(InvocationTargetException expected){refused=expected.getCause() instanceof IllegalArgumentException;}
                        check(refused&&(int)call(paged,"pageCount",new Class<?>[0])==3&&count(page(paged,2),Material.DIAMOND)==5,"Nonempty later page cannot be removed");
                        grant(insert,PAGES,false);
                        Object craftInput=make(PAGES_CRAFT_INPUT,"CHEST","QA Paged Craft Input"),craftOutput=make(PAGES_CRAFT_OUTPUT,"CHEST","QA Paged Craft Output"),craft=make(UUID.randomUUID(),"CRAFT","QA Multi Page Craft");
                        resize(craftInput,2);resize(craftOutput,2);
                        Block table=w.getBlockAt(40,85,20),in=w.getBlockAt(40,86,20),out=w.getBlockAt(40,84,20);
                        table.setType(Material.CRAFTING_TABLE);in.setType(Material.BARREL);out.setType(Material.BARREL);attach(craftInput,in);attach(craftOutput,out);attach(craft,table);
                        w.getBlockAt(41,85,20).setType(Material.REDSTONE_BLOCK);
                        for(int i=0;i<54;i++)page(craftInput,0).setItem(i,new ItemStack(Material.DIRT,64));
                        page(craftInput,1).setItem(0,new ItemStack(Material.OAK_LOG,2));
                        for(int p=0;p<2;p++){for(int i=0;i<54;i++)page(craftOutput,p).setItem(i,new ItemStack(Material.DIRT,64));page(craftOutput,p).setItem(0,new ItemStack(Material.OAK_PLANKS,60));}
                        ItemStack[] recipe=new ItemStack[9];recipe[0]=new ItemStack(Material.OAK_LOG);set(craft,"recipe",recipe);set(craft,"minimumCraftOutput",8);call(plugin,"structural",new Class<?>[0]);
                        Bukkit.getScheduler().runTaskLater(this,()->{
                            try{
                                check(countAll(craftInput,Material.OAK_LOG)==0&&count(page(craftOutput,0),Material.OAK_PLANKS)==64&&count(page(craftOutput,1),Material.OAK_PLANKS)==64,"Atomic AutoCraft batch consumes later-page ingredients and distributes result across two output pages");
                                check(inv(in).isEmpty()&&inv(out).isEmpty()&&inv(linked).isEmpty(),"No physical staging during multi-page hopper or crafting transfers");
                                Object os=make(UUID.randomUUID(),"CHEST","QA Paged Overflow Source"),ot=make(UUID.randomUUID(),"CHEST","QA Paged Overflow Target");
                                resize(os,2);resize(ot,2);Block sb=w.getBlockAt(44,85,20),tb=w.getBlockAt(46,85,20);sb.setType(Material.BARREL);tb.setType(Material.BARREL);attach(os,sb);attach(ot,tb);
                                for(int i=0;i<54;i++){page(os,0).setItem(i,new ItemStack(Material.GOLD_INGOT,64));page(ot,0).setItem(i,new ItemStack(Material.DIRT,64));}
                                call(catalog,"setOverflow",new Class<?>[]{network,network},os,ot);call(plugin,"structural",new Class<?>[0]);
                                Bukkit.getScheduler().runTaskLater(this,()->{
                                    try{
                                        check(countAll(ot,Material.GOLD_INGOT)==0,"Full first page alone does not trigger overflow");
                                        for(int i=0;i<54;i++)page(os,1).setItem(i,new ItemStack(Material.GOLD_INGOT,64));
                                        Bukkit.getScheduler().runTaskLater(this,()->{
                                            try{
                                                check(count(page(ot,1),Material.GOLD_INGOT)==64&&countAll(os,Material.GOLD_INGOT)+countAll(ot,Material.GOLD_INGOT)==108*64,"Full multi-page source overflows to later destination page without loss");
                                                call(plugin,"structural",new Class<?>[0]);getLogger().info("QA COMPLETE PAGES "+passes);Bukkit.shutdown();
                                            }catch(Throwable ex){fail(ex);}
                                        },30);
                                    }catch(Throwable ex){fail(ex);}
                                },30);
                            }catch(Throwable ex){fail(ex);}
                        },40);
                    }catch(Throwable ex){fail(ex);}
                },70);
            }catch(Throwable ex){fail(ex);}
        },70);
    }
    private void furnaceGrant(Block furnace,String role,UUID owner,UUID id){
        TileState tile=(TileState)furnace.getState();NamespacedKey key=new NamespacedKey(plugin,"furnace-"+role);
        if(id==null)tile.getPersistentDataContainer().remove(key);else tile.getPersistentDataContainer().set(key,PersistentDataType.STRING,owner+":"+id);
        tile.update();
    }
    private record FurnaceVariant(Block machine,Block inputNode,Block fuelNode,Block outputNode,Inventory input,Inventory output,Material rejected,Material cooked){}
    private FurnaceVariant furnaceVariant(World w,int x,Material machine,Material rejected,Material ingredient,Material cooked)throws Exception{
        Block block=w.getBlockAt(x,85,20),ore=w.getBlockAt(x,86,20),fuel=w.getBlockAt(x-1,85,20),result=w.getBlockAt(x,84,20);
        block.setType(machine);ore.setType(Material.BARREL);fuel.setType(Material.BARREL);result.setType(Material.BARREL);
        UUID a=UUID.randomUUID(),b=UUID.randomUUID(),c=UUID.randomUUID();
        Object input=make(a,"CHEST","QA "+machine+" Input"),fuelGroup=make(b,"CHEST","QA "+machine+" Fuel"),output=make(c,"CHEST","QA "+machine+" Output");
        attach(input,ore);attach(fuelGroup,fuel);attach(output,result);
        resize(input,2);resize(fuelGroup,2);resize(output,2);
        for(Object n:List.of(input,fuelGroup,output))for(int i=0;i<54;i++)page(n,0).setItem(i,new ItemStack(Material.DIRT,64));
        page(input,1).setItem(0,new ItemStack(rejected,2));page(input,1).setItem(1,new ItemStack(ingredient));
        page(fuelGroup,1).setItem(0,new ItemStack(Material.COAL));
        furnaceGrant(block,"input",OWNER,a);furnaceGrant(block,"fuel",OWNER,b);furnaceGrant(block,"output",OWNER,c);
        return new FurnaceVariant(block,ore,fuel,result,page(input,1),page(output,1),rejected,cooked);
    }
    private void furnacePhase(World w)throws Exception{
        w.setChunkForceLoaded(1,1,true);
        Block furnace=w.getBlockAt(20,85,20),ore=w.getBlockAt(20,86,20),fuel=w.getBlockAt(19,85,20),result=w.getBlockAt(20,84,20);
        furnace.setType(Material.FURNACE);ore.setType(Material.BARREL);fuel.setType(Material.BARREL);result.setType(Material.BARREL);
        Object input=make(FURNACE_INPUT,"CHEST","QA Furnace Input"),fuelGroup=make(FURNACE_FUEL,"CHEST","QA Furnace Fuel"),output=make(FURNACE_OUTPUT,"CHEST","QA Furnace Output");
        attach(input,ore);attach(fuelGroup,fuel);attach(output,result);
        Inventory inputInv=virtual(input),fuelInv=virtual(fuelGroup),outputInv=virtual(output);
        inputInv.setItem(0,new ItemStack(Material.DIRT,2));inputInv.setItem(1,new ItemStack(Material.RAW_IRON));
        fuelInv.setItem(0,new ItemStack(Material.DIRT,2));fuelInv.setItem(1,new ItemStack(Material.COAL));
        for(int i=0;i<54;i++)outputInv.setItem(i,new ItemStack(Material.DIRT,64));
        call(plugin,"structural",new Class<?>[0]);
        final int[] stage={0},time={0},mode={0};final BukkitTask[] task={null};final FurnaceVariant[] variants=new FurnaceVariant[2];
        Listener veto=new Listener(){
            @EventHandler(priority=EventPriority.NORMAL,ignoreCancelled=true)
            public void moving(InventoryMoveItemEvent event){
                if(!event.getSource().equals(inputInv))return;
                if(mode[0]==1)event.setCancelled(true);
                if(mode[0]==2)furnaceGrant(furnace,"input",OWNER,null);
            }
        };
        Bukkit.getPluginManager().registerEvents(veto,this);
        task[0]=Bukkit.getScheduler().runTaskTimer(this,()->{
            try{
                time[0]+=2;FurnaceInventory real=((Furnace)furnace.getState()).getInventory();
                int raw=count(inputInv,Material.RAW_IRON),coal=count(fuelInv,Material.COAL),smelted=count(real,Material.IRON_INGOT),stored=count(outputInv,Material.IRON_INGOT);
                switch(stage[0]){
                    case 0 -> {if(time[0]>=24){
                        check(raw==1&&coal==1&&real.getSmelting()==null&&real.getFuel()==null,"Ungranted furnace cannot access linked inputs or fuel");
                        furnaceGrant(furnace,"input",OWNER,FURNACE_INPUT);furnaceGrant(furnace,"fuel",OWNER,FURNACE_FUEL);furnaceGrant(furnace,"output",UUID.randomUUID(),FURNACE_OUTPUT);stage[0]++;time[0]=0;
                    }}
                    case 1 -> {if(time[0]>=24){
                        check(raw==1&&coal==1,"Foreign-owner binding blocks all direct furnace transfers");
                        furnaceGrant(furnace,"output",OWNER,FURNACE_OUTPUT);mode[0]=1;stage[0]++;time[0]=0;
                    }}
                    case 2 -> {if(time[0]>=24){
                        check(raw==1&&real.getSmelting()==null,"Inventory transfer event veto leaves ingredients unchanged");
                        check(coal==0&&count(real,Material.COAL)==1,"Only valid fuel is fed into the real fuel slot");
                        mode[0]=2;stage[0]++;time[0]=0;
                    }}
                    case 3 -> {if(time[0]>=24){
                        check(raw==1&&real.getSmelting()==null,"Revocation during transfer event rechecked without consuming ingredients");
                        mode[0]=0;furnaceGrant(furnace,"input",OWNER,FURNACE_INPUT);stage[0]++;time[0]=0;
                    }}
                    case 4 -> {
                        if(smelted==1){
                            check(raw==0&&stored==0,"Actual vanilla furnace smelts the transferred raw iron and full target refuses result");
                            check(count(inputInv,Material.DIRT)==2&&count(fuelInv,Material.DIRT)==2,"Invalid input and fuel materials remain in their virtual inventories");
                            outputInv.setItem(0,null);plugin.getConfig().set("features.furnace-links",false);stage[0]++;time[0]=0;
                        }else if(time[0]>360)throw new IllegalStateException("Furnace smelt timeout "+raw+"/"+coal+"/"+real.getSmelting()+"/"+real.getFuel());
                    }
                    case 5 -> {if(time[0]>=24){
                        check(smelted==1&&stored==0,"Disabled furnace automation leaves result in the physical result slot");
                        plugin.getConfig().set("features.furnace-links",true);stage[0]++;time[0]=0;
                    }}
                    case 6 -> {if(time[0]>=24){
                        check(stored==1&&smelted==0&&raw==0,"Smelted iron moves directly into the selected output network; conserved");
                        check(inv(ore).isEmpty()&&inv(fuel).isEmpty()&&inv(result).isEmpty(),"Linked physical barrels remain empty without hopper staging");
                        real.setFuel(new ItemStack(Material.BUCKET));outputInv.setItem(1,null);stage[0]++;time[0]=0;
                    }}
                    case 7 -> {if(time[0]>=24){
                        check(count(outputInv,Material.BUCKET)==1&&count(real,Material.BUCKET)==0,"Empty fuel bucket extracted through authorized output");
                        variants[0]=furnaceVariant(w,24,Material.BLAST_FURNACE,Material.SAND,Material.RAW_IRON,Material.IRON_INGOT);
                        variants[1]=furnaceVariant(w,28,Material.SMOKER,Material.RAW_IRON,Material.BEEF,Material.COOKED_BEEF);
                        call(plugin,"structural",new Class<?>[0]);stage[0]++;time[0]=0;
                    }}
                    case 8 -> {
                        if(count(variants[0].output(),variants[0].cooked())==1&&count(variants[1].output(),variants[1].cooked())==1){
                            for(FurnaceVariant variant:variants){
                                check(count(variant.input(),variant.rejected())==2,variant.machine().getType()+" refuses recipes for another furnace type");
                                check(inv(variant.inputNode()).isEmpty()&&inv(variant.fuelNode()).isEmpty()&&inv(variant.outputNode()).isEmpty(),variant.machine().getType()+" performs real native cooking with no physical chest staging");
                            }
                            task[0].cancel();HandlerList.unregisterAll(veto);call(plugin,"structural",new Class<?>[0]);getLogger().info("QA COMPLETE FURNACE "+passes);Bukkit.shutdown();
                        }else if(time[0]>240)throw new IllegalStateException("Furnace variant timeout");
                    }
                    default -> throw new IllegalStateException("Unexpected furnace stage");
                }
            }catch(Throwable ex){task[0].cancel();HandlerList.unregisterAll(veto);fail(ex);}
        },2,2);
    }
    private Object qaOverflowGroup(String name)throws Exception{
        for(Object n:((Map<?,?>)field(catalog,"groups")).values())if(field(n,"name").equals(name))return n;
        return null;
    }
    private void overflowClientPhase(World w){
        Bukkit.getPluginManager().registerEvents(new Listener(){
            @EventHandler(priority=EventPriority.NORMAL,ignoreCancelled=true)
            public void moving(InventoryMoveItemEvent event){
                try{
                    Object source=qaOverflowGroup("OverflowSource");if(source==null||!((List<?>)call(source,"pages",new Class<?>[0])).contains(event.getSource()))return;
                    Object target=((Map<?,?>)field(catalog,"groups")).get(field(source,"overflow"));
                    if(target==null||!((List<?>)call(target,"pages",new Class<?>[0])).contains(event.getDestination()))return;
                    overflowEvents++;String mode=overflowMode;
                    getLogger().info("QA OVERFLOW CALLBACK "+mode+" "+event.getItem().getType()+" "+event.getItem().getAmount());
                    if(mode.equals("veto")){event.setCancelled(true);return;}
                    if(mode.equals("allow"))return;
                    overflowMode="veto"; // one mutation, all subsequent attempts are deliberately vetoed
                    switch(mode){
                        case "rewrite" -> event.setItem(new ItemStack(Material.EMERALD,1));
                        case "target-change" -> event.getDestination().setItem(0,new ItemStack(Material.DIRT,1));
                        case "raw-target" -> inv(w.getBlockAt(12,80,2)).setItem(0,new ItemStack(Material.DIRT,1));
                        case "reload" -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"chestflow reload");
                        case "resize" -> Bukkit.dispatchCommand(Objects.requireNonNull(Bukkit.getPlayerExact("QAOwning")),"cl resize 2 OverflowSource");
                        case "revoke" -> Bukkit.dispatchCommand(Objects.requireNonNull(Bukkit.getPlayerExact("QAOwning")),"cl overflow off OverflowSource");
                        default -> throw new IllegalStateException("Unexpected overflow mode");
                    }
                }catch(Exception e){event.setCancelled(true);fail(e);}
            }
        },this);
    }
    private void filterOverflowPhase(World w)throws Exception{
        UUID first=UUID.fromString("4259f351-4d15-445b-bccc-666666666664"),second=UUID.fromString("4259f351-4d15-445b-bccc-666666666665");
        Class<?> groupType=plugin.getClass().getClassLoader().loadClass("de.exadious.chestflow.FilterGroup");
        var constructor=groupType.getDeclaredConstructor(UUID.class,UUID.class,String.class);constructor.setAccessible(true);
        Object group=constructor.newInstance(FILTER_GROUP,OWNER,"Iron Set");
        call(group,"add",new Class<?>[]{Material.class},Material.IRON_ORE);
        call(catalog,"addFilterGroup",new Class<?>[]{groupType},group);
        Object a=make(first,"CHEST","QA Filter One"),b=make(second,"CHEST","QA Filter Two");
        Block an=w.getBlockAt(4,85,11),bn=w.getBlockAt(8,85,11),ah=w.getBlockAt(4,84,11),bh=w.getBlockAt(8,84,11);
        an.setType(Material.CHEST);bn.setType(Material.CHEST);attach(a,an);attach(b,bn);
        ah.setType(Material.HOPPER);bh.setType(Material.HOPPER);
        w.getBlockAt(4,83,11).setType(Material.STONE);w.getBlockAt(8,83,11).setType(Material.STONE);
        grant(ah,first,true);grant(bh,second,true);
        NamespacedKey key=Objects.requireNonNull(NamespacedKey.fromString("exadious_chestflow:filter-group"));
        for(Block h:List.of(ah,bh)){
            TileState tile=(TileState)h.getState();tile.getPersistentDataContainer().set(key,PersistentDataType.STRING,FILTER_GROUP+":"+OWNER+":allow");tile.update();
        }
        for(Object n:List.of(a,b)){virtual(n).setItem(0,new ItemStack(Material.STONE,3));virtual(n).setItem(1,new ItemStack(Material.IRON_ORE,2));virtual(n).setItem(2,new ItemStack(Material.IRON_INGOT,2));}
        Object source=make(OVERFLOW_SRC,"CHEST","QA Overflow Source"),target=make(OVERFLOW_DST,"CHEST","QA Overflow Target");
        Block sn=w.getBlockAt(4,85,5),tn=w.getBlockAt(8,85,5);
        sn.setType(Material.CHEST);tn.setType(Material.CHEST);attach(source,sn);attach(target,tn);
        call(catalog,"setOverflow",new Class<?>[]{network,network},source,target);
        for(int i=0;i<54;i++){virtual(source).setItem(i,new ItemStack(Material.DIAMOND,64));virtual(target).setItem(i,new ItemStack(Material.DIRT,64));}
        virtual(source).setItem(0,new ItemStack(Material.DIAMOND,63));
        call(plugin,"structural",new Class<?>[0]);
        Bukkit.getScheduler().runTaskLater(this,()->{
            try{
                check(count(inv(ah),Material.IRON_ORE)==2&&count(inv(bh),Material.IRON_ORE)==2,"Two native hoppers reuse one named filter group");
                check(count(inv(ah),Material.STONE)+count(inv(bh),Material.STONE)==0&&count(virtual(a),Material.STONE)+count(virtual(b),Material.STONE)==6,"Native hopper skips denied earlier slot without consuming it");
                check(count(inv(ah),Material.IRON_INGOT)+count(inv(bh),Material.IRON_INGOT)==0,"Nonmember materials remain in virtual inventories");
                check(count(virtual(source),Material.DIAMOND)==54*64-1,"Overflow refuses not-quite-full source");
                virtual(source).setItem(0,new ItemStack(Material.DIAMOND,64));
                call(group,"add",new Class<?>[]{Material.class},Material.IRON_INGOT);
                Bukkit.getScheduler().runTaskLater(this,()->{
                    try{
                        check(count(inv(ah),Material.IRON_INGOT)==2&&count(inv(bh),Material.IRON_INGOT)==2,"Editing group updates both native hoppers");
                        check(count(virtual(source),Material.DIAMOND)==54*64&&count(virtual(target),Material.DIAMOND)==0,"Full overflow target refuses entire transfer");
                        virtual(target).setItem(0,null);plugin.getConfig().set("features.overflow",false);
                        Bukkit.getScheduler().runTaskLater(this,()->{
                            try{
                                check(count(virtual(target),Material.DIAMOND)==0,"Disabled overflow does not move items");
                                plugin.getConfig().set("features.overflow",true);
                                Bukkit.getScheduler().runTaskLater(this,()->{
                                    try{
                                        check(count(virtual(target),Material.DIAMOND)==64&&count(virtual(source),Material.DIAMOND)==53*64,"Full source transfers one stack directly to overflow");
                                        check(count(inv(sn),Material.DIAMOND)+count(inv(tn),Material.DIAMOND)==0,"No physical overflow staging");
                                        check(count(virtual(source),Material.DIAMOND)+count(virtual(target),Material.DIAMOND)==54*64,"All overflow diamonds conserved");
                                        TileState firstTile=(TileState)ah.getState();firstTile.getPersistentDataContainer().set(key,PersistentDataType.STRING,UUID.randomUUID()+":"+OWNER+":allow");firstTile.update();
                                        TileState secondTile=(TileState)bh.getState();secondTile.getPersistentDataContainer().set(key,PersistentDataType.STRING,FILTER_GROUP+":"+OWNER+":deny");secondTile.update();
                                        virtual(a).setItem(1,new ItemStack(Material.IRON_ORE,2));virtual(b).setItem(1,new ItemStack(Material.IRON_ORE,2));
                                        Bukkit.getScheduler().runTaskLater(this,()->{
                                            try{
                                                check(count(virtual(a),Material.IRON_ORE)==2&&count(virtual(a),Material.STONE)==3,"Missing group binding fails closed in native hopper");
                                                check(count(virtual(b),Material.IRON_ORE)==2&&count(inv(bh),Material.STONE)==3,"Named deny rule excludes group and accepts other items");
                                                for(Block h:List.of(ah,bh)){TileState tile=(TileState)h.getState();tile.getPersistentDataContainer().set(key,PersistentDataType.STRING,FILTER_GROUP+":"+OWNER+":allow");tile.update();}
                                                Class<?> partyType=plugin.getClass().getClassLoader().loadClass("de.exadious.chestflow.Party");
                                                var partyConstructor=partyType.getDeclaredConstructor(UUID.class,UUID.class,String.class);partyConstructor.setAccessible(true);
                                                Object party=partyConstructor.newInstance(PARTY,OWNER,"QA Scoped Party");
                                                @SuppressWarnings("unchecked") Map<UUID,Object> parties=(Map<UUID,Object>)field(catalog,"parties");parties.put(PARTY,party);
                                                @SuppressWarnings("unchecked") Set<UUID> members=(Set<UUID>)field(party,"members");members.add(PARTY_MEMBER);
                                                @SuppressWarnings({"rawtypes","unchecked"}) Object selected=Enum.valueOf((Class<? extends Enum>)plugin.getClass().getClassLoader().loadClass("de.exadious.chestflow.Party$Scope"),"SELECTED");
                                                set(party,"scope",selected);call(catalog,"partyGrant",new Class<?>[]{partyType,network,boolean.class},party,source,true);
                                                check((boolean)call(catalog,"partyAccess",new Class<?>[]{network,UUID.class},source,PARTY_MEMBER)&&!(boolean)call(catalog,"partyAccess",new Class<?>[]{network,UUID.class},target,PARTY_MEMBER),"Scoped party member can open only explicitly shared network");
                                                check(Bukkit.getServer().getCommandMap().getCommand("ac")==Bukkit.getServer().getPluginCommand("autocraft")&&Bukkit.getServer().getCommandMap().getCommand(plugin.getName().toLowerCase(Locale.ROOT)+":ac")==Bukkit.getServer().getPluginCommand("autocraft"),"Default legacy /ac and namespaced alias remain registered");
                                                plugin.getConfig().set("disabled-legacy-aliases",List.of("ac"));plugin.saveConfig();
                                                call(plugin,"structural",new Class<?>[0]);getLogger().info("QA COMPLETE FILTER_OVERFLOW "+passes);Bukkit.shutdown();
                                            }catch(Throwable ex){fail(ex);}
                                        },40);
                                    }catch(Throwable ex){fail(ex);}
                                },30);
                            }catch(Throwable ex){fail(ex);}
                        },30);
                    }catch(Throwable ex){fail(ex);}
                },40);
            }catch(Throwable ex){fail(ex);}
        },40);
    }
    private static final UUID CAKE_INPUT=UUID.fromString("92200000-0000-0000-0000-000000000033");
    private static final UUID CAKE_OUTPUT=UUID.fromString("92200000-0000-0000-0000-000000000034");
    private static final UUID CAKE_FILTER=UUID.fromString("92200000-0000-0000-0000-000000000035");
    private ItemStack[] cakeRecipe(){
        return new ItemStack[]{new ItemStack(Material.MILK_BUCKET),new ItemStack(Material.MILK_BUCKET),new ItemStack(Material.MILK_BUCKET),
                new ItemStack(Material.SUGAR),new ItemStack(Material.EGG),new ItemStack(Material.SUGAR),
                new ItemStack(Material.WHEAT),new ItemStack(Material.WHEAT),new ItemStack(Material.WHEAT)};
    }
    private void fillCake(Inventory in){in.clear();ItemStack[] contents=cakeRecipe();for(int i=0;i<contents.length;i++)in.setItem(i,contents[i]);}
    private void checkCakeIngredients(Inventory in,String label){
        check(count(in,Material.MILK_BUCKET)==3&&count(in,Material.SUGAR)==2&&count(in,Material.EGG)==1&&count(in,Material.WHEAT)==3&&count(in,Material.BUCKET)==0,label);
    }
    private void remainderPhase(World w,boolean restart)throws Exception{
        Block tableA=w.getBlockAt(4,90,3),inA=w.getBlockAt(4,91,3),outA=w.getBlockAt(4,89,3);
        Block tableB=w.getBlockAt(8,90,3),inB=w.getBlockAt(8,91,3),outB=w.getBlockAt(8,89,3);
        if(restart){
            Map<?,?> groups=(Map<?,?>)field(catalog,"groups");
            Object a=groups.get(CAKE_INPUT),b=groups.get(CAKE_OUTPUT);
            check(a!=null&&b!=null&&!(boolean)field(a,"remaindersToOutput")&&(boolean)field(b,"remaindersToOutput"),"Input-first and explicit output policy survive actual clean restart");
            check(count(inv(inA),Material.BUCKET)==3&&count(inv(outA),Material.CAKE)==1&&count(inv(outA),Material.BUCKET)==0,"Input-first three empty buckets and actual cake persist");
            check(inv(inB).isEmpty()&&count(inv(outB),Material.CAKE)==1&&count(inv(outB),Material.BUCKET)==3,"Output-mode exact cake and three buckets persist");
            getLogger().info("QA COMPLETE REMAINDERS_RESTART "+passes);Bukkit.shutdown();return;
        }
        check(Bukkit.getCraftingRecipe(cakeRecipe(),w) instanceof ShapedRecipe&&Bukkit.getCraftingRecipe(cakeRecipe(),w).getResult().equals(new ItemStack(Material.CAKE)),"Actual built-in Paper cake recipe resolved");
        for(Block table:List.of(tableA,tableB))table.setType(Material.CRAFTING_TABLE);
        for(Block in:List.of(inA,inB)){in.setType(Material.BARREL);fillCake(inv(in));}
        for(Block out:List.of(outA,outB)){out.setType(Material.HOPPER);w.getBlockAt(out.getX(),out.getY()-1,out.getZ()).setType(Material.STONE);inv(out).clear();}
        Object a=make(CAKE_INPUT,"CRAFT","QA Input Cake"),b=make(CAKE_OUTPUT,"CRAFT","QA Output Cake");
        attach(a,tableA);attach(b,tableB);set(a,"recipe",cakeRecipe());set(b,"recipe",cakeRecipe());set(b,"remaindersToOutput",true);
        grant(inA,CAKE_INPUT,true);grant(outA,CAKE_INPUT,true);grant(inB,CAKE_OUTPUT,true);grant(outB,CAKE_OUTPUT,true);
        for(int i=0;i<4;i++)inv(outB).setItem(i,new ItemStack(Material.DIRT,64));
        call(plugin,"structural",new Class<?>[0]);
        Class<?> groupType=plugin.getClass().getClassLoader().loadClass("de.exadious.chestflow.FilterGroup");
        var constructor=groupType.getDeclaredConstructor(UUID.class,UUID.class,String.class);constructor.setAccessible(true);
        Object group=constructor.newInstance(CAKE_FILTER,OWNER,"Cake Only");call(group,"add",new Class<?>[]{Material.class},Material.CAKE);
        call(catalog,"addFilterGroup",new Class<?>[]{groupType},group);
        NamespacedKey key=Objects.requireNonNull(NamespacedKey.fromString("exadious_chestflow:filter-group"));
        int[] stage={0},time={0};BukkitTask[] task={null};
        task[0]=Bukkit.getScheduler().runTaskTimer(this,()->{
            try{
                time[0]+=2;
                if(stage[0]==0&&time[0]>=40){
                    check(count(inv(outA),Material.CAKE)==1&&count(inv(inA),Material.BUCKET)==3&&count(inv(outA),Material.BUCKET)==0&&count(inv(inA),Material.MILK_BUCKET)==0,"Input-first native cake craft preserves all three empty buckets in input");
                    checkCakeIngredients(inv(inB),"Unstackable cake output fits but buckets do not: complete recipe refused");
                    check(count(inv(outB),Material.CAKE)==0&&count(inv(outB),Material.DIRT)==4*64,"Insufficient remainder capacity changes no output slots");
                    inv(outB).clear();TileState tile=(TileState)outB.getState();tile.getPersistentDataContainer().set(key,PersistentDataType.STRING,CAKE_FILTER+":"+OWNER+":allow");tile.update();
                    stage[0]++;time[0]=0;
                }else if(stage[0]==1&&time[0]>=40){
                    checkCakeIngredients(inv(inB),"Cake-only output filter refuses whole recipe when bucket remainder is disallowed");
                    check(inv(outB).isEmpty(),"Rejected remainder leaves output empty, no partial cake");
                    TileState tile=(TileState)outB.getState();tile.getPersistentDataContainer().remove(key);tile.update();stage[0]++;time[0]=0;
                }else if(stage[0]==2&&count(inv(outB),Material.CAKE)==1){
                    check(inv(inB).isEmpty()&&count(inv(outB),Material.BUCKET)==3,"Output policy delivers exactly one cake and three buckets through native AutoCraft without input remainder");
                    task[0].cancel();call(plugin,"structural",new Class<?>[0]);getLogger().info("QA COMPLETE REMAINDERS "+passes);Bukkit.shutdown();
                }else if(time[0]>160)throw new IllegalStateException("Remainder phase timed out at "+stage[0]);
            }catch(Throwable failure){task[0].cancel();fail(failure);}
        },2,2);
    }
    private void conveyorPhase(World w)throws Exception{
        UUID targetId=UUID.fromString("92200000-0000-0000-0000-000000000095"),filterId=UUID.fromString("92200000-0000-0000-0000-000000000096");
        Object target=make(targetId,"CHEST","QA Conveyor Iron");
        Class<?> groupType=plugin.getClass().getClassLoader().loadClass("de.exadious.chestflow.FilterGroup");
        var constructor=groupType.getDeclaredConstructor(UUID.class,UUID.class,String.class);constructor.setAccessible(true);
        Object group=constructor.newInstance(filterId,OWNER,"Conveyor Iron");call(group,"add",new Class<?>[]{Material.class},Material.IRON_ORE);call(catalog,"addFilterGroup",new Class<?>[]{groupType},group);
        NamespacedKey key=Objects.requireNonNull(NamespacedKey.fromString("exadious_chestflow:filter-group"));
        List<Block> row=new ArrayList<>(),lower=new ArrayList<>(),raw=new ArrayList<>();
        for(int x=3;x<=5;x++){
            Block upper=w.getBlockAt(x,90,10),below=w.getBlockAt(x,89,10),linked=w.getBlockAt(x,88,10);
            upper.setType(Material.HOPPER);var dir=(org.bukkit.block.data.Directional)upper.getBlockData();dir.setFacing(BlockFace.EAST);upper.setBlockData(dir);
            below.setType(Material.HOPPER);dir=(org.bukkit.block.data.Directional)below.getBlockData();dir.setFacing(BlockFace.DOWN);below.setBlockData(dir);
            linked.setType(Material.BARREL);attach(target,linked);grant(below,targetId,true);
            TileState tile=(TileState)below.getState();tile.getPersistentDataContainer().set(key,PersistentDataType.STRING,filterId+":"+OWNER+":allow");tile.update();
            row.add(upper);lower.add(below);raw.add(linked);
        }
        Block terminal=w.getBlockAt(6,90,10);terminal.setType(Material.BARREL);inv(terminal).clear();
        inv(row.getFirst()).setItem(0,new ItemStack(Material.IRON_ORE,16));inv(row.getFirst()).setItem(1,new ItemStack(Material.STONE,16));
        call(plugin,"structural",new Class<?>[0]);
        int[] time={0};BukkitTask[] task={null};
        task[0]=Bukkit.getScheduler().runTaskTimer(this,()->{
            try{
                time[0]+=5;
                boolean empty=row.stream().allMatch(b->inv(b).isEmpty())&&lower.stream().allMatch(b->inv(b).isEmpty());
                if(empty&&time[0]>=20){
                    int accepted=count(virtual(target),Material.IRON_ORE),remaining=count(inv(terminal),Material.IRON_ORE);
                    check(accepted>0&&accepted+remaining==16,"Native conveyor routes permitted iron while conserving every iron ore");
                    check(count(virtual(target),Material.STONE)==0&&count(inv(terminal),Material.STONE)==16,"All rejected stone continues along native hopper row to terminal without disappearing");
                    check(raw.stream().allMatch(b->inv(b).isEmpty()),"Filter conveyor uses no physical linked-barrel staging");
                    task[0].cancel();call(plugin,"structural",new Class<?>[0]);getLogger().info("QA COMPLETE FILTER_CONVEYOR "+passes);Bukkit.shutdown();
                }else if(time[0]>500)throw new IllegalStateException("Filter conveyor did not drain; terminal stone="+count(inv(terminal),Material.STONE)+" virtual iron="+count(virtual(target),Material.IRON_ORE));
            }catch(Throwable failure){task[0].cancel();fail(failure);}
        },5,5);
    }
    private void craftProfilePhase(World w)throws Exception{
        int duration=Integer.getInteger("chestflow.qa.profile-ticks",2400);
        if(duration<200||duration>360000||duration%2!=0)throw new IllegalArgumentException("Profile ticks must be even, 200–360000");
        int sampleInterval=Integer.getInteger("chestflow.qa.profile-sample-ticks",0);
        if(sampleInterval!=0&&(sampleInterval<200||sampleInterval>=duration||sampleInterval%2!=0||duration%sampleInterval!=0))
            throw new IllegalArgumentException("Profile sample ticks must be zero or an even divisor of duration, 200 or greater");
        List<Object> sources=new ArrayList<>(),outputs=new ArrayList<>();
        List<Block> tables=new ArrayList<>();
        for(int i=0;i<6;i++){
            int x=2+(i%3)*4,z=3+(i/3)*6;
            Object source=make(UUID.randomUUID(),"CHEST","Profile Source "+i),out=make(UUID.randomUUID(),"CHEST","Profile Output "+i),craft=make(UUID.randomUUID(),"CRAFT","Profile Craft "+i);
            resize(source,2);resize(out,2);sources.add(source);outputs.add(out);
            Block table=w.getBlockAt(x,90,z),input=w.getBlockAt(x,91,z),output=w.getBlockAt(x,89,z);
            table.setType(Material.CRAFTING_TABLE);input.setType(Material.BARREL);output.setType(Material.BARREL);
            attach(source,input);attach(out,output);attach(craft,table);tables.add(table);w.getBlockAt(x+1,90,z).setType(Material.REDSTONE_BLOCK);
            for(int page=0;page<2;page++)for(int slot=0;slot<54;slot++){
                page(source,page).setItem(slot,new ItemStack(Material.DIRT,64));page(out,page).setItem(slot,new ItemStack(Material.DIRT,64));
            }
            page(source,1).setItem(53,new ItemStack(Material.OAK_LOG,64));
            ItemStack[] recipe=new ItemStack[9];recipe[0]=new ItemStack(Material.OAK_LOG);set(craft,"recipe",recipe);
        }
        check(tables.stream().allMatch(b->b.isBlockPowered()||b.isBlockIndirectlyPowered()),"Six real linked crafters powered with fully saturated two-page outputs");
        call(plugin,"structural",new Class<?>[0]);
        var baseBean=java.lang.management.ManagementFactory.getThreadMXBean();
        var bean=baseBean instanceof com.sun.management.ThreadMXBean ext?ext:null;
        if(bean!=null&&bean.isThreadAllocatedMemorySupported()&&!bean.isThreadAllocatedMemoryEnabled())bean.setThreadAllocatedMemoryEnabled(true);
        final long thread=Thread.currentThread().threadId();
        int[] stage={0},time={0};long[] allocated={0},startNs={0},heapStart={0};BukkitTask[] task={null};
        task[0]=Bukkit.getScheduler().runTaskTimer(this,()->{
            try{
                time[0]+=2;
                if(stage[0]==0&&time[0]>=100){
                    for(int i=0;i<6;i++)if(countAll(sources.get(i),Material.OAK_LOG)!=64||countAll(sources.get(i),Material.DIRT)!=107*64||countAll(outputs.get(i),Material.DIRT)!=108*64)throw new IllegalStateException("Blocked profile warmup changed inventory");
                    check(true,"All six saturated crafters retain exact stock after warmup");
                    System.gc();heapStart[0]=java.lang.management.ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
                    allocated[0]=bean!=null&&bean.isThreadAllocatedMemoryEnabled()?bean.getThreadAllocatedBytes(thread):-1;
                    startNs[0]=System.nanoTime();stage[0]++;time[0]=0;
                    getLogger().info("QA PROFILE START ticks="+duration+" heapBytes="+heapStart[0]);
                }else if(stage[0]==1&&time[0]>=duration){
                    long elapsed=System.nanoTime()-startNs[0];
                    long bytes=allocated[0]<0?-1:bean.getThreadAllocatedBytes(thread)-allocated[0];
                    System.gc();long heap=java.lang.management.ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
                    getLogger().info("QA PROFILE END ticks="+duration+" elapsedMs="+(elapsed/1_000_000)+" serverThreadAllocatedBytes="+bytes+" heapBeforeBytes="+heapStart[0]+" heapAfterBytes="+heap);
                    for(int i=0;i<6;i++)if(countAll(sources.get(i),Material.OAK_LOG)!=64||countAll(sources.get(i),Material.DIRT)!=107*64||countAll(outputs.get(i),Material.DIRT)!=108*64)throw new IllegalStateException("Blocked profile consumed stock");
                    check(true,"All six saturated crafters retain exact stock throughout measured run");
                    for(Object out:outputs)page(out,0).setItem(0,new ItemStack(Material.OAK_PLANKS,60));
                    stage[0]++;time[0]=0;
                }else if(stage[0]==1&&sampleInterval>0&&time[0]%sampleInterval==0){
                    long elapsed=System.nanoTime()-startNs[0];
                    long bytes=allocated[0]<0?-1:bean.getThreadAllocatedBytes(thread)-allocated[0];
                    for(int i=0;i<6;i++)if(countAll(sources.get(i),Material.OAK_LOG)!=64||countAll(sources.get(i),Material.DIRT)!=107*64||countAll(outputs.get(i),Material.DIRT)!=108*64)
                        throw new IllegalStateException("Blocked profile changed stock at tick "+time[0]);
                    long before=java.lang.management.ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
                    System.gc();long after=java.lang.management.ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
                    getLogger().info("QA PROFILE SAMPLE ticks="+time[0]+" elapsedMs="+(elapsed/1_000_000)+" serverThreadAllocatedBytes="+bytes+" heapBeforeGCBytes="+before+" heapAfterGCBytes="+after);
                    check(true,"All six saturated crafters retain exact stock at tick "+time[0]);
                }else if(stage[0]==2&&time[0]>=40){
                    for(int i=0;i<6;i++)if(countAll(sources.get(i),Material.OAK_LOG)!=63||countAll(sources.get(i),Material.DIRT)!=107*64||countAll(outputs.get(i),Material.OAK_PLANKS)!=64||countAll(outputs.get(i),Material.DIRT)!=107*64)throw new IllegalStateException("Crafter did not resume exactly once when capacity returned");
                    check(true,"All six crafters resume exactly one recipe when output gains four slots of stack space");
                    task[0].cancel();call(plugin,"structural",new Class<?>[0]);getLogger().info("QA COMPLETE CRAFT_PROFILE "+passes);Bukkit.shutdown();
                }
            }catch(Throwable failure){task[0].cancel();fail(failure);}
        },2,2);
    }
    private void grantGolem(Block block,UUID id,boolean yes){
        TileState tile=(TileState)block.getState();NamespacedKey k=new NamespacedKey(plugin,"golem-"+id);
        if(yes)tile.getPersistentDataContainer().set(k,PersistentDataType.BYTE,(byte)1);else tile.getPersistentDataContainer().remove(k);
        tile.update();
    }
    private static final UUID LIFE_SRC=UUID.fromString("4259f351-4d15-445b-bccc-666666666680");
    private static final UUID LIFE_DST=UUID.fromString("4259f351-4d15-445b-bccc-666666666681");
    private Path lifeMarker(){return getDataFolder().toPath().resolve("golem-life-uuid");}
    private int handEmeralds(CopperGolem golem){
        if(golem==null)return 0;ItemStack held=golem.getEquipment().getItemInMainHand();
        return held.getType()==Material.EMERALD?held.getAmount():0;
    }
    private CopperGolem lifeGolem(World w){
        CopperGolem g=w.spawn(new Location(w,194.5,80,194.5),CopperGolem.class);
        g.setRemoveWhenFarAway(false);return g;
    }
    @SuppressWarnings("unchecked")
    private void golemLifePhase(World w,boolean restart)throws Exception{
        int cx=12,cz=12;w.setChunkForceLoaded(cx,cz,true);
        Block copper=w.getBlockAt(196,80,194),wood=w.getBlockAt(199,80,194),destination=w.getBlockAt(200,80,198);
        final Object source,target;
        final CopperGolem[] golem={null};final int[] ticks={0},stage={0};final BukkitTask[] task={null};
        if(!restart){
            for(int x=192;x<=205;x++)for(int z=192;z<=205;z++){
                w.getBlockAt(x,79,z).setType(Material.STONE);
                for(int y=80;y<=83;y++)w.getBlockAt(x,y,z).setType(Material.AIR);
            }
            copper.setType(Material.WAXED_COPPER_CHEST);wood.setType(Material.CHEST);destination.setType(Material.CHEST);
            source=make(LIFE_SRC,"CHEST","Lifecycle Copper Source");target=make(LIFE_DST,"CHEST","Lifecycle Destination");
            attach(source,copper);attach(source,wood);attach(target,destination);
            virtual(source).setItem(0,new ItemStack(Material.EMERALD,16));virtual(target).setItem(0,new ItemStack(Material.EMERALD,1));
            grantGolem(copper,LIFE_SRC,true);grantGolem(wood,LIFE_SRC,true);grantGolem(destination,LIFE_DST,false);
            call(plugin,"structural",new Class<?>[0]);
            golem[0]=lifeGolem(w);final CopperGolem doomed=golem[0];
            Bukkit.getPluginManager().registerEvents(new Listener(){
                @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
                public void opened(GenericGameEvent event){
                    if(stage[0]!=0||event.getEvent()!=GameEvent.CONTAINER_OPEN||!doomed.equals(event.getEntity())||!event.getLocation().getBlock().equals(copper))return;
                    stage[0]=1;doomed.setHealth(0);
                    Bukkit.getScheduler().runTaskLater(RealPaperHarness.this,()->{
                        try{
                            check(countAll(source,Material.EMERALD)==16&&countAll(target,Material.EMERALD)==1&&handEmeralds(doomed)==0,"Death after actual chest-open before deferred pickup does not spend stock");
                            golem[0]=lifeGolem(w);stage[0]=2;ticks[0]=0;
                        }catch(Throwable failure){fail(failure);}
                    },10);
                }
            },this);
        }else{
            source=((Map<UUID,Object>)field(catalog,"groups")).get(LIFE_SRC);target=((Map<UUID,Object>)field(catalog,"groups")).get(LIFE_DST);
            check(source!=null&&target!=null&&countAll(source,Material.EMERALD)==0&&countAll(target,Material.EMERALD)==1,"Plugin item state restored after unload and clean restart");
            UUID id=UUID.fromString(Files.readString(lifeMarker()).trim());
            // Entity load is asynchronous relative to chunk access; wait for its exact UUID.
            stage[0]=10;
            Bukkit.getScheduler().runTaskLater(this,()->{
                try{
                    Entity loaded=Bukkit.getEntity(id);
                    check(loaded instanceof CopperGolem,"Exact original Copper Golem restored from unloaded chunk");
                    golem[0]=(CopperGolem)loaded;
                    check(handEmeralds(golem[0])==16&&LIFE_SRC.toString().equals(golem[0].getPersistentDataContainer().get(new NamespacedKey(plugin,"golem-source"),PersistentDataType.STRING)),"Golem hand and source identity persisted exactly");
                    check(golem[0].getEquipment().getItemInMainHandDropChance()>1,"Loaded legacy carrier repaired to guaranteed equipment drop");
                    check(countAll(source,Material.EMERALD)+countAll(target,Material.EMERALD)+handEmeralds(golem[0])==17,"All 17 emeralds conserved through unload and restart");
                    var probe=new io.papermc.paper.event.entity.ItemTransportingEntityValidateTargetEvent(golem[0],wood);
                    Bukkit.getPluginManager().callEvent(probe);check(!probe.isAllowed(),"Restored source identity blocks return into the same virtual group");
                    grantGolem(destination,LIFE_DST,true);golem[0].setMemory(org.bukkit.entity.memory.MemoryKey.TRANSPORT_ITEMS_COOLDOWN_TICKS,0);
                    stage[0]=11;ticks[0]=0;
                }catch(Throwable failure){fail(failure);}
            },40);
        }
        task[0]=Bukkit.getScheduler().runTaskTimer(this,()->{
            try{
                ticks[0]+=2;
                int from=countAll(source,Material.EMERALD),to=countAll(target,Material.EMERALD);
                CopperGolem current=golem[0];int hand=handEmeralds(current);
                if(!restart&&stage[0]==2&&hand==16){
                    check(from==0&&to==1,"Actual golem picks up 16 virtual emeralds before chunk unload");
                    check(LIFE_SRC.toString().equals(current.getPersistentDataContainer().get(new NamespacedKey(plugin,"golem-source"),PersistentDataType.STRING)),"Source identity tagged before unload");
                    check(current.getEquipment().getItemInMainHandDropChance()>1,"Virtual pickup uses native preserved-equipment drop chance");
                    // Simulate the legacy bug in this test entity only before saving the chunk.
                    current.getEquipment().setItemInMainHandDropChance(0f);
                    Files.createDirectories(getDataFolder().toPath());Files.writeString(lifeMarker(),current.getUniqueId().toString());
                    call(plugin,"structural",new Class<?>[0]);
                    w.setChunkForceLoaded(cx,cz,false);
                    stage[0]=3;ticks[0]=0;
                    // Defer chunk unload outside the entity's tick, with no players in this isolated test world.
                    Bukkit.getScheduler().runTaskLater(this,()->{
                        try{w.unloadChunk(cx,cz,true);}catch(Throwable failure){fail(failure);}
                    },1);
                }else if(!restart&&stage[0]==3&&!w.isChunkLoaded(cx,cz)){
                    check(from==0&&to==1,"Actual chunk unloaded without changing virtual stock");
                    Entity found=Bukkit.getEntity(current.getUniqueId());
                    check(found==null||!found.isValid(),"Golem no longer active in the unloaded chunk");
                    task[0].cancel();getLogger().info("QA COMPLETE GOLEM_LIFE "+passes);Bukkit.shutdown();
                }else if(restart&&stage[0]==11&&to==17&&hand==0){
                    check(from==0,"Restored golem completes actual native delivery to independent group");
                    check(inv(copper).isEmpty()&&inv(wood).isEmpty()&&inv(destination).isEmpty(),"No physical staging during lifecycle delivery");
                    grantGolem(destination,LIFE_DST,false);virtual(source).setItem(0,new ItemStack(Material.EMERALD,16));
                    current.remove();golem[0]=lifeGolem(w);stage[0]=12;ticks[0]=0;
                }else if(restart&&stage[0]==12&&hand==16){
                    check(from==0&&to==17&&current.getEquipment().getItemInMainHandDropChance()>1,"Second native pickup ready for death conservation test");
                    stage[0]=13;ticks[0]=0;current.setHealth(0);
                }else if(restart&&stage[0]==13&&ticks[0]>=20){
                    int drops=w.getNearbyEntities(current.getLocation(),4,3,4).stream().filter(e->e instanceof org.bukkit.entity.Item)
                        .map(e->((org.bukkit.entity.Item)e).getItemStack()).filter(item->item.getType()==Material.EMERALD).mapToInt(ItemStack::getAmount).sum();
                    check(drops==16&&from==0&&to==17,"Vanilla death releases exactly the carried 16 emeralds: "+drops);
                    check(from+to+drops==33,"No stock duplication or loss after actual golem death");
                    task[0].cancel();getLogger().info("QA COMPLETE GOLEM_LIFE_RESTART "+passes);Bukkit.shutdown();
                }
                if(ticks[0]>2400)throw new IllegalStateException("Lifecycle timeout stage "+stage[0]+" source="+from+" target="+to+" hand="+hand+" loaded="+w.isChunkLoaded(cx,cz));
            }catch(Throwable failure){task[0].cancel();fail(failure);}
        },2,2);
    }

    private void golemPhase(World w)throws Exception{
        UUID srcId=UUID.fromString("4259f351-4d15-445b-bccc-777777777777");
        UUID dstId=UUID.fromString("4259f351-4d15-445b-bccc-888888888888");
        for(int x=90;x<=110;x++)for(int z=78;z<=88;z++){
            w.setChunkForceLoaded(x>>4,z>>4,true);
            w.getBlockAt(x,79,z).setType(Material.STONE);
            for(int y=80;y<=83;y++)w.getBlockAt(x,y,z).setType(Material.AIR);
        }
        Block copper=w.getBlockAt(95,80,82),wood=w.getBlockAt(97,80,85),destination=w.getBlockAt(104,80,82);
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
        CopperGolem first=w.spawn(new Location(w,94.5,80,82.5),CopperGolem.class);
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
                    task[0].cancel();check(from==0,"Actual golem sorts across the loaded chunk boundary without returning to source");
                    check(copper.getChunk().getX()!=destination.getChunk().getX(),"Source and destination are in different loaded chunks");
                    check(inv(copper).isEmpty()&&inv(destination).isEmpty()&&inv(wood).isEmpty(),"No physical staging or residual items");
                    check(from+to+hand==17,"All 17 emeralds conserved");
                    first.remove();call(plugin,"structural",new Class<?>[0]);
                    getLogger().info("QA COMPLETE GOLEM "+passes);Bukkit.shutdown();
                }else if(ticks[0]>=2400){throw new IllegalStateException("Golem timeout: source="+from+" destination="+to+" hand="+hand+" state="+first.getGolemState()+" loc="+first.getLocation());}
            }catch(Throwable e){task[0].cancel();fail(e);}
        },2,2);
    }

    private void multiGolemPhase(World w)throws Exception{
        UUID srcId=UUID.fromString("4259f351-4d15-445b-bccc-777777777771");
        UUID dstId=UUID.fromString("4259f351-4d15-445b-bccc-888888888882");
        for(int x=140;x<=164;x++)for(int z=140;z<=154;z++){
            w.setChunkForceLoaded(x>>4,z>>4,true);
            w.getBlockAt(x,79,z).setType(Material.STONE);
            for(int y=80;y<=83;y++)w.getBlockAt(x,y,z).setType(Material.AIR);
        }
        Block copperA=w.getBlockAt(143,80,144),copperB=w.getBlockAt(160,80,150),
              destA=w.getBlockAt(145,80,144),destB=w.getBlockAt(158,80,150);
        copperA.setType(Material.WAXED_COPPER_CHEST);copperB.setType(Material.WAXED_OXIDIZED_COPPER_CHEST);
        destA.setType(Material.CHEST);destB.setType(Material.CHEST);
        Object source=make(srcId,"CHEST","QA Competing Golem Source"),target=make(dstId,"CHEST","QA Competing Golem Target");
        attach(source,copperA);attach(source,copperB);attach(target,destA);attach(target,destB);
        resize(source,2);resize(target,2);page(source,1).setItem(0,new ItemStack(Material.DIAMOND,32));page(target,1).setItem(0,new ItemStack(Material.DIAMOND,1));
        grantGolem(copperA,srcId,true);grantGolem(copperB,srcId,true);grantGolem(destA,dstId,true);grantGolem(destB,dstId,true);
        call(plugin,"structural",new Class<?>[0]);
        CopperGolem first=w.spawn(new Location(w,143.5,80,145.5),CopperGolem.class);
        CopperGolem second=w.spawn(new Location(w,160.5,80,149.5),CopperGolem.class);
        first.setRemoveWhenFarAway(false);second.setRemoveWhenFarAway(false);
        Set<UUID> opened=new HashSet<>(),carriedBy=new HashSet<>();
        Bukkit.getPluginManager().registerEvents(new Listener(){
            @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
            public void opened(GenericGameEvent e){
                if(e.getEvent()!=GameEvent.CONTAINER_OPEN||!(e.getEntity() instanceof CopperGolem golem))return;
                if((golem.equals(first)||golem.equals(second))&&(e.getLocation().getBlock().equals(copperA)||e.getLocation().getBlock().equals(copperB)))opened.add(golem.getUniqueId());
            }
        },this);
        final int[] time={0};final BukkitTask[] task={null};
        task[0]=Bukkit.getScheduler().runTaskTimer(this,()->{
            try{
                time[0]+=2;
                int from=countAll(source,Material.DIAMOND),to=countAll(target,Material.DIAMOND),held=0;
                for(CopperGolem golem:List.of(first,second)){
                    ItemStack item=golem.getEquipment().getItemInMainHand();
                    if(item.getType()==Material.DIAMOND){
                        held+=item.getAmount();carriedBy.add(golem.getUniqueId());
                        if(!opened.contains(golem.getUniqueId()))throw new IllegalStateException("Item assigned to a golem that did not actually open a linked copper chest");
                    }
                }
                if(from+to+held!=33)throw new IllegalStateException("Multi-golem conservation: "+from+"/"+to+"/"+held);
                for(Block b:List.of(copperA,copperB,destA,destB))if(!inv(b).isEmpty())throw new IllegalStateException("Raw buffer detected");
                if(from==0&&to==33&&held==0){
                    task[0].cancel();check(carriedBy.size()==2,"Both actual golems obtained items only after their own copper chest opening");
                    check(from+to+held==33&&count(page(target,1),Material.DIAMOND)==33,"Two golems sharing paginated virtual source preserve every item and match later-page stack");
                    check(List.of(copperA,copperB,destA,destB).stream().allMatch(b->inv(b).isEmpty()),"Concurrent golems leave all physical nodes empty");
                    first.remove();second.remove();call(plugin,"structural",new Class<?>[0]);
                    getLogger().info("QA COMPLETE GOLEM_MULTI "+passes);Bukkit.shutdown();
                }else if(time[0]>2400)throw new IllegalStateException("Multi-golem timeout: "+from+"/"+to+"/"+held+" carriedBy="+carriedBy.size());
            }catch(Throwable error){task[0].cancel();fail(error);}
        },2,2);
    }

    private void grantCart(Block block,UUID id,String mode){
        TileState tile=(TileState)block.getState();NamespacedKey k=new NamespacedKey(plugin,"cart-"+id);
        if(mode.equals("OFF"))tile.getPersistentDataContainer().remove(k);else tile.getPersistentDataContainer().set(k,PersistentDataType.STRING,mode);
        if(!tile.update())throw new IllegalStateException("Cannot configure QA cart station");
    }
    private void rail(Block b){
        b.getRelative(BlockFace.DOWN).setType(Material.STONE);
        b.setType(Material.RAIL);
        var data=(org.bukkit.block.data.Rail)b.getBlockData();data.setShape(org.bukkit.block.data.Rail.Shape.NORTH_SOUTH);b.setBlockData(data);
    }
    private void cartPhase(World w)throws Exception{
        UUID srcId=UUID.fromString("4259f351-4d15-445b-bccc-999999999991");
        UUID dstId=UUID.fromString("4259f351-4d15-445b-bccc-999999999992");
        for(int x=116;x<=132;x++)for(int z=116;z<=125;z++){
            w.setChunkForceLoaded(x>>4,z>>4,true);
            w.getBlockAt(x,79,z).setType(Material.STONE);
            for(int y=80;y<=83;y++)w.getBlockAt(x,y,z).setType(Material.AIR);
        }
        Block src=w.getBlockAt(120,80,120),srcRail=w.getBlockAt(121,80,120),conflict=w.getBlockAt(122,80,120),
              dst=w.getBlockAt(126,80,120),dstRail=w.getBlockAt(127,80,120);
        src.setType(Material.CHEST);conflict.setType(Material.CHEST);dst.setType(Material.BARREL);
        rail(srcRail);rail(dstRail);
        Object source=make(srcId,"CHEST","QA Rail Source"),target=make(dstId,"CHEST","QA Rail Destination");
        attach(source,src);attach(source,conflict);attach(target,dst);
        resize(source,2);resize(target,2);page(source,1).setItem(0,new ItemStack(Material.STONE,4));for(int i=0;i<54;i++)page(target,0).setItem(i,new ItemStack(Material.DIRT,64));
        call(plugin,"structural",new Class<?>[0]);
        StorageMinecart cart=w.spawn(srcRail.getLocation().add(.5,.1,.5),StorageMinecart.class);
        cart.setVelocity(new org.bukkit.util.Vector());
        final int[] stage={0},time={0},events={0};final boolean[] veto={false},revokeDuringEvent={false};
        Bukkit.getPluginManager().registerEvents(new Listener(){
            @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
            public void stationMove(InventoryMoveItemEvent event){
                if(!event.getInitiator().equals(cart.getInventory()))return;
                events[0]++;
                if(veto[0])event.setCancelled(true);
                if(revokeDuringEvent[0]){revokeDuringEvent[0]=false;grantCart(src,srcId,"OFF");}
            }
        },this);
        HopperMinecart hopperCart=w.spawn(dstRail.getLocation().add(.5,.1,.5),HopperMinecart.class);
        hopperCart.setVelocity(new org.bukkit.util.Vector());
        // The destination is inactive until its own stage.
        final BukkitTask[] task={null};
        task[0]=Bukkit.getScheduler().runTaskTimer(this,()->{
            try{
                time[0]+=2;
                int from=countAll(source,Material.STONE),to=countAll(target,Material.STONE),
                    carried=count(cart.getInventory(),Material.STONE),other=count(hopperCart.getInventory(),Material.STONE);
                if(from+to+carried+other!=4)throw new IllegalStateException("Rail conservation: "+from+"/"+to+"/"+carried+"/"+other);
                if(!inv(src).isEmpty()||!inv(conflict).isEmpty()||!inv(dst).isEmpty())throw new IllegalStateException("Physical station inventories must remain empty");
                switch(stage[0]){
                    case 0 -> {if(time[0]>=24){
                        check(from==4&&carried==0,"Unauthorized cart cannot extract from private storage");
                        for(int i=0;i<cart.getInventory().getSize();i++)cart.getInventory().setItem(i,new ItemStack(Material.DIRT,64));
                        grantCart(src,srcId,"LOAD");stage[0]++;time[0]=0;
                    }}
                    case 1 -> {if(time[0]>=24){
                        check(from==4&&carried==0,"Full storage cart refuses transfer without removing source");
                        cart.getInventory().clear();grantCart(conflict,srcId,"LOAD");stage[0]++;time[0]=0;
                    }}
                    case 2 -> {if(time[0]>=24){
                        check(from==4&&carried==0,"Two adjacent grants are ambiguous and fail closed");
                        grantCart(conflict,srcId,"OFF");veto[0]=true;stage[0]++;time[0]=0;
                    }}
                    case 3 -> {if(time[0]>=32){
                        check(from==4&&carried==0&&events[0]>0,"Other plugin's InventoryMoveItemEvent veto respected");
                        veto[0]=false;revokeDuringEvent[0]=true;stage[0]=31;time[0]=0;
                    }}
                    case 31 -> {if(time[0]>=24){
                        check(!revokeDuringEvent[0]&&from==4&&carried==0,"Revocation during transfer event rechecked before inventory commit");
                        grantCart(src,srcId,"LOAD");
                        plugin.getConfig().set("features.minecart-stations",false);stage[0]=32;time[0]=0;
                    }}
                    case 32 -> {if(time[0]>=24){
                        check(from==4&&carried==0,"Disabled station feature permits no transfer despite grant");
                        plugin.getConfig().set("features.minecart-stations",true);stage[0]=4;time[0]=0;
                    }}
                    case 4 -> {
                        if(carried==4){
                            check(from==0,"Actual native storage cart loads 4 items from a virtual node");
                            grantCart(src,srcId,"OFF");cart.teleport(dstRail.getLocation().add(.5,.1,.5));cart.setVelocity(new org.bukkit.util.Vector());
                            // Avoid two carts physically colliding while testing unloading.
                            hopperCart.teleport(srcRail.getLocation().add(.5,.1,.5));hopperCart.setVelocity(new org.bukkit.util.Vector());
                            grantCart(dst,dstId,"UNLOAD");stage[0]++;time[0]=0;
                        }else if(time[0]>120)throw new IllegalStateException("Storage cart load timeout at "+cart.getLocation()+" speed="+cart.getVelocity()+" from="+from+" held="+carried);
                    }
                    case 5 -> {
                        if(to==4){
                            check(carried==0&&count(page(target,1),Material.STONE)==4,"Actual storage cart unloads all 4 items into later page of virtual barrel");page(target,0).clear();
                            grantCart(dst,dstId,"OFF");cart.teleport(new Location(w,129.5,80,121.5));cart.setVelocity(new org.bukkit.util.Vector());
                            // Use the same virtual items for the hopper-cart cycle; no new stone.
                            grantCart(dst,dstId,"LOAD");hopperCart.teleport(dstRail.getLocation().add(.5,.1,.5));hopperCart.setVelocity(new org.bukkit.util.Vector());
                            hopperCart.setEnabled(false);stage[0]++;time[0]=0;
                        }else if(time[0]>120)throw new IllegalStateException("Storage cart unload timeout: "+to+"/"+carried);
                    }
                    case 6 -> {if(time[0]>=24){
                        check(to==4&&other==0,"Disabled hopper cart cannot load from station");
                        hopperCart.setEnabled(true);stage[0]++;time[0]=0;
                    }}
                    case 7 -> {
                        if(other==4){
                            check(to==0,"Actual hopper cart loads from virtual barrel");
                            for(int i=0;i<54;i++)page(source,0).setItem(i,new ItemStack(Material.DIRT,64));grantCart(dst,dstId,"OFF");hopperCart.teleport(srcRail.getLocation().add(.5,.1,.5));hopperCart.setVelocity(new org.bukkit.util.Vector());
                            grantCart(src,srcId,"UNLOAD");stage[0]++;time[0]=0;
                        }else if(time[0]>120)throw new IllegalStateException("Hopper cart load timeout: "+to+"/"+other+" enabled="+hopperCart.isEnabled());
                    }
                    case 8 -> {
                        if(from==4){
                            check(other==0&&count(page(source,1),Material.STONE)==4,"Actual hopper cart unloads to later page of virtual chest");
                            check(from+to+carried+other==4,"All four stone conserved across storage and hopper cart cycles");
                            check(inv(src).isEmpty()&&inv(dst).isEmpty(),"No physical staging during cart station transfers");
                            grantCart(src,srcId,"OFF");task[0].cancel();cart.remove();hopperCart.remove();call(plugin,"structural",new Class<?>[0]);
                            getLogger().info("QA COMPLETE CART "+passes);Bukkit.shutdown();
                        }else if(time[0]>120)throw new IllegalStateException("Hopper cart unload timeout: "+from+"/"+other);
                    }
                    default -> throw new IllegalStateException("Unexpected QA stage");
                }
            }catch(Throwable error){task[0].cancel();fail(error);}
        },2,2);
    }

    private static final UUID FEATURE_CHEST=UUID.fromString("4259f351-4d15-445b-bccc-666666666682");
    private static final UUID FEATURE_CRAFT=UUID.fromString("4259f351-4d15-445b-bccc-666666666683");
    private List<org.bukkit.entity.ItemDisplay> nodeDisplays(Block block){
        return block.getWorld().getNearbyEntities(block.getLocation().add(.5,1.08,.5),.7,.7,.7).stream()
            .filter(e->e instanceof org.bukkit.entity.ItemDisplay&&e.isValid()).map(e->(org.bukkit.entity.ItemDisplay)e).toList();
    }
    private void featureReload(String key,boolean value){
        plugin.getConfig().set("features."+key,value);plugin.saveConfig();
        if(!Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"chestflow reload"))throw new IllegalStateException("Reload command unavailable");
    }
    private void featurePhase(World w)throws Exception{
        int cx=13,cz=13;w.setChunkForceLoaded(cx,cz,true);
        Block link=w.getBlockAt(210,85,210),incoming=w.getBlockAt(211,85,210);
        link.setType(Material.BARREL);incoming.setType(Material.HOPPER);w.getBlockAt(211,84,210).setType(Material.STONE);
        var dir=(org.bukkit.block.data.Directional)incoming.getBlockData();dir.setFacing(BlockFace.WEST);incoming.setBlockData(dir);
        Object n=make(FEATURE_CHEST,"CHEST","Feature Storage");attach(n,link);grant(incoming,FEATURE_CHEST,true);
        virtual(n).setItem(0,new ItemStack(Material.DIAMOND,3));
        Block table=w.getBlockAt(6,80,6),craftInput=w.getBlockAt(7,80,6),output=w.getBlockAt(6,79,6);
        table.setType(Material.CRAFTING_TABLE);craftInput.setType(Material.BARREL);output.setType(Material.HOPPER);w.getBlockAt(6,78,6).setType(Material.STONE);
        Object craft=make(FEATURE_CRAFT,"CRAFT","Feature Craft");attach(craft,table);
        ItemStack[] recipe=new ItemStack[9];recipe[0]=new ItemStack(Material.OAK_LOG);set(craft,"recipe",recipe);
        grant(craftInput,FEATURE_CRAFT,true);grant(output,FEATURE_CRAFT,true);
        call(plugin,"structural",new Class<?>[0]);
        Path data=plugin.getDataFolder().toPath().resolve("state.yml");byte[] last=Files.readAllBytes(data);
        final int[] stage={0},reloadWait={0};final BukkitTask[] task={null};final UUID[] oldDisplay={null},foreignDisplay={null};
        task[0]=Bukkit.getScheduler().runTaskTimer(this,()->{
            try{
                switch(stage[0]++){
                    case 0 -> {
                        var displays=nodeDisplays(link);
                        check(displays.size()==1&&!displays.getFirst().isPersistent()&&displays.getFirst().getItemStack().getType()==Material.DIAMOND,"Exactly one nonpersistent display representing virtual stock");
                        oldDisplay[0]=displays.getFirst().getUniqueId();
                        featureReload("item-displays",false);
                        check(nodeDisplays(link).isEmpty(),"Reload immediately removes disabled displays");
                        check(Arrays.equals(last,Files.readAllBytes(data))&&count(virtual(n),Material.DIAMOND)==3,"Reload changes config, not exact saved storage");
                        inv(incoming).setItem(0,new ItemStack(Material.EMERALD,2));
                    }
                    case 1 -> {
                        check(count(virtual(n),Material.EMERALD)==2&&count(inv(incoming),Material.EMERALD)==0&&nodeDisplays(link).isEmpty(),"Display toggle leaves native chestlink routing active");
                        featureReload("item-displays",true);
                        plugin.getConfig().set("native-hopper-search",false);plugin.saveConfig();
                        check(Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"chestflow reload"),"Reload selects explicit physical-event fallback mode");
                        inv(incoming).setItem(0,new ItemStack(Material.EMERALD,1));
                        virtual(n).setItem(0,new ItemStack(Material.IRON_INGOT,7));
                    }
                    case 2 -> {
                        check(count(virtual(n),Material.EMERALD)==3&&inv(incoming).isEmpty()&&inv(link).isEmpty(),"Healthy deferred fallback transfers exactly one item without physical staging");
                        var displays=nodeDisplays(link);check(displays.size()==1&&displays.getFirst().getItemStack().getType()==Material.IRON_INGOT&&!displays.getFirst().getUniqueId().equals(oldDisplay[0]),"Reenabled display has current representative material and no duplicate");
                        oldDisplay[0]=displays.getFirst().getUniqueId();virtual(n).setItem(0,new ItemStack(Material.GOLD_INGOT,9));
                        plugin.getConfig().set("native-hopper-search",true);plugin.saveConfig();Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"chestflow reload");
                    }
                    case 3 -> {
                        var displays=nodeDisplays(link);check(displays.size()==1&&displays.getFirst().getUniqueId().equals(oldDisplay[0])&&displays.getFirst().getItemStack().getType()==Material.GOLD_INGOT,"Existing display updates in place, no accumulating entities");
                        featureReload("chestlinks",false);
                        inv(incoming).setItem(0,new ItemStack(Material.DIAMOND,5));inv(craftInput).setItem(0,new ItemStack(Material.OAK_LOG,1));
                    }
                    case 4 -> {
                        check(count(inv(incoming),Material.DIAMOND)==5&&countAll(n,Material.DIAMOND)==0&&inv(link).isEmpty(),"Disabled linked chest blocks native hopper without physical fallback");
                        check(count(inv(output),Material.OAK_PLANKS)==4&&inv(craftInput).isEmpty(),"AutoCraft remains enabled and functional when chestlinks are disabled");
                        check(nodeDisplays(link).isEmpty(),"Disabled chestlink does not display stale item");
                        featureReload("autocraft",false);featureReload("chestlinks",true);
                        inv(craftInput).setItem(0,new ItemStack(Material.OAK_LOG,1));
                    }
                    case 5 -> {
                        check(count(virtual(n),Material.DIAMOND)==5&&inv(incoming).isEmpty(),"Reenabled chestlink resumes exact authorized hopper transfer");
                        check(count(inv(craftInput),Material.OAK_LOG)==1&&count(inv(output),Material.OAK_PLANKS)==4,"Disabled AutoCraft independently retains ingredients");
                        var displays=nodeDisplays(link);check(displays.size()==1,"Reenabled chestlink creates precisely one display");
                        inv(link).setItem(0,new ItemStack(Material.STONE,1));inv(incoming).setItem(0,new ItemStack(Material.DIAMOND,1));
                    }
                    case 6 -> {
                        check(count(inv(incoming),Material.DIAMOND)==1&&countAll(n,Material.DIAMOND)==5&&count(inv(link),Material.STONE)==1,"Unexpected physical contents block native routing without hiding or changing items");
                        inv(link).clear();var barrel=(Barrel)link.getState();barrel.setLock("Test lock");barrel.update();
                    }
                    case 7 -> {
                        check(count(inv(incoming),Material.DIAMOND)==1&&countAll(n,Material.DIAMOND)==5&&inv(link).isEmpty(),"Locked linked barrel blocks authorized native routing");
                        var barrel=(Barrel)link.getState();barrel.setLock(null);barrel.update();
                    }
                    case 8 -> {
                        check(count(virtual(n),Material.DIAMOND)==6&&inv(incoming).isEmpty(),"Unlock and restored empty raw node allow normal transfer again");
                        var displays=nodeDisplays(link);check(displays.size()==1,"One display still exists before actual unload");
                        oldDisplay[0]=displays.getFirst().getUniqueId();
                        var foreign=w.spawn(link.getLocation().add(.5,1.08,.5),org.bukkit.entity.ItemDisplay.class,d->{d.setPersistent(true);d.setItemStack(new ItemStack(Material.BOOK));});
                        foreignDisplay[0]=foreign.getUniqueId();
                        check(nodeDisplays(link).size()==2,"Unrelated persistent decorative display coexists before unload");
                        w.setChunkForceLoaded(cx,cz,false);w.unloadChunk(cx,cz,true);
                    }
                    case 9 -> {
                        check(!w.isChunkLoaded(cx,cz),"Display-containing chunk actually unloaded");
                        Entity old=Bukkit.getEntity(oldDisplay[0]);
                        check(!((Map<?,?>)field(plugin,"displays")).containsValue(oldDisplay[0])&&(old==null||!old.isValid()),"Unloaded display is removed from world and plugin index");
                        check(countAll(n,Material.GOLD_INGOT)==9&&countAll(n,Material.EMERALD)==3&&countAll(n,Material.DIAMOND)==6,"Virtual contents preserved while chunk is absent");
                        w.setChunkForceLoaded(cx,cz,true);w.getChunkAt(cx,cz);
                        check(w.isChunkLoaded(cx,cz)&&link.getType()==Material.BARREL,"Chunk and original physical node actually reloaded");
                    }
                    case 10 -> {
                        var displays=nodeDisplays(link);
                        var owned=displays.stream().filter(d->d.getPersistentDataContainer().has(new NamespacedKey(plugin,"display-node"),PersistentDataType.STRING)).toList();
                        if(owned.isEmpty()&&reloadWait[0]++<3){stage[0]=10;break;}
                        check(owned.size()==1&&!owned.getFirst().getUniqueId().equals(oldDisplay[0])&&!owned.getFirst().isPersistent(),"Loaded chunk recreates exactly one owned ephemeral display: count="+owned.size()+" total="+displays.size()+" loaded="+w.isChunkLoaded(cx,cz));
                        check(displays.size()==2&&displays.stream().anyMatch(d->d.getUniqueId().equals(foreignDisplay[0])&&d.isPersistent()&&d.getItemStack().getType()==Material.BOOK),"Unrelated persistent display remains intact, no stray plugin displays");
                        check(inv(link).isEmpty(),"Physical linked node remains empty throughout toggles and unload");
                        task[0].cancel();getLogger().info("QA COMPLETE FEATURE_LIFECYCLE "+passes);Bukkit.shutdown();
                    }
                    default -> throw new IllegalStateException("Unexpected feature stage");
                }
            }catch(Throwable failure){task[0].cancel();fail(failure);}
        },60,60);
    }

    private static final UUID BLOCK_SRC=UUID.fromString("4259f351-4d15-445b-bccc-666666666684");
    private static final UUID BLOCK_CRAFT=UUID.fromString("4259f351-4d15-445b-bccc-666666666685");
    private static final UUID SILK_NET=UUID.fromString("4259f351-4d15-445b-bccc-666666666686");
    private Object makeOwned(UUID id,UUID owner,String type,String name)throws Exception{
        @SuppressWarnings({"unchecked","rawtypes"}) Object value=Enum.valueOf((Class<? extends Enum>)kind,type);
        Constructor<?> c=network.getDeclaredConstructor(UUID.class,UUID.class,kind,String.class);c.setAccessible(true);
        Object n=c.newInstance(id,owner,value,name);call(catalog,"add",new Class<?>[]{network},n);return n;
    }
    private void silkLifePhase(World w)throws Exception{
        final BukkitTask[] waiting={null};final int[] tries={0};
        waiting[0]=Bukkit.getScheduler().runTaskTimer(this,()->{
            try{
                org.bukkit.entity.Player owner=Bukkit.getPlayerExact("QAOwning"),visitor=Bukkit.getPlayerExact("QAVisitor");
                if(owner!=null&&visitor!=null){waiting[0].cancel();silkWithPlayers(w,owner,visitor);}
                else if(++tries[0]>100)throw new IllegalStateException("Two native test clients never joined");
            }catch(Throwable failure){waiting[0].cancel();fail(failure);}
        },20,10);
    }
    private void silkWithPlayers(World w,org.bukkit.entity.Player owner,org.bukkit.entity.Player visitor)throws Exception{
        for(int x=0;x<=16;x++)for(int z=0;z<=8;z++){
            w.setChunkForceLoaded(x>>4,z>>4,true);w.getBlockAt(x,79,z).setType(Material.STONE);
            for(int y=80;y<=83;y++)w.getBlockAt(x,y,z).setType(Material.AIR);
        }
        Block denied=w.getBlockAt(2,80,2),movable=w.getBlockAt(8,80,2),adjacent=w.getBlockAt(10,80,2),linkedChest=w.getBlockAt(13,80,2);
        denied.setType(Material.BARREL);movable.setType(Material.BARREL);adjacent.setType(Material.BARREL);linkedChest.setType(Material.CHEST);
        Object n=makeOwned(SILK_NET,owner.getUniqueId(),"CHEST","Silk Life");
        for(Block block:List.of(denied,movable,adjacent,linkedChest))attach(n,block);
        virtual(n).setItem(0,new ItemStack(Material.EMERALD,10));call(plugin,"structural",new Class<?>[0]);
        owner.setGameMode(GameMode.SURVIVAL);visitor.setGameMode(GameMode.SURVIVAL);
        owner.getInventory().clear();visitor.getInventory().clear();
        ItemStack axe=new ItemStack(Material.DIAMOND_AXE);axe.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.SILK_TOUCH,1);
        owner.getInventory().setItem(0,axe.clone());visitor.getInventory().setItem(0,axe.clone());
        owner.getInventory().setHeldItemSlot(0);visitor.getInventory().setHeldItemSlot(0);
        visitor.teleport(movable.getLocation().add(.5,0,-1.5));
        owner.teleport(denied.getLocation().add(.5,0,-1.5));
        NamespacedKey key=new NamespacedKey(plugin,"network-id");
        final org.bukkit.entity.Item[] drop={null};final boolean[] realDrop={false};final ItemStack[] tokenFixture={null};
        Bukkit.getPluginManager().registerEvents(new Listener(){
            @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
            public void drops(org.bukkit.event.block.BlockDropItemEvent e){
                if(!e.getBlock().equals(movable)||!e.getPlayer().equals(owner))return;
                realDrop[0]=true;
                for(org.bukkit.entity.Item item:e.getItems()){
                    ItemStack stack=item.getItemStack();
                    if(stack.getType()==Material.BARREL&&stack.hasItemMeta()&&SILK_NET.toString().equals(stack.getItemMeta().getPersistentDataContainer().get(key,PersistentDataType.STRING)))drop[0]=item;
                }
            }
        },this);
        final int[] stage={0},time={0};final BukkitTask[] task={null};
        Block visitorPlace=w.getBlockAt(10,80,5),ownerPlace=w.getBlockAt(8,80,5),deniedPlace=w.getBlockAt(3,80,4),
            distancePlace=w.getBlockAt(15,80,5),ordinaryChest=w.getBlockAt(11,80,2),doubleNeighbor=w.getBlockAt(14,80,2);
        task[0]=Bukkit.getScheduler().runTaskTimer(this,()->{
            try{
                time[0]+=2;
                switch(stage[0]){
                    case 0 -> {if(time[0]>=20){
                        check(!visitor.breakBlock(movable)&&movable.getType()==Material.BARREL,"Actual unauthorized player break refuses linked barrel");
                        check(!owner.breakBlock(denied)&&denied.getType()==Material.BARREL,"WorldGuard protects existing linked barrel from owner break");
                        check(countAll(n,Material.EMERALD)==10,"Denied break attempts preserve virtual stock");
                        owner.teleport(movable.getLocation().add(.5,0,-1.5));stage[0]++;time[0]=0;
                    }}
                    case 1 -> {if(time[0]>=12){
                        check(owner.breakBlock(movable)&&movable.getType().isAir(),"Actual owner Silk Touch break of allowed barrel succeeds");
                        check(realDrop[0]&&drop[0]!=null,"Native BlockDropItemEvent produces a barrel tagged with exact network UUID");
                        drop[0].setPickupDelay(0);owner.teleport(drop[0].getLocation());stage[0]++;time[0]=0;
                    }}
                    case 2 -> {
                        int slot=-1;
                        for(int i=0;i<36;i++){ItemStack item=owner.getInventory().getItem(i);if(item!=null&&item.hasItemMeta()&&SILK_NET.toString().equals(item.getItemMeta().getPersistentDataContainer().get(key,PersistentDataType.STRING))){slot=i;break;}}
                        if(slot>=0){
                            check(countAll(n,Material.EMERALD)==10&&((Set<?>)field(n,"nodes")).size()==3,"Break detaches only the original node; entire virtual stock remains");
                            ItemStack token=owner.getInventory().getItem(slot).clone();tokenFixture[0]=token.clone();
                            if(slot!=0){owner.getInventory().setItem(slot,owner.getInventory().getItem(0));owner.getInventory().setItem(0,token);}
                            // Deliberate duplicate fixture for testing a traded/stolen token's authorization, not a game-generated copy.
                            visitor.getInventory().setItem(0,token.clone());visitor.getInventory().setHeldItemSlot(0);
                            visitor.teleport(visitorPlace.getLocation().add(.5,0,-1.5));
                            getLogger().info("QA READY VISITOR_PLACE");stage[0]++;time[0]=0;
                        }else if(time[0]>120)throw new IllegalStateException("Actual tagged barrel was not picked up");
                    }
                    case 3 -> {
                        if(visitorPlace.getType()==Material.BARREL&&time[0]>=20){
                            check(((Set<?>)field(n,"nodes")).size()==3&&inv(visitorPlace).isEmpty(),"Actual visitor placement of tagged barrel does not attach private network");
                            owner.teleport(deniedPlace.getLocation().add(.5,0,-1.5));owner.getInventory().setHeldItemSlot(0);
                            getLogger().info("QA READY DENIED_PLACE");stage[0]++;time[0]=0;
                        }else if(time[0]>200)throw new IllegalStateException("Visitor native placement not observed");
                    }
                    case 4 -> {if(time[0]>=40){
                        ItemStack held=owner.getInventory().getItemInMainHand();
                        check(deniedPlace.getType().isAir()&&held.hasItemMeta()&&SILK_NET.toString().equals(held.getItemMeta().getPersistentDataContainer().get(key,PersistentDataType.STRING)),"WorldGuard rejects actual tagged placement, original token stays in owner's hand");
                        check(((Set<?>)field(n,"nodes")).size()==3&&countAll(n,Material.EMERALD)==10,"Denied placement does not reattach or spend virtual stock");
                        owner.teleport(ownerPlace.getLocation().add(.5,0,-1.5));getLogger().info("QA READY OWNER_PLACE");stage[0]++;time[0]=0;
                    }}
                    case 5 -> {
                        if(ownerPlace.getType()==Material.BARREL&&time[0]>=20){
                            check(((Set<?>)field(n,"nodes")).size()==4&&countAll(n,Material.EMERALD)==10&&inv(ownerPlace).isEmpty(),"Owner's actual tagged barrel placement restores original virtual network without duplication");
                            // Reuse a deliberately copied test token solely for distance refusal.
                            plugin.getConfig().set("limits.chestlink-distance",1);plugin.saveConfig();Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"chestflow reload");
                            owner.getInventory().setItem(0,tokenFixture[0].clone());owner.getInventory().setHeldItemSlot(0);
                            owner.teleport(distancePlace.getLocation().add(.5,0,-1.5));getLogger().info("QA READY DISTANCE_PLACE");stage[0]++;time[0]=0;
                        }else if(time[0]>200)throw new IllegalStateException("Owner native placement not observed");
                    }
                    case 6 -> {if(time[0]>=40){
                        check(distancePlace.getType()==Material.BARREL&&inv(distancePlace).isEmpty()&&((Set<?>)field(n,"nodes")).size()==4,"Actual tagged barrel beyond configured distance remains ordinary and virtual stock unchanged");
                        plugin.getConfig().set("limits.chestlink-distance",-1);plugin.saveConfig();Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"chestflow reload");
                        owner.getInventory().setItem(0,new ItemStack(Material.CHEST));owner.getInventory().setHeldItemSlot(0);
                        owner.teleport(ordinaryChest.getLocation().add(.5,0,-1.5));getLogger().info("QA READY ADJACENT_BARREL");stage[0]++;time[0]=0;
                    }}
                    case 7 -> {if(time[0]>=40){
                        check(ordinaryChest.getType()==Material.CHEST&&inv(adjacent).isEmpty(),"Ordinary chest may be placed beside linked barrel without creating a double chest");
                        check(((Set<?>)field(n,"nodes")).size()==4,"Adjacent ordinary chest is not silently linked");
                        owner.getInventory().setItem(0,new ItemStack(Material.CHEST));owner.getInventory().setHeldItemSlot(0);
                        owner.teleport(doubleNeighbor.getLocation().add(.5,0,-1.5));getLogger().info("QA READY DOUBLE_CHEST");stage[0]++;time[0]=0;
                    }}
                    case 8 -> {if(time[0]>=40){
                        check(doubleNeighbor.getType().isAir()&&linkedChest.getBlockData() instanceof org.bukkit.block.data.type.Chest c&&c.getType()==org.bukkit.block.data.type.Chest.Type.SINGLE,"Linked chest still refuses potential double chest placement");
                        check(countAll(n,Material.EMERALD)==10&&((Set<?>)field(n,"nodes")).size()==4,"Exact stock and link count conserved through Silk Touch lifecycle");
                        task[0].cancel();getLogger().info("QA COMPLETE SILK_LIFE "+passes);Bukkit.shutdown();
                    }}
                    default -> throw new IllegalStateException("Unexpected Silk Touch stage");
                }
            }catch(Throwable failure){task[0].cancel();fail(failure);}
        },2,2);
    }

    private void blockProtectionPhase(World w)throws Exception{
        // All coordinates are in disposable isolated test chunks.
        for(int x=0;x<=3;x++)for(int z=0;z<=3;z++)w.setChunkForceLoaded(x,z,true);
        Block entityTarget=w.getBlockAt(10,85,10),blockTarget=w.getBlockAt(25,85,10);
        entityTarget.setType(Material.BARREL);blockTarget.setType(Material.BARREL);
        Object n=make(BLOCK_SRC,"CHEST","Protected Block Stock");attach(n,entityTarget);attach(n,blockTarget);
        virtual(n).setItem(0,new ItemStack(Material.EMERALD,10));call(plugin,"structural",new Class<?>[0]);
        Block entityNeighbor=w.getBlockAt(12,85,10),blockNeighbor=w.getBlockAt(27,85,10);
        entityNeighbor.setType(Material.GLASS);blockNeighbor.setType(Material.GLASS);
        final boolean[] entityBefore={false},entityAfter={false},blockBefore={false},blockAfter={false};
        final boolean[] pushBefore={false},pushAfter={false},pullBefore={false},pullAfter={false};
        final Block pushTarget=w.getBlockAt(36,85,10),pullTarget=w.getBlockAt(47,85,10);
        Object craft=make(BLOCK_CRAFT,"CRAFT","Protected Piston");
        Bukkit.getPluginManager().registerEvents(new Listener(){
            @EventHandler(priority=EventPriority.LOWEST) public void entityBefore(org.bukkit.event.entity.EntityExplodeEvent e){if(e.getEntity() instanceof org.bukkit.entity.TNTPrimed&&e.blockList().contains(entityTarget))entityBefore[0]=true;}
            @EventHandler(priority=EventPriority.MONITOR) public void entityAfter(org.bukkit.event.entity.EntityExplodeEvent e){if(entityBefore[0]&&e.getEntity() instanceof org.bukkit.entity.TNTPrimed&&!e.blockList().contains(entityTarget))entityAfter[0]=true;}
            @EventHandler(priority=EventPriority.LOWEST) public void blockBefore(org.bukkit.event.block.BlockExplodeEvent e){if(e.blockList().contains(blockTarget))blockBefore[0]=true;}
            @EventHandler(priority=EventPriority.MONITOR) public void blockAfter(org.bukkit.event.block.BlockExplodeEvent e){if(blockBefore[0]&&!e.blockList().contains(blockTarget))blockAfter[0]=true;}
            @EventHandler(priority=EventPriority.LOWEST) public void pushBefore(org.bukkit.event.block.BlockPistonExtendEvent e){if(e.getBlocks().contains(pushTarget))pushBefore[0]=true;}
            @EventHandler(priority=EventPriority.MONITOR) public void pushAfter(org.bukkit.event.block.BlockPistonExtendEvent e){if(e.getBlocks().contains(pushTarget)&&e.isCancelled())pushAfter[0]=true;}
            @EventHandler(priority=EventPriority.LOWEST) public void pullBefore(org.bukkit.event.block.BlockPistonRetractEvent e){if(e.getBlocks().contains(pullTarget))pullBefore[0]=true;}
            @EventHandler(priority=EventPriority.MONITOR) public void pullAfter(org.bukkit.event.block.BlockPistonRetractEvent e){if(e.getBlocks().contains(pullTarget)&&e.isCancelled())pullAfter[0]=true;}
        },this);
        w.spawn(entityTarget.getLocation().add(.5,.2,1.3),org.bukkit.entity.TNTPrimed.class,e->{e.setFuseTicks(1);e.setYield(4);});
        final int[] stage={0};final BukkitTask[] task={null};
        Block pushPiston=w.getBlockAt(35,85,10),pushPower=w.getBlockAt(34,85,10);
        Block pullPiston=w.getBlockAt(45,85,10),pullPower=w.getBlockAt(44,85,10);
        Block ordinaryPiston=w.getBlockAt(35,85,16),ordinaryPower=w.getBlockAt(34,85,16),ordinaryTarget=w.getBlockAt(36,85,16);
        task[0]=Bukkit.getScheduler().runTaskTimer(this,()->{
            try{
                switch(stage[0]++){
                    case 0 -> {
                        check(entityBefore[0]&&entityAfter[0]&&entityTarget.getType()==Material.BARREL,"Actual TNT entity event removes linked barrel from blast list");
                        check(entityNeighbor.getType().isAir(),"Explosion really affected nearby unlinked block");
                        check(countAll(n,Material.EMERALD)==10&&inv(entityTarget).isEmpty(),"Entity explosion leaves exact virtual stock and raw node");
                        w.createExplosion(blockTarget.getLocation().add(.5,.2,1.3),4f,false,true);
                    }
                    case 1 -> {
                        check(blockBefore[0]&&blockAfter[0]&&blockTarget.getType()==Material.BARREL,"Actual block explosion event protects linked barrel");
                        check(blockNeighbor.getType().isAir(),"Block explosion really affected nearby unlinked block");
                        check(countAll(n,Material.EMERALD)==10&&inv(blockTarget).isEmpty(),"Block explosion conserves virtual stock");
                        pushTarget.setType(Material.CRAFTING_TABLE);ordinaryTarget.setType(Material.CRAFTING_TABLE);
                        attach(craft,pushTarget);call(plugin,"structural",new Class<?>[0]);
                        for(Block b:List.of(pushPiston,ordinaryPiston)){
                            b.setType(Material.PISTON);var data=(org.bukkit.block.data.Directional)b.getBlockData();data.setFacing(BlockFace.EAST);b.setBlockData(data);
                        }
                        pushPower.setType(Material.REDSTONE_BLOCK);ordinaryPower.setType(Material.REDSTONE_BLOCK);
                    }
                    case 2 -> {
                        check(pushBefore[0]&&pushAfter[0]&&pushTarget.getType()==Material.CRAFTING_TABLE,"Actual powered piston push of linked crafting table vetoed");
                        check(w.getBlockAt(37,85,16).getType()==Material.CRAFTING_TABLE,"Unlinked crafting table actually moves under ordinary piston");
                        pullPiston.setType(Material.STICKY_PISTON);var data=(org.bukkit.block.data.Directional)pullPiston.getBlockData();data.setFacing(BlockFace.EAST);pullPiston.setBlockData(data);pullPower.setType(Material.REDSTONE_BLOCK);
                    }
                    case 3 -> {
                        check(w.getBlockAt(46,85,10).getType()==Material.PISTON_HEAD,"Sticky piston genuinely extended before pull fixture");
                        pullTarget.setType(Material.CRAFTING_TABLE);attach(craft,pullTarget);call(plugin,"structural",new Class<?>[0]);pullPower.setType(Material.AIR);
                    }
                    case 4 -> {
                        check(pullBefore[0]&&pullAfter[0]&&pullTarget.getType()==Material.CRAFTING_TABLE,"Actual sticky piston pull of linked table vetoed");
                        check(((Set<?>)field(craft,"nodes")).size()==2&&countAll(n,Material.EMERALD)==10,"Both protected table links and exact virtual stock retained");
                        task[0].cancel();getLogger().info("QA COMPLETE BLOCK_PROTECTION "+passes);Bukkit.shutdown();
                    }
                    default -> throw new IllegalStateException("Unexpected block protection stage");
                }
            }catch(Throwable failure){task[0].cancel();fail(failure);}
        },30,30);
    }

    private void fallbackFailurePhase(World w)throws Exception{
        plugin.getConfig().set("native-hopper-search",false);
        Block target=w.getBlockAt(1,80,1),incoming=w.getBlockAt(1,81,1);
        target.setType(Material.CHEST);incoming.setType(Material.HOPPER);w.getBlockAt(1,79,1).setType(Material.STONE);
        Object n=make(CHEST,"CHEST","QA Deferred Fallback");attach(n,target);grant(incoming,CHEST,true);
        virtual(n).setItem(0,new ItemStack(Material.EMERALD,10));call(plugin,"structural",new Class<?>[0]);
        Path data=plugin.getDataFolder().toPath().resolve("state.yml");byte[] last=Files.readAllBytes(data);
        Files.createDirectories(getDataFolder().toPath());Files.write(getDataFolder().toPath().resolve("last-durable.yml"),last);
        final boolean[] observed={false};
        Bukkit.getPluginManager().registerEvents(new Listener(){
            @EventHandler(priority=EventPriority.MONITOR)
            public void moving(InventoryMoveItemEvent e){
                if(observed[0]||e.getSource().getLocation()==null||e.getDestination().getLocation()==null
                        ||!e.getSource().getLocation().getBlock().equals(incoming)||!e.getDestination().getLocation().getBlock().equals(target))return;
                observed[0]=true;
                try{
                    check(e.isCancelled()&&!((Set<?>)field(plugin,"scheduledMoves")).isEmpty(),"Real native hopper event queues deferred virtual fallback before failure");
                    Object original=field(plugin,"store");call(original,"close",new Class<?>[0]);
                    Path blocker=plugin.getDataFolder().toPath().resolve("qa-write-blocker");Files.writeString(blocker,"untouched blocker");
                    var constructor=original.getClass().getDeclaredConstructor(Path.class,java.util.logging.Logger.class);constructor.setAccessible(true);
                    Object failing=constructor.newInstance(blocker.resolve("state.yml"),plugin.getLogger());set(plugin,"store",failing);
                    boolean failed=false;try{call(failing,"flush",new Class<?>[]{String.class},"format: 1\n");}catch(InvocationTargetException expected){failed=true;}
                    check(failed&&(boolean)call(failing,"failed",new Class<?>[0]),"Actual write failure occurs after fallback is queued");
                    call(plugin,"observePersistenceFault",new Class<?>[0]);
                    check((boolean)field(plugin,"quarantined")&&!(boolean)field(plugin,"ready"),"Quarantine activates before deferred callback");
                    Bukkit.getScheduler().runTaskLater(RealPaperHarness.this,()->{
                        try{
                            int left=count(inv(incoming),Material.EMERALD),stored=count(virtual(n),Material.EMERALD);
                            check(left==5&&stored==10&&inv(target).isEmpty(),"Previously queued fallback cannot drain or mutate virtual stock after quarantine: "+left+"/"+stored);
                            check(Arrays.equals(last,Files.readAllBytes(data))&&Files.readString(blocker).equals("untouched blocker"),"Exact durable state and unrelated blocker unchanged");
                            check(Files.isRegularFile(plugin.getDataFolder().toPath().resolve("state.running")),"Dirty marker remains after deferred fault");
                            getLogger().info("QA COMPLETE FALLBACK_FAILURE "+passes);Bukkit.shutdown();
                        }catch(Throwable failure){fail(failure);}
                    },40);
                }catch(Throwable failure){fail(failure);}
            }
        },this);
        inv(incoming).setItem(0,new ItemStack(Material.EMERALD,5));
        Bukkit.getScheduler().runTaskLater(this,()->{if(!observed[0])fail(new IllegalStateException("Native fallback event never observed"));},200);
    }

    private void persistenceFailurePhase(World w,boolean async)throws Exception{
        Block target=w.getBlockAt(1,80,1),incoming=w.getBlockAt(1,81,1);
        target.setType(Material.CHEST);incoming.setType(Material.HOPPER);w.getBlockAt(1,79,1).setType(Material.STONE);
        Object n=make(CHEST,"CHEST","QA Last Durable");attach(n,target);grant(incoming,CHEST,true);virtual(n).setItem(0,new ItemStack(Material.EMERALD,10));
        call(plugin,"structural",new Class<?>[0]);
        Path data=plugin.getDataFolder().toPath().resolve("state.yml");byte[] last=Files.readAllBytes(data);
        check(new String(last,java.nio.charset.StandardCharsets.UTF_8).contains(CHEST.toString()),"Initial real snapshot committed before structural operation returned");
        Files.createDirectories(getDataFolder().toPath());Files.write(getDataFolder().toPath().resolve("last-durable.yml"),last);
        Object original=field(plugin,"store");call(original,"close",new Class<?>[0]);
        Path blocker=plugin.getDataFolder().toPath().resolve("qa-write-blocker");Files.writeString(blocker,"untouched blocker");
        Class<?> storeClass=original.getClass();Constructor<?> constructor=storeClass.getDeclaredConstructor(Path.class,java.util.logging.Logger.class);constructor.setAccessible(true);
        Object failing=constructor.newInstance(blocker.resolve("state.yml"),plugin.getLogger());set(plugin,"store",failing);
        if(async)call(failing,"enqueue",new Class<?>[]{String.class},"format: 1\n");
        else {
            Block fresh=w.getBlockAt(4,80,1);fresh.setType(Material.BARREL);
            Object rejected=make(STRUCTURAL,"CHEST","QA Failed Structural");attach(rejected,fresh);
            boolean refused=false;try{call(plugin,"structural",new Class<?>[0]);}catch(InvocationTargetException x){refused=x.getCause() instanceof IllegalArgumentException;}
            check(refused,"Failed structural write not acknowledged");
        }
        final int[] time={0};final BukkitTask[] task={null};
        task[0]=Bukkit.getScheduler().runTaskTimer(this,()->{
            try{
                time[0]+=2;
                if(time[0]==20){
                    check((boolean)field(plugin,"quarantined")&&!(boolean)field(plugin,"ready")&&(boolean)call(failing,"failed",new Class<?>[0]),"Observed persistence fault freezes plugin, error remains sticky");
                    check(Arrays.equals(last,Files.readAllBytes(data))&&Files.readString(blocker).equals("untouched blocker"),"Exact last durable state and unrelated blocking file unchanged");
                    check(Files.isRegularFile(plugin.getDataFolder().toPath().resolve("state.running")),"Dirty marker retained on persistence fault");
                    inv(incoming).setItem(0,new ItemStack(Material.EMERALD,5));
                }
                if(time[0]>=70){
                    check(count(inv(incoming),Material.EMERALD)==5&&count(virtual(n),Material.EMERALD)==10&&inv(target).isEmpty(),"Native hopper and virtual network remain frozen after persistence failure");
                    check(Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"chestflow version"),"Version command remains available in live quarantine");
                    check(Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"chestflow recovery list")&&Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"chestflow recovery inspect "+CHEST),"Local console recovery inspection available after live writer fault");
                    check(Arrays.equals(last,Files.readAllBytes(data))&&count(virtual(n),Material.EMERALD)==10&&Files.isRegularFile(plugin.getDataFolder().toPath().resolve("state.running")),"Live quarantine inspection leaves durable bytes, dirty marker and virtual contents intact");
                    task[0].cancel();getLogger().info("QA COMPLETE "+(async?"PERIODIC_FAILURE":"STRUCTURAL_FAILURE")+" "+passes);Bukkit.shutdown();
                }
            }catch(Throwable failure){task[0].cancel();fail(failure);}
        },2,2);
    }

    private static final UUID MIGRATION_MEMBER=UUID.fromString("4259f351-4d15-445b-bccc-555555555577");
    private static final UUID MIGRATION_PARTY_MEMBER=UUID.fromString("4259f351-4d15-445b-bccc-555555555578");
    private ItemStack[] migrationItems(){
        ItemStack[] items=new ItemStack[54];items[0]=new ItemStack(Material.DIAMOND,17);
        ItemStack sword=new ItemStack(Material.DIAMOND_SWORD);var swordMeta=(org.bukkit.inventory.meta.Damageable)sword.getItemMeta();
        swordMeta.setDamage(24);swordMeta.displayName(net.kyori.adventure.text.Component.text("QA Legacy Sword"));
        swordMeta.addEnchant(org.bukkit.enchantments.Enchantment.SHARPNESS,3,true);
        swordMeta.getPersistentDataContainer().set(new NamespacedKey(this,"legacy-token"),PersistentDataType.STRING,"preserve-me");
        sword.setItemMeta(swordMeta);items[2]=sword;
        ItemStack potion=new ItemStack(Material.POTION);var potionMeta=(org.bukkit.inventory.meta.PotionMeta)potion.getItemMeta();
        potionMeta.setBasePotionType(org.bukkit.potion.PotionType.HEALING);potionMeta.setColor(Color.fromRGB(11,22,33));potion.setItemMeta(potionMeta);items[5]=potion;
        ItemStack book=new ItemStack(Material.ENCHANTED_BOOK);var bookMeta=(org.bukkit.inventory.meta.EnchantmentStorageMeta)book.getItemMeta();
        bookMeta.addStoredEnchant(org.bukkit.enchantments.Enchantment.UNBREAKING,3,true);book.setItemMeta(bookMeta);items[7]=book;
        ItemStack box=new ItemStack(Material.SHULKER_BOX);var boxMeta=(org.bukkit.inventory.meta.BlockStateMeta)box.getItemMeta();
        org.bukkit.block.ShulkerBox nested=(org.bukkit.block.ShulkerBox)boxMeta.getBlockState();
        nested.getInventory().setItem(3,new ItemStack(Material.GOLD_INGOT,5));boxMeta.setBlockState(nested);box.setItemMeta(boxMeta);items[9]=box;
        ItemStack written=new ItemStack(Material.WRITTEN_BOOK);var writtenMeta=(org.bukkit.inventory.meta.BookMeta)written.getItemMeta();
        writtenMeta.title(net.kyori.adventure.text.Component.text("QA Legacy Book"));writtenMeta.author(net.kyori.adventure.text.Component.text("QA"));
        writtenMeta.pages(List.of(net.kyori.adventure.text.Component.text("Nested test content")));written.setItemMeta(writtenMeta);items[11]=written;
        items[53]=new ItemStack(Material.EMERALD,42);return items;
    }
    private Map<String,Object> legacyLocation(Block b){
        return Map.of("==","LocationInfo","Location",Map.of("==","org.bukkit.Location","world",b.getWorld().getName(),"x",(double)b.getX(),"y",(double)b.getY(),"z",(double)b.getZ(),"yaw",0.0,"pitch",0.0));
    }
    private String fixture(World w,Block a,Block b,Block table){return fixture(List.of(a,b),table,null);}
    private String fixture(List<Block> locations,Block table,Block conflicting){
        List<Object> serialized=new ArrayList<>(Arrays.asList(migrationItems()));
        // Representative old Bukkit item map plus current Paper-serialized nested components.
        serialized.set(0,Map.of("==","org.bukkit.inventory.ItemStack","v",2230,"type","DIAMOND","amount",17));
        Map<String,Object> chest=new LinkedHashMap<>();
        chest.put("==","ChestLinkStorage");chest.put("inventoryName","Warehouse");chest.put("playerUUID",OWNER.toString());chest.put("isPublic",false);
        chest.put("members",List.of(MIGRATION_MEMBER.toString()));chest.put("sortMethod","AMOUNT_DESC");chest.put("inventory",serialized);
        chest.put("locationInfo",locations.stream().map(this::legacyLocation).toList());
        Map<String,Object> chestGroups=new LinkedHashMap<>();chestGroups.put("Warehouse",chest);
        if(conflicting!=null){
            Map<String,Object> other=new LinkedHashMap<>(chest);other.put("inventoryName","Other");other.put("inventory",List.of());
            other.put("locationInfo",List.of(legacyLocation(conflicting)));chestGroups.put("Other",other);
        }
        Map<String,Object> crafter=new LinkedHashMap<>();
        crafter.put("==","AutoCraftingStorage");crafter.put("identifier","Oak Craft");crafter.put("playerUUID",OWNER.toString());crafter.put("isPublic",true);crafter.put("members",List.of());
        crafter.put("locationInfo",List.of(legacyLocation(table)));
        ItemStack[] recipe=new ItemStack[9];recipe[0]=new ItemStack(Material.OAK_LOG);
        crafter.put("recipe",Map.of("==","C++Recipe","namespace","minecraft","key","oak_planks","items",Arrays.asList(recipe)));
        Map<String,Object> party=Map.of("==","PlayerParty","owner",OWNER.toString(),"partyName","Farm Workers","members",List.of(MIGRATION_PARTY_MEMBER.toString()));
        Map<String,Object> ownerParty=Map.of("==","PlayerPartyStorage","owner",OWNER.toString(),"ownedParties",Map.of("Farm Workers",party));
        var legacy=new org.bukkit.configuration.file.YamlConfiguration();
        legacy.set("chests++",Map.of("==","ConfigStorage","chests",Map.of(OWNER.toString(),chestGroups),
                "autocraftingtables",Map.of(OWNER.toString(),Map.of("Oak Craft",crafter)),"parties",Map.of(OWNER.toString(),ownerParty)));
        return legacy.saveToString();
    }
    private void runMigration(String command)throws Exception{
        if(!Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"chestflow migrate"+command))throw new IllegalStateException("Migration command unavailable");
        catalog=field(plugin,"catalog");
    }
    private String sha(byte[] bytes)throws Exception{return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes));}
    private void migrationPhase(World w,boolean restart)throws Exception{
        Block a=w.getBlockAt(2,80,2),b=w.getBlockAt(4,80,2),table=w.getBlockAt(6,80,2);
        Path source=plugin.getDataFolder().toPath().getParent().resolve("ChestsPlusPlus/data/storage.yml");
        if(!restart){
            check(((Map<?,?>)field(catalog,"groups")).isEmpty(),"Fresh target catalog is empty");
            a.setType(Material.CHEST);b.setType(Material.BARREL);table.setType(Material.CRAFTING_TABLE);
            Files.createDirectories(source.getParent());String yaml=fixture(w,a,b,table);Files.writeString(source,yaml);
            getLogger().info("QA migration synthetic source file "+source);
            runMigration(" confirm");check(((Map<?,?>)field(catalog,"groups")).isEmpty(),"Confirm without preview refuses import");
            var barrel=(Barrel)b.getState();barrel.setLock("QA locked barrel");barrel.update();
            runMigration("");runMigration(" confirm");check(((Map<?,?>)field(catalog,"groups")).isEmpty(),"Locked physical legacy barrel prevents preview and import");
            barrel=(Barrel)b.getState();barrel.setLock(null);barrel.update();
            runMigration("");check(((Map<?,?>)field(catalog,"groups")).isEmpty()&&Files.readString(source).equals(yaml)&&!((Map<?,?>)field(plugin,"migrationPreviews")).isEmpty(),"Successful dry run creates no networks and leaves source intact");
            String changed=yaml+"\n# source changed after preview\n";Files.writeString(source,changed);
            runMigration(" confirm");check(((Map<?,?>)field(catalog,"groups")).isEmpty()&&Files.readString(source).equals(changed),"Altered source cannot be confirmed against prior checksum");
            runMigration("");runMigration(" confirm");
        }
        byte[] sourceBytes=Files.readAllBytes(source);String fingerprint=sha(sourceBytes);
        @SuppressWarnings("unchecked") Map<UUID,Object> groups=(Map<UUID,Object>)field(catalog,"groups");
        check(groups.size()==2,"Exactly two expected legacy networks present");
        Object stored=groups.values().stream().filter(n->{try{return "Warehouse".equals(field(n,"name"));}catch(Exception e){throw new RuntimeException(e);}}).findFirst().orElseThrow();
        Object craft=groups.values().stream().filter(n->{try{return "Oak Craft".equals(field(n,"name"));}catch(Exception e){throw new RuntimeException(e);}}).findFirst().orElseThrow();
        ItemStack[] expected=migrationItems(),actual=virtual(stored).getStorageContents();
        check(Arrays.equals(expected,actual),"All seven populated legacy slots including old item, metadata, potion, nested shulker and book equal exactly");
        check((boolean)field(craft,"publiclyAccessible")&&!(boolean)field(stored,"publiclyAccessible")&&((Set<?>)field(stored,"members")).contains(MIGRATION_MEMBER),"Group privacy and direct legacy membership preserved");
        check(field(stored,"owner").equals(OWNER)&&field(craft,"owner").equals(OWNER)&&field(stored,"sort").toString().equals("AMOUNT_DESC"),"Exact owner and sorting settings preserved");
        check(((Set<?>)field(stored,"nodes")).size()==2&&((Set<?>)field(craft,"nodes")).size()==1&&inv(a).isEmpty()&&inv(b).isEmpty(),"Three legitimate physical nodes registered without materializing virtual items");
        ItemStack[] recipe=(ItemStack[])field(craft,"recipe");
        check(recipe[0].equals(new ItemStack(Material.OAK_LOG))&&Arrays.stream(recipe).filter(Objects::nonNull).count()==1&&Bukkit.getCraftingRecipe(recipe,w) instanceof Keyed k&&k.getKey().equals(NamespacedKey.minecraft("oak_planks")),"Legacy AutoCraft ghost recipe retains exact registered result");
        check((boolean)call(catalog,"partyAccess",new Class<?>[]{network,UUID.class},stored,MIGRATION_PARTY_MEMBER),"Named legacy party has equivalent owner-wide access");
        Object party=call(catalog,"party",new Class<?>[]{UUID.class,String.class},OWNER,"Farm Workers");
        check(party!=null&&field(party,"scope").toString().equals("ALL")&&((Set<?>)field(party,"members")).contains(MIGRATION_PARTY_MEMBER),"Party name, scope and exact member retained for management");
        Path backup=plugin.getDataFolder().toPath().resolve("legacy-"+fingerprint+".yml");
        check(Files.isRegularFile(backup)&&Files.mismatch(source,backup)==-1&&fingerprint.equals(field(catalog,"legacyFingerprint")),"Source and archived byte-for-byte backup match persisted fingerprint");
        runMigration("");runMigration(" confirm");check(((Map<?,?>)field(catalog,"groups")).size()==2&&Files.mismatch(source,backup)==-1,"Repeat import refused and original source still untouched");
        getLogger().info("QA COMPLETE "+(restart?"MIGRATION_RESTART":"MIGRATION")+" "+passes);Bukkit.shutdown();
    }
    private void legacyPair(Block west,Block east,Material material,boolean reversed){
        west.setType(material,false);east.setType(material,false);
        var left=(org.bukkit.block.data.type.Chest)west.getBlockData();
        var right=(org.bukkit.block.data.type.Chest)east.getBlockData();
        left.setFacing(reversed?BlockFace.SOUTH:BlockFace.NORTH);right.setFacing(left.getFacing());
        left.setType(reversed?org.bukkit.block.data.type.Chest.Type.RIGHT:org.bukkit.block.data.type.Chest.Type.LEFT);
        right.setType(reversed?org.bukkit.block.data.type.Chest.Type.LEFT:org.bukkit.block.data.type.Chest.Type.RIGHT);
        west.setBlockData(left,false);east.setBlockData(right,false);
    }
    private boolean migrationRefused()throws Exception{
        return ((Map<?,?>)field(catalog,"groups")).isEmpty()&&((Map<?,?>)field(plugin,"migrationPreviews")).isEmpty();
    }
    private boolean migrationPreviewed()throws Exception{
        return ((Map<?,?>)field(catalog,"groups")).isEmpty()&&!((Map<?,?>)field(plugin,"migrationPreviews")).isEmpty();
    }
    private void migrationPairPhase(World w,boolean restart)throws Exception{
        Block a=w.getBlockAt(2,80,2),b=w.getBlockAt(3,80,2),c=w.getBlockAt(5,80,2),d=w.getBlockAt(6,80,2),table=w.getBlockAt(8,80,2);
        List<Block> halves=List.of(a,b,c,d);
        Path source=plugin.getDataFolder().toPath().getParent().resolve("ChestsPlusPlus/data/storage.yml");
        if(!restart){
            legacyPair(a,b,Material.CHEST,false);legacyPair(c,d,Material.TRAPPED_CHEST,false);table.setType(Material.CRAFTING_TABLE);
            check(!plugin.getConfig().getBoolean("features.double-chests",false),"Double chest migration starts opt-in disabled");
            Files.createDirectories(source.getParent());String complete=fixture(halves,table,null);Files.writeString(source,complete);
            Path target=plugin.getDataFolder().toPath().resolve("state.yml");
            byte[] baseline=Files.exists(target)?Files.readAllBytes(target):null;
            runMigration("");runMigration(" confirm");check(migrationRefused(),"Default-off paired migration refuses even a complete explicit pair");
            plugin.getConfig().set("features.double-chests",true);plugin.saveConfig();
            Files.writeString(source,fixture(List.of(a,c,d),table,null));
            runMigration("");runMigration(" confirm");check(migrationRefused(),"Unlisted reciprocal half is never inferred");
            Files.writeString(source,fixture(List.of(a,c,d),table,b));
            runMigration("");runMigration(" confirm");check(migrationRefused(),"Reciprocal halves assigned to separate groups refuse migration");
            check(!w.isChunkLoaded(2000,2000),"Distant legacy chunk starts unloaded");
            Files.writeString(source,fixture(List.of(a,b,c,d,w.getBlockAt(32000,80,32000)),table,null));
            runMigration("");runMigration(" confirm");check(migrationRefused()&&!w.isChunkLoaded(2000,2000),"Unloaded referenced node refuses import without loading its chunk");
            Files.writeString(source,complete);
            ((org.bukkit.block.Chest)b.getState()).getBlockInventory().setItem(0,new ItemStack(Material.DIAMOND,5));
            runMigration("");runMigration(" confirm");
            check(migrationRefused()&&count(((org.bukkit.block.Chest)b.getState()).getBlockInventory(),Material.DIAMOND)==5,"Occupied half refuses import without moving its five raw diamonds");
            ((org.bukkit.block.Chest)b.getState()).getBlockInventory().clear();
            var locked=(org.bukkit.block.Chest)d.getState();locked.setLock("QA locked pair");locked.update();
            runMigration("");runMigration(" confirm");check(migrationRefused()&&((org.bukkit.block.Chest)d.getState()).isLocked(),"One locked half refuses import without unlocking");
            locked=(org.bukkit.block.Chest)d.getState();locked.setLock(null);locked.update();
            var loot=(org.bukkit.block.Chest)b.getState();loot.setLootTable(Objects.requireNonNull(Bukkit.getLootTable(NamespacedKey.minecraft("chests/simple_dungeon"))));loot.update();
            runMigration("");runMigration(" confirm");check(migrationRefused()&&((org.bukkit.block.Chest)b.getState()).getLootTable()!=null,"Pending loot table refuses import without generating loot");
            loot=(org.bukkit.block.Chest)b.getState();loot.setLootTable(null);loot.update();
            plugin.getConfig().set("world-blacklist",List.of(w.getName()));
            runMigration("");runMigration(" confirm");check(migrationRefused(),"Blacklisted world prevents pair import");
            plugin.getConfig().set("world-blacklist",List.of());plugin.saveConfig();
            var malformed=(org.bukkit.block.data.type.Chest)b.getBlockData();malformed.setType(org.bukkit.block.data.type.Chest.Type.SINGLE);b.setBlockData(malformed,false);
            runMigration("");runMigration(" confirm");check(migrationRefused(),"Non-reciprocal pair refuses import");
            legacyPair(a,b,Material.CHEST,false);
            runMigration("");check(migrationPreviewed(),"Complete opted-in ordinary and trapped pair dry-run succeeds without importing");
            legacyPair(a,b,Material.CHEST,true);
            runMigration(" confirm");
            check(migrationRefused()&&Files.readString(source).equals(complete)&&Arrays.equals(baseline,Files.exists(target)?Files.readAllBytes(target):null),"Changed valid reciprocal facing rejects stale preview and preserves source and target");
            runMigration("");check(migrationPreviewed(),"New dry-run binds changed reciprocal topology");
            runMigration(" confirm");
        }
        byte[] sourceBytes=Files.readAllBytes(source);String fingerprint=sha(sourceBytes);
        @SuppressWarnings("unchecked") Map<UUID,Object> groups=(Map<UUID,Object>)field(catalog,"groups");
        check(groups.size()==2,"Exactly expected storage and recipe networks exist");
        Object stored=groups.values().stream().filter(n->{try{return "Warehouse".equals(field(n,"name"));}catch(Exception e){throw new RuntimeException(e);}}).findFirst().orElseThrow();
        check(((Set<?>)field(stored,"nodes")).size()==4&&((Map<?,?>)field(catalog,"blocks")).size()==5,"Both explicit ordinary and trapped halves registered in one group without inventing nodes");
        check(Arrays.equals(migrationItems(),virtual(stored).getStorageContents()),"Exact legacy slot metadata and quantities survive pair import");
        for(Block half:halves){
            check(((org.bukkit.block.Chest)half.getState()).getBlockInventory().isEmpty()&&call(plugin,"physical",new Class<?>[]{Block.class},half)==virtual(stored),"Imported half routes to same virtual inventory without raw staging");
        }
        Path backup=plugin.getDataFolder().toPath().resolve("legacy-"+fingerprint+".yml");
        check(Files.isRegularFile(backup)&&Files.mismatch(source,backup)==-1&&fingerprint.equals(field(catalog,"legacyFingerprint")),"Exact source and backup retained; fingerprint survives restart");
        runMigration("");runMigration(" confirm");check(((Map<?,?>)field(catalog,"groups")).size()==2,"Repeat pair import refused");
        getLogger().info("QA COMPLETE "+(restart?"MIGRATION_PAIR_RESTART":"MIGRATION_PAIR")+" "+passes);Bukkit.shutdown();
    }

    private Object variantBinding(ItemStack[] recipe,World w)throws Exception{
        Class<?> variants=plugin.getClass().getClassLoader().loadClass("de.exadious.chestflow.RecipeVariants");
        Method method=variants.getDeclaredMethod("bind",ItemStack[].class,World.class);method.setAccessible(true);
        return method.invoke(null,recipe,w);
    }
    private boolean directCraft(Object n,World w,Inventory source,Inventory output)throws Exception{
        Class<?> crafting=plugin.getClass().getClassLoader().loadClass("de.exadious.chestflow.Crafting");
        Method method=crafting.getDeclaredMethod("craft",network,World.class,List.class,Inventory.class);method.setAccessible(true);
        return (boolean)method.invoke(null,n,w,List.of(source),output);
    }
    private void variantsPhase(World w)throws Exception{
        NamespacedKey shapedKey=new NamespacedKey(this,"variant_shaped"),shapelessKey=new NamespacedKey(this,"variant_shapeless");
        ShapedRecipe shaped=new ShapedRecipe(shapedKey,new ItemStack(Material.QUARTZ,2));
        shaped.shape("AB");shaped.setIngredient('A',new RecipeChoice.MaterialChoice(Material.COPPER_INGOT,Material.GOLD_INGOT));
        shaped.setIngredient('B',new RecipeChoice.MaterialChoice(Material.FEATHER));
        check(Bukkit.addRecipe(shaped),"Real custom shaped recipe registered");
        ItemStack[] ghost=new ItemStack[9];ghost[4]=new ItemStack(Material.FEATHER);ghost[5]=new ItemStack(Material.COPPER_INGOT);
        Object n=make(VARIANTS,"CRAFT","QA Variants");set(n,"recipe",ghost);
        Block table=w.getBlockAt(15,100,15),in=w.getBlockAt(15,101,15),out=w.getBlockAt(15,99,15);
        table.setType(Material.CRAFTING_TABLE);in.setType(Material.CHEST);out.setType(Material.HOPPER);w.getBlockAt(15,98,15).setType(Material.STONE);
        inv(in).clear();inv(out).clear();inv(in).setItem(0,new ItemStack(Material.GOLD_INGOT,2));inv(in).setItem(1,new ItemStack(Material.FEATHER,2));
        check(!directCraft(n,w,inv(in),inv(out))&&count(inv(in),Material.GOLD_INGOT)==2,"Legacy exact ingredients refuse alternative gold without consuming it");
        set(n,"recipeVariants",variantBinding(ghost,w));set(n,"minimumCraftOutput",4);attach(n,table);grant(in,VARIANTS,true);grant(out,VARIANTS,true);
        ItemStack exact=new ItemStack(Material.COPPER_INGOT);var meta=exact.getItemMeta();
        meta.displayName(net.kyori.adventure.text.Component.text("QA exact ingredient"));
        meta.getPersistentDataContainer().set(new NamespacedKey(this,"ingredient"),PersistentDataType.STRING,"exact");exact.setItemMeta(meta);
        ShapelessRecipe shapeless=new ShapelessRecipe(shapelessKey,new ItemStack(Material.LAPIS_LAZULI,3));
        shapeless.addIngredient(new RecipeChoice.MaterialChoice(Material.COPPER_INGOT,Material.GOLD_INGOT,Material.AMETHYST_SHARD));
        shapeless.addIngredient(RecipeChoice.exactChoice(List.of(exact)));
        check(Bukkit.addRecipe(shapeless),"Real custom shapeless recipe with overlapping exact metadata choice registered");
        Object other=make(VARIANTS_SHAPELESS,"CRAFT","QA Shapeless Choices");ItemStack[] sample=new ItemStack[9];sample[0]=exact.clone();sample[1]=new ItemStack(Material.GOLD_INGOT);set(other,"recipe",sample);
        Object shapelessBinding=variantBinding(sample,w);set(other,"recipeVariants",shapelessBinding);
        check(call(shapelessBinding,"key",new Class<?>[0]).equals(shapelessKey),"Ghost recipe selects exact registered custom shapeless key");
        Inventory src=Bukkit.createInventory(null,9),dest=Bukkit.createInventory(null,9);
        src.setItem(0,new ItemStack(Material.COPPER_INGOT));src.setItem(1,new ItemStack(Material.GOLD_INGOT));
        check(!directCraft(other,w,src,dest)&&count(src,Material.COPPER_INGOT)==1&&count(src,Material.GOLD_INGOT)==1&&dest.isEmpty(),"Wrong exact metadata refuses all ingredients without partial use");
        src.setItem(0,exact.clone());src.setItem(1,new ItemStack(Material.COPPER_INGOT));
        ItemStack[] rejectedMatrix=new ItemStack[9];rejectedMatrix[0]=exact.clone();rejectedMatrix[1]=new ItemStack(Material.COPPER_INGOT);
        check(Bukkit.getCraftingRecipe(rejectedMatrix,w)==null&&!directCraft(other,w,src,dest)&&count(src,Material.COPPER_INGOT)==2&&dest.isEmpty(),"Native Paper rejection of a combined item choice cannot consume ingredients");
        src.setItem(0,exact.clone());src.setItem(1,new ItemStack(Material.AMETHYST_SHARD));
        boolean crafted=directCraft(other,w,src,dest);
        check(crafted&&src.isEmpty()&&count(dest,Material.LAPIS_LAZULI)==3,"Real shapeless choices preserve exact ingredient and consume a valid alternative only once");
        src.setItem(0,exact.clone());src.setItem(1,new ItemStack(Material.GOLD_INGOT));
        Bukkit.removeRecipe(shapelessKey);
        check(!directCraft(other,w,src,dest)&&count(src,Material.COPPER_INGOT)==1&&count(src,Material.GOLD_INGOT)==1&&count(dest,Material.LAPIS_LAZULI)==3,"Removed bound recipe cannot consume or craft");
        ShapelessRecipe changed=new ShapelessRecipe(shapelessKey,new ItemStack(Material.LAPIS_LAZULI,4));
        changed.addIngredient(new RecipeChoice.MaterialChoice(Material.COPPER_INGOT,Material.GOLD_INGOT,Material.AMETHYST_SHARD));changed.addIngredient(RecipeChoice.exactChoice(List.of(exact)));
        check(Bukkit.addRecipe(changed),"Same-key changed recipe registered on server");
        check(!directCraft(other,w,src,dest)&&count(src,Material.COPPER_INGOT)==1&&count(src,Material.GOLD_INGOT)==1&&count(dest,Material.LAPIS_LAZULI)==3,"Changed actual result cannot override bound exact result");
        // Reference issue #20: exercise the exact built-in dried-kelp recipe
        // through a genuinely linked workbench, normal scheduled production,
        // insufficient ingredients and a full output hopper (no artificial event).
        UUID kelpId=UUID.fromString("92200000-0000-0000-0000-000000000020");
        Object kelp=make(kelpId,"CRAFT","QA Dried Kelp");
        Block kelpTable=w.getBlockAt(12,100,2),kelpIn=w.getBlockAt(12,101,2),kelpOut=w.getBlockAt(12,99,2);
        kelpTable.setType(Material.CRAFTING_TABLE);kelpIn.setType(Material.CHEST);kelpOut.setType(Material.HOPPER);w.getBlockAt(12,98,2).setType(Material.STONE);
        inv(kelpIn).clear();inv(kelpOut).clear();
        ItemStack[] kelpRecipe=new ItemStack[9];Arrays.setAll(kelpRecipe,i->new ItemStack(Material.DRIED_KELP));
        Recipe realKelp=Bukkit.getCraftingRecipe(kelpRecipe,w);
        check(realKelp instanceof ShapedRecipe&&realKelp.getResult().equals(new ItemStack(Material.DRIED_KELP_BLOCK)),"Paper resolves actual nine dried kelp block recipe");
        set(kelp,"recipe",kelpRecipe);attach(kelp,kelpTable);grant(kelpIn,kelpId,true);grant(kelpOut,kelpId,true);
        inv(kelpIn).setItem(0,new ItemStack(Material.DRIED_KELP,8));
        call(plugin,"structural",new Class<?>[0]);
        final int[] time={0},stage={0};final boolean[] variantDone={false};final BukkitTask[] task={null};
        task[0]=Bukkit.getScheduler().runTaskTimer(this,()->{
            try{
                time[0]+=2;
                if(!variantDone[0]&&count(inv(out),Material.QUARTZ)==4){
                    check(count(inv(in),Material.GOLD_INGOT)==0&&count(inv(in),Material.FEATHER)==0,"Live linked AutoCraft uses mirrored shifted material alternatives for complete four-item batch");variantDone[0]=true;
                }
                if(stage[0]==0&&time[0]>=24){
                    check(count(inv(kelpIn),Material.DRIED_KELP)==8&&count(inv(kelpOut),Material.DRIED_KELP_BLOCK)==0,"Eight dried kelp do not produce a partial block or lose ingredients");
                    inv(kelpIn).setItem(0,new ItemStack(Material.DRIED_KELP,9));
                    for(int i=0;i<inv(kelpOut).getSize();i++)inv(kelpOut).setItem(i,new ItemStack(Material.DIRT,64));
                    stage[0]++;time[0]=0;
                }else if(stage[0]==1&&time[0]>=24){
                    check(count(inv(kelpIn),Material.DRIED_KELP)==9&&count(inv(kelpOut),Material.DRIED_KELP_BLOCK)==0,"Full output hopper refuses dried kelp craft without consuming any of nine ingredients");
                    inv(kelpOut).clear();stage[0]++;time[0]=0;
                }else if(stage[0]==2&&count(inv(kelpOut),Material.DRIED_KELP_BLOCK)==1&&variantDone[0]){
                    check(count(inv(kelpIn),Material.DRIED_KELP)==0&&count(inv(kelpOut),Material.DRIED_KELP_BLOCK)==1,"Actual scheduled AutoCraft consumes exactly nine dried kelp and emits one block");
                    task[0].cancel();call(plugin,"structural",new Class<?>[0]);getLogger().info("QA COMPLETE VARIANTS "+passes);Bukkit.shutdown();
                }else if(time[0]>120)throw new IllegalStateException("Recipe variants or dried kelp native scheduler timeout");
            }catch(Throwable failure){task[0].cancel();fail(failure);}
        },2,2);
    }
    private void batchPhase(World w)throws Exception{
        Block table=w.getBlockAt(10,80,10),in=w.getBlockAt(10,81,10),out=w.getBlockAt(10,79,10);
        table.setType(Material.CRAFTING_TABLE);in.setType(Material.CHEST);out.setType(Material.HOPPER);w.getBlockAt(10,78,10).setType(Material.STONE);
        Object n=make(BATCH,"CRAFT","QA Atomic Batch");attach(n,table);grant(in,BATCH,true);grant(out,BATCH,true);
        ItemStack[] recipe=new ItemStack[9];recipe[0]=new ItemStack(Material.OAK_LOG);set(n,"recipe",recipe);
        set(n,"minimumCraftOutput",16);inv(in).setItem(0,new ItemStack(Material.OAK_LOG,3));
        call(plugin,"structural",new Class<?>[0]);
        final int[] stage={0},time={0};final BukkitTask[] task={null};
        task[0]=Bukkit.getScheduler().runTaskTimer(this,()->{
            try{
                time[0]+=2;
                int logs=count(inv(in),Material.OAK_LOG),planks=count(inv(out),Material.OAK_PLANKS);
                switch(stage[0]){
                    case 0 -> {if(time[0]>=24){
                        check(logs==3&&planks==0,"Minimum sixteen output: three logs cannot craft a partial batch");
                        inv(in).setItem(0,new ItemStack(Material.OAK_LOG,4));
                        for(int i=0;i<inv(out).getSize();i++)inv(out).setItem(i,new ItemStack(Material.DIRT,64));
                        inv(out).setItem(0,new ItemStack(Material.OAK_PLANKS,49));stage[0]++;time[0]=0;
                    }}
                    case 1 -> {if(time[0]>=24){
                        check(logs==4&&planks==49,"Insufficient output capacity refuses entire four-craft batch");
                        inv(out).clear();
                        TileState tile=(TileState)out.getState();tile.getPersistentDataContainer().set(Objects.requireNonNull(NamespacedKey.fromString("exadious_chestflow:filter-group")),PersistentDataType.STRING,UUID.randomUUID()+":"+OWNER+":allow");tile.update();
                        stage[0]++;time[0]=0;
                    }}
                    case 2 -> {if(time[0]>=24){
                        check(logs==4&&planks==0,"AutoCraft respects blocked named-filter hopper output without consuming ingredients");
                        TileState tile=(TileState)out.getState();tile.getPersistentDataContainer().remove(Objects.requireNonNull(NamespacedKey.fromString("exadious_chestflow:filter-group")));tile.update();stage[0]=5;time[0]=0;
                    }}
                    case 5 -> {
                        if(planks==16){
                            check(logs==0,"Four logs commit one complete sixteen-plank batch");
                            inv(out).clear();set(n,"minimumCraftOutput",5);inv(in).setItem(0,new ItemStack(Material.OAK_LOG));stage[0]=3;time[0]=0;
                        }else if(time[0]>120)throw new IllegalStateException("Batch timeout "+logs+"/"+planks);
                    }
                    case 3 -> {if(time[0]>=24){
                        check(logs==1&&planks==0,"Nonmultiple threshold five refuses a four-plank recipe alone");
                        inv(in).setItem(0,new ItemStack(Material.OAK_LOG,2));stage[0]++;time[0]=0;
                    }}
                    case 4 -> {
                        if(planks==8){
                            check(logs==0,"Nonmultiple threshold five rounds up to eight actual output items");
                            task[0].cancel();call(plugin,"structural",new Class<?>[0]);getLogger().info("QA COMPLETE BATCH "+passes);Bukkit.shutdown();
                        }else if(time[0]>120)throw new IllegalStateException("Rounded batch timeout "+logs+"/"+planks);
                    }
                    default -> throw new IllegalStateException("Unexpected stage");
                }
            }catch(Throwable error){task[0].cancel();fail(error);}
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
            grant(hopper,CHEST,false);
            inv(incoming).setItem(0,new ItemStack(Material.OAK_SIGN,12));
            Bukkit.getScheduler().runTaskLater(this,this::finishSignPhase,130);
        }catch(Throwable e){fail(e);}
    }
    private void finishSignPhase(){
        try{
            check(count(inv(incoming),Material.OAK_SIGN)==0&&count(virtual(chest),Material.OAK_SIGN)==12,"Actual native hopper conserves all twelve signs entering linked storage");
            check(count(inv(hopper),Material.OAK_SIGN)==0&&count(inv(hopper.getWorld().getBlockAt(1,80,1)),Material.OAK_SIGN)==0,"No signs enter unauthorized output or physical linked chest");
            grant(incoming,CHEST,false);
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
