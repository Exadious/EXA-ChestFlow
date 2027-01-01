package de.exadious.chestflow;

import java.nio.file.*;
import java.util.*;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.Directional;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.entity.minecart.HopperMinecart;
import org.bukkit.entity.minecart.StorageMinecart;
import org.bukkit.entity.minecart.RideableMinecart;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public class ChestFlow extends JavaPlugin implements Listener,CommandExecutor,TabCompleter {
    private Catalog catalog=new Catalog();
    private StateFile store;
    private RunGuard runGuard;
    private boolean quarantined,controlledTransferActive;
    // Published only on the server thread; pre-login may execute asynchronously.
    private volatile boolean quarantineLoginLockdown;
    // The preview is read-only, but eligibility models the future narrow
    // maintenance gate. Reloaded plugins and any observed join disqualify it.
    private boolean recoveryStartupCandidate,recoveryStartupConfirmed,recoveryJoinObserved;
    private boolean enabledBefore;
    private RecoveryResolutionPreview.Preview pendingRecoveryPreview;
    private boolean recoveryWriteFault;
    private Path data;
    private NamespacedKey silk;
    private boolean ready,dirty;
    private String previous="";
    private final WorldGuardProtection worldGuardProtection=new WorldGuardProtection(this);
    private final Set<String> scheduledMoves=new HashSet<>();
    private long settingsGeneration;
    private final Map<Network.Node,Long> cooldown=new HashMap<>();
    private final Map<UUID,PendingLink> pending=new HashMap<>();
    private record MigrationPreview(String sourceHash,String snapshot,Map<String,String> physicalTopology,long expires){}
    private final Map<String,MigrationPreview> migrationPreviews=new HashMap<>();
    private record PendingLink(Network.Kind kind,String name,long expires){}
    private record PendingPort(UUID network,long expires){}
    private final Map<UUID,PendingPort> pendingPorts=new HashMap<>();
    private final Map<UUID,PendingPort> pendingGolems=new HashMap<>();
    private record PendingFilter(Filters.Binding binding,long expires){}
    private final Map<UUID,PendingFilter> pendingFilters=new HashMap<>();
    private final Map<UUID,Long> overflowDue=new HashMap<>();
    private final Set<UUID> golemTransfers=new HashSet<>();
    private record PendingCart(UUID network,CartTransfers.Mode mode,long expires){}
    private final Map<UUID,PendingCart> pendingCarts=new HashMap<>();
    private record PendingDepot(UUID network,DepotTransfers.Mode mode,long expires){}
    private final Map<UUID,PendingDepot> pendingDepots=new HashMap<>();
    private final Map<Network.Node,DepotTransfers.Edge> depotEdges=new HashMap<>();
    private final Set<Network.Node> depotInFlight=new HashSet<>();
    private record PendingFurnace(UUID network,FurnaceTransfers.Role role,boolean clear,long expires){}
    private final Map<UUID,PendingFurnace> pendingFurnaces=new HashMap<>();
    private final Set<Network.Node> furnaceInFlight=new HashSet<>(),boostedInFlight=new HashSet<>();
    private final Map<Material,List<CookingRecipe<?>>> furnaceRecipes=new EnumMap<>(Material.class);
    private long furnaceRecipesDue;
    private final Set<InventoryMoveItemEvent> stationEvents=Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<UUID> stationInFlight=new HashSet<>();
    private record CartStation(Network.Node node,Network network,CartTransfers.Mode mode){}
    private final Deque<Network.Node> work=new ArrayDeque<>();
    private final Map<Network.Node,UUID> displays=new HashMap<>();
    private final Map<Network.Node,Long> displayDue=new HashMap<>();
    private boolean rebuild=true;
    private record RemoteView(Inventory inventory,Network.Kind kind){}
    private final Map<UUID,RemoteView> remoteViews=new HashMap<>();
    enum MenuType { HUB, RECIPE, FILTER, PARTY, PARTY_DETAIL, PARTY_MEMBERS, PARTY_NETWORKS, PAGES, MANAGE, MEMBERS }
    enum PartyRole { NONE, INVITED, MEMBER, OWNER }
    static final class Editor implements InventoryHolder {
        final MenuType type;final UUID player,network;final Network.Kind kind;Inventory inv;
        final Map<Integer,UUID> entries=new HashMap<>(); int page; String query="";
        final Set<UUID> listedMembers=new HashSet<>(); boolean wasPublic,remoteView;
        UUID partyId; Party.Scope partyScope; PartyRole partyRole;
        final Map<UUID,PartyRole> partyRoles=new HashMap<>(); final Set<UUID> selectedNetworks=new HashSet<>();
        Network.Node filterNode; String filterToken; final Filters.Rule[] filterRules=new Filters.Rule[8];
        ItemStack[] recipeSnapshot;
        Editor(MenuType t,Player p,Network n,Network.Kind k){type=t;player=p.getUniqueId();network=n==null?null:n.id;kind=k;}
        @Override public Inventory getInventory(){return inv;}
    }

    @Override public void onEnable(){
        boolean sameInstanceReenable=enabledBefore;enabledBefore=true;
        recoveryStartupCandidate=false;recoveryStartupConfirmed=false;recoveryJoinObserved=false;pendingRecoveryPreview=null;recoveryWriteFault=false;
        if(sameInstanceReenable){
            // Paper does not promise a hot-plugin reload as fresh server
            // startup. Preserve any outstanding writer/lock; otherwise load
            // a new independent catalog and remain quarantined, never resume.
            if(store!=null&&!store.terminated()){
                getLogger().severe("Previous writer has not terminated; refusing a second instance. Stop the entire server.");
                getServer().getPluginManager().disablePlugin(this);return;
            }
            closeRunGuard();store=null;ready=false;quarantined=true;controlledTransferActive=false;dirty=false;
            quarantineLoginLockdown=false;previous="";rebuild=true;invalidateDeferredWork();
            cooldown.clear();overflowDue.clear();depotInFlight.clear();furnaceInFlight.clear();boostedInFlight.clear();
            furnaceRecipes.clear();furnaceRecipesDue=0;stationEvents.clear();stationInFlight.clear();work.clear();
            displays.clear();displayDue.clear();remoteViews.clear();
        }
        saveDefaultConfig();
        data=getDataFolder().toPath().resolve("state.yml");
        silk=new NamespacedKey(this,"network-id");
        try{runGuard=RunGuard.acquire(data.getParent());Catalog loaded=new Catalog();loaded.load(data);catalog=loaded;previous=catalog.snapshot();}
        catch(Exception e){getLogger().log(Level.SEVERE,"State could not be locked or loaded; refusing to overwrite it. Restore a verified backup before restarting.",e);closeRunGuard();getServer().getPluginManager().disablePlugin(this);return;}
        getServer().getPluginManager().registerEvents(this,this);
        for(String c:List.of("chestlink","autocraft","chestflow")){
            PluginCommand cmd=Objects.requireNonNull(getCommand(c));cmd.setExecutor(this);cmd.setTabCompleter(this);
        }
        configureLegacyAliases();
        boolean interrupted=Files.isRegularFile(data.getParent().resolve("state.running"),LinkOption.NOFOLLOW_LINKS);
        try{quarantined=!runGuard.begin();}
        catch(Exception e){quarantined=true;getLogger().log(Level.SEVERE,"Unable to record active state session; entering quarantine.",e);}
        if(sameInstanceReenable){
            quarantined=true;
            getLogger().severe("ChestFlow was re-enabled without a fresh server startup. Keep quarantine; stop and restart the entire server after reconciliation.");
        }
        if(RecoveryIntentGate.pending(data.getParent())){
            quarantined=true;
            getLogger().severe("ChestFlow recovery: pending or unreadable transfer intent; preserve it and both participant records. No automatic replay.");
        }
        if(RecoveryResolutionJournal.pending(data.getParent())){
            quarantined=true;
            getLogger().severe("ChestFlow recovery: existing or unreadable resolution evidence; preserve it unchanged. No resolution replay.");
        }
        try{RecoveryCompletionReceipt.requireMarker(data.getParent(),catalog.lastRecoveryTransaction());}
        catch(Exception e){
            quarantined=true;
            getLogger().log(Level.SEVERE,"ChestFlow recovery: completion witness and storage marker disagree or are unreadable. Preserve evidence; no automatic replay.",e);
        }
        if(quarantined){
            getLogger().severe("ChestFlow quarantine: prior run was not confirmed clean or marker could not be written. Known linked inventories are blocked. Back up and reconcile plugin, world and player inventories offline before removing state.running.");
            activateQuarantineLoginLockdown();
            recoveryStartupCandidate=!sameInstanceReenable&&interrupted&&quarantineLoginLockdown&&Bukkit.getOnlinePlayers().isEmpty();
            if(quarantineLoginLockdown)getServer().getScheduler().runTask(this,this::disconnectQuarantinedPlayers);
            return;
        }
        store=new StateFile(data,getLogger());ready=true;
        // Repair already-carried items from prior plugin versions on loaded entities.
        for(World world:Bukkit.getWorlds()){
            for(CopperGolem golem:world.getEntitiesByClass(CopperGolem.class))preserveGolemHand(golem);
            for(ItemDisplay display:world.getEntitiesByClass(ItemDisplay.class))cleanLoadedDisplay(display);
        }
        getServer().getScheduler().runTaskTimer(this,this::tick,1,1);
        long save=Math.max(20,getConfig().getLong("save-interval-ticks",100));
        getServer().getScheduler().runTaskTimer(this,this::save,save,save);
        getLogger().info("Loaded "+catalog.groups.size()+" networks; Java "+System.getProperty("java.version")+".");
    }
    private void configureLegacyAliases(){
        for(String raw:getConfig().getStringList("disabled-legacy-aliases")){
            String alias=raw.strip().toLowerCase(Locale.ROOT);
            String name=LegacyAliases.COMMANDS.get(alias);
            if(name==null){getLogger().warning("Unknown ChestFlow legacy alias: "+alias);continue;}
            PluginCommand command=getCommand(name);
            if(command==null)continue;
            LegacyAliases.remove(getServer().getCommandMap().getKnownCommands(),command,alias,getName().toLowerCase(Locale.ROOT));
            getLogger().info("Disabled legacy alias /"+alias+"; /"+name+" remains available.");
        }
    }
    @Override public void onDisable(){
        recoveryStartupCandidate=false;recoveryStartupConfirmed=false;pendingRecoveryPreview=null;
        boolean clean=ready&&!quarantined&&!RecoveryIntentGate.pending(getDataFolder().toPath())&&!RecoveryResolutionJournal.pending(getDataFolder().toPath());
        ready=false;
        try{
            closeChestFlowViews();
            for(UUID id:displays.values()){Entity ent=Bukkit.getEntity(id);if(ent!=null)ent.remove();}displays.clear();
            if(clean&&store!=null){
                RecoveryCompletionReceipt.requireMarker(data.getParent(),catalog.lastRecoveryTransaction());
                store.flush(catalog.snapshot());store.close();runGuard.markClean();
            }
        }catch(Exception e){getLogger().log(Level.SEVERE,"Final persistence failed; unclean-session marker retained.",e);}
        finally{
            try{if(store!=null&&!store.terminated())store.close();}
            catch(Exception e){getLogger().log(Level.SEVERE,"Persistence worker did not terminate; state lock retained",e);}
            // Never hand the data directory to another instance while a writer
            // could still commit a snapshot.
            if(store==null||store.terminated())closeRunGuard();
            else getLogger().severe("State lock retained until persistence worker stops or JVM exits.");
        }
    }
    private void closeChestFlowViews(){
        for(Player p:Bukkit.getOnlinePlayers()){
            InventoryView view=p.getOpenInventory();Inventory top=view==null?null:view.getTopInventory();
            InventoryHolder h=top==null?null:top.getHolder();
            if(h instanceof Network.Holder||h instanceof Editor)p.closeInventory();
        }
    }
    private void persistenceQuarantine(Throwable cause){
        if(quarantined)return;
        quarantined=true;ready=false;
        activateQuarantineLoginLockdown();
        invalidateDeferredWork();
        for(Network.Node node:new ArrayList<>(displays.keySet()))try{removeDisplay(node);}catch(RuntimeException failure){getLogger().log(Level.WARNING,"Unable to remove a quarantined display",failure);}
        getLogger().log(Level.SEVERE,"ChestFlow persistence fault: linked inventory and automation frozen. The dirty-session marker is retained; preserve and reconcile all data offline.",cause);
        // Close on the next tick rather than inside an inventory click callback.
        getServer().getScheduler().runTask(this,()->{try{closeChestFlowViews();}finally{disconnectQuarantinedPlayers();}});
    }
    private static final Component QUARANTINE_LOGIN_MESSAGE=Component.text(
            "ChestFlow recovery maintenance: the server administrator must reconcile data before player access.");
    private void activateQuarantineLoginLockdown(){
        if(!getConfig().getBoolean("recovery.lockdown-player-logins",false))return;
        quarantineLoginLockdown=true;
        getLogger().severe("ChestFlow recovery maintenance: player login lockdown enabled. Local console inspection remains available; reconcile offline before restart.");
    }
    private void disconnectQuarantinedPlayers(){
        if(!quarantineLoginLockdown)return;
        // Player kicks use the normal server save path; this is containment, not reconciliation.
        for(Player player:List.copyOf(Bukkit.getOnlinePlayers())){
            try{player.kick(QUARANTINE_LOGIN_MESSAGE,PlayerKickEvent.Cause.PLUGIN);}
            catch(RuntimeException failure){getLogger().log(Level.SEVERE,"Recovery lockdown could not disconnect a player; stop the server for offline reconciliation.",failure);}
        }
        getServer().getScheduler().runTask(this,()->{
            if(quarantineLoginLockdown&&!Bukkit.getOnlinePlayers().isEmpty())
                getLogger().severe("Players remain connected during recovery lockdown; stop the server for offline reconciliation.");
        });
    }
    @EventHandler(priority=EventPriority.HIGHEST)
    public void quarantinePreLogin(AsyncPlayerPreLoginEvent event){
        // No Bukkit world/config access from the asynchronous login thread.
        if(quarantineLoginLockdown&&event.getLoginResult()==AsyncPlayerPreLoginEvent.Result.ALLOWED)
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER,QUARANTINE_LOGIN_MESSAGE);
    }
    @EventHandler(priority=EventPriority.HIGHEST)
    public void quarantineJoin(PlayerJoinEvent event){
        // Covers a login that passed pre-login just before a runtime fault.
        if(quarantined){recoveryJoinObserved=true;pendingRecoveryPreview=null;}
        if(quarantineLoginLockdown)event.getPlayer().kick(QUARANTINE_LOGIN_MESSAGE,PlayerKickEvent.Cause.PLUGIN);
    }
    @EventHandler(priority=EventPriority.MONITOR)
    public void recoveryServerLoad(org.bukkit.event.server.ServerLoadEvent event){
        pendingRecoveryPreview=null;
        recoveryStartupConfirmed=event.getType()==org.bukkit.event.server.ServerLoadEvent.LoadType.STARTUP
                &&recoveryStartupCandidate&&!recoveryJoinObserved&&Bukkit.getOnlinePlayers().isEmpty();
    }
    private void requireRecoveryPreview()throws java.io.IOException{
        if(!Bukkit.isPrimaryThread()||!quarantined||ready||store!=null||runGuard==null||!runGuard.held()
                ||!recoveryStartupConfirmed||recoveryJoinObserved||!quarantineLoginLockdown||!Bukkit.getOnlinePlayers().isEmpty()
                ||!System.getProperty("os.name","").equalsIgnoreCase("Linux")||!Bukkit.getMinecraftVersion().equals("26.3")
                ||!Bukkit.getVersion().startsWith("26.3-278-"))
            throw new java.io.IOException("Unqualified maintenance context");
    }
    private void recoveryPreview(CommandSender sender,String[] args){
        sender.sendMessage("ChestFlow recovery preview: READ ONLY; no recovery write, no replay, no unlock.");
        if(args.length!=2){sender.sendMessage("Usage: chestflow recovery preview");return;}
        try{
            var preview=RecoveryResolutionPreview.capture(Path.of("").toRealPath(),data,this::requireRecoveryPreview);
            var plan=preview.plan();
            sender.sendMessage("Qualified narrow preview: transaction="+plan.transaction()+"; alignment="+plan.alignment()+"; catalog rewrite would be required="+!plan.originalCatalogSha256().equals(plan.targetCatalogSha256())+".");
            sender.sendMessage("The selected player file would not be changed by alignment.");
            sender.sendMessage("Keep the server offline, preserve a stopped-server backup, and reconcile unrelated world/player/physical contents separately.");
            pendingRecoveryPreview=null;
            if(getConfig().getBoolean("recovery.experimental-explicit-resolution",false)&&!recoveryWriteFault){
                pendingRecoveryPreview=preview;
                sender.sendMessage("Explicit staging confirmation (expires in two minutes; stage writes ONLY immutable evidence):");
                sender.sendMessage("chestflow recovery stage "+preview.challenge()+" backup-confirmed no-player-activity-confirmed");
                sender.sendMessage("Only confirm after a complete stopped-server backup and no player login/save/external edit since the interrupted transaction.");
            }else sender.sendMessage("Explicit resolution is disabled or uncertain in this boot; no staging command is authorized.");
        }catch(Exception invalid){
            pendingRecoveryPreview=null;
            sender.sendMessage("Recovery preview: UNKNOWN_RETAIN; maintenance context or exact bound evidence is not qualified. No files written.");
        }
    }
    private void requireExplicitResolution()throws java.io.IOException{
        requireRecoveryPreview();
        if(recoveryWriteFault||!isEnabled()||!getConfig().getBoolean("recovery.experimental-explicit-resolution",false))
            throw new java.io.IOException("Explicit recovery is disabled or uncertain in this boot");
    }
    private boolean explicitBackupConfirmation(String[] args){
        return args.length==5&&args[3].equals("backup-confirmed")&&args[4].equals("no-player-activity-confirmed")
                &&args[2].matches("[0-9a-f]{64}");
    }
    private void recoveryResolutionStatus(CommandSender sender,String[] args){
        sender.sendMessage("ChestFlow resolution status: READ ONLY; quarantine remains.");
        if(args.length!=2){sender.sendMessage("Usage: chestflow recovery status");return;}
        try{
            var status=RecoveryResolutionExecutor.inspect(Path.of("").toRealPath(),data,this::requireRecoveryPreview);
            sender.sendMessage("Exact staged resolution: transaction="+status.transaction()+"; alignment="+status.alignment()+"; phase="+status.phase()+".");
            sender.sendMessage("Envelope SHA-256: "+status.envelopeSha256());
            sender.sendMessage("A resolution is never resumed automatically. Keep the stopped backup and confirm no player activity before explicit execution.");
        }catch(Exception invalid){sender.sendMessage("Resolution status: UNKNOWN_RETAIN or no staged envelope; no files written.");}
    }
    private void recoveryResolutionStage(CommandSender sender,String[] args){
        if(!explicitBackupConfirmation(args)){
            sender.sendMessage("Usage: chestflow recovery stage <preview challenge> backup-confirmed no-player-activity-confirmed");return;
        }
        var preview=pendingRecoveryPreview;pendingRecoveryPreview=null;
        if(preview==null||!RecoveryResolutionPreview.challengeMatches(preview,args[2],System.nanoTime())){
            sender.sendMessage("Stage refused: obtain a fresh exact preview and explicitly confirm the stopped backup and no subsequent player activity.");return;
        }
        try{
            requireExplicitResolution();
            RecoveryResolutionExecutor.stage(Path.of("").toRealPath(),data,preview,args[2],this::requireExplicitResolution);
            var status=RecoveryResolutionExecutor.inspect(Path.of("").toRealPath(),data,this::requireExplicitResolution);
            sender.sendMessage("Exact immutable resolution evidence staged. No catalog, player or receipt was changed by staging.");
            sender.sendMessage("Execute only after reviewing the exact status and same stopped backup:");
            sender.sendMessage("chestflow recovery resume "+status.envelopeSha256()+" backup-confirmed no-player-activity-confirmed");
        }catch(Exception uncertain){
            recoveryWriteFault=true;
            getLogger().log(Level.SEVERE,"Explicit resolution staging uncertain or refused; preserve evidence and restart only into qualified maintenance.",uncertain);
            sender.sendMessage("Resolution staging refused or uncertain. Quarantine retained; keep all evidence, no automatic retry this boot.");
        }
    }
    private void recoveryResolutionResume(CommandSender sender,String[] args){
        if(!explicitBackupConfirmation(args)){
            sender.sendMessage("Usage: chestflow recovery resume <exact envelope SHA-256> backup-confirmed no-player-activity-confirmed");return;
        }
        pendingRecoveryPreview=null;
        try{
            requireExplicitResolution();
            var status=RecoveryResolutionExecutor.inspect(Path.of("").toRealPath(),data,this::requireExplicitResolution);
            if(!status.envelopeSha256().equals(args[2])){sender.sendMessage("Resolution execution refused: exact envelope hash differs. No writes.");return;}
            var result=RecoveryResolutionExecutor.resume(Path.of("").toRealPath(),data,args[2],this::requireExplicitResolution);
            recoveryStartupConfirmed=false;
            sender.sendMessage("Explicit narrow resolution saved and verified: "+result.transaction()+"; alignment="+result.alignment()+".");
            sender.sendMessage("Player file was not written. Dirty marker and quarantine remain. The startup in-memory view can be stale. Stop the server and reconcile unrelated world/player/physical contents from the complete backup; no automatic unlock.");
        }catch(Exception uncertain){
            recoveryWriteFault=true;
            getLogger().log(Level.SEVERE,"Explicit resolution execution uncertain; keep all evidence and restart only into qualified maintenance.",uncertain);
            sender.sendMessage("Resolution execution refused or uncertain. Quarantine retained; keep all evidence, no automatic retry this boot.");
        }
    }
    private void invalidateDeferredWork(){
        settingsGeneration++;
        pending.clear();pendingPorts.clear();pendingGolems.clear();pendingFilters.clear();pendingCarts.clear();pendingDepots.clear();pendingFurnaces.clear();migrationPreviews.clear();
        scheduledMoves.clear();golemTransfers.clear();depotEdges.clear();
    }
    private void observePersistenceFault(){
        if(ready&&store!=null&&store.failed())persistenceQuarantine(new java.io.IOException("Snapshot writer reported a failure"));
    }
    private void closeRunGuard(){
        if(runGuard==null)return;
        try{runGuard.close();}catch(Exception e){getLogger().log(Level.WARNING,"Unable to release state lock",e);}
        finally{runGuard=null;}
    }
    private boolean linked(Inventory inventory){
        return inventory.getHolder() instanceof Network.Holder || rawLinkedNode(inventory)!=null;
    }
    private void quarantineMessage(CommandSender sender){tell(sender,"ChestFlow is quarantined after an unsafe data state. Contact the server administrator.","ChestFlow ist nach einem unsicheren Datenstand gesperrt. Wende dich an die Serveradministration.");}
    private void changed(){dirty=true;}
    private String snapshotForSave(){
        for(Network n:catalog.groups.values())if(n.inventory!=null&&n.viewers().isEmpty()&&n.sort!=Network.Sort.OFF)n.sortAll();
        return catalog.snapshot();
    }
    private void structural(){
        changed();rebuild=true;cooldown.keySet().retainAll(catalog.blocks.keySet());overflowDue.keySet().retainAll(catalog.groups.keySet());depotEdges.keySet().retainAll(catalog.blocks.keySet());
        for(Network.Node node:new ArrayList<>(displays.keySet()))if(!catalog.blocks.containsKey(node))removeDisplay(node);
        if(!ready||quarantined)throw new IllegalArgumentException("ChestFlow is quarantined; no structural change acknowledged.");
        try{
            String snapshot=snapshotForSave();
            store.flush(snapshot);previous=snapshot;dirty=false;
        }catch(Exception ex){
            persistenceQuarantine(ex);
            throw new IllegalArgumentException("Could not save structural change; ChestFlow quarantined.",ex);
        }
    }
    private void save(){
        if(!ready)return;
        if(store.failed()){persistenceQuarantine(new java.io.IOException("Snapshot writer reported a failure"));return;}
        if(!dirty)return;
        try{
            String snapshot=snapshotForSave();
            if(!snapshot.equals(previous)){store.enqueue(snapshot);previous=snapshot;}
            dirty=false;
        }catch(RuntimeException ex){persistenceQuarantine(ex);}
    }
    private boolean enabled(Network.Kind kind){return getConfig().getBoolean(kind==Network.Kind.CHEST?"features.chestlinks":"features.autocraft",true);}
    private boolean filters(){return getConfig().getBoolean("features.hopper-filters",true);}
    private boolean worldAllowed(World w){return !getConfig().getStringList("world-blacklist").contains(w.getName());}
    private String nodePerm(Network.Kind k,String suffix){return "chestflow."+(k==Network.Kind.CHEST?"chestlink":"autocraft")+"."+suffix;}
    private boolean allowed(Player p,Network.Kind k,String op){
        return LegacyPermissionDenials.allows(p.hasPermission(nodePerm(k,op)),p.hasPermission("chestflow.admin.bypass"),
                getConfig().getBoolean("compatibility.legacy-permission-denials",false),LegacyPermissionDenials.node(k,op),p::isPermissionSet,p::hasPermission);
    }
    private boolean legacyPartyAllowed(Player p,String action){
        // Party's canonical broad permission never had an admin-bypass
        // shortcut; preserve that rule, only apply the selected old denial.
        return LegacyPermissionDenials.allows(p.hasPermission("chestflow.party"),false,
                getConfig().getBoolean("compatibility.legacy-permission-denials",false),LegacyPermissionDenials.partyNode(action),p::isPermissionSet,p::hasPermission);
    }
    private boolean access(Player p,Network n){return ready&&!quarantined&&enabled(n.kind)&&(n.accessible(p,catalog.trust)||catalog.partyAccess(n,p.getUniqueId()))&&allowed(p,n.kind,"open");}
    private void tell(CommandSender p,String en,String de){p.sendMessage(getConfig().getString("language","en").equalsIgnoreCase("de")?de:en);}
    private void denied(CommandSender p){tell(p,"You don't have permission for this action.","Du hast hierfür keine Berechtigung.");}
    private void notFound(CommandSender p){tell(p,"Network not found or not accessible.","Netzwerk nicht gefunden oder kein Zugriff.");}
    private boolean validLink(Block b,Network.Kind k){
        if(k==Network.Kind.CRAFT)return b.getType()==Material.CRAFTING_TABLE;
        if(b.getState() instanceof Chest c){
            return b.getBlockData() instanceof org.bukkit.block.data.type.Chest d&&d.getType()==org.bukkit.block.data.type.Chest.Type.SINGLE&&c.getBlockInventory().isEmpty()&&!c.isLocked()&&c.getLootTable()==null;
        }
        return b.getState() instanceof Barrel barrel&&barrel.getInventory().isEmpty()&&!barrel.isLocked()&&barrel.getLootTable()==null;
    }
    private boolean doubleChests(){return getConfig().getBoolean("features.double-chests",false);}
    private Network.Node rawLinkedNode(Inventory inv){
        for(Network.Node node:DoubleChests.rawNodes(inv))if(catalog.blocks.containsKey(node))return node;
        return null;
    }
    private Network linkedMate(Block block){
        Network.Node mate=DoubleChests.partnerNode(block);return mate==null?null:catalog.blocks.get(mate);
    }
    private boolean validLinkedNode(Block block,Network n){
        if(block==null||n==null||!worldAllowed(block.getWorld())||catalog.blocks.get(Network.Node.of(block))!=n)return false;
        if(validLink(block,n.kind))return true;
        if(!doubleChests()||n.kind!=Network.Kind.CHEST||DoubleChests.partnerNode(block)==null)return false;
        Block other=DoubleChests.reciprocal(block);
        return other!=null&&catalog.blocks.get(Network.Node.of(other))==n&&worldAllowed(other.getWorld())
                &&DoubleChests.emptyHalf(block)&&DoubleChests.emptyHalf(other);
    }
    private Inventory physical(Block b){
        if(b==null)return null;
        Network linked=catalog.blocks.get(Network.Node.of(b));
        if(linked!=null)return enabled(linked.kind)&&validLinkedNode(b,linked)?linked.inventory:null;
        if(linkedMate(b)!=null)return null;
        if(b.getState() instanceof Chest c)return c.getInventory();
        if(b.getState() instanceof Container c)return c.getInventory();
        return null;
    }
    private List<Inventory> physicalPages(Block b){
        if(b==null)return List.of();
        Network n=catalog.blocks.get(Network.Node.of(b));
        if(n!=null)return enabled(n.kind)&&validLinkedNode(b,n)?n.pages():List.of();
        if(linkedMate(b)!=null)return List.of();
        Inventory inventory=physical(b);return inventory==null?List.of():List.of(inventory);
    }
    private Network resolve(Player p,Network.Kind k,String name){
        UUID owner=p.getUniqueId();String group=name;
        int idx=name.indexOf(':');if(idx>=0){owner=playerId(name.substring(0,idx));group=name.substring(idx+1);if(owner==null)return null;}
        return catalog.find(owner,k,group);
    }
    private UUID playerId(String input){
        try{return UUID.fromString(input);}catch(IllegalArgumentException ignored){}
        Player online=Bukkit.getPlayerExact(input);if(online!=null)return online.getUniqueId();
        OfflinePlayer cached=Bukkit.getOfflinePlayerIfCached(input);return cached==null?null:cached.getUniqueId();
    }
    private int limit(Player p,Network.Kind k){
        String prefix="chestflow.limit."+(k==Network.Kind.CHEST?"chestlink":"autocraft")+".";
        int configured=getConfig().getInt(k==Network.Kind.CHEST?"limits.chestlink":"limits.autocraft",-1);
        int perm=-2;
        for(var info:p.getEffectivePermissions()){
            if(!info.getValue()||!info.getPermission().startsWith(prefix))continue;
            try{int n=Integer.parseInt(info.getPermission().substring(prefix.length()));if(n>=0)perm=Math.max(perm,n);}catch(NumberFormatException ignored){}
        }
        return p.hasPermission("chestflow.admin.bypass")?-1:perm>=0?perm:configured;
    }
    private boolean linkDistanceAllowed(Network n,Block b){
        return n.kind!=Network.Kind.CHEST||n.withinLinkDistance(Network.Node.of(b),getConfig().getDouble("limits.chestlink-distance",-1));
    }
    private boolean craftResultAllowed(ItemStack result){
        if(InventoryOps.empty(result))return false;
        for(String name:getConfig().getStringList("autocraft-result-blacklist")){
            Material material=Material.matchMaterial(name);
            if(material!=null&&result.getType()==material)return false;
        }
        return true;
    }
    private boolean link(Player p,Block b,Network.Kind k,String label){
        if(!ready||!enabled(k)||!allowed(p,k,"create")||!worldAllowed(b.getWorld())||!worldGuardProtection.canModify(p,b)){denied(p);return false;}
        List<Block> nodes;
        if(validLink(b,k))nodes=List.of(b);
        else if(k==Network.Kind.CHEST&&doubleChests()&&DoubleChests.partnerNode(b)!=null){
            Block mate=DoubleChests.reciprocal(b);
            if(mate==null||!DoubleChests.emptyHalf(b)||!DoubleChests.emptyHalf(mate)){tell(p,"Both empty, unlocked double-chest halves must be loaded.","Beide leeren, unverschlossenen Doppeltruhenhälften müssen geladen sein.");return false;}
            if(!worldGuardProtection.canModify(p,mate)){denied(p);return false;}
            double max=getConfig().getDouble("limits.chestlink-distance",-1);
            if(max>=0&&max<1){tell(p,"Configured link distance is too short for the pair.","Die konfigurierte Verknüpfungsdistanz ist für die Doppeltruhe zu klein.");return false;}
            nodes=List.of(b,mate);
        }else {tell(p,"Use an unlinked, empty single chest/barrel or crafting table.","Nutze eine unverknüpfte, leere Einzeltruhe/Tonne oder Werkbank.");return false;}
        if(nodes.stream().anyMatch(node->catalog.blocks.containsKey(Network.Node.of(node)))){tell(p,"A physical node is already linked.","Ein physischer Knoten ist bereits verknüpft.");return false;}
        Network n=resolve(p,k,label);
        boolean fresh=n==null;
        if(fresh){
            if(label.contains(":")){notFound(p);return false;}
            int max=limit(p,k);
            if(max>=0&&catalog.groups.values().stream().filter(g->g.owner.equals(p.getUniqueId())&&g.kind==k).count()>=max){tell(p,"Network limit reached.","Netzwerk-Limit erreicht.");return false;}
            n=new Network(UUID.randomUUID(),p.getUniqueId(),k,Network.validName(label));
        }else if(!n.own(p)){denied(p);return false;}
        for(Block node:nodes)if(!linkDistanceAllowed(n,node)){tell(p,"Node exceeds the configured link distance or is in another world.","Knoten überschreitet die konfigurierte Verknüpfungsdistanz oder liegt in einer anderen Welt.");return false;}
        for(Block node:nodes){
            Inventory raw=node.getState() instanceof Container c?c.getInventory():null;
            if(raw!=null)for(var viewer:new ArrayList<>(raw.getViewers()))viewer.closeInventory();
        }
        // Inventory-close callbacks may have changed a real container. Validate
        // both halves again before catalog state changes; never claim their items.
        if(nodes.size()==2&&(!doubleChests()||DoubleChests.reciprocal(b)==null||!DoubleChests.reciprocal(b).equals(nodes.get(1))||nodes.stream().anyMatch(node->!DoubleChests.emptyHalf(node)||catalog.blocks.containsKey(Network.Node.of(node))||!worldGuardProtection.canModify(p,node)))){denied(p);return false;}
        if(nodes.size()==1&&(!validLink(b,k)||catalog.blocks.containsKey(Network.Node.of(b)))){denied(p);return false;}
        if(!ready||quarantined||!enabled(k)||!allowed(p,k,"create")||(fresh?resolve(p,k,label)!=null:catalog.groups.get(n.id)!=n||!n.own(p))){denied(p);return false;}
        for(Block node:nodes)if(!worldAllowed(node.getWorld())||!worldGuardProtection.canModify(p,node)||!linkDistanceAllowed(n,node)){denied(p);return false;}
        if(fresh)catalog.add(n);
        for(Block node:nodes)catalog.attach(n,Network.Node.of(node));
        structural();
        tell(p,"Linked "+b.getType()+" to "+n.name+(nodes.size()==2?" (both halves)":""),"Verknüpft: "+n.name+(nodes.size()==2?" (beide Hälften)":""));return true;
    }
    private boolean protectionPresent(){
        for(String n:List.of("WorldGuard","GriefPrevention","Lands","Residence","Towny","GriefDefender","PlotSquared","ProtectionStones"))if(Bukkit.getPluginManager().isPluginEnabled(n))return true;
        return false;
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void interact(PlayerInteractEvent e){
        observePersistenceFault();
        if(e.getAction()!=Action.RIGHT_CLICK_BLOCK||e.getClickedBlock()==null)return;
        if(quarantined&&(catalog.blocks.containsKey(Network.Node.of(e.getClickedBlock()))||linkedMate(e.getClickedBlock())!=null)){e.setCancelled(true);quarantineMessage(e.getPlayer());return;}
        if(!ready||e.getHand()!=EquipmentSlot.HAND)return;
        Player p=e.getPlayer();Block b=e.getClickedBlock();Network n=catalog.blocks.get(Network.Node.of(b));
        PendingFurnace furnaceRequest=pendingFurnaces.remove(p.getUniqueId());
        if(furnaceRequest!=null&&furnaceRequest.expires()>System.currentTimeMillis()){
            if(e.useInteractedBlock()==Event.Result.DENY)return;e.setCancelled(true);
            Network network=furnaceRequest.network()==null?null:catalog.groups.get(furnaceRequest.network());
            if(furnaceRequest.clear()||network!=null)configureFurnace(p,network,b,furnaceRequest.role(),furnaceRequest.clear());
            return;
        }
        PendingFilter filterRequest=pendingFilters.remove(p.getUniqueId());
        if(filterRequest!=null&&filterRequest.expires()>System.currentTimeMillis()){if(e.useInteractedBlock()==Event.Result.DENY)return;e.setCancelled(true);configureFilter(p,b,filterRequest.binding());return;}
        PendingPort request=pendingPorts.remove(p.getUniqueId());
        if(request!=null&&request.expires()>System.currentTimeMillis()){e.setCancelled(true);Network g=catalog.groups.get(request.network());if(g!=null)togglePort(p,g,b);return;}
        PendingPort golemRequest=pendingGolems.remove(p.getUniqueId());
        if(golemRequest!=null&&golemRequest.expires()>System.currentTimeMillis()){e.setCancelled(true);Network g=catalog.groups.get(golemRequest.network());if(g!=null)toggleGolem(p,g,b);return;}
        PendingDepot depotRequest=pendingDepots.remove(p.getUniqueId());
        if(depotRequest!=null&&depotRequest.expires()>System.currentTimeMillis()){
            if(e.useInteractedBlock()==Event.Result.DENY)return;e.setCancelled(true);
            Network g=catalog.groups.get(depotRequest.network());if(g!=null)configureDepot(p,g,b,depotRequest.mode());return;
        }
        PendingCart cartRequest=pendingCarts.remove(p.getUniqueId());
        if(cartRequest!=null&&cartRequest.expires()>System.currentTimeMillis()){e.setCancelled(true);Network g=catalog.groups.get(cartRequest.network());if(g!=null)configureCart(p,g,b,cartRequest.mode());return;}
        PendingLink link=pending.remove(p.getUniqueId());
        if(link!=null&&link.expires()>System.currentTimeMillis()){
            e.setCancelled(true);try{link(p,b,link.kind(),link.name());}catch(IllegalArgumentException x){p.sendMessage(x.getMessage());}return;
        }
        if(n==null&&linkedMate(b)!=null){e.setCancelled(true);denied(p);return;}
        if(n!=null){
            e.setCancelled(true);if(DoubleChests.partnerNode(b)!=null&&!validLinkedNode(b,n)){denied(p);return;}if(!access(p,n)){denied(p);return;}
            if(p.isSneaking()&&InventoryOps.empty(e.getItem())){
                if(n.owner.equals(p.getUniqueId())&&mayManage(p,n,false)){management(p,n,false);return;}
                if(n.kind==Network.Kind.CHEST&&n.pageCount()>1){pageMenu(p,n);return;}
            }
            open(p,n);return;
        }
        ItemStack item=e.getItem();
        if(filters()&&p.isSneaking()&&b.getType()==Material.HOPPER&&InventoryOps.empty(item)&&p.hasPermission("chestflow.filter")){e.setCancelled(true);filterEditor(p,b);return;}
        if(item!=null&&item.getType()==Material.NAME_TAG&&item.hasItemMeta()&&item.getItemMeta().hasDisplayName()&&p.isSneaking()){
            Network.Kind kind=b.getType()==Material.CRAFTING_TABLE?Network.Kind.CRAFT:Network.Kind.CHEST;
            if(!validLink(b,kind)&&!(kind==Network.Kind.CHEST&&doubleChests()&&DoubleChests.reciprocal(b)!=null))return;
            String name=net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(Objects.requireNonNull(item.getItemMeta().displayName()));
            try{if(link(p,b,kind,name)){e.setCancelled(true);if(getConfig().getBoolean("consume-name-tags",true)&&p.getGameMode()!=GameMode.CREATIVE)item.setAmount(item.getAmount()-1);}}catch(IllegalArgumentException x){p.sendMessage(x.getMessage());}return;
        }
    }
    private record FurnaceSignRequest(Network network,FurnaceTransfers.Role role,String nameLine,String lastLine,Material targetType){}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void sign(SignChangeEvent e){
        var plaintext=net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
        if(e.line(0)==null||e.line(1)==null)return;
        String first=plaintext.serialize(e.line(0)),group=plaintext.serialize(e.line(1));
        Network.Kind kind=first.equalsIgnoreCase("[ChestLink]")?Network.Kind.CHEST:first.equalsIgnoreCase("[AutoCraft]")?Network.Kind.CRAFT:null;
        boolean furnaceSign=first.equalsIgnoreCase("[FurnaceLink]");
        if(kind==null&&!furnaceSign)return;
        Block sign=e.getBlock();if(!(sign.getBlockData() instanceof org.bukkit.block.data.type.WallSign facing))return;
        BlockFace direction=facing.getFacing();Material material=sign.getType();
        Block b=loadedRelative(sign,direction.getOppositeFace());if(b==null)return;
        Network.Node signNode=Network.Node.of(sign),targetNode=Network.Node.of(b);
        Player player=e.getPlayer();var side=e.getSide();long generation=settingsGeneration;
        final FurnaceSignRequest furnaceRequest;
        if(furnaceSign){
            if(!ready||quarantined||e.line(2)==null||e.line(3)==null||!FurnaceTransfers.supported(b.getType()))return;
            String name=plaintext.serialize(e.line(2)),last=plaintext.serialize(e.line(3));
            FurnaceTransfers.Role role;
            try{role=FurnaceTransfers.Role.valueOf(group.strip().toUpperCase(Locale.ROOT));}
            catch(IllegalArgumentException ex){tell(player,"Use INPUT, FUEL or OUTPUT on line two.","Nutze INPUT, FUEL oder OUTPUT in Zeile zwei.");return;}
            if(!last.isBlank()){tell(player,"Use the owned group name on line three and leave line four empty.","Nutze den eigenen Gruppennamen in Zeile drei und lasse Zeile vier frei.");return;}
            Network targetGroup=catalog.find(player.getUniqueId(),Network.Kind.CHEST,name.strip());
            if(targetGroup==null){notFound(player);return;}
            furnaceRequest=new FurnaceSignRequest(targetGroup,role,name,last,b.getType());
        }else furnaceRequest=null;
        // The native sign text is applied after SignChangeEvent. Re-read the
        // actual edited side next tick; a later listener can veto or rewrite
        // it, or move/remove the sign. Never link based on stale event text.
        Bukkit.getScheduler().runTask(this,()->{
            observePersistenceFault();
            if(!ready||quarantined||generation!=settingsGeneration||e.isCancelled()||!player.isOnline())return;
            Block current=signNode.loadedBlock(),target=targetNode.loadedBlock();
            if(current==null||target==null||current.getType()!=material||player.getWorld()!=current.getWorld()
                    ||player.getEyeLocation().distanceSquared(current.getLocation().add(.5,.5,.5))>64
                    ||!worldAllowed(current.getWorld())||!worldGuardProtection.canModify(player,current)
                    ||!(current.getBlockData() instanceof org.bukkit.block.data.type.WallSign currentFacing)||currentFacing.getFacing()!=direction
                    ||!target.equals(loadedRelative(current,direction.getOppositeFace()))||!(current.getState() instanceof Sign currentSign))return;
            var text=currentSign.getSide(side);
            if(!first.equals(plaintext.serialize(text.line(0)))||!group.equals(plaintext.serialize(text.line(1))))return;
            if(furnaceRequest!=null){
                // Bind the exact owned group seen when editing, not a later same-name group.
                if(!furnaceRequest.nameLine().equals(plaintext.serialize(text.line(2)))
                        ||!furnaceRequest.lastLine().equals(plaintext.serialize(text.line(3)))
                        ||target.getType()!=furnaceRequest.targetType()
                        ||catalog.groups.get(furnaceRequest.network().id)!=furnaceRequest.network()
                        ||catalog.find(player.getUniqueId(),Network.Kind.CHEST,furnaceRequest.nameLine().strip())!=furnaceRequest.network())return;
                configureFurnace(player,furnaceRequest.network(),target,furnaceRequest.role(),false);
            }else try{link(player,target,kind,group);}catch(IllegalArgumentException ex){player.sendMessage(ex.getMessage());}
        });
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void place(BlockPlaceEvent e){
        observePersistenceFault();
        Block b=e.getBlockPlaced();
        if(quarantined&&catalog.blocks.containsKey(Network.Node.of(b))){e.setCancelled(true);quarantineMessage(e.getPlayer());return;}
        if(b.getState() instanceof Chest&&b.getBlockData() instanceof org.bukkit.block.data.type.Chest placed){
            for(BlockFace f:horizontal()){
                Block neighbor=loadedRelative(b,f);
                if(neighbor==null){
                    Network.Node unknown=new Network.Node(b.getWorld().getUID(),b.getX()+f.getModX(),b.getY(),b.getZ()+f.getModZ());
                    if(catalog.blocks.containsKey(unknown)){
                        e.setCancelled(true);tell(e.getPlayer(),"Load the adjacent linked chunk first.","Lade zuerst den angrenzenden verknüpften Chunk.");return;
                    }
                    continue;
                }
                if(!catalog.blocks.containsKey(Network.Node.of(neighbor))
                        ||!(neighbor.getState() instanceof Chest)||!(neighbor.getBlockData() instanceof org.bukkit.block.data.type.Chest existing))continue;
                // Refuse potential same-material merges and any observed double state,
                // but an adjacent linked barrel or crafting table cannot merge.
                if(b.getType()==neighbor.getType()||placed.getType()!=org.bukkit.block.data.type.Chest.Type.SINGLE||existing.getType()!=org.bukkit.block.data.type.Chest.Type.SINGLE){
                    e.setCancelled(true);tell(e.getPlayer(),"Cannot merge a linked chest with a physical chest.","Verknüpfte Truhen dürfen nicht zu Doppeltruhen verbunden werden.");return;
                }
            }
        }
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void relinkPlaced(BlockPlaceEvent e){
        observePersistenceFault();
        if(!ready)return;
        ItemStack item=e.getItemInHand();if(!item.hasItemMeta())return;
        String id=item.getItemMeta().getPersistentDataContainer().get(silk,PersistentDataType.STRING);if(id==null)return;
        Block b=e.getBlockPlaced();Player p=e.getPlayer();long generation=settingsGeneration;
        Bukkit.getScheduler().runTask(this,()->{try{
            observePersistenceFault();if(!ready||generation!=settingsGeneration||!p.isOnline())return;
            Network n=catalog.groups.get(UUID.fromString(id));
            if(n!=null&&n.own(p)&&allowed(p,n.kind,"create")&&enabled(n.kind)&&worldAllowed(b.getWorld())&&worldGuardProtection.canModify(p,b)&&validLink(b,n.kind)&&linkDistanceAllowed(n,b)&&!catalog.blocks.containsKey(Network.Node.of(b))){catalog.attach(n,Network.Node.of(b));structural();}
        }catch(IllegalArgumentException x){getLogger().warning("Invalid relink item ignored");}});
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void breakBlock(BlockBreakEvent e){
        observePersistenceFault();
        Block block=e.getBlock();Network n=catalog.blocks.get(Network.Node.of(block));if(n==null){if(linkedMate(block)!=null){e.setCancelled(true);denied(e.getPlayer());}return;}
        if(quarantined){e.setCancelled(true);quarantineMessage(e.getPlayer());return;}
        if(!n.own(e.getPlayer())||!allowed(e.getPlayer(),n.kind,"remove")){e.setCancelled(true);denied(e.getPlayer());return;}
        if(DoubleChests.partnerNode(block)!=null){Block mate=DoubleChests.reciprocal(block);if(mate==null||catalog.blocks.get(Network.Node.of(mate))!=n||!worldGuardProtection.canModify(e.getPlayer(),mate)){e.setCancelled(true);denied(e.getPlayer());}}
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void breakDrops(BlockDropItemEvent e){
        Network.Node node=Network.Node.of(e.getBlockState().getBlock());Network n=catalog.blocks.get(node);
        if(n==null)return;
        if(e.getPlayer().getInventory().getItemInMainHand().containsEnchantment(org.bukkit.enchantments.Enchantment.SILK_TOUCH)){
            for(Item drop:e.getItems()){
                ItemStack stack=drop.getItemStack();if(stack.getType()!=e.getBlockState().getType())continue;
                ItemMeta meta=stack.getItemMeta();meta.getPersistentDataContainer().set(silk,PersistentDataType.STRING,n.id.toString());meta.displayName(Component.text("ChestFlow | "+n.name));stack.setItemMeta(meta);drop.setItemStack(stack);
            }
        }
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void broken(BlockBreakEvent e){
        Network.Node node=Network.Node.of(e.getBlock());Network n=catalog.blocks.get(node);if(n==null)return;
        Bukkit.getScheduler().runTask(this,()->{observePersistenceFault();if(!ready)return;Block b=node.loadedBlock();if(b!=null&&!typeMatches(b,n.kind)){catalog.detach(node);cooldown.remove(node);structural();}});
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void entityExplode(EntityExplodeEvent e){e.blockList().removeIf(b->catalog.blocks.containsKey(Network.Node.of(b)));}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void blockExplode(BlockExplodeEvent e){e.blockList().removeIf(b->catalog.blocks.containsKey(Network.Node.of(b)));}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void piston(BlockPistonExtendEvent e){for(Block b:e.getBlocks())if(catalog.blocks.containsKey(Network.Node.of(b))){e.setCancelled(true);return;}}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void piston(BlockPistonRetractEvent e){for(Block b:e.getBlocks())if(catalog.blocks.containsKey(Network.Node.of(b))){e.setCancelled(true);return;}}
    private boolean mayOpen(Player p,Network n,boolean remote){
        return n!=null&&catalog.groups.get(n.id)==n&&access(p,n)&&(!remote||allowed(p,n.kind,"remote"));
    }
    private boolean viewAccess(Player p,Network n,Inventory inv){
        RemoteView tracked=remoteViews.get(p.getUniqueId());
        return mayOpen(p,n,tracked!=null&&tracked.inventory()==inv);
    }
    private InventoryView openTracked(Player p,Inventory inv,Network n,boolean remote){
        if(!mayOpen(p,n,remote)){notFound(p);return null;}
        InventoryView view=p.openInventory(inv);
        if(view!=null&&p.getOpenInventory().getTopInventory()==inv){
            if(remote)remoteViews.put(p.getUniqueId(),new RemoteView(inv,n.kind));else remoteViews.remove(p.getUniqueId());
        }
        return view;
    }
    private void closeRemoteDenied(){
        for(var entry:new ArrayList<>(remoteViews.entrySet())){
            Player p=Bukkit.getPlayer(entry.getKey());RemoteView view=entry.getValue();
            if(p==null||p.getOpenInventory().getTopInventory()!=view.inventory()){remoteViews.remove(entry.getKey(),view);continue;}
            if(!allowed(p,view.kind(),"remote"))p.closeInventory();
        }
    }
    private void closeIfCurrent(Player p,Inventory inv){
        Bukkit.getScheduler().runTask(this,()->{if(p.getOpenInventory().getTopInventory()==inv)p.closeInventory();});
    }
    private void open(Player p,Network n){open(p,n,false);}
    private void open(Player p,Network n,boolean remote){
        if(n.kind==Network.Kind.CHEST){openPage(p,n,0,remote);}
        else recipeEditor(p,n,remote);
    }
    private void openPage(Player p,Network n,int page,boolean remote){
        if(!mayOpen(p,n,remote)||n.kind!=Network.Kind.CHEST||n.page(page)==null){notFound(p);return;}
        InventoryView view=openTracked(p,n.page(page),n,remote);if(view!=null)updateNetworkTitle(view,n);
    }
    private void pageMenu(Player p,Network n){pageMenu(p,n,false);}
    private void pageMenu(Player p,Network n,boolean remote){
        if(!mayOpen(p,n,remote)||n.kind!=Network.Kind.CHEST){notFound(p);return;}
        Editor h=new Editor(MenuType.PAGES,p,n,n.kind);h.remoteView=remote;h.inv=Bukkit.createInventory(h,9,Component.text("ChestFlow | "+n.name+" pages"));
        for(int i=0;i<n.pageCount();i++){long used=Arrays.stream(n.page(i).getStorageContents()).filter(x->!InventoryOps.empty(x)).count();h.inv.setItem(i,icon(Material.CHEST,"Page "+(i+1)+" / "+n.pageCount()+" ("+used+"/54)"));}
        openTracked(p,h.inv,n,remote);
    }
    private int configuredPageLimit(){return Math.max(1,Math.min(Network.MAX_PAGES,getConfig().getInt("limits.storage-pages",8)));}
    @SuppressWarnings("deprecation") // Bukkit's view setter is still the supported update for an already created chest.
    private void updateNetworkTitle(InventoryView view,Network n){
        int page=view.getTopInventory().getHolder() instanceof Network.Holder holder?holder.page:0;
        String title="ChestFlow | "+n.name+(n.pageCount()>1?" ("+(page+1)+"/"+n.pageCount()+")":"")+(n.hopperRate>1?" [x"+n.hopperRate+"]":"");
        try{if(!view.getTitle().equals(title))view.setTitle(title);}catch(RuntimeException ex){getLogger().fine("Client view title update unavailable");}
    }
    private void recipeEditor(Player p,Network n,boolean remote){
        if(!mayOpen(p,n,remote)||!n.own(p)){denied(p);return;}
        Editor h=new Editor(MenuType.RECIPE,p,n,n.kind);h.remoteView=remote;h.recipeSnapshot=InventoryOps.copy(n.recipe);
        h.inv=Bukkit.createInventory(h,27,Component.text("Recipe | "+n.name));
        for(int i=0;i<9;i++)if(!InventoryOps.empty(n.recipe[i]))h.inv.setItem(i,n.recipe[i].clone());
        h.inv.setItem(22,icon(Material.LIME_DYE,"Save ghost recipe"));h.inv.setItem(26,icon(Material.BARRIER,"Cancel"));
        openTracked(p,h.inv,n,remote);
    }

    private boolean mayEditFilter(Player p,Block b){
        if(!filters()||!p.hasPermission("chestflow.filter")||b==null||b.getType()!=Material.HOPPER||!worldAllowed(b.getWorld())||!(b.getState() instanceof TileState tile)||!worldGuardProtection.canModify(p,b))return false;
        try{
            Filters.Binding binding=Filters.binding(tile);
            if(binding!=null&&!binding.owner().equals(p.getUniqueId())&&!p.hasPermission("chestflow.admin.bypass"))return false;
        }catch(RuntimeException malformed){if(!p.hasPermission("chestflow.admin.bypass"))return false;}
        for(Network n:catalog.groups.values())if(tile.getPersistentDataContainer().has(portKey(n),PersistentDataType.BYTE)&&!n.own(p))return false;
        return true;
    }
    private void configureFilter(Player p,Block b,Filters.Binding binding){
        if(!mayEditFilter(p,b)){denied(p);return;}
        TileState tile=(TileState)b.getState();
        if(binding!=null){
            FilterGroup group=catalog.filterGroups.get(binding.group());
            if(group==null||!group.owner.equals(p.getUniqueId())||!group.owner.equals(binding.owner())||group.materials.isEmpty()){denied(p);return;}
            for(Network n:catalog.groups.values())if(tile.getPersistentDataContainer().has(portKey(n),PersistentDataType.BYTE)&&!n.owner.equals(binding.owner())){denied(p);return;}
        }
        if(!Filters.bind(tile,binding)){tell(p,"Hopper changed; retry.","Trichter wurde verändert; versuche es erneut.");return;}
        tell(p,binding==null?"Named filter cleared.":"Named filter applied.",binding==null?"Benannter Filter entfernt.":"Benannter Filter aktiviert.");
    }
    private void filterCommand(Player p,String[] args){
        if(!filters()||!p.hasPermission("chestflow.filter")){denied(p);return;}
        String usage="/chestflow filter create <name> | add|remove <name> <material> | list | show|delete <name> | apply <allow|deny> <name> | clear | families | family <tag>";
        if(args.length<2){p.sendMessage(usage);return;}
        try{
            String op=args[1].toLowerCase(Locale.ROOT);
            if(op.equals("families")&&args.length==2){p.sendMessage("Families: "+String.join(", ",Filters.familyNames()));return;}
            if(op.equals("family")&&args.length==3){
                List<String> values=Filters.familyMembers(args[2]);p.sendMessage(args[2]+" ("+values.size()+")");
                for(int i=0;i<values.size();i+=10)p.sendMessage(String.join(", ",values.subList(i,Math.min(i+10,values.size()))));return;
            }
            if(op.equals("list")&&args.length==2){for(FilterGroup g:catalog.filterGroups.values())if(g.owner.equals(p.getUniqueId()))p.sendMessage(g.name+" ("+g.materials.size()+")");return;}
            if(op.equals("clear")&&args.length==2){pendingFilters.put(p.getUniqueId(),new PendingFilter(null,System.currentTimeMillis()+30000));tell(p,"Right-click the allowed hopper.","Rechtsklick auf den erlaubten Trichter.");return;}
            if(args.length<3){p.sendMessage(usage);return;}
            if(op.equals("create")){
                catalog.addFilterGroup(new FilterGroup(UUID.randomUUID(),p.getUniqueId(),CommandWords.join(args,2,args.length)));structural();tell(p,"Filter group created.","Filtergruppe erstellt.");return;
            }
            if(op.equals("apply")){
                if(args.length<4||(!args[2].equalsIgnoreCase("allow")&&!args[2].equalsIgnoreCase("deny"))){p.sendMessage(usage);return;}
                FilterGroup group=catalog.filterGroup(p.getUniqueId(),CommandWords.join(args,3,args.length));
                if(group==null||group.materials.isEmpty())throw new IllegalArgumentException("Unknown or empty filter group");
                pendingFilters.put(p.getUniqueId(),new PendingFilter(new Filters.Binding(group.id,group.owner,args[2].equalsIgnoreCase("deny")),System.currentTimeMillis()+30000));
                tell(p,"Right-click the allowed hopper.","Rechtsklick auf den erlaubten Trichter.");return;
            }
            boolean edit=op.equals("add")||op.equals("remove");
            if(edit&&args.length<4){p.sendMessage(usage);return;}
            FilterGroup group=catalog.filterGroup(p.getUniqueId(),CommandWords.join(args,2,edit?args.length-1:args.length));
            if(group==null)throw new IllegalArgumentException("Unknown filter group");
            switch(op){
                case "add" -> group.add(FilterGroup.material(args[args.length-1]));
                case "remove" -> group.materials.remove(FilterGroup.material(args[args.length-1]));
                case "show" -> {p.sendMessage(group.name+": "+group.materials);return;}
                case "delete" -> {catalog.filterGroups.remove(group.id);tell(p,"Deleted. Referencing hoppers refuse items until cleared or rebound.","Gelöscht. Betroffene Trichter verweigern Items bis zur Entfernung oder Neuzuordnung.");}
                default -> {p.sendMessage(usage);return;}
            }
            structural();tell(p,"Filter group updated.","Filtergruppe aktualisiert.");
        }catch(IllegalArgumentException ex){p.sendMessage("ChestFlow: "+ex.getMessage());}
    }
    private void filterEditor(Player p,Block b){
        if(!mayEditFilter(p,b)){denied(p);return;}
        TileState tile=(TileState)b.getState();
        String token=tile.getPersistentDataContainer().get(Filters.TOKEN,PersistentDataType.STRING);
        if(token==null){token=UUID.randomUUID().toString();tile.getPersistentDataContainer().set(Filters.TOKEN,PersistentDataType.STRING,token);if(!tile.update()){denied(p);return;}}
        Editor h=new Editor(MenuType.FILTER,p,null,null);h.filterNode=Network.Node.of(b);h.filterToken=token;
        h.inv=Bukkit.createInventory(h,27,Component.text("ChestFlow | Hopper rules"));
        try{var rules=Filters.readStored(b);for(int i=0;i<rules.size();i++)h.filterRules[i]=rules.get(i);}
        catch(RuntimeException e){tell(p,"Invalid stored rules; save a repaired set.","Ungültige Filterregeln; speichere eine korrigierte Auswahl.");}
        updateFilterEditor(h);
        h.inv.setItem(22,icon(Material.LIME_DYE,"Save rules"));h.inv.setItem(26,icon(Material.BARRIER,"Cancel"));
        p.openInventory(h.inv);
    }
    private void updateFilterEditor(Editor h){
        for(int i=0;i<8;i++){
            Filters.Rule r=h.filterRules[i];
            h.inv.setItem(i,r==null?null:r.sample().clone());
            h.inv.setItem(9+i,icon(r==null?Material.GRAY_DYE:r.deny()?Material.RED_DYE:Material.LIME_DYE,r==null?"Click with item to set":(r.deny()?"Deny ":"Allow ")+(r.family()?"type/family":"exact item")+" (click to cycle)"));
        }
    }
    private TileState filterEditorTile(Player p,Editor h){
        Block b=h.filterNode==null?null:h.filterNode.loadedBlock();
        if(!mayEditFilter(p,b)||!(b.getState() instanceof TileState tile)
                ||!Objects.equals(h.filterToken,tile.getPersistentDataContainer().get(Filters.TOKEN,PersistentDataType.STRING))
                ||!p.getWorld().equals(b.getWorld())||p.getLocation().distanceSquared(b.getLocation())>64)return null;
        return tile;
    }
    private Network editableRecipe(Player p,Editor h){
        Network n=catalog.groups.get(h.network);
        return mayOpen(p,n,h.remoteView)&&n.own(p)&&Arrays.equals(h.recipeSnapshot,n.recipe)?n:null;
    }
    private boolean safeEditorPlayerClick(InventoryClickEvent e,Inventory top){
        if(e.getRawSlot()<top.getSize()||e.getClickedInventory()==null
                ||!e.getClickedInventory().equals(e.getView().getBottomInventory())
                ||(e.getClick()!=ClickType.LEFT&&e.getClick()!=ClickType.RIGHT))return false;
        return switch(e.getAction()){
            case PICKUP_ALL,PICKUP_SOME,PICKUP_HALF,PICKUP_ONE,PLACE_ALL,PLACE_SOME,PLACE_ONE,SWAP_WITH_CURSOR,NOTHING -> true;
            default -> false;
        };
    }
    private void editFilterClick(Player p,Editor h,int slot,InventoryClickEvent e){
        TileState tile=filterEditorTile(p,h);
        if(tile==null){tell(p,"Hopper or rules changed; reopen the editor.","Trichter oder Regeln wurden verändert; öffne den Editor erneut.");closeIfCurrent(p,h.inv);return;}
        if(slot<8){
            if(e.getClick()!=ClickType.LEFT&&e.getClick()!=ClickType.SHIFT_LEFT&&e.getClick()!=ClickType.SHIFT_RIGHT)return;
            if(e.isShiftClick()||InventoryOps.empty(e.getCursor()))h.filterRules[slot]=null;
            else h.filterRules[slot]=new Filters.Rule(InventoryOps.withAmount(e.getCursor(),1),false,false);
            updateFilterEditor(h);
        }else if(e.getClick()!=ClickType.LEFT)return;
        else if(slot>=9&&slot<17){
            int i=slot-9;Filters.Rule r=h.filterRules[i];if(r==null)return;
            int mode=(((r.family()?2:0)+(r.deny()?1:0))+1)%4;
            h.filterRules[i]=new Filters.Rule(r.sample(),mode==1||mode==3,mode>=2);updateFilterEditor(h);
        }else if(slot==22){
            if(!Filters.saveStored(tile,Arrays.stream(h.filterRules).filter(Objects::nonNull).toList()))tell(p,"Hopper changed; reopen the editor.","Trichter wurde verändert; öffne den Editor erneut.");
            closeIfCurrent(p,h.inv);
        }else if(slot==26)closeIfCurrent(p,h.inv);
    }

    private void hub(Player p,Network.Kind kind){hub(p,kind,0,"");}
    private void hub(Player p,Network.Kind kind,int page,String query){
        if(!ready||quarantined||!enabled(kind)||!allowed(p,kind,"menu")){denied(p);return;}
        Editor h=new Editor(MenuType.HUB,p,null,kind);
        h.inv=Bukkit.createInventory(h,54,Component.text(kind==Network.Kind.CHEST?"ChestFlow networks":"ChestFlow crafting"));
        var relevant=catalog.groups.values().stream().filter(n->n.kind==kind&&access(p,n)&&n.name.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT))).sorted(java.util.Comparator.comparing((Network g)->g.name,String.CASE_INSENSITIVE_ORDER).thenComparing(g->g.owner).thenComparing(g->g.id)).toList();
        h.query=query;h.page=Math.max(0,Math.min(page,Math.max(0,(relevant.size()-1)/45)));
        int slot=0;for(int j=h.page*45;j<Math.min(relevant.size(),(h.page+1)*45);j++){
            Network n=relevant.get(j);h.entries.put(slot,n.id);h.inv.setItem(slot++,icon(kind==Network.Kind.CHEST?Material.CHEST:Material.CRAFTING_TABLE,(n.owner.equals(p.getUniqueId())?n.name:localName(n.owner)+": "+n.name)+" ("+n.nodes.size()+")"+(!allowed(p,kind,"remote")?menuText(" - local only"," - nur vor Ort"):"")));
        }
        if(h.page>0)h.inv.setItem(45,icon(Material.ARROW,"Previous page"));
        if((h.page+1)*45<relevant.size())h.inv.setItem(53,icon(Material.ARROW,"Next page"));
        h.inv.setItem(49,icon(Material.PAPER,"Page "+(h.page+1)));
        p.openInventory(h.inv);
    }
    private void hubClick(Player p,Editor ed,int slot,InventoryClickEvent e){
        if(e.getClick()!=ClickType.LEFT)return;
        laterView(p,()->{
            if(p.getOpenInventory().getTopInventory()!=ed.inv)return;
            if(!enabled(ed.kind)||!allowed(p,ed.kind,"menu")){p.closeInventory();return;}
            if(slot==45&&ed.page>0){hub(p,ed.kind,ed.page-1,ed.query);return;}
            if(slot==53&&!InventoryOps.empty(ed.inv.getItem(53))){hub(p,ed.kind,ed.page+1,ed.query);return;}
            Network n=catalog.groups.get(ed.entries.get(slot));
            if(n!=null&&n.kind==ed.kind&&mayOpen(p,n,true))open(p,n,true);
            else if(n!=null)denied(p);
        });
    }
    private boolean mayManage(Player p,Network n,boolean remote){
        return n!=null&&catalog.groups.get(n.id)==n&&n.own(p)&&access(p,n)&&allowed(p,n.kind,"members")&&(!remote||allowed(p,n.kind,"remote"));
    }
    private String menuText(String en,String de){return getConfig().getString("language","en").equalsIgnoreCase("de")?de:en;}
    private void management(Player p,Network n,boolean remote){
        if(!mayManage(p,n,remote)){denied(p);return;}
        Editor h=new Editor(MenuType.MANAGE,p,n,n.kind);h.remoteView=remote;h.wasPublic=n.publiclyAccessible;
        h.inv=Bukkit.createInventory(h,27,Component.text(menuText("Manage | ","Verwalten | ")+n.name));
        h.inv.setItem(10,icon(Material.PLAYER_HEAD,menuText("Direct members: ","Direkte Mitglieder: ")+n.members.size()));
        h.inv.setItem(12,icon(n.publiclyAccessible?Material.LIME_DYE:Material.GRAY_DYE,n.publiclyAccessible?
                menuText("Public - click to make private","Öffentlich - privat machen"):
                menuText("Private - click to make public","Privat - öffentlich machen")));
        h.inv.setItem(16,icon(n.kind==Network.Kind.CHEST?Material.CHEST:Material.CRAFTING_TABLE,n.kind==Network.Kind.CHEST?
                menuText("Storage pages","Speicherseiten"):menuText("Edit recipe","Rezept bearbeiten")));
        h.inv.setItem(26,icon(Material.BARRIER,menuText("Close","Schließen")));
        openTracked(p,h.inv,n,remote);
    }
    private void memberMenu(Player p,Network n,boolean remote,int page){
        if(!mayManage(p,n,remote)){denied(p);return;}
        Editor h=new Editor(MenuType.MEMBERS,p,n,n.kind);h.remoteView=remote;h.listedMembers.addAll(n.members);
        // No name/skin lookup over the network. Existing offline grants are
        // revocable by UUID even when the local profile cache has no name.
        Map<UUID,String> names=new HashMap<>();
        for(UUID id:n.members){String name=Bukkit.getOfflinePlayer(id).getName();names.put(id,name==null?id.toString():name);}
        for(Player candidate:Bukkit.getOnlinePlayers())names.put(candidate.getUniqueId(),candidate.getName());
        names.remove(n.owner);
        List<UUID> ids=names.keySet().stream().sorted(java.util.Comparator.comparing((UUID id)->!n.members.contains(id))
                .thenComparing(id->names.get(id),String.CASE_INSENSITIVE_ORDER).thenComparing(UUID::toString)).toList();
        h.page=Math.max(0,Math.min(page,Math.max(0,(ids.size()-1)/45)));
        h.inv=Bukkit.createInventory(h,54,Component.text(menuText("Members | ","Mitglieder | ")+n.name));
        int slot=0;
        for(int i=h.page*45;i<Math.min(ids.size(),(h.page+1)*45);i++){
            UUID id=ids.get(i);boolean member=h.listedMembers.contains(id);h.entries.put(slot,id);
            h.inv.setItem(slot++,icon(member?Material.LIME_DYE:Material.GRAY_DYE,names.get(id)+" - "+(member?
                    menuText("Revoke direct access","Direkten Zugriff entziehen"):menuText("Grant direct access","Direkten Zugriff gewähren"))));
        }
        if(h.page>0)h.inv.setItem(45,icon(Material.ARROW,menuText("Previous page","Vorherige Seite")));
        h.inv.setItem(49,icon(Material.BARRIER,menuText("Back","Zurück")+" ("+(h.page+1)+")"));
        if((h.page+1)*45<ids.size())h.inv.setItem(53,icon(Material.ARROW,menuText("Next page","Nächste Seite")));
        openTracked(p,h.inv,n,remote);
    }
    private void manageClick(Player p,Editor ed,int slot,InventoryClickEvent e){
        // Ghost controls are activated only by an ordinary left click. All item
        // movement incl. shift, number-key, double-click and drag stays cancelled.
        if(e.getClick()!=ClickType.LEFT)return;
        laterView(p,()->{
            if(p.getOpenInventory().getTopInventory()!=ed.inv)return;
            Network n=catalog.groups.get(ed.network);
            if(!mayManage(p,n,ed.remoteView)){p.closeInventory();return;}
            try{
                if(ed.type==MenuType.MANAGE){
                    if(slot==10)memberMenu(p,n,ed.remoteView,0);
                    else if(slot==12){
                        if(n.publiclyAccessible==ed.wasPublic){n.publiclyAccessible=!ed.wasPublic;closeRevoked(n);structural();}
                        management(p,n,ed.remoteView);
                    }else if(slot==16){
                        if(n.kind==Network.Kind.CHEST)pageMenu(p,n,ed.remoteView);else recipeEditor(p,n,ed.remoteView);
                    }else if(slot==26)p.closeInventory();
                }else {
                    if(slot==45&&ed.page>0){memberMenu(p,n,ed.remoteView,ed.page-1);return;}
                    if(slot==49){management(p,n,ed.remoteView);return;}
                    if(slot==53&&!InventoryOps.empty(ed.inv.getItem(53))){memberMenu(p,n,ed.remoteView,ed.page+1);return;}
                    UUID id=ed.entries.get(slot);
                    if(id==null||id.equals(n.owner))return;
                    boolean wasMember=ed.listedMembers.contains(id);
                    // A stale grant icon must not turn a concurrent revoke into a
                    // grant (nor the reverse); refresh instead of toggling blind.
                    if(n.members.contains(id)==wasMember&&(wasMember||Bukkit.getPlayer(id)!=null)){
                        if(wasMember)n.members.remove(id);else n.members.add(id);
                        closeRevoked(n);structural();
                    }
                    memberMenu(p,n,ed.remoteView,ed.page);
                }
            }catch(IllegalArgumentException ex){p.closeInventory();p.sendMessage("ChestFlow: "+ex.getMessage());}
        });
    }
    private PartyRole partyRole(Party party,UUID player){
        if(party==null)return PartyRole.NONE;
        if(party.owner.equals(player))return PartyRole.OWNER;
        if(party.members.contains(player))return PartyRole.MEMBER;
        return party.invites.contains(player)?PartyRole.INVITED:PartyRole.NONE;
    }
    private boolean partyPermitted(Player p){return ready&&!quarantined&&p.hasPermission("chestflow.party");}
    private String localName(UUID id){
        Player online=Bukkit.getPlayer(id);if(online!=null)return online.getName();
        String name=Bukkit.getOfflinePlayer(id).getName();return name==null?id.toString():name;
    }
    private String scopeLabel(Party party){return party.scope==Party.Scope.ALL?menuText("all networks","alle Netzwerke"):party.networks.size()+menuText(" selected"," ausgewählt");}
    private int pageStart(Editor h,int page,int size){
        h.page=Math.max(0,Math.min(page,Math.max(0,(size-1)/45)));return h.page*45;
    }
    private void partyNavigation(Editor h,int size,String middle){
        if(h.page>0)h.inv.setItem(45,icon(Material.ARROW,menuText("Previous page","Vorherige Seite")));
        h.inv.setItem(49,icon(Material.BARRIER,middle+" ("+(h.page+1)+")"));
        if((h.page+1)*45<size)h.inv.setItem(53,icon(Material.ARROW,menuText("Next page","Nächste Seite")));
    }
    private void partyHub(Player p){partyHub(p,0);}
    private void partyHub(Player p,int page){
        if(!partyPermitted(p)){denied(p);return;}
        Editor h=new Editor(MenuType.PARTY,p,null,null);
        h.inv=Bukkit.createInventory(h,54,Component.text(menuText("ChestFlow | Parties","ChestFlow | Gruppen")));
        UUID me=p.getUniqueId();
        List<Party> parties=catalog.parties.values().stream().filter(party->partyRole(party,me)!=PartyRole.NONE)
                .sorted(java.util.Comparator.comparing((Party party)->partyRole(party,me)!=PartyRole.INVITED)
                        .thenComparing(party->party.name,String.CASE_INSENSITIVE_ORDER).thenComparing(party->party.id)).toList();
        int slot=0;
        for(int i=pageStart(h,page,parties.size());i<Math.min(parties.size(),(h.page+1)*45);i++){
            Party party=parties.get(i);PartyRole role=partyRole(party,me);h.entries.put(slot,party.id);h.partyRoles.put(party.id,role);
            String label=switch(role){
                case INVITED -> menuText("Accept invitation: ","Einladung annehmen: ");
                case OWNER -> menuText("Manage: ","Verwalten: ");
                default -> menuText("Member: ","Mitglied: ");
            };
            h.inv.setItem(slot++,icon(role==PartyRole.INVITED?Material.PAPER:Material.PLAYER_HEAD,label+localName(party.owner)+": "+party.name+" ["+scopeLabel(party)+"]"));
        }
        partyNavigation(h,parties.size(),menuText("Close","Schließen"));p.openInventory(h.inv);
    }
    private Editor partyEditor(Player p,Party party,MenuType type,int size,String title){
        Editor h=new Editor(type,p,null,null);h.partyId=party.id;h.partyRole=partyRole(party,p.getUniqueId());h.partyScope=party.scope;
        h.inv=Bukkit.createInventory(h,size,Component.text(title+party.name));return h;
    }
    private boolean partyOwner(Player p,Party party){
        return partyPermitted(p)&&party!=null&&catalog.parties.get(party.id)==party&&party.owner.equals(p.getUniqueId());
    }
    private void partyDetail(Player p,Party party){
        PartyRole role=partyRole(party,p.getUniqueId());
        if(!partyPermitted(p)||party==null||catalog.parties.get(party.id)!=party||(role!=PartyRole.OWNER&&role!=PartyRole.MEMBER)){denied(p);return;}
        Editor h=partyEditor(p,party,MenuType.PARTY_DETAIL,27,menuText("Party | ","Gruppe | "));
        if(role==PartyRole.OWNER){
            h.inv.setItem(10,icon(Material.PLAYER_HEAD,menuText("Members and invitations: ","Mitglieder und Einladungen: ")+party.members.size()+" / "+party.invites.size()));
            h.inv.setItem(12,icon(party.scope==Party.Scope.ALL?Material.LIME_DYE:Material.GRAY_DYE,party.scope==Party.Scope.ALL?
                    menuText("All networks - switch to selected","Alle Netzwerke - auf Auswahl wechseln"):
                    menuText("Selected networks - switch to all","Ausgewählte Netzwerke - auf alle wechseln")));
            if(party.scope==Party.Scope.SELECTED)h.inv.setItem(16,icon(Material.CHEST,menuText("Selected networks: ","Ausgewählte Netzwerke: ")+party.networks.size()));
        }else{
            h.inv.setItem(12,icon(Material.PAPER,menuText("Scope: ","Freigabe: ")+scopeLabel(party)));
            h.inv.setItem(22,icon(Material.RED_DYE,menuText("Leave party","Gruppe verlassen")));
        }
        h.inv.setItem(26,icon(Material.BARRIER,menuText("Back","Zurück")));p.openInventory(h.inv);
    }
    private void partyMembers(Player p,Party party,int page){
        if(!partyOwner(p,party)){denied(p);return;}
        Editor h=partyEditor(p,party,MenuType.PARTY_MEMBERS,54,menuText("Party members | ","Gruppenmitglieder | "));
        Set<UUID> candidates=new HashSet<>(party.members);candidates.addAll(party.invites);
        for(Player candidate:Bukkit.getOnlinePlayers())candidates.add(candidate.getUniqueId());
        candidates.remove(party.owner);
        Map<UUID,String> names=new HashMap<>();for(UUID id:candidates)names.put(id,localName(id));
        List<UUID> ids=candidates.stream().sorted(java.util.Comparator.comparing((UUID id)->partyRole(party,id)==PartyRole.NONE)
                .thenComparing(id->names.get(id),String.CASE_INSENSITIVE_ORDER).thenComparing(UUID::toString)).toList();
        int slot=0;
        for(int i=pageStart(h,page,ids.size());i<Math.min(ids.size(),(h.page+1)*45);i++){
            UUID id=ids.get(i);PartyRole role=partyRole(party,id);h.entries.put(slot,id);h.partyRoles.put(id,role);
            String action=switch(role){
                case MEMBER -> menuText("Remove member","Mitglied entfernen");
                case INVITED -> menuText("Cancel invitation","Einladung zurückziehen");
                default -> menuText("Invite player","Spieler einladen");
            };
            h.inv.setItem(slot++,icon(role==PartyRole.MEMBER?Material.LIME_DYE:role==PartyRole.INVITED?Material.PAPER:Material.GRAY_DYE,names.get(id)+" - "+action));
        }
        partyNavigation(h,ids.size(),menuText("Back","Zurück"));p.openInventory(h.inv);
    }
    private void partyNetworks(Player p,Party party,int page){
        if(!partyOwner(p,party)||party.scope!=Party.Scope.SELECTED){denied(p);return;}
        Editor h=partyEditor(p,party,MenuType.PARTY_NETWORKS,54,menuText("Party networks | ","Gruppennetzwerke | "));
        h.selectedNetworks.addAll(party.networks);
        List<Network> groups=catalog.groups.values().stream().filter(n->n.owner.equals(party.owner)&&allowed(p,n.kind,"members"))
                .sorted(java.util.Comparator.comparing((Network n)->!party.networks.contains(n.id)).thenComparing(n->n.kind)
                        .thenComparing(n->n.name,String.CASE_INSENSITIVE_ORDER).thenComparing(n->n.id)).toList();
        int slot=0;
        for(int i=pageStart(h,page,groups.size());i<Math.min(groups.size(),(h.page+1)*45);i++){
            Network n=groups.get(i);boolean selected=h.selectedNetworks.contains(n.id);h.entries.put(slot,n.id);
            String kind=n.kind==Network.Kind.CHEST?menuText("Chest: ","Truhe: "):menuText("Craft: ","Werkbank: ");
            h.inv.setItem(slot++,icon(selected?Material.LIME_DYE:Material.GRAY_DYE,kind+n.name+" - "+(selected?menuText("Revoke","Entziehen"):menuText("Grant","Freigeben"))));
        }
        partyNavigation(h,groups.size(),menuText("Back","Zurück"));p.openInventory(h.inv);
    }
    private boolean partyMenu(MenuType type){
        return type==MenuType.PARTY||type==MenuType.PARTY_DETAIL||type==MenuType.PARTY_MEMBERS||type==MenuType.PARTY_NETWORKS;
    }
    private void closeInvalidPartyEditors(){
        for(Player p:Bukkit.getOnlinePlayers()){
            Inventory top=p.getOpenInventory().getTopInventory();
            if(top==null||!(top.getHolder() instanceof Editor ed)||!partyMenu(ed.type))continue;
            Party party=catalog.parties.get(ed.partyId);
            if(!partyPermitted(p)||(ed.type!=MenuType.PARTY&&partyRole(party,p.getUniqueId())!=ed.partyRole)
                    ||(ed.type==MenuType.PARTY_NETWORKS&&(party==null||party.scope!=Party.Scope.SELECTED)))p.closeInventory();
        }
    }
    private void partyChanged(Party party){
        for(Network n:catalog.groups.values())if(n.owner.equals(party.owner))closeRevoked(n);
        closeInvalidPartyEditors();structural();
    }
    private void partyClick(Player p,Editor ed,int slot,InventoryClickEvent e){
        if(e.getClick()!=ClickType.LEFT)return;
        laterView(p,()->{
            if(p.getOpenInventory().getTopInventory()!=ed.inv)return;
            if(!partyPermitted(p)){p.closeInventory();return;}
            UUID me=p.getUniqueId();
            try{
                if(ed.type==MenuType.PARTY){
                    if(slot==45&&ed.page>0){partyHub(p,ed.page-1);return;}
                    if(slot==49){p.closeInventory();return;}
                    if(slot==53&&!InventoryOps.empty(ed.inv.getItem(53))){partyHub(p,ed.page+1);return;}
                    UUID id=ed.entries.get(slot);if(id==null)return;
                    Party party=catalog.parties.get(id);PartyRole role=partyRole(party,me);
                    if(role!=ed.partyRoles.get(id)){partyHub(p,ed.page);return;}
                    if(role==PartyRole.INVITED){if(!legacyPartyAllowed(p,"accept")){denied(p);return;}party.invites.remove(me);party.members.add(me);partyChanged(party);partyHub(p,ed.page);}
                    else if(role==PartyRole.OWNER||role==PartyRole.MEMBER)partyDetail(p,party);
                    return;
                }
                Party party=catalog.parties.get(ed.partyId);
                PartyRole role=partyRole(party,me);
                if(role!=ed.partyRole||party==null){p.closeInventory();return;}
                if(ed.type==MenuType.PARTY_DETAIL){
                    if(slot==26){partyHub(p);return;}
                    if(role==PartyRole.MEMBER){
                        if(slot==22){party.members.remove(me);partyChanged(party);partyHub(p);}
                        return;
                    }
                    if(!partyOwner(p,party)){p.closeInventory();return;}
                    if(slot==10)partyMembers(p,party,0);
                    else if(slot==12){
                        if(party.scope==ed.partyScope){
                            party.scope=party.scope==Party.Scope.ALL?Party.Scope.SELECTED:Party.Scope.ALL;partyChanged(party);
                        }
                        partyDetail(p,party);
                    }else if(slot==16&&ed.partyScope==Party.Scope.SELECTED){
                        if(party.scope==Party.Scope.SELECTED)partyNetworks(p,party,0);else partyDetail(p,party);
                    }
                    return;
                }
                if(!partyOwner(p,party)){p.closeInventory();return;}
                if(slot==49){partyDetail(p,party);return;}
                int page=slot==45&&ed.page>0?ed.page-1:slot==53&&!InventoryOps.empty(ed.inv.getItem(53))?ed.page+1:-1;
                if(ed.type==MenuType.PARTY_NETWORKS&&party.scope!=Party.Scope.SELECTED){partyDetail(p,party);return;}
                if(page>=0){if(ed.type==MenuType.PARTY_MEMBERS)partyMembers(p,party,page);else partyNetworks(p,party,page);return;}
                UUID id=ed.entries.get(slot);if(id==null)return;
                if(ed.type==MenuType.PARTY_MEMBERS){
                    PartyRole shown=ed.partyRoles.get(id),current=partyRole(party,id);
                    if(shown==current&&current!=PartyRole.OWNER){
                        if(current==PartyRole.MEMBER){party.members.remove(id);party.invites.remove(id);partyChanged(party);}
                        else if(current==PartyRole.INVITED){party.invites.remove(id);partyChanged(party);}
                        else if(Bukkit.getPlayer(id)!=null){if(!legacyPartyAllowed(p,"invite")){denied(p);return;}party.invites.add(id);partyChanged(party);}
                    }
                    partyMembers(p,party,ed.page);
                }else if(ed.type==MenuType.PARTY_NETWORKS){
                    Network n=catalog.groups.get(id);boolean shown=ed.selectedNetworks.contains(id);
                    if(n!=null&&n.owner.equals(party.owner)&&allowed(p,n.kind,"members")&&party.networks.contains(id)==shown){
                        catalog.partyGrant(party,n,!shown);partyChanged(party);
                    }
                    partyNetworks(p,party,ed.page);
                }
            }catch(IllegalArgumentException ex){p.closeInventory();p.sendMessage("ChestFlow: "+ex.getMessage());}
        });
    }
    private void partyCommand(Player p,String[] a){
        if(!p.hasPermission("chestflow.party")){denied(p);return;}
        UUID me=p.getUniqueId();String sub=a.length<2?"menu":a[1].toLowerCase(Locale.ROOT);
        if(!legacyPartyAllowed(p,sub)){denied(p);return;}
        if(sub.equals("menu")){partyHub(p);return;}
        if(sub.equals("list")){for(Party party:catalog.parties.values())if(party.owner.equals(me)||party.members.contains(me)||party.invites.contains(me))p.sendMessage(party.owner+":"+party.name);return;}
        if(a.length<3){p.sendMessage("/chestflow party <create|invite|accept|leave|kick|delete|list|scope|grant|revoke|show> <name> [value]");return;}
        try{
            if(sub.equals("scope")){
                if(a.length<4)throw new IllegalArgumentException("/chestflow party scope <name> <all|selected>");
                Party party=catalog.party(me,CommandWords.join(a,2,a.length-1));
                if(party==null)throw new IllegalArgumentException("Party not found");
                party.scope=Party.Scope.valueOf(a[a.length-1].toUpperCase(Locale.ROOT));
                partyChanged(party);tell(p,"Party scope updated.","Gruppenfreigabe aktualisiert.");return;
            }
            if(sub.equals("grant")||sub.equals("revoke")){
                int arrow=-1;for(int i=2;i<a.length;i++)if(a[i].equals("->")){if(arrow>=0)throw new IllegalArgumentException("Only one arrow allowed");arrow=i;}
                if(arrow<3||arrow+2>=a.length)throw new IllegalArgumentException("/chestflow party grant|revoke <party> -> <chest|craft> <network>");
                Party party=catalog.party(me,CommandWords.join(a,2,arrow));
                Network.Kind kind=Network.Kind.valueOf(a[arrow+1].toUpperCase(Locale.ROOT));
                Network n=resolve(p,kind,CommandWords.join(a,arrow+2,a.length));
                if(party==null||n==null||!n.owner.equals(me)||!allowed(p,n.kind,"members")){denied(p);return;}
                catalog.partyGrant(party,n,sub.equals("grant"));partyChanged(party);tell(p,"Party network access updated.","Netzwerkfreigabe der Gruppe aktualisiert.");return;
            }
            if(sub.equals("show")){
                Party party=catalog.party(me,CommandWords.join(a,2,a.length));
                if(party==null)throw new IllegalArgumentException("Party not found");
                p.sendMessage("Scope: "+party.scope);
                for(UUID id:party.networks){Network n=catalog.groups.get(id);if(n!=null&&n.owner.equals(me))p.sendMessage(n.kind+" "+n.name);}
                return;
            }
            boolean playerArg=sub.equals("invite")||sub.equals("kick");
            if(playerArg&&a.length<4)throw new IllegalArgumentException("Party or player missing");
            String name=CommandWords.join(a,2,playerArg?a.length-1:a.length);Party party=catalog.party(me,name);
            if(sub.equals("create")){
                if(party!=null)throw new IllegalArgumentException("Party already exists");
                Party n=new Party(UUID.randomUUID(),me,name);catalog.parties.put(n.id,n);
            }else if(sub.equals("accept")||sub.equals("leave")){
                int colon=name.indexOf(':');if(colon<1)throw new IllegalArgumentException("Use owner:party (UUID or player name)");
                UUID owner=playerId(name.substring(0,colon));party=owner==null?null:catalog.party(owner,name.substring(colon+1));
                if(party==null)throw new IllegalArgumentException("Party not found");
                if(sub.equals("accept")){if(!party.invites.remove(me))throw new IllegalArgumentException("No valid invitation");party.members.add(me);}
                else if(!party.members.remove(me))throw new IllegalArgumentException("Not a party member");
            }else if(sub.equals("invite")||sub.equals("kick")){
                if(party==null)throw new IllegalArgumentException("Party or player missing");
                UUID person=playerId(a[a.length-1]);if(person==null||person.equals(me))throw new IllegalArgumentException("Invalid player");
                if(sub.equals("invite")){if(!party.members.contains(person))party.invites.add(person);}
                else{party.members.remove(person);party.invites.remove(person);}
            }else if(sub.equals("delete")){
                if(party==null)throw new IllegalArgumentException("Party not found");
                catalog.parties.remove(party.id);
            }else return;
            for(Network n:catalog.groups.values())closeRevoked(n);closeInvalidPartyEditors();structural();tell(p,"Party updated.","Gruppe aktualisiert.");
        }catch(IllegalArgumentException ex){p.sendMessage(ex.getMessage());}
    }
    private ItemStack icon(Material type,String name){ItemStack item=new ItemStack(type);ItemMeta meta=item.getItemMeta();meta.displayName(Component.text(name));item.setItemMeta(meta);return item;}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void inventoryOpen(InventoryOpenEvent e){
        observePersistenceFault();
        if(!(e.getPlayer() instanceof Player p))return;
        Inventory top=e.getInventory();
        if(quarantined&&(linked(top)||top.getHolder() instanceof Editor)){e.setCancelled(true);return;}
        if(top.getHolder() instanceof Network.Holder h){
            Network n=catalog.groups.get(h.id);if(n==null||!n.containsPage(top)||!access(p,n))e.setCancelled(true);return;
        }
        if(rawLinkedNode(top)!=null)e.setCancelled(true);
    }
    private void laterView(Player p,Runnable action){
        long generation=settingsGeneration;
        Bukkit.getScheduler().runTask(this,()->{
            observePersistenceFault();
            if(ready&&!quarantined&&generation==settingsGeneration&&p.isOnline())action.run();
        });
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void inventoryClick(InventoryClickEvent e){
        observePersistenceFault();
        Inventory top=e.getView().getTopInventory();
        if(!(e.getWhoClicked() instanceof Player p))return;
        if(quarantined&&(linked(top)||top.getHolder() instanceof Editor)){e.setCancelled(true);return;}
        if(!ready)return;
        if(top.getHolder() instanceof Network.Holder h){
            Network n=catalog.groups.get(h.id);
            if(n==null||!n.containsPage(top)||!viewAccess(p,n,top)){e.setCancelled(true);closeIfCurrent(p,top);}
            else changed();return;
        }
        if(!(top.getHolder() instanceof Editor ed))return;
        if(!ed.player.equals(p.getUniqueId())||p.getOpenInventory().getTopInventory()!=ed.inv){e.setCancelled(true);return;}
        if(ed.remoteView&&!allowed(p,ed.kind,"remote")){e.setCancelled(true);closeIfCurrent(p,top);return;}
        // Ghost recipe/filter samples come from the player's real cursor.
        // Permit ONLY ordinary safe clicks wholly inside their own inventory,
        // never cross-inventory shift, collect, hotbar swap, drop or drag.
        int slot=e.getRawSlot();
        if(slot>=top.getSize()&&(ed.type==MenuType.RECIPE||ed.type==MenuType.FILTER)){
            if(ed.type==MenuType.RECIPE?editableRecipe(p,ed)==null:filterEditorTile(p,ed)==null){e.setCancelled(true);closeIfCurrent(p,top);return;}
            if(safeEditorPlayerClick(e,top))return;
        }
        e.setCancelled(true);
        if(slot<0||slot>=top.getSize())return;
        if(ed.type==MenuType.HUB){hubClick(p,ed,slot,e);
        }else if(ed.type==MenuType.PAGES){
            if(e.getClick()==ClickType.LEFT)laterView(p,()->{
                if(p.getOpenInventory().getTopInventory()!=ed.inv)return;
                Network n=catalog.groups.get(ed.network);
                if(!mayOpen(p,n,ed.remoteView)){p.closeInventory();return;}
                if(slot<n.pageCount())openPage(p,n,slot,ed.remoteView);
            });
        }else if(partyMenu(ed.type)){partyClick(p,ed,slot,e);
        }else if(ed.type==MenuType.MANAGE||ed.type==MenuType.MEMBERS){manageClick(p,ed,slot,e);
        }else if(ed.type==MenuType.FILTER){editFilterClick(p,ed,slot,e);
        }else if(ed.type==MenuType.RECIPE){
            Network n=editableRecipe(p,ed);if(n==null){tell(p,"Recipe changed or access revoked; reopen the editor.","Rezept geändert oder Zugriff entzogen; öffne den Editor erneut.");closeIfCurrent(p,top);return;}
            if(e.getClick()!=ClickType.LEFT)return;
            if(slot<9){ItemStack held=e.getCursor();top.setItem(slot,InventoryOps.empty(held)?null:InventoryOps.withAmount(held,1));}
            else if(slot==22){
                ItemStack[] matrix=Arrays.copyOf(InventoryOps.copy(top.getContents()),9);
                Recipe r=Bukkit.getCraftingRecipe(InventoryOps.copy(matrix),p.getWorld());
                if(!(r instanceof ShapedRecipe||r instanceof ShapelessRecipe)){tell(p,"Set a valid shaped or shapeless recipe.","Gib ein gültiges Rezept an.");return;}
                if(!craftResultAllowed(r.getResult())){tell(p,"This result is disabled for AutoCraft.","Dieses Ergebnis ist für AutoCraft gesperrt.");return;}
                if(n.recipeVariants!=null){try{n.recipeVariants=RecipeVariants.bind(matrix,p.getWorld());}catch(IllegalArgumentException ex){p.sendMessage(ex.getMessage());return;}}
                n.recipe=matrix;structural();closeIfCurrent(p,top);
            }else if(slot==26)closeIfCurrent(p,top);
        }
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void inventoryDrag(InventoryDragEvent e){
        observePersistenceFault();
        if(quarantined&&(linked(e.getView().getTopInventory())||e.getView().getTopInventory().getHolder() instanceof Editor)){e.setCancelled(true);return;}
        if(!ready)return;
        InventoryHolder h=e.getView().getTopInventory().getHolder();
        if(h instanceof Editor)e.setCancelled(true);
        if(h instanceof Network.Holder nh){Network n=catalog.groups.get(nh.id);if(!(e.getWhoClicked() instanceof Player p)||n==null||!n.containsPage(e.getView().getTopInventory())||!viewAccess(p,n,e.getView().getTopInventory())){e.setCancelled(true);if(e.getWhoClicked() instanceof Player deniedPlayer)closeIfCurrent(deniedPlayer,e.getView().getTopInventory());}else changed();}
    }
    @EventHandler public void quit(PlayerQuitEvent e){remoteViews.remove(e.getPlayer().getUniqueId());pending.remove(e.getPlayer().getUniqueId());pendingPorts.remove(e.getPlayer().getUniqueId());pendingGolems.remove(e.getPlayer().getUniqueId());pendingCarts.remove(e.getPlayer().getUniqueId());pendingDepots.remove(e.getPlayer().getUniqueId());pendingFilters.remove(e.getPlayer().getUniqueId());pendingFurnaces.remove(e.getPlayer().getUniqueId());}
    @EventHandler public void close(InventoryCloseEvent e){RemoteView tracked=remoteViews.get(e.getPlayer().getUniqueId());if(tracked!=null&&tracked.inventory()==e.getInventory())remoteViews.remove(e.getPlayer().getUniqueId(),tracked);if(e.getInventory().getHolder() instanceof Network.Holder)changed();}

    private NamespacedKey portKey(Network n){return new NamespacedKey(this,"port-"+n.id);}
    private boolean authorizedPort(Block b,Network network){
        if(b==null)return false;
        Network linked=catalog.blocks.get(Network.Node.of(b));
        if(linked!=null)return linked.owner.equals(network.owner)&&linked.kind==Network.Kind.CHEST&&enabled(linked.kind);
        if(!getConfig().getBoolean("require-authorized-automation",true))return true;
        return b.getState() instanceof TileState tile&&tile.getPersistentDataContainer().has(portKey(network),PersistentDataType.BYTE);
    }
    private void togglePort(Player p,Network n,Block b){
        if(!n.own(p)||!allowed(p,n.kind,"members")||!worldAllowed(b.getWorld())||!(b.getState() instanceof Container)||!(b.getState() instanceof TileState tile)||!worldGuardProtection.canModify(p,b)){denied(p);return;}
        boolean nearby=false;
        for(BlockFace f:new BlockFace[]{BlockFace.UP,BlockFace.DOWN,BlockFace.NORTH,BlockFace.SOUTH,BlockFace.WEST,BlockFace.EAST}){
            Block candidate=loadedRelative(b,f);if(candidate!=null&&catalog.blocks.get(Network.Node.of(candidate))==n){nearby=true;break;}
        }
        if(!nearby){tell(p,"Port must touch a node of your network.","Der Port muss direkt an deinem Netzwerk liegen.");return;}
        var pdc=tile.getPersistentDataContainer();
        if(pdc.has(portKey(n),PersistentDataType.BYTE)){
            pdc.remove(portKey(n));tile.update();tell(p,"Automation port revoked.","Automatisierungs-Port entfernt.");
        }else {
            if(b.getType()==Material.HOPPER)try{Filters.Binding binding=Filters.binding(tile);if(binding!=null&&!binding.owner().equals(n.owner)){denied(p);return;}}catch(RuntimeException malformed){denied(p);return;}
            pdc.set(portKey(n),PersistentDataType.BYTE,(byte)1);tile.update();tell(p,"Automation port authorized.","Automatisierungs-Port freigegeben.");}
    }
    private NamespacedKey golemKey(Network n){return new NamespacedKey(this,"golem-"+n.id);}
    private NamespacedKey golemSourceKey(){return new NamespacedKey(this,"golem-source");}
    private void preserveGolemHand(CopperGolem golem){
        if(!ready||quarantined||InventoryOps.empty(golem.getEquipment().getItemInMainHand())
                ||!golem.getPersistentDataContainer().has(golemSourceKey(),PersistentDataType.STRING))return;
        try{GolemTransfers.preserveCarriedItem(golem.getEquipment());}
        catch(RuntimeException failure){getLogger().log(Level.WARNING,"Unable to preserve carried Copper Golem item",failure);}
    }
    @EventHandler(priority=EventPriority.MONITOR)
    public void entitiesLoaded(org.bukkit.event.world.EntitiesLoadEvent e){
        observePersistenceFault();
        for(Entity entity:e.getEntities()){
            if(entity instanceof CopperGolem golem)preserveGolemHand(golem);
            else if(entity instanceof ItemDisplay display)cleanLoadedDisplay(display);
        }
    }
    private boolean golemAuthorized(Block block,Network n){
        if(!ready||quarantined||!enabled(Network.Kind.CHEST)||!getConfig().getBoolean("features.copper-golems",true)
                ||n.kind!=Network.Kind.CHEST||catalog.blocks.get(Network.Node.of(block))!=n||!worldAllowed(block.getWorld()))return false;
        if(!(GolemTransfers.copperChest(block.getType())||GolemTransfers.receives(block.getType())))return false;
        return block.getState() instanceof Chest chest && !chest.isLocked() && chest.getLootTable()==null && !chest.isBlocked()
                && block.getBlockData() instanceof org.bukkit.block.data.type.Chest data && data.getType()==org.bukkit.block.data.type.Chest.Type.SINGLE
                && chest.getBlockInventory().isEmpty()
                && chest.getPersistentDataContainer().has(golemKey(n),PersistentDataType.BYTE);
    }
    private void toggleGolem(Player p,Network n,Block block){
        if(!n.own(p)||!allowed(p,n.kind,"members")||n.kind!=Network.Kind.CHEST||catalog.blocks.get(Network.Node.of(block))!=n
                ||DoubleChests.partnerNode(block)!=null||!worldAllowed(block.getWorld())||!(block.getState() instanceof Chest chest)
                ||!(GolemTransfers.copperChest(block.getType())||GolemTransfers.receives(block.getType()))||!worldGuardProtection.canModify(p,block)){denied(p);return;}
        var pdc=chest.getPersistentDataContainer();NamespacedKey key=golemKey(n);
        boolean removing=pdc.has(key,PersistentDataType.BYTE);
        if(removing)pdc.remove(key);else pdc.set(key,PersistentDataType.BYTE,(byte)1);
        if(!chest.update()){tell(p,"Chest changed; retry.","Truhe wurde verändert; versuche es erneut.");return;}
        tell(p,removing?"Copper golem access revoked.":"Copper golem access granted at this node (all nearby golems).",
                removing?"Kupfergolem-Zugriff entfernt.":"Kupfergolem-Zugriff an diesem Knoten freigegeben (alle nahen Golems).");
    }
    @EventHandler(priority=EventPriority.HIGHEST)
    public void validateGolem(io.papermc.paper.event.entity.ItemTransportingEntityValidateTargetEvent e){
        observePersistenceFault();
        Block b=e.getBlock();Network n=catalog.blocks.get(Network.Node.of(b));
        if(!(e.getEntity() instanceof CopperGolem golem)){if(n!=null)e.setAllowed(false);return;}
        preserveGolemHand(golem);
        ItemStack held=golem.getEquipment().getItemInMainHand();
        var pdc=golem.getPersistentDataContainer();
        if(InventoryOps.empty(held)&&pdc.has(golemSourceKey(),PersistentDataType.STRING))pdc.remove(golemSourceKey());
        if(n==null)return;
        if(!golemAuthorized(b,n)){e.setAllowed(false);return;}
        // Never override a protection plugin's denial. Validation is not a transfer.
        if(!e.isAllowed())return;
        boolean fromCopper=GolemTransfers.copperChest(b.getType());
        if(fromCopper?(!InventoryOps.empty(held)||n.empty()):(!GolemTransfers.receives(b.getType())||n.id.toString().equals(pdc.get(golemSourceKey(),PersistentDataType.STRING))||!GolemTransfers.canDeposit(n,held)))e.setAllowed(false);
    }
    @EventHandler(priority=EventPriority.HIGHEST)
    public void sortGolem(io.papermc.paper.event.entity.ItemTransportingEntitySortEvent e){
        // Vanilla must never place a golem's items into a linked physical inventory.
        // The authorized transfer happens only after the actual chest-open event.
        if(linked(e.getContainerInventory()))e.setResult(Event.Result.DENY);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void golemOpen(org.bukkit.event.world.GenericGameEvent e){
        observePersistenceFault();
        if(!ready||e.getEvent()!=GameEvent.CONTAINER_OPEN||!(e.getEntity() instanceof CopperGolem golem))return;
        Network.Node node=Network.Node.of(e.getLocation());Network n=catalog.blocks.get(node);
        Block b=node==null?null:node.loadedBlock();
        if(n==null||b==null||!golemAuthorized(b,n)||!golemTransfers.add(golem.getUniqueId()))return;
        UUID entityId=golem.getUniqueId();long generation=settingsGeneration;
        Bukkit.getScheduler().runTask(this,()->{
            if(generation!=settingsGeneration)return;
            golemTransfers.remove(entityId);observePersistenceFault();if(!ready||generation!=settingsGeneration)return;
            try{
                Entity entity=Bukkit.getEntity(entityId);Block target=node.loadedBlock();
                if(!(entity instanceof CopperGolem current)||!current.isValid()||current.isDead()||target==null
                        ||!current.getWorld().equals(target.getWorld())||current.getLocation().distanceSquared(target.getLocation().add(.5,.5,.5))>9
                        ||!golemAuthorized(target,n))return;
                boolean pickup=GolemTransfers.copperChest(target.getType());
                CopperGolem.State state=current.getGolemState();
                if(pickup?(state!=CopperGolem.State.GETTING_ITEM&&state!=CopperGolem.State.GETTING_NO_ITEM)
                        :(state!=CopperGolem.State.DROPPING_ITEM&&state!=CopperGolem.State.DROPPING_NO_ITEM))return;
                var pdc=current.getPersistentDataContainer();
                if(!pickup&&n.id.toString().equals(pdc.get(golemSourceKey(),PersistentDataType.STRING)))return;
                if(GolemTransfers.transfer(n,current.getEquipment(),pickup)){
                    if(pickup)pdc.set(golemSourceKey(),PersistentDataType.STRING,n.id.toString());else pdc.remove(golemSourceKey());
                    changed();
                }
            }catch(RuntimeException error){getLogger().log(Level.WARNING,"Copper golem transfer aborted",error);}
        });
    }

    private NamespacedKey cartKey(Network n){return new NamespacedKey(this,"cart-"+n.id);}
    private void configureCart(Player p,Network n,Block block,CartTransfers.Mode mode){
        if(!n.own(p)||!allowed(p,n.kind,"members")||n.kind!=Network.Kind.CHEST||catalog.blocks.get(Network.Node.of(block))!=n
                ||!worldAllowed(block.getWorld())||!(block.getState() instanceof TileState tile)||!(tile instanceof Container)||!worldGuardProtection.canModify(p,block)){denied(p);return;}
        if(mode!=CartTransfers.Mode.OFF){
            if(DoubleChests.partnerNode(block)!=null){tell(p,"Cart stations require a single linked node.","Lorenstationen benötigen einen verknüpften Einzelknoten.");return;}
            boolean rail=false;
            for(BlockFace face:horizontal()){Block adjacent=loadedRelative(block,face);if(adjacent!=null&&adjacent.getBlockData() instanceof org.bukkit.block.data.Rail){rail=true;break;}}
            if(!rail){tell(p,"Place a rail directly next to this node, at the same height.","Lege eine Schiene direkt neben diesen Knoten auf gleicher Höhe.");return;}
        }
        var pdc=tile.getPersistentDataContainer();
        if(mode==CartTransfers.Mode.OFF)pdc.remove(cartKey(n));
        else pdc.set(cartKey(n),PersistentDataType.STRING,mode.name());
        if(!tile.update()){tell(p,"Container changed; retry.","Behälter wurde verändert; versuche es erneut.");return;}
        tell(p,"Minecart station: "+mode+" (all carts on the adjacent rail).","Lorenstation: "+mode+" (alle Loren auf der angrenzenden Schiene).");
    }
    private Inventory cartInventory(Minecart cart){
        if(!cart.isValid()||cart.isDead()||!cart.getPassengers().isEmpty())return null;
        if(cart instanceof HopperMinecart hopper)return hopper.isEnabled()&&hopper.getLootTable()==null?hopper.getInventory():null;
        if(cart instanceof StorageMinecart storage)return storage.getLootTable()==null?storage.getInventory():null;
        return null;
    }
    private CartStation stationFor(Minecart cart){
        if(!ready||quarantined||!enabled(Network.Kind.CHEST)||!getConfig().getBoolean("features.minecart-stations",true)||!worldAllowed(cart.getWorld()))return null;
        if(cartInventory(cart)==null||cart.getVelocity().lengthSquared()>.0004)return null;
        Location location=cart.getLocation();Network.Node position=Network.Node.of(location);Block rail=position==null?null:position.loadedBlock();
        if(rail==null||!(rail.getBlockData() instanceof org.bukkit.block.data.Rail railData))return null;
        if(railData.getShape().name().startsWith("ASCENDING"))return null;
        if(Math.abs(location.getX()-(rail.getX()+.5))>.45||Math.abs(location.getZ()-(rail.getZ()+.5))>.45)return null;
        CartStation chosen=null;
        for(BlockFace face:horizontal()){
            Block b=loadedRelative(rail,face);if(b==null)continue;Network.Node node=Network.Node.of(b);Network n=catalog.blocks.get(node);
            if(n==null||n.kind!=Network.Kind.CHEST||!typeMatches(b,n.kind)||!(b.getState() instanceof TileState tile)||!(tile instanceof Container container))continue;
            CartTransfers.Mode mode=CartTransfers.Mode.parse(tile.getPersistentDataContainer().get(cartKey(n),PersistentDataType.STRING));
            if(mode==CartTransfers.Mode.OFF)continue;
            // Do not select among conflicting stations, even if one is temporarily full.
            if(chosen!=null)return null;
            if(!validLink(b,n.kind)||container.isLocked()||!container.getInventory().isEmpty()
                    ||container instanceof org.bukkit.loot.Lootable lootable&&lootable.getLootTable()!=null)return null;
            chosen=new CartStation(node,n,mode);
        }
        return chosen;
    }
    @EventHandler(priority=EventPriority.MONITOR)
    public void cartUpdate(org.bukkit.event.vehicle.VehicleUpdateEvent e){
        observePersistenceFault();
        if(e.getVehicle() instanceof RideableMinecart rideable){
            try{collectDepot(rideable);}catch(RuntimeException error){getLogger().log(Level.WARNING,"Minecart depot collection aborted",error);}
            return;
        }
        if(!(e.getVehicle() instanceof Minecart cart)||!(cart instanceof HopperMinecart||cart instanceof StorageMinecart)||!ready||quarantined)return;
        long interval=Math.max(1,Math.min(1200,getConfig().getLong("minecart-interval-ticks",8)));
        if(Math.floorMod(cart.getTicksLived(),interval)!=0||!stationInFlight.add(cart.getUniqueId()))return;
        try{
            CartStation station=stationFor(cart);if(station==null)return;
            Inventory cartInv=cartInventory(cart);if(cartInv==null)return;
            boolean loading=station.mode()==CartTransfers.Mode.LOAD;
            InventoryOps.Choice choice=InventoryOps.choose(loading?station.network().pages():List.of(cartInv),loading?List.of(cartInv):station.network().pages(),x->true,null);
            if(choice==null)return;Inventory source=choice.source(),destination=choice.destination();ItemStack item=choice.item();
            // Give plugins the normal transfer veto. This station has not pre-removed an item,
            // so refuse mutated event payloads rather than interpreting them as a replacement.
            InventoryMoveItemEvent transferEvent=new InventoryMoveItemEvent(source,item.clone(),destination,!loading);
            stationEvents.add(transferEvent);
            try{Bukkit.getPluginManager().callEvent(transferEvent);}finally{stationEvents.remove(transferEvent);}
            if(transferEvent.isCancelled()||!item.equals(transferEvent.getItem())||!station.equals(stationFor(cart)))return;
            Inventory fresh=cartInventory(cart);if(fresh==null||!fresh.equals(cartInv)||!station.network().containsPage(loading?source:destination))return;
            if(InventoryOps.transfer(source,destination,1,x->true,item)>0)changed();
        }catch(RuntimeException error){getLogger().log(Level.WARNING,"Minecart station transfer aborted",error);}
        finally{stationInFlight.remove(cart.getUniqueId());}
    }

    private NamespacedKey depotKey(Network n){return new NamespacedKey(this,"depot-"+n.id);}
    private boolean depotsEnabled(){return ready&&!quarantined&&enabled(Network.Kind.CHEST)&&getConfig().getBoolean("features.minecart-depots",true);}
    private boolean depotRail(Block rail){
        if(rail==null||!(rail.getBlockData() instanceof org.bukkit.block.data.Rail data)||!DepotTransfers.straight(data))return false;
        // Never operate on a CraftBook dispenser rail. Its physical-inventory manipulation
        // is not a native inventory-transfer event and cannot safely be redirected here.
        for(int depth=2;depth<=3;depth++){
            int y=rail.getY()-depth;
            if(y<rail.getWorld().getMinHeight())continue;
            Block underneath=rail.getWorld().getBlockAt(rail.getX(),y,rail.getZ());
            if(underneath.getState() instanceof Sign sign)
                for(org.bukkit.block.sign.Side side:org.bukkit.block.sign.Side.values())
                    if("[Dispenser]".equalsIgnoreCase(org.bukkit.ChatColor.stripColor(sign.getSide(side).getLine(1)).strip()))return false;
        }
        return true;
    }
    private Block uniqueDepotRail(Block node){
        Block rail=null;
        for(BlockFace face:horizontal()){
            Block adjacent=loadedRelative(node,face);if(adjacent==null)return null;
            if(adjacent.getBlockData() instanceof org.bukkit.block.data.Rail){
                if(rail!=null||!depotRail(adjacent))return null;
                rail=adjacent;
            }
        }
        return rail;
    }
    private record DepotStation(Network.Node node,Network network,DepotTransfers.Binding binding){}
    private DepotStation depotStation(Block rail){
        if(!depotsEnabled()||rail==null||!(rail.getBlockData() instanceof org.bukkit.block.data.Rail data)||!DepotTransfers.straight(data)||!worldAllowed(rail.getWorld()))return null;
        DepotStation chosen=null;
        for(BlockFace face:horizontal()){
            Block b=loadedRelative(rail,face);if(b==null)return null;
            Network.Node node=Network.Node.of(b);Network n=catalog.blocks.get(node);
            if(n==null||n.kind!=Network.Kind.CHEST||catalog.groups.get(n.id)!=n||!(b.getState() instanceof TileState tile))continue;
            var pdc=tile.getPersistentDataContainer();
            // The older payload-station binding and the whole-cart depot must not share a rail.
            if(CartTransfers.Mode.parse(pdc.get(cartKey(n),PersistentDataType.STRING))!=CartTransfers.Mode.OFF)return null;
            if(!pdc.has(depotKey(n)))continue;
            DepotTransfers.Binding binding=DepotTransfers.Binding.decode(pdc.get(depotKey(n),PersistentDataType.STRING));
            if(binding==null)return null;
            if(!binding.rail().equals(Network.Node.of(rail)))continue;
            if(chosen!=null||!validLink(b,n.kind)||!rail.equals(uniqueDepotRail(b)))return null;
            chosen=new DepotStation(node,n,binding);
        }
        return chosen;
    }
    private void configureDepot(Player p,Network n,Block block,DepotTransfers.Mode mode){
        if(!n.owner.equals(p.getUniqueId())||!allowed(p,n.kind,"members")||n.kind!=Network.Kind.CHEST||catalog.blocks.get(Network.Node.of(block))!=n
                ||!worldAllowed(block.getWorld())||!(block.getState() instanceof TileState tile)||!(tile instanceof Container)||!worldGuardProtection.canModify(p,block)){denied(p);return;}
        var pdc=tile.getPersistentDataContainer();
        if(mode==DepotTransfers.Mode.OFF)pdc.remove(depotKey(n));
        else{
            if(!depotsEnabled()||!validLink(block,n.kind)){denied(p);return;}
            Block rail=uniqueDepotRail(block);
            if(rail==null||!worldGuardProtection.canModify(p,rail)){tell(p,"Use one unambiguous loaded straight rail you may build on.","Nutze genau eine eindeutige geladene gerade Schiene mit Baurecht.");return;}
            for(BlockFace face:horizontal()){
                Block other=loadedRelative(rail,face);if(other==null){denied(p);return;}
                Network existing=catalog.blocks.get(Network.Node.of(other));
                if(existing!=null&&other.getState() instanceof TileState otherTile){
                    var data=otherTile.getPersistentDataContainer();
                    if(CartTransfers.Mode.parse(data.get(cartKey(existing),PersistentDataType.STRING))!=CartTransfers.Mode.OFF
                        ||!other.equals(block)&&data.has(depotKey(existing))){tell(p,"Rail already has a station binding.","Die Schiene hat bereits eine Stationsfreigabe.");return;}
                }
            }
            pdc.set(depotKey(n),PersistentDataType.STRING,new DepotTransfers.Binding(mode,Network.Node.of(rail)).encode());
        }
        if(!tile.update()){tell(p,"Container changed; retry.","Behälter wurde verändert; versuche es erneut.");return;}
        depotEdges.remove(Network.Node.of(block));
        tell(p,"Minecart depot: "+mode+" (ordinary empty minecarts only).","Loren-Depot: "+mode+" (nur gewöhnliche leere Loren).");
    }
    private Block cartRail(RideableMinecart cart){
        Location loc=cart.getLocation();Network.Node position=Network.Node.of(loc);Block rail=position==null?null:position.loadedBlock();
        return rail!=null&&Math.abs(loc.getX()-(rail.getX()+.5))<=.49&&Math.abs(loc.getZ()-(rail.getZ()+.5))<=.49?rail:null;
    }
    private boolean railOccupied(Block rail,UUID except){
        return rail.getWorld().getNearbyEntities(rail.getLocation().add(.5,.4,.5),.65,.8,.65).stream()
            .anyMatch(e->e instanceof Minecart&&e.isValid()&&!e.getUniqueId().equals(except));
    }
    private void collectDepot(RideableMinecart cart){
        if(!depotsEnabled()||!DepotTransfers.plain(cart))return;
        Block rail=cartRail(cart);DepotStation station=depotStation(rail);
        if(station==null||station.binding().mode()!=DepotTransfers.Mode.COLLECT||!depotInFlight.add(station.node()))return;
        try{
            DepotTransfers.Slot plan=DepotTransfers.plan(station.network().pages(),true);
            if(plan==null)return;
            Block node=station.node().loadedBlock();if(node==null)return;
            MinecartDepotEvent event=new MinecartDepotEvent(station.network().id,node,rail,cart);
            Bukkit.getPluginManager().callEvent(event);observePersistenceFault();
            if(event.isCancelled()||!DepotTransfers.plain(cart)||!rail.equals(cartRail(cart))||!station.equals(depotStation(rail))
                    ||!station.network().containsPage(plan.inventory())||!plan.unchanged())return;
            // Put one plain item into the reserved virtual slot, then remove the entity.
            // If synchronous removal fails, roll back only this slot.
            try{plan.apply();}catch(RuntimeException error){recoverDepotSlot(plan);throw error;}
            try{cart.remove();}catch(RuntimeException error){if(cart.isValid()&&!cart.isDead())rollbackDepot(plan);else changed();throw error;}
            if(cart.isValid()&&!cart.isDead()){rollbackDepot(plan);return;}
            changed();
        }finally{depotInFlight.remove(station.node());}
    }
    private void rollbackDepot(DepotTransfers.Slot plan){
        if(!plan.applied())persistenceQuarantine(new IllegalStateException("Minecart conversion slot changed during rollback"));
        else try{plan.undo();}catch(RuntimeException error){persistenceQuarantine(error);}
    }
    private void recoverDepotSlot(DepotTransfers.Slot plan){
        if(plan.applied())rollbackDepot(plan);
        else if(!plan.unchanged())persistenceQuarantine(new IllegalStateException("Minecart conversion slot changed during write"));
    }
    private void dispenseDepot(Block node,Network n){
        Network.Node position=Network.Node.of(node);
        if(!depotsEnabled()||!(node.getState() instanceof TileState tile)){
            depotEdges.remove(position);return;
        }
        DepotTransfers.Binding binding=DepotTransfers.Binding.decode(tile.getPersistentDataContainer().get(depotKey(n),PersistentDataType.STRING));
        Block rail=binding==null?null:binding.rail().loadedBlock();
        DepotStation station=depotStation(rail);
        if(station==null||station.network()!=n||!station.node().equals(position)||binding.mode()!=DepotTransfers.Mode.DISPENSE){
            depotEdges.remove(position);return;
        }
        boolean high=powered(rail);
        DepotTransfers.Edge previous=depotEdges.put(position,new DepotTransfers.Edge(binding,high));
        // New/reloaded stations must observe low before a high pulse. Failed pulses are
        // not retried until the next edge, avoiding delayed unexpected entity spawns.
        if(previous==null||!previous.rising(binding,high)||!depotInFlight.add(position))return;
        try{
            if(railOccupied(rail,null))return;
            DepotTransfers.Slot plan=DepotTransfers.plan(n.pages(),false);if(plan==null)return;
            MinecartDepotEvent event=new MinecartDepotEvent(n.id,node,rail,null);Bukkit.getPluginManager().callEvent(event);observePersistenceFault();
            if(event.isCancelled()||!station.equals(depotStation(rail))||!powered(rail)||railOccupied(rail,null)
                    ||!n.containsPage(plan.inventory())||!plan.unchanged())return;
            RideableMinecart cart=rail.getWorld().spawn(rail.getLocation().add(.5,.1,.5),RideableMinecart.class);observePersistenceFault();
            // Spawn callbacks can veto or change the entity, binding, rail or reserved item.
            if(!DepotTransfers.plain(cart)||!rail.equals(cartRail(cart))||!station.equals(depotStation(rail))
                    ||!powered(rail)||railOccupied(rail,cart.getUniqueId())||!n.containsPage(plan.inventory())||!plan.unchanged()){
                if(cart.isValid())cart.remove();return;
            }
            try{plan.apply();}catch(RuntimeException error){try{cart.remove();}finally{recoverDepotSlot(plan);}throw error;}
            changed();
        }finally{depotInFlight.remove(position);}
    }

    private NamespacedKey furnaceKey(FurnaceTransfers.Role role){return new NamespacedKey(this,"furnace-"+role.name().toLowerCase(Locale.ROOT));}
    private Map<FurnaceTransfers.Role,FurnaceTransfers.Binding> furnaceBindings(TileState tile){
        Map<FurnaceTransfers.Role,FurnaceTransfers.Binding> bindings=new EnumMap<>(FurnaceTransfers.Role.class);
        var pdc=tile.getPersistentDataContainer();
        for(FurnaceTransfers.Role role:FurnaceTransfers.Role.values())if(pdc.has(furnaceKey(role))){
            bindings.put(role,FurnaceTransfers.Binding.decode(Objects.requireNonNull(pdc.get(furnaceKey(role),PersistentDataType.STRING))));
        }
        return bindings;
    }
    private Block furnaceNode(Block furnace,Network n,FurnaceTransfers.Role role){
        for(BlockFace face:role.faces){
            Block candidate=loadedRelative(furnace,face);
            if(candidate!=null&&catalog.blocks.get(Network.Node.of(candidate))==n&&worldAllowed(candidate.getWorld())&&validLink(candidate,n.kind))return candidate;
        }
        return null;
    }
    private void configureFurnace(Player p,Network n,Block block,FurnaceTransfers.Role role,boolean clear){
        if(!allowed(p,Network.Kind.CHEST,"members")||!worldAllowed(block.getWorld())||!FurnaceTransfers.supported(block.getType())||!(block.getState() instanceof Furnace furnace)||furnace.isLocked()||!worldGuardProtection.canModify(p,block)){denied(p);return;}
        if(!clear&&(n==null||!n.owner.equals(p.getUniqueId())||n.kind!=Network.Kind.CHEST||catalog.groups.get(n.id)!=n)){denied(p);return;}
        Map<FurnaceTransfers.Role,FurnaceTransfers.Binding> bindings;
        try{bindings=furnaceBindings(furnace);}catch(RuntimeException invalid){
            if(!clear||!p.hasPermission("chestflow.admin.bypass")){denied(p);return;}
            bindings=new EnumMap<>(FurnaceTransfers.Role.class);
        }
        UUID owner=p.getUniqueId();
        if(bindings.values().stream().anyMatch(binding->!binding.owner().equals(owner))&&!(clear&&p.hasPermission("chestflow.admin.bypass"))){denied(p);return;}
        if(clear)bindings.clear();
        else if(role==null)bindings.entrySet().removeIf(entry->entry.getValue().network().equals(n.id));
        else {
            if(!getConfig().getBoolean("features.furnace-links",true)||!enabled(n.kind)||furnaceNode(block,n,role)==null){tell(p,"Place your linked chest in the required adjacent position.","Platziere deine verknüpfte Truhe an der erforderlichen Nachbarposition.");return;}
            bindings.put(role,new FurnaceTransfers.Binding(n.owner,n.id));
            if(!FurnaceTransfers.compatible(bindings,owner)){tell(p,"Output must use a separate network from input/fuel.","Die Ausgabe benötigt ein separates Netzwerk von Zutaten/Brennstoff.");return;}
        }
        for(FurnaceTransfers.Role each:FurnaceTransfers.Role.values()){
            FurnaceTransfers.Binding binding=bindings.get(each);
            if(binding==null)furnace.getPersistentDataContainer().remove(furnaceKey(each));
            else furnace.getPersistentDataContainer().set(furnaceKey(each),PersistentDataType.STRING,binding.encode());
        }
        if(!furnace.update()){tell(p,"Furnace changed; retry.","Ofen wurde verändert; versuche es erneut.");return;}
        tell(p,"Furnace grant updated.","Ofenfreigabe aktualisiert.");
    }
    private Furnace furnaceStation(Block furnaceBlock,Network n,FurnaceTransfers.Role role,Block node){
        if(!ready||quarantined||!getConfig().getBoolean("features.furnace-links",true)||!enabled(Network.Kind.CHEST)||!worldAllowed(furnaceBlock.getWorld())||catalog.groups.get(n.id)!=n||n.kind!=Network.Kind.CHEST||!FurnaceTransfers.supported(furnaceBlock.getType())||!(furnaceBlock.getState() instanceof Furnace furnace)||furnace.isLocked())return null;
        Map<FurnaceTransfers.Role,FurnaceTransfers.Binding> bindings;
        try{bindings=furnaceBindings(furnace);}catch(RuntimeException invalid){return null;}
        if(!FurnaceTransfers.compatible(bindings,n.owner)||!new FurnaceTransfers.Binding(n.owner,n.id).equals(bindings.get(role)))return null;
        for(var binding:bindings.values()){Network g=catalog.groups.get(binding.network());if(g!=null&&(g.kind!=Network.Kind.CHEST||!g.owner.equals(binding.owner())))return null;}
        if(!node.equals(furnaceNode(furnaceBlock,n,role)))return null;
        return furnace;
    }
    private boolean smeltable(Material type,ItemStack item){
        if(tick>=furnaceRecipesDue||furnaceRecipes.isEmpty()){
            furnaceRecipes.clear();
            for(Material m:List.of(Material.FURNACE,Material.BLAST_FURNACE,Material.SMOKER))furnaceRecipes.put(m,new ArrayList<>());
            var recipes=Bukkit.recipeIterator();
            while(recipes.hasNext())if(recipes.next() instanceof CookingRecipe<?> cooking)
                for(var entry:furnaceRecipes.entrySet())if(FurnaceTransfers.recipeType(entry.getKey(),cooking))entry.getValue().add(cooking);
            furnaceRecipesDue=tick+200;
        }
        for(var recipe:furnaceRecipes.getOrDefault(type,List.of()))try{if(recipe.getInputChoice().test(item)&&Bukkit.getRecipe(recipe.getKey()) instanceof CookingRecipe<?> fresh&&FurnaceTransfers.recipeType(type,fresh)&&fresh.getInputChoice().test(item))return true;}catch(RuntimeException invalid){/* A broken custom ingredient is not transferable. */}
        return false;
    }
    private void furnaceTransfer(Block node,Network n,Block furnaceBlock,FurnaceTransfers.Role role){
        if(furnaceBlock==null||!FurnaceTransfers.supported(furnaceBlock.getType()))return;
        Network.Node furnaceNode=Network.Node.of(furnaceBlock);
        if(!furnaceInFlight.add(furnaceNode))return;
        try{
            Furnace furnace=furnaceStation(furnaceBlock,n,role,node);if(furnace==null)return;
            Material type=furnaceBlock.getType();FurnaceInventory inv=furnace.getInventory();
            Inventory storage=null;FurnaceTransfers.Plan plan=null;
            for(Inventory page:n.pages()){plan=FurnaceTransfers.plan(page,inv,role,item->smeltable(type,item));if(plan!=null){storage=page;break;}}
            if(plan==null)return;
            boolean loading=role!=FurnaceTransfers.Role.OUTPUT;
            InventoryMoveItemEvent event=new InventoryMoveItemEvent(loading?storage:inv,plan.item().clone(),loading?inv:storage,loading);
            stationEvents.add(event);try{Bukkit.getPluginManager().callEvent(event);}finally{stationEvents.remove(event);}
            if(event.isCancelled()||!plan.item().equals(event.getItem()))return;
            Block freshBlock=furnaceNode.loadedBlock();Block freshNode=Network.Node.of(node).loadedBlock();
            if(freshBlock==null||freshNode==null||freshBlock.getType()!=type)return;
            Furnace fresh=furnaceStation(freshBlock,n,role,freshNode);if(fresh==null)return;
            FurnaceInventory freshInv=fresh.getInventory();
            if(!freshInv.equals(inv)||!n.containsPage(storage))return;
            if(role==FurnaceTransfers.Role.INPUT&&!smeltable(type,plan.item())||role==FurnaceTransfers.Role.FUEL&&!freshInv.isFuel(plan.item()))return;
            if(plan.commit(storage,freshInv))changed();
        }finally{furnaceInFlight.remove(furnaceNode);}
    }
    private void furnaceLinks(Block node,Network n){
        if(!getConfig().getBoolean("features.furnace-links",true))return;
        for(FurnaceTransfers.Role role:FurnaceTransfers.Role.values())for(BlockFace face:role.faces)
            furnaceTransfer(node,n,loadedRelative(node,face.getOppositeFace()),role);
    }
    private boolean quarantinedNamed(Inventory inventory){
        if(!quarantined)return false;
        Network.Node node=Network.Node.of(inventory.getLocation());Block block=node==null?null:node.loadedBlock();
        return block!=null&&block.getType()==Material.HOPPER&&block.getState() instanceof TileState tile&&tile.getPersistentDataContainer().has(Filters.GROUP);
    }
    @EventHandler(priority=EventPriority.HIGHEST)
    public void prepareHopper(io.papermc.paper.event.inventory.PrepareHopperTransferEvent e){
        observePersistenceFault();
        if(quarantinedNamed(e.getDestination())){for(int i=0;i<Math.min(64,e.getSource().getSize());i++)e.setSlotAllowed(i,false);return;}
        if(!ready||!filters())return;
        Network.Node loc=Network.Node.of(e.getDestination().getLocation());Block b=loc==null?null:loc.loadedBlock();
        if(b==null||b.getType()!=Material.HOPPER)return;
        List<Filters.Rule> rules=Filters.read(b,catalog);if(rules.isEmpty())return;
        ItemStack[] contents=e.getSource().getContents();
        for(int i=0;i<Math.min(64,contents.length);i++)if(!InventoryOps.empty(contents[i])&&!Filters.accepts(rules,contents[i]))e.setSlotAllowed(i,false);
    }

    @EventHandler(priority=EventPriority.HIGHEST)
    public void hopperSearch(HopperInventorySearchEvent e){
        observePersistenceFault();
        Block searched=e.getSearchBlock(),hopper=e.getBlock();
        Network n=catalog.blocks.get(Network.Node.of(searched));if(n==null){if(linkedMate(searched)!=null)e.setInventory(null);return;}
        if(quarantined||!ready){e.setInventory(null);return;}
        if(n.hopperRate>1){e.setInventory(null);return;}
        if(!getConfig().getBoolean("native-hopper-search",true))return;
        if(n.kind!=Network.Kind.CHEST||!enabled(n.kind)||!worldAllowed(searched.getWorld())||!authorizedPort(hopper,n)||!validLinkedNode(searched,n)){
            e.setInventory(null);return;
        }
        // Paper supplies the real hopper cooldown/transfer amount and handles native cancellation.
        if(n.pageCount()==1){e.setInventory(n.inventory);changed();return;}
        if(!(hopper.getState() instanceof Hopper h)){e.setInventory(null);return;}
        Inventory machine=h.getInventory();
        boolean pulling=e.getContainerType()==HopperInventorySearchEvent.ContainerType.SOURCE;
        List<Filters.Rule> rules=pulling&&filters()?Filters.read(hopper,catalog):List.of();
        InventoryOps.Choice choice=InventoryOps.choose(pulling?n.pages():List.of(machine),pulling?List.of(machine):n.pages(),item->!pulling||Filters.accepts(rules,item),null);
        e.setInventory(choice==null?null:pulling?choice.source():choice.destination());changed();
    }
    private Network virtualNetwork(Inventory inv){
        Network n=inv.getHolder() instanceof Network.Holder h?catalog.groups.get(h.id):null;return n!=null&&n.containsPage(inv)?n:null;
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void move(InventoryMoveItemEvent e){
        observePersistenceFault();
        if(stationEvents.contains(e))return;
        if(quarantined&&(linked(e.getSource())||linked(e.getDestination())||quarantinedNamed(e.getDestination()))){e.setCancelled(true);return;}
        if(!ready)return;
        Network.Node rawFrom=rawLinkedNode(e.getSource()),rawTo=rawLinkedNode(e.getDestination());
        Network.Node from=rawFrom==null?Network.Node.of(e.getSource().getLocation()):rawFrom,to=rawTo==null?Network.Node.of(e.getDestination().getLocation()):rawTo;
        if(rawTo!=null&&e.getDestination() instanceof DoubleChestInventory&&from!=null){
            Block source=from.loadedBlock();
            if(source!=null&&source.getBlockData() instanceof Directional dir){
                Block exact=loadedRelative(source,dir.getFacing());
                if(exact!=null&&DoubleChests.rawNodes(e.getDestination()).contains(Network.Node.of(exact))&&catalog.blocks.containsKey(Network.Node.of(exact)))to=Network.Node.of(exact);
            }
        }
        Network src=catalog.blocks.get(from),dst=catalog.blocks.get(to);
        Block destination=to==null?null:to.loadedBlock();
        if(filters()&&destination!=null&&destination.getType()==Material.HOPPER&&!Filters.accepts(Filters.read(destination,catalog),e.getItem())){e.setCancelled(true);return;}
        Network vsrc=virtualNetwork(e.getSource()),vdst=virtualNetwork(e.getDestination());
        if(vsrc==null&&e.getSource().getHolder() instanceof Network.Holder||vdst==null&&e.getDestination().getHolder() instanceof Network.Holder){e.setCancelled(true);return;}
        if(vsrc!=null||vdst!=null){
            Network.Node initiator=Network.Node.of(e.getInitiator().getLocation());Block machine=initiator==null?null:initiator.loadedBlock();
            if(machine==null||machine.getType()!=Material.HOPPER||(vsrc!=null&&(vsrc.hopperRate>1||!enabled(vsrc.kind)||!authorizedPort(machine,vsrc)||!validLinkedNode(loadedRelative(machine,BlockFace.UP),vsrc)))||(vdst!=null&&(vdst.hopperRate>1||!enabled(vdst.kind)||!authorizedPort(machine,vdst)||!(machine.getBlockData() instanceof Directional facing)||!validLinkedNode(loadedRelative(machine,facing.getFacing()),vdst)))||vsrc!=null&&vsrc==vdst){e.setCancelled(true);return;}
            changed();return;
        }
        if(src==null&&dst==null)return;
        e.setCancelled(true);
        if(dst==null||dst.kind!=Network.Kind.CHEST||dst.hopperRate>1||!enabled(dst.kind)||from==null||to==null)return;
        Network.Node targetNode=to;String key=from.encode()+">"+targetNode.encode();
        if(!scheduledMoves.add(key))return;
        ItemStack want=e.getItem().clone();long generation=settingsGeneration;
        Bukkit.getScheduler().runTask(this,()->{
            if(generation!=settingsGeneration)return;
            scheduledMoves.remove(key);observePersistenceFault();
            if(!ready||quarantined||generation!=settingsGeneration)return;
            try{
                Block b=from.loadedBlock(),d=targetNode.loadedBlock();
                if(b==null||d==null||catalog.blocks.get(targetNode)!=dst||dst.hopperRate>1||!enabled(dst.kind)||!worldAllowed(d.getWorld())||!validLinkedNode(d,dst)||!authorizedPort(b,dst))return;
                Inventory actual=physical(b);if(actual==null||dst.containsPage(actual)||!worldAllowed(b.getWorld()))return;
                if(b.getType()!=Material.HOPPER||!(b.getBlockData() instanceof Directional dir)||!b.getRelative(dir.getFacing()).equals(d)||powered(b))return;
                if(InventoryOps.transferPages(List.of(actual),dst.pages(),Math.max(1,want.getAmount()),x->true,want)>0)changed();
            }catch(RuntimeException ex){getLogger().log(Level.WARNING,"Unable to route a hopper transfer",ex);}
        });
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void pickup(InventoryPickupItemEvent e){
        observePersistenceFault();
        if(quarantined&&(linked(e.getInventory())||quarantinedNamed(e.getInventory()))){e.setCancelled(true);return;}
        if(!ready||!filters())return;Network.Node node=Network.Node.of(e.getInventory().getLocation());
        Block b=node==null?null:node.loadedBlock();
        if(b!=null&&b.getType()==Material.HOPPER&&!Filters.accepts(Filters.read(b,catalog),e.getItem().getItemStack()))e.setCancelled(true);
    }
    private boolean powered(Block b){return b.isBlockPowered()||b.isBlockIndirectlyPowered();}
    private boolean typeMatches(Block b,Network.Kind kind){return kind==Network.Kind.CRAFT?b.getType()==Material.CRAFTING_TABLE:b.getType()==Material.CHEST||b.getType()==Material.TRAPPED_CHEST||b.getType()==Material.BARREL||GolemTransfers.copperChest(b.getType());}
    private static BlockFace[] horizontal(){return new BlockFace[]{BlockFace.NORTH,BlockFace.SOUTH,BlockFace.EAST,BlockFace.WEST};}
    private Block loadedRelative(Block b,BlockFace face){
        int x=b.getX()+face.getModX(),y=b.getY()+face.getModY(),z=b.getZ()+face.getModZ();
        World w=b.getWorld();return y>=w.getMinHeight()&&y<w.getMaxHeight()&&w.isChunkLoaded(x>>4,z>>4)?w.getBlockAt(x,y,z):null;
    }
    private long tick;
    private void tick(){
        observePersistenceFault();if(!ready)return;
        tick++;
        if(tick%10==0&&!remoteViews.isEmpty())closeRemoteDenied();
        if(rebuild||work.isEmpty()){work.clear();work.addAll(catalog.blocks.keySet());rebuild=false;}
        int budget=Math.max(1,getConfig().getInt("work-per-tick",64));int count=Math.min(budget,work.size());
        int craftBudget=Math.max(64,Math.min(1024,getConfig().getInt("craft-batch-work-budget",64)));
        for(int i=0;i<count;i++){
            Network.Node node=work.pollFirst();if(node==null)break;
            Network n=catalog.blocks.get(node);if(n==null)continue;work.addLast(node);
            if(!enabled(n.kind)){removeDisplay(node);depotEdges.remove(node);continue;}
            if(tick<cooldown.getOrDefault(node,0L))continue;
            Block block=node.loadedBlock();if(block==null){removeDisplay(node);depotEdges.remove(node);continue;}
            if(!typeMatches(block,n.kind)){catalog.detach(node);cooldown.remove(node);structural();continue;}
            if(!worldAllowed(block.getWorld())){removeDisplay(node);depotEdges.remove(node);continue;}
            if(tick>=displayDue.getOrDefault(node,0L)){displayDue.put(node,tick+40);try{refreshDisplay(node,block,n);}catch(RuntimeException ex){displayDue.put(node,tick+200);getLogger().log(Level.WARNING,"Display update postponed",ex);}}
            if(n.kind==Network.Kind.CRAFT){
                // Reserve the conservative upper bound on craft attempts. A postponed
                // node remains in the round-robin queue and keeps no artificial cooldown.
                if(n.minimumCraftOutput>craftBudget)continue;
                craftBudget-=n.minimumCraftOutput;
            }
            cooldown.put(node,tick+Math.max(1,getConfig().getLong("automation-interval-ticks",8)));
            try{
                if(n.kind==Network.Kind.CHEST){if(n.hopperRate>1)boostedHoppers(block,n);else if(!getConfig().getBoolean("native-hopper-search",true))pullDown(block,n);overflow(n,block);furnaceLinks(block,n);dispenseDepot(block,n);}
                else craft(block,n);
            }catch(RuntimeException ex){cooldown.put(node,tick+200);getLogger().log(Level.WARNING,"Automation paused for "+node.encode(),ex);}
        }
    }

    private NamespacedKey displayNodeKey(){return new NamespacedKey(this,"display-node");}
    /** A chunk may expose its blocks before entities are loaded. Never treat a
     * temporarily invisible old display as proof that no display exists. */
    private void cleanLoadedDisplay(ItemDisplay display){
        String tag=display.getPersistentDataContainer().get(displayNodeKey(),PersistentDataType.STRING);
        if(tag==null)return; // Never touch another plugin's or a player's display.
        Network.Node node=null;
        try{node=Network.Node.decode(tag);}catch(IllegalArgumentException ignored){}
        Network n=node==null?null:catalog.blocks.get(node);
        if(n!=null&&ready&&!quarantined&&enabled(n.kind)&&getConfig().getBoolean("features.item-displays",true)
                &&display.getUniqueId().equals(displays.get(node)))return;
        if(node!=null&&display.getUniqueId().equals(displays.get(node))){displays.remove(node);displayDue.remove(node);}
        display.remove();
    }
    private void removeDisplay(Network.Node node){
        UUID id=displays.remove(node);if(id!=null){Entity e=Bukkit.getEntity(id);if(e!=null)e.remove();}
        displayDue.remove(node);
    }
    private void refreshDisplay(Network.Node node,Block b,Network n){
        if(!getConfig().getBoolean("features.item-displays",true)){removeDisplay(node);return;}
        if(!b.getChunk().isEntitiesLoaded()){displayDue.put(node,tick+4);return;}
        ItemStack sample=null;
        if(n.inventory!=null){
            Map<Material,Integer> counts=new HashMap<>();Map<Material,ItemStack> samples=new HashMap<>();
            for(ItemStack item:n.contents())if(!InventoryOps.empty(item)){counts.merge(item.getType(),item.getAmount(),Integer::sum);samples.putIfAbsent(item.getType(),InventoryOps.withAmount(item,1));}
            Material best=counts.entrySet().stream().max(Map.Entry.<Material,Integer>comparingByValue().thenComparing(e->e.getKey().name())).map(Map.Entry::getKey).orElse(null);
            if(best!=null)sample=samples.get(best);
        }else {
            if(Arrays.stream(n.recipe).allMatch(InventoryOps::empty)){removeDisplay(node);return;}
            Recipe r=Bukkit.getCraftingRecipe(InventoryOps.copy(n.recipe),b.getWorld());if(r!=null&&!InventoryOps.empty(r.getResult()))sample=InventoryOps.withAmount(r.getResult(),1);
        }
        if(InventoryOps.empty(sample)){removeDisplay(node);return;}
        UUID id=displays.get(node);Entity entity=id==null?null:Bukkit.getEntity(id);
        if(entity instanceof ItemDisplay display&&display.isValid()){
            if(!display.getItemStack().isSimilar(sample))display.setItemStack(sample);return;
        }
        // Reconcile only exact, namespaced ownership tags. Old entities can
        // reappear when a previously unloaded chunk finishes loading entities.
        Location location=b.getLocation().add(.5,1.08,.5);
        for(Entity nearby:b.getWorld().getNearbyEntities(location,.7,.7,.7))
            if(nearby instanceof ItemDisplay old&&node.encode().equals(old.getPersistentDataContainer().get(displayNodeKey(),PersistentDataType.STRING)))old.remove();
        ItemStack showing=sample;
        ItemDisplay display=b.getWorld().spawn(location,ItemDisplay.class,d->{
            d.getPersistentDataContainer().set(displayNodeKey(),PersistentDataType.STRING,node.encode());
            d.setPersistent(false);d.setItemStack(showing);d.setBillboard(Display.Billboard.CENTER);d.setInvulnerable(true);d.setViewRange(.6f);
        });
        if(display.isValid())displays.put(node,display.getUniqueId());
        else displayDue.put(node,tick+4);
    }
    @EventHandler public void chunkUnload(org.bukkit.event.world.ChunkUnloadEvent e){
        UUID world=e.getWorld().getUID();int x=e.getChunk().getX(),z=e.getChunk().getZ();
        depotEdges.entrySet().removeIf(entry->inChunk(entry.getKey(),world,x,z)||inChunk(entry.getValue().binding().rail(),world,x,z));
        for(Network.Node node:new ArrayList<>(displays.keySet()))if(node.world().equals(world)&&(node.x()>>4)==x&&(node.z()>>4)==z)removeDisplay(node);
    }
    private static boolean inChunk(Network.Node node,UUID world,int x,int z){
        return node.world().equals(world)&&(node.x()>>4)==x&&(node.z()>>4)==z;
    }
    private boolean overflowAllowed(Network source,Network target,Block sourceBlock,Block targetBlock){
        return ready&&!quarantined&&enabled(Network.Kind.CHEST)&&getConfig().getBoolean("features.overflow",true)
                &&source!=null&&target!=null&&source!=target&&source.kind==Network.Kind.CHEST&&target.kind==Network.Kind.CHEST
                &&catalog.groups.get(source.id)==source&&catalog.groups.get(target.id)==target&&target.id.equals(source.overflow)
                &&source.owner.equals(target.owner)&&validLinkedNode(sourceBlock,source)&&validLinkedNode(targetBlock,target)&&source.full();
    }
    private void overflow(Network source,Block sourceBlock){
        if(!ready||quarantined||!getConfig().getBoolean("features.overflow",true)||source.overflow==null
                ||tick<overflowDue.getOrDefault(source.id,0L)||!validLinkedNode(sourceBlock,source))return;
        overflowDue.put(source.id,tick+Math.max(1,getConfig().getLong("automation-interval-ticks",8)));
        Network target=catalog.groups.get(source.overflow);
        if(target==null||target==source||target.kind!=Network.Kind.CHEST||!source.owner.equals(target.owner)||!source.full())return;
        // Bind a loaded physical destination witness, but never stage an item there
        // or load a chunk. A third party may veto or change a binding during dispatch.
        Network.Node targetNode=null;
        for(Network.Node node:target.nodes){Block b=node.loadedBlock();if(b!=null&&validLinkedNode(b,target)){targetNode=node;break;}}
        if(targetNode==null)return;
        Network.Node sourceNode=Network.Node.of(sourceBlock);
        if(!overflowAllowed(source,target,sourceBlock,targetNode.loadedBlock()))return;
        InventoryOps.TransferPlan plan=InventoryOps.planPages(source.pages(),target.pages(),64,x->true);
        if(plan==null)return;
        long generation=settingsGeneration;
        InventoryMoveItemEvent event=new InventoryMoveItemEvent(plan.source(),plan.item().clone(),plan.destination(),true);
        stationEvents.add(event);try{Bukkit.getPluginManager().callEvent(event);}finally{stationEvents.remove(event);}
        observePersistenceFault();
        if(event.isCancelled()||!plan.item().equals(event.getItem())||generation!=settingsGeneration
                ||!overflowAllowed(source,target,sourceNode.loadedBlock(),targetNode.loadedBlock())
                ||!source.containsPage(plan.source())||!target.containsPage(plan.destination()))return;
        // The detached plan verifies both exact inventory snapshots again before writing.
        if(plan.commit())changed();
    }
    private int configuredHopperLimit(){return Math.max(1,Math.min(64,getConfig().getInt("limits.hopper-rate",64)));}
    private Inventory boostedPort(Block linked,Network n,Block hopper,boolean loading){
        if(!ready||quarantined||!enabled(Network.Kind.CHEST)||!getConfig().getBoolean("features.boosted-hoppers",true)||n.hopperRate<=1||catalog.groups.get(n.id)!=n||catalog.blocks.get(Network.Node.of(linked))!=n||!worldAllowed(linked.getWorld())||!validLinkedNode(linked,n)||hopper==null||hopper.getType()!=Material.HOPPER||powered(hopper)||!worldAllowed(hopper.getWorld())||!(hopper.getState() instanceof Hopper h)||!h.getPersistentDataContainer().has(portKey(n),PersistentDataType.BYTE))return null;
        if(loading){if(!(hopper.getBlockData() instanceof Directional dir)||!linked.equals(loadedRelative(hopper,dir.getFacing())))return null;}
        else if(!linked.equals(loadedRelative(hopper,BlockFace.UP)))return null;
        return h.getInventory();
    }
    private void boostedTransfer(Block linked,Network n,Block hopper,boolean loading){
        if(hopper==null||hopper.getType()!=Material.HOPPER)return;
        Network.Node machine=Network.Node.of(hopper);if(!boostedInFlight.add(machine))return;
        try{
            Inventory port=boostedPort(linked,n,hopper,loading);if(port==null)return;
            int configured=n.hopperRate,rate=Math.min(configured,configuredHopperLimit());
            List<Filters.Rule> rules=!loading&&filters()?Filters.read(hopper,catalog):List.of();
            InventoryOps.TransferPlan plan=InventoryOps.planPages(loading?List.of(port):n.pages(),loading?n.pages():List.of(port),rate,item->loading||Filters.accepts(rules,item));
            if(plan==null)return;
            var event=new InventoryMoveItemEvent(plan.source(),plan.item().clone(),plan.destination(),loading);
            stationEvents.add(event);try{Bukkit.getPluginManager().callEvent(event);}finally{stationEvents.remove(event);}
            if(event.isCancelled()||!plan.item().equals(event.getItem())||configured!=n.hopperRate||rate!=Math.min(n.hopperRate,configuredHopperLimit()))return;
            Block freshMachine=machine.loadedBlock(),freshLink=Network.Node.of(linked).loadedBlock();if(freshMachine==null||freshLink==null)return;
            Inventory fresh=boostedPort(freshLink,n,freshMachine,loading);
            if(fresh==null||!fresh.equals(port)||!n.containsPage(loading?plan.destination():plan.source()))return;
            if(!loading&&filters()&&!Filters.accepts(Filters.read(freshMachine,catalog),plan.item()))return;
            if(plan.commit())changed();
        }finally{boostedInFlight.remove(machine);}
    }
    private void boostedHoppers(Block linked,Network n){
        if(!getConfig().getBoolean("features.boosted-hoppers",true))return;
        for(BlockFace face:List.of(BlockFace.UP,BlockFace.DOWN,BlockFace.NORTH,BlockFace.SOUTH,BlockFace.EAST,BlockFace.WEST))
            boostedTransfer(linked,n,loadedRelative(linked,face),true);
        boostedTransfer(linked,n,loadedRelative(linked,BlockFace.DOWN),false);
    }
    private void pullDown(Block b,Network n){
        Block down=loadedRelative(b,BlockFace.DOWN);if(!validLinkedNode(b,n)||down==null||down.getType()!=Material.HOPPER||powered(down)||!authorizedPort(down,n))return;
        Inventory dst=physical(down);if(dst==null||n.containsPage(dst))return;
        List<Filters.Rule> rules=filters()?Filters.read(down,catalog):List.of();
        if(InventoryOps.transferPages(n.pages(),List.of(dst),1,x->Filters.accepts(rules,x),null)>0)changed();
    }
    private void craft(Block b,Network n){
        Block down=loadedRelative(b,BlockFace.DOWN);if(down==null||!authorizedPort(down,n))return;
        if(down.getType()!=Material.HOPPER&&!powered(b))return;
        if(down.getType()==Material.HOPPER&&powered(down))return;
        // All full output pages cannot accept even one recipe result. Avoid copying
        // source pages or asking Paper for a recipe repeatedly under back-pressure.
        List<Inventory> output=physicalPages(down);if(output.isEmpty()||output.stream().allMatch(Overflow::full))return;
        LinkedHashMap<Network.Node,List<Inventory>> ports=new LinkedHashMap<>();
        for(BlockFace f:new BlockFace[]{BlockFace.UP,BlockFace.NORTH,BlockFace.SOUTH,BlockFace.EAST,BlockFace.WEST}){
            Block input=loadedRelative(b,f);if(!authorizedPort(input,n))continue;List<Inventory> in=physicalPages(input);if(!in.isEmpty())ports.put(Network.Node.of(input),in);
        }
        Network.Node tableNode=Network.Node.of(b),outputNode=Network.Node.of(down);
        if(Crafting.craft(n,b.getWorld(),ports.values().stream().flatMap(List::stream).toList(),output,this::craftResultAllowed,()->{
            Block table=tableNode.loadedBlock(),out=outputNode.loadedBlock();
            if(!ready||quarantined||!enabled(n.kind)||table==null||catalog.blocks.get(tableNode)!=n||!typeMatches(table,n.kind)
                    ||!worldAllowed(table.getWorld())||out==null||!authorizedPort(out,n)||!output.equals(physicalPages(out)))return false;
            if(out.getType()==Material.HOPPER?powered(out):!powered(table))return false;
            for(var entry:ports.entrySet()){
                Block current=entry.getKey().loadedBlock();
                if(current==null||!authorizedPort(current,n)||!entry.getValue().equals(physicalPages(current)))return false;
            }
            return true;
        },item->{Block out=outputNode.loadedBlock();return out!=null&&(!filters()||out.getType()!=Material.HOPPER||Filters.accepts(Filters.read(out,catalog),item));}))changed();
    }
    private void closeRevoked(Network n){
        if(n.inventory!=null)for(var v:n.viewers())if(v instanceof Player p&&!access(p,n))p.closeInventory();
        for(Player p:Bukkit.getOnlinePlayers()){
            InventoryView view=p.getOpenInventory();Inventory top=view==null?null:view.getTopInventory();
            InventoryHolder h=top==null?null:top.getHolder();
            if(h instanceof Editor ed&&n.id.equals(ed.network)&&(!access(p,n)||ed.type==MenuType.RECIPE&&!n.own(p)||(ed.type==MenuType.MANAGE||ed.type==MenuType.MEMBERS)&&!mayManage(p,n,ed.remoteView)))p.closeInventory();
        }
    }
    private void reloadSettings(){
        reloadConfig();invalidateDeferredWork();furnaceRecipesDue=0;displayDue.clear();
        // Ghost editors were made against the old settings. Close rather than
        // applying stale choices to a newly configured network or filter.
        for(Player p:Bukkit.getOnlinePlayers()){
            InventoryView view=p.getOpenInventory();Inventory top=view==null?null:view.getTopInventory();
            InventoryHolder holder=top==null?null:top.getHolder();
            if(holder instanceof Editor)p.closeInventory();
            else if(holder instanceof Network.Holder h){
                Network n=catalog.groups.get(h.id);if(n==null||!n.containsPage(top)||!access(p,n))p.closeInventory();
            }
        }
        for(Network.Node node:new ArrayList<>(displays.keySet())){
            Network n=catalog.blocks.get(node);Block block=node.loadedBlock();
            if(n==null||!enabled(n.kind)||!getConfig().getBoolean("features.item-displays",true)||block==null||!worldAllowed(block.getWorld()))removeDisplay(node);
        }
    }
    /** Deliberately narrow opt-in experimental operation; no ordinary click, hopper,
     * entity or world mutation uses this protocol. Quarantine is the common
     * temporary mutation gate while the synchronous participant proof executes. */
    private void controlledTransfer(Player p,String[] args){
        if(!getConfig().getBoolean("recovery.experimental-controlled-transfer",false)||!p.hasPermission("chestflow.experimental.transfer")){
            denied(p);return;
        }
        if(args.length!=6){p.sendMessage("/chestflow transfer <deposit|withdraw> <owned network UUID> <page 1> <player slot 0–35> <storage slot 0–53>");return;}
        // An external stale or torn witness is evidence of uncertainty, not
        // merely an invalid command. Freeze even if the server is already live.
        try{
            if(RecoveryIntentGate.pending(data.getParent())||RecoveryResolutionJournal.pending(data.getParent()))throw new java.io.IOException("Pending controlled transfer or resolution evidence");
            RecoveryCompletionReceipt.requireMarker(data.getParent(),catalog.lastRecoveryTransaction());
        }catch(Exception e){persistenceQuarantine(e);quarantineMessage(p);return;}
        RecoveryControlledTransfer operation;
        try{
            RecoveryTransferPlan.Direction direction=RecoveryTransferPlan.Direction.valueOf(args[1].toUpperCase(Locale.ROOT));
            UUID id=UUID.fromString(args[2]);if(!id.toString().equals(args[2]))throw new IllegalArgumentException("Expected canonical UUID");
            int pageIndex=Integer.parseInt(args[3])-1,playerSlot=Integer.parseInt(args[4]),storageSlot=Integer.parseInt(args[5]);
            Network n=catalog.groups.get(id);if(n==null||!n.owner.equals(p.getUniqueId())||n.kind!=Network.Kind.CHEST||pageIndex!=0||n.pageCount()!=1)throw new IllegalArgumentException("An owned single-page storage group is required");
            long generation=settingsGeneration;
            RecoveryControlledTransfer.Guard guard=()->{
                boolean phase=controlledTransferActive?!ready&&quarantined:ready&&!quarantined;
                InventoryView view=p.getOpenInventory();
                if(!phase||!isEnabled()||runGuard==null||!runGuard.held()||store==null||store.failed()||generation!=settingsGeneration
                        ||RecoveryResolutionJournal.pending(data.getParent())
                        ||!getConfig().getBoolean("recovery.experimental-controlled-transfer",false)||!p.hasPermission("chestflow.experimental.transfer")
                        ||!p.isOnline()||p.isDead()||p.getGameMode()!=GameMode.SURVIVAL||p.isInsideVehicle()||p.isSleeping()
                        ||Bukkit.getOnlinePlayers().size()!=1||!worldAllowed(p.getWorld())||!enabled(Network.Kind.CHEST)
                        ||!allowed(p,Network.Kind.CHEST,"open")||!allowed(p,Network.Kind.CHEST,"remote")
                        ||catalog.groups.get(id)!=n||!n.owner.equals(p.getUniqueId())||n.pageCount()!=1||n.sort!=Network.Sort.OFF
                        ||n.overflow!=null||catalog.groups.values().stream().anyMatch(g->id.equals(g.overflow))||!n.viewers().isEmpty()
                        ||view.getTopInventory().getType()!=InventoryType.CRAFTING||!view.getTopInventory().isEmpty()||!InventoryOps.empty(view.getCursor())
                        ||Arrays.stream(p.getInventory().getArmorContents()).anyMatch(i->!InventoryOps.empty(i))||!InventoryOps.empty(p.getInventory().getItemInOffHand())
                        ||!pending.isEmpty()||!pendingPorts.isEmpty()||!pendingGolems.isEmpty()||!pendingFilters.isEmpty()||!pendingCarts.isEmpty()
                        ||!pendingDepots.isEmpty()||!pendingFurnaces.isEmpty()||!migrationPreviews.isEmpty()||!scheduledMoves.isEmpty()||!golemTransfers.isEmpty()
                        ||!depotInFlight.isEmpty()||!furnaceInFlight.isEmpty()||!boostedInFlight.isEmpty()||!stationInFlight.isEmpty())
                    throw new java.io.IOException("Controlled transfer requires an idle single survival owner, empty open/cursor/equipment state, and an owned unsorted single page with no overflow or pending work");
            };
            guard.validate();
            Path root=Path.of("").toRealPath();
            String configured=getConfig().getString("recovery.experimental-player-data-directory","");
            if(configured.isBlank())throw new IllegalArgumentException("Explicit player-data directory required");
            Path relative=Path.of(configured);
            if(relative.isAbsolute())throw new IllegalArgumentException("Use a relative player-data directory under the server root");
            Path dir=root.resolve(relative).normalize();
            if(!dir.startsWith(root)||dir.equals(root))throw new IllegalArgumentException("Player-data path outside server root");
            var plan=RecoveryTransferPlan.plan(direction,playerSlot,storageSlot,p.getInventory().getStorageContents(),n.page(0).getStorageContents());
            operation=new RecoveryControlledTransfer(this,data,dir.resolve(p.getUniqueId()+".dat"),store,catalog,n,0,p,plan,guard,snapshot->{previous=snapshot;dirty=false;});
        }catch(Exception ex){
            tell(p,"Controlled transfer refused: "+ex.getMessage(),"Kontrollierter Transfer verweigert: "+ex.getMessage());return;
        }
        controlledTransferActive=true;ready=false;quarantined=true;
        try{
            RecoveryControlledTransfer.Result result=operation.execute();
            controlledTransferActive=false;quarantined=false;ready=true;
            tell(p,"Controlled transfer saved and verified: "+result.transaction(),"Kontrollierter Transfer gespeichert und geprüft: "+result.transaction());
        }catch(Exception ex){
            controlledTransferActive=false;quarantined=false;ready=false;
            persistenceQuarantine(ex);
            quarantineMessage(p);
        }
    }

    @Override public boolean onCommand(CommandSender sender,Command cmd,String label,String[] args){
        observePersistenceFault();
        if(cmd.getName().equals("chestflow")&&args.length>0&&args[0].equalsIgnoreCase("recovery")){
            if(sender!=Bukkit.getConsoleSender()){denied(sender);return true;}
            if(!quarantined){sender.sendMessage("Recovery inspection is available only in quarantine.");return true;}
            if(args.length>=2&&args[1].equalsIgnoreCase("status")){recoveryResolutionStatus(sender,args);return true;}
            if(args.length>=2&&args[1].equalsIgnoreCase("stage")){recoveryResolutionStage(sender,args);return true;}
            if(args.length>=2&&args[1].equalsIgnoreCase("resume")){recoveryResolutionResume(sender,args);return true;}
            if(args.length>=2&&args[1].equalsIgnoreCase("preview")){
                recoveryPreview(sender,args);
                return true;
            }
            if(args.length>=2&&args[1].equalsIgnoreCase("classify")){
                try{
                    String[] words=CommandWords.quoted(args);
                    if(words.length>3)throw new IllegalArgumentException("Usage: chestflow recovery classify [relative UUID.dat]");
                    RecoveryExactInspection.report(sender,catalog,data,store==null,words.length==3?words[2]:null);
                }catch(IllegalArgumentException ex){sender.sendMessage(ex.getMessage());}
                return true;
            }
            RecoveryInspection.report(sender,catalog,store==null,args);
            if(RecoveryIntentGate.pending(data.getParent())) RecoveryInspection.reportIntent(sender,data.getParent());
            if(RecoveryResolutionJournal.pending(data.getParent()))sender.sendMessage("Resolution evidence present or unreadable; preserve it unchanged. No resolution replay.");
            RecoveryInspection.reportCompletion(sender,data.getParent(),catalog.lastRecoveryTransaction());
            return true;
        }
        if(quarantined){
            if(cmd.getName().equals("chestflow")&&args.length==1&&args[0].equalsIgnoreCase("version"))sender.sendMessage(getPluginMeta().getName()+" "+getPluginMeta().getVersion()+" (quarantined)");
            else quarantineMessage(sender);
            return true;
        }
        if(!ready)return true;
        try{args=CommandWords.quoted(args);}catch(IllegalArgumentException ex){sender.sendMessage(ex.getMessage());return true;}
        if(cmd.getName().equals("chestflow")){
            if(args.length>0&&args[0].equalsIgnoreCase("transfer")){if(sender instanceof Player player)controlledTransfer(player,args);else sender.sendMessage("In-game controlled transfer only.");return true;}
            if(args.length>0&&args[0].equalsIgnoreCase("migrate")){migrate(sender,args.length>1&&args[1].equalsIgnoreCase("confirm"));return true;}
            if(args.length>0&&args[0].equalsIgnoreCase("version")){sender.sendMessage(getPluginMeta().getName()+" "+getPluginMeta().getVersion());return true;}
            if(args.length>0&&args[0].equalsIgnoreCase("reload")){
                if(!sender.hasPermission("chestflow.admin.reload")){denied(sender);return true;}
                reloadSettings();tell(sender,"Settings reloaded.","Einstellungen neu geladen.");return true;
            }
            if(sender instanceof Player filterPlayer&&args.length>0&&args[0].equalsIgnoreCase("filter")){filterCommand(filterPlayer,args);return true;}
            if(sender instanceof Player partyPlayer&&args.length>0&&args[0].equalsIgnoreCase("party")){partyCommand(partyPlayer,args);return true;}
            if(sender instanceof Player p&&args.length>0&&args[0].equalsIgnoreCase("trust")){
                if(!p.hasPermission("chestflow.trust")){denied(p);return true;}
                Set<UUID> current=catalog.trust.getOrDefault(p.getUniqueId(),Set.of());
                if(args.length<2||args[1].equalsIgnoreCase("list")){p.sendMessage("Trusted: "+current);return true;}
                if(args[1].equalsIgnoreCase("add-many")||args[1].equalsIgnoreCase("remove-many")){
                    try{
                        Set<UUID> desired=MembershipBatch.plan(current,p.getUniqueId(),List.of(Arrays.copyOfRange(args,2,args.length)),this::playerId,args[1].equalsIgnoreCase("add-many"));
                        if(desired.isEmpty())catalog.trust.remove(p.getUniqueId());else catalog.trust.put(p.getUniqueId(),new LinkedHashSet<>(desired));
                        for(Network n:catalog.groups.values())if(n.owner.equals(p.getUniqueId()))closeRevoked(n);
                        structural();tell(p,"Trust batch updated.","Mehrere Vertrauensfreigaben aktualisiert.");
                    }catch(IllegalArgumentException ex){p.sendMessage(ex.getMessage());}
                    return true;
                }
                Set<UUID> members=catalog.trust.computeIfAbsent(p.getUniqueId(),k->new LinkedHashSet<>());
                if(args.length!=3){p.sendMessage("/chestflow trust <add|remove|list|add-many|remove-many> [players]");return true;}
                UUID id=playerId(args[2]);if(id==null||id.equals(p.getUniqueId())){p.sendMessage("Unknown player or own ID");return true;}
                if(args[1].equalsIgnoreCase("add"))members.add(id);else if(args[1].equalsIgnoreCase("remove"))members.remove(id);else return true;
                for(Network n:catalog.groups.values())if(n.owner.equals(p.getUniqueId()))closeRevoked(n);structural();p.sendMessage("Trust updated.");return true;
            }
            sender.sendMessage("/chestflow version | reload | trust | party | filter | migrate [confirm]");return true;
        }
        if(!(sender instanceof Player p)){sender.sendMessage("This command is in-game only.");return true;}
        Network.Kind kind=cmd.getName().equals("autocraft")?Network.Kind.CRAFT:Network.Kind.CHEST;
        if(!enabled(kind)){denied(p);return true;}
        String sub=args.length==0?"menu":args[0].toLowerCase(Locale.ROOT);
        if(sub.equals("party")){String[] list=new String[args.length];System.arraycopy(args,0,list,0,args.length);partyCommand(p,list);return true;}
        if(sub.equals("help")){p.sendMessage("/"+label+" add <name> | open <name> | manage <name> | menu | list | port <name> | golem <name> | cart <load|unload|off> <name> | depot <collect|dispense|off> <name> | furnace <input|fuel|output|off> <name> | hopper-rate <1-64> <name> | resize <pages> <name> | pages <name> | page <number> <name> | unlink | remove <name> | rename <name> <new> | public <name> <true|false> | members <add|remove|list> <name> [player] | members add-many|remove-many <name> -> <players> | members add-to-all|remove-from-all <player> | sort <name> <off|name|amount_asc|amount_desc> | batch <1-64> <name> | ingredients exact|choices <name> | remainders input|output <name> | overflow <source> -> <destination>");return true;}
        if(sub.equals("menu")||sub.equals("list")){
            if(!allowed(p,kind,"menu")){denied(p);return true;}
            if(sub.equals("menu"))hub(p,kind,0,args.length>1?String.join(" ",Arrays.copyOfRange(args,1,args.length)):"");else for(Network n:catalog.groups.values())if(n.kind==kind&&access(p,n))p.sendMessage(n.name+" ("+n.nodes.size()+")");return true;
        }
        try{
            if(sub.equals("add")){
                if(args.length<2||!allowed(p,kind,"create")){denied(p);return true;}
                String name=String.join(" ",Arrays.copyOfRange(args,1,args.length));
                if(protectionPresent()&&!p.hasPermission("chestflow.admin.bypass")) {pending.put(p.getUniqueId(),new PendingLink(kind,name,System.currentTimeMillis()+30000));tell(p,"Right-click the authorized block within 30 seconds.","Klicke den erlaubten Block innerhalb von 30 Sekunden an.");return true;}
                Block target=p.getTargetBlockExact(6);if(target!=null)link(p,target,kind,name);else tell(p,"Look at a nearby block.","Sieh einen nahen Block an.");return true;
            }
            if(sub.equals("port")){
                Network n=args.length>=2?resolve(p,kind,String.join(" ",Arrays.copyOfRange(args,1,args.length))):null;
                if(n==null||!n.own(p)||!allowed(p,kind,"members")){denied(p);return true;}
                if(protectionPresent()&&!p.hasPermission("chestflow.admin.bypass")){pendingPorts.put(p.getUniqueId(),new PendingPort(n.id,System.currentTimeMillis()+30000));tell(p,"Right-click the allowed automation port.","Rechtsklick auf den erlaubten Automatisierungs-Port.");return true;}
                Block target=p.getTargetBlockExact(6);if(target!=null)togglePort(p,n,target);return true;
            }
            if(sub.equals("golem")){
                Network n=args.length>=2?resolve(p,kind,String.join(" ",Arrays.copyOfRange(args,1,args.length))):null;
                if(n==null||n.kind!=Network.Kind.CHEST||!n.own(p)||!allowed(p,n.kind,"members")){denied(p);return true;}
                if(protectionPresent()&&!p.hasPermission("chestflow.admin.bypass")){pendingGolems.put(p.getUniqueId(),new PendingPort(n.id,System.currentTimeMillis()+30000));tell(p,"Right-click the allowed linked chest.","Rechtsklick auf die erlaubte verknüpfte Truhe.");return true;}
                Block target=p.getTargetBlockExact(6);if(target!=null)toggleGolem(p,n,target);return true;
            }
            if(sub.equals("hopper-rate")){
                if(kind!=Network.Kind.CHEST||args.length<3||!p.hasPermission("chestflow.chestlink.hopperrate")){denied(p);return true;}
                int rate=Network.validateHopperRate(Integer.parseInt(args[1]));Network n=resolve(p,kind,CommandWords.join(args,2,args.length));
                if(n==null||!n.owner.equals(p.getUniqueId())){denied(p);return true;}
                if(rate>configuredHopperLimit())throw new IllegalArgumentException("Configured hopper rate limit: "+configuredHopperLimit());
                n.hopperRate=rate;for(var viewer:n.viewers())updateNetworkTitle(viewer.getOpenInventory(),n);structural();tell(p,"Hopper rate: "+rate,"Hopper-Transferrate: "+rate);return true;
            }
            if(sub.equals("resize")||sub.equals("page")||sub.equals("pages")){
                boolean listing=sub.equals("pages");if(kind!=Network.Kind.CHEST||args.length<(listing?2:3)){p.sendMessage("/cl resize <pages> <name> | /cl pages <name> | /cl page <page> <name>");return true;}
                Network n=resolve(p,kind,CommandWords.join(args,listing?1:2,args.length));
                if(sub.equals("resize")){
                    if(n==null||!n.owner.equals(p.getUniqueId())||!p.hasPermission("chestflow.chestlink.resize")){denied(p);return true;}
                    int count=Integer.parseInt(args[1]);if(count>configuredPageLimit())throw new IllegalArgumentException("Configured page limit: "+configuredPageLimit());
                    n.resize(count);for(var viewer:n.viewers())updateNetworkTitle(viewer.getOpenInventory(),n);structural();tell(p,"Storage: "+(n.pageCount()*54)+" slots.","Speicher: "+(n.pageCount()*54)+" Plätze.");return true;
                }
                if(n==null||!allowed(p,kind,"remote")||!access(p,n)){notFound(p);return true;}
                if(listing)pageMenu(p,n,true);else openPage(p,n,Integer.parseInt(args[1])-1,true);
                return true;
            }
            if(sub.equals("furnace")){
                if(kind!=Network.Kind.CHEST||!allowed(p,kind,"members")||args.length<2){p.sendMessage("/cl furnace input|fuel|output|off <name> | clear");return true;}
                boolean clear=args[1].equalsIgnoreCase("clear");
                Network n=clear?null:args.length>=3?resolve(p,kind,CommandWords.join(args,2,args.length)):null;
                if((clear&&args.length!=2)||(!clear&&(n==null||!n.owner.equals(p.getUniqueId())))){denied(p);return true;}
                FurnaceTransfers.Role role=clear||args[1].equalsIgnoreCase("off")?null:FurnaceTransfers.Role.valueOf(args[1].toUpperCase(Locale.ROOT));
                pendingFurnaces.put(p.getUniqueId(),new PendingFurnace(n==null?null:n.id,role,clear,System.currentTimeMillis()+30000));
                tell(p,"Right-click the allowed furnace within 30 seconds.","Klicke den erlaubten Ofen innerhalb von 30 Sekunden an.");return true;
            }
            if(sub.equals("depot")){
                DepotTransfers.Mode mode=args.length>=2?DepotTransfers.Mode.parse(args[1]):DepotTransfers.Mode.OFF;
                if(kind!=Network.Kind.CHEST||args.length<3||(!args[1].equalsIgnoreCase("off")&&mode==DepotTransfers.Mode.OFF)){p.sendMessage("/cl depot <collect|dispense|off> <name>");return true;}
                Network n=resolve(p,kind,CommandWords.join(args,2,args.length));
                if(n==null||!n.owner.equals(p.getUniqueId())||!allowed(p,n.kind,"members")){denied(p);return true;}
                pendingDepots.put(p.getUniqueId(),new PendingDepot(n.id,mode,System.currentTimeMillis()+30000));
                tell(p,"Right-click the allowed linked depot node within 30 seconds.","Klicke den erlaubten verknüpften Depotknoten innerhalb von 30 Sekunden an.");return true;
            }
            if(sub.equals("cart")){
                CartTransfers.Mode mode=args.length>=2?CartTransfers.Mode.parse(args[1]):CartTransfers.Mode.OFF;
                if(args.length<3||(!args[1].equalsIgnoreCase("off")&&mode==CartTransfers.Mode.OFF)){p.sendMessage("/cl cart <load|unload|off> <name>");return true;}
                Network n=resolve(p,kind,String.join(" ",Arrays.copyOfRange(args,2,args.length)));
                if(n==null||n.kind!=Network.Kind.CHEST||!n.own(p)||!allowed(p,n.kind,"members")){denied(p);return true;}
                if(protectionPresent()&&!p.hasPermission("chestflow.admin.bypass")){pendingCarts.put(p.getUniqueId(),new PendingCart(n.id,mode,System.currentTimeMillis()+30000));tell(p,"Right-click the allowed linked station node.","Rechtsklick auf den erlaubten verknüpften Stationsknoten.");return true;}
                Block target=p.getTargetBlockExact(6);if(target!=null)configureCart(p,n,target,mode);return true;
            }
            if(sub.equals("unlink")){
                Block b=p.getTargetBlockExact(6);Network n=b==null?null:catalog.blocks.get(Network.Node.of(b));
                if(n==null||n.kind!=kind||!n.own(p)||!allowed(p,kind,"remove")||!worldGuardProtection.canModify(p,b)){denied(p);return true;}
                List<Block> unlink=List.of(b);
                if(DoubleChests.partnerNode(b)!=null){
                    Block mate=DoubleChests.reciprocal(b);
                    if(mate==null||catalog.blocks.get(Network.Node.of(mate))!=n||!worldGuardProtection.canModify(p,mate)||!DoubleChests.emptyHalf(b)||!DoubleChests.emptyHalf(mate)){denied(p);return true;}
                    unlink=List.of(b,mate);
                }
                for(Block node:unlink)if(node.getState() instanceof TileState tile){tile.getPersistentDataContainer().remove(golemKey(n));tile.getPersistentDataContainer().remove(cartKey(n));tile.getPersistentDataContainer().remove(depotKey(n));if(!tile.update()){tell(p,"Chest changed; retry.","Truhe wurde verändert; versuche es erneut.");return true;}}
                for(Block node:unlink)catalog.detach(Network.Node.of(node));structural();tell(p,"Node unlinked; group contents retained.","Verknüpfung entfernt; Gruppeninhalt bleibt erhalten.");return true;
            }
            if(sub.equals("overflow")){
                if(kind!=Network.Kind.CHEST||!allowed(p,kind,"members")||args.length<3){p.sendMessage("/cl overflow <source> -> <destination> | off <source>");return true;}
                if(args[1].equalsIgnoreCase("off")&&!Arrays.asList(args).contains("->")){
                    Network source=resolve(p,kind,CommandWords.join(args,2,args.length));
                    if(source==null||!source.owner.equals(p.getUniqueId())){denied(p);return true;}
                    catalog.setOverflow(source,null);
                }else {
                    int arrow=-1;for(int i=1;i<args.length;i++)if(args[i].equals("->")){if(arrow>=0)throw new IllegalArgumentException("Only one arrow allowed");arrow=i;}
                    if(arrow<2||arrow>=args.length-1){p.sendMessage("/cl overflow <source> -> <destination>");return true;}
                    Network source=resolve(p,kind,CommandWords.join(args,1,arrow)),target=resolve(p,kind,CommandWords.join(args,arrow+1,args.length));
                    if(source==null||target==null||!source.owner.equals(p.getUniqueId())||!target.owner.equals(p.getUniqueId())){denied(p);return true;}
                    catalog.setOverflow(source,target);
                }
                structural();tell(p,"Overflow updated.","Überlauf aktualisiert.");return true;
            }
            if(sub.equals("ingredients")){
                if(kind!=Network.Kind.CRAFT||args.length<3||!allowed(p,kind,"members")){p.sendMessage("/ac ingredients exact|choices <name>");return true;}
                Network n=resolve(p,kind,CommandWords.join(args,2,args.length));
                if(n==null||!n.own(p)){denied(p);return true;}
                if(args[1].equalsIgnoreCase("exact"))n.recipeVariants=null;
                else if(args[1].equalsIgnoreCase("choices")){
                    RecipeVariants.Binding binding=RecipeVariants.bind(n.recipe,p.getWorld());
                    if(!craftResultAllowed(binding.result())){denied(p);return true;}
                    n.recipeVariants=binding;
                }else{p.sendMessage("/ac ingredients exact|choices <name>");return true;}
                structural();tell(p,"Recipe ingredients: "+args[1],"Rezeptzutaten: "+args[1]);return true;
            }
            if(sub.equals("remainders")){
                if(kind!=Network.Kind.CRAFT||args.length<3||!allowed(p,kind,"members")){p.sendMessage("/ac remainders input|output <name>");return true;}
                Network n=resolve(p,kind,CommandWords.join(args,2,args.length));
                if(n==null||!n.owner.equals(p.getUniqueId())){denied(p);return true;}
                if(!args[1].equalsIgnoreCase("input")&&!args[1].equalsIgnoreCase("output")){p.sendMessage("/ac remainders input|output <name>");return true;}
                n.remaindersToOutput=args[1].equalsIgnoreCase("output");structural();
                tell(p,"Craft remainders: "+(n.remaindersToOutput?"output":"input first"),"Rezeptreste: "+(n.remaindersToOutput?"Ausgabe":"zuerst Eingabe"));return true;
            }
            if(sub.equals("batch")){
                if(kind!=Network.Kind.CRAFT||args.length<3||!allowed(p,kind,"members")){p.sendMessage("/ac batch <1-64> <name>");return true;}
                int amount=Network.validateMinimumCraftOutput(Integer.parseInt(args[1]));
                Network n=resolve(p,kind,CommandWords.join(args,2,args.length));
                if(n==null||!n.own(p)){denied(p);return true;}
                n.minimumCraftOutput=amount;structural();tell(p,"Minimum output per craft batch set to "+amount,"Mindestausgabe je Fertigungscharge: "+amount);return true;
            }
            if(sub.equals("member"))sub="members";
            if(sub.equals("setpublic"))sub="public";
            if(sub.equals("members")){
                if(args.length<3||!allowed(p,kind,"members")){denied(p);return true;}
                boolean listing=args[1].equalsIgnoreCase("list");
                if(args[1].equalsIgnoreCase("add-to-all")||args[1].equalsIgnoreCase("remove-from-all")){
                    if(args.length!=3){p.sendMessage("/"+label+" members add-to-all|remove-from-all <player>");return true;}
                    UUID id=playerId(args[2]);
                    if(id==null||id.equals(p.getUniqueId()))throw new IllegalArgumentException("Unknown player or own ID");
                    if(args[2].indexOf('-')>=0&&!id.toString().equalsIgnoreCase(args[2]))throw new IllegalArgumentException("Use a full canonical player UUID");
                    boolean adding=args[1].equalsIgnoreCase("add-to-all");
                    // This is a one-time direct grant/revoke across existing
                    // owned groups of the command's kind, never owner-wide
                    // trust, future networks or foreign groups.
                    List<Network> changed=catalog.groups.values().stream().filter(n->n.kind==kind&&n.owner.equals(p.getUniqueId()))
                            .filter(n->adding!=n.members.contains(id)).toList();
                    if(changed.isEmpty()){tell(p,"No direct membership changes needed.","Keine direkten Mitgliedschaften zu ändern.");return true;}
                    for(Network n:changed){if(adding)n.members.add(id);else n.members.remove(id);}
                    for(Network n:changed)closeRevoked(n);
                    structural();tell(p,"Updated "+changed.size()+" existing owned groups.","Direkte Mitgliedschaften in "+changed.size()+" vorhandenen eigenen Gruppen aktualisiert.");return true;
                }
                if(args[1].equalsIgnoreCase("add-many")||args[1].equalsIgnoreCase("remove-many")){
                    var selection=MembershipBatch.group(args);
                    Network n=resolve(p,kind,selection.group());if(n==null||!n.own(p)){denied(p);return true;}
                    Set<UUID> desired=MembershipBatch.plan(n.members,n.owner,selection.players(),this::playerId,args[1].equalsIgnoreCase("add-many"));
                    n.members.clear();n.members.addAll(desired);closeRevoked(n);structural();
                    tell(p,"Member batch updated.","Mehrere Mitgliedschaften aktualisiert.");return true;
                }
                if(!listing&&(!args[1].equalsIgnoreCase("add")&&!args[1].equalsIgnoreCase("remove")||args.length<4)){p.sendMessage("/"+label+" members <add|remove|list> <name> [player]");return true;}
                Network n=resolve(p,kind,CommandWords.join(args,2,listing?args.length:args.length-1));if(n==null||!n.own(p)){denied(p);return true;}
                if(listing){p.sendMessage("Members: "+n.members);return true;}
                UUID id=playerId(args[args.length-1]);if(id==null||id.equals(n.owner)){p.sendMessage("Unknown player or owner");return true;}
                if(args[1].equalsIgnoreCase("add")){if(!n.members.add(id)){tell(p,"Player is already a member.","Spieler ist bereits Mitglied.");return true;}}
                else if(args[1].equalsIgnoreCase("remove")){if(!n.members.remove(id)){tell(p,"Player is not a member.","Spieler ist kein Mitglied.");return true;}}
                else return true;
                closeRevoked(n);structural();p.sendMessage("Members updated.");return true;
            }
            if(args.length<2){p.sendMessage("/"+label+" help");return true;}
            CommandWords.Rename rename=null;
            Network n;
            if(sub.equals("rename")){
                if(!allowed(p,kind,"members")){denied(p);return true;}
                // Multiple existing prefixes are ambiguous: refuse rather than rename the wrong group.
                rename=CommandWords.rename(args,name->{Network candidate=resolve(p,kind,name);return candidate!=null&&candidate.own(p);});
                n=resolve(p,kind,rename.oldName());
            }else if(sub.equals("sort")||sub.equals("public")){
                if(args.length<3){p.sendMessage("/"+label+" "+sub+" <name> <value>");return true;}
                n=resolve(p,kind,CommandWords.join(args,1,args.length-1));
            }else n=resolve(p,kind,CommandWords.join(args,1,args.length));
            if(sub.equals("manage")){management(p,n,true);return true;}
            if(sub.equals("open")){
                if(n==null||!allowed(p,kind,"remote")||!access(p,n)){notFound(p);return true;}open(p,n,true);return true;
            }
            if(n==null||!n.own(p)){notFound(p);return true;}
            switch(sub){
                case "remove" -> {
                    if(!allowed(p,kind,"remove")){denied(p);return true;}
                    // Never destroy stored items or release a large inventory into the world.
                    if(n.inventory!=null&&!n.empty()){tell(p,"Empty this network before deleting it.","Leere das Netzwerk vollständig, bevor du es löschst.");return true;}
                    if(n.inventory!=null)for(var v:n.viewers())v.closeInventory();
                    catalog.delete(n);structural();
                }
                case "rename" -> {
                    if(!allowed(p,kind,"members")||args.length<3){denied(p);return true;}
                    String next=Network.validName(Objects.requireNonNull(rename).newName());
                    Network exists=catalog.find(n.owner,kind,next);if(exists!=null&&exists!=n)throw new IllegalArgumentException("Name already exists");
                    n.name=next;if(n.inventory!=null)for(var viewer:n.viewers())updateNetworkTitle(viewer.getOpenInventory(),n);structural();
                }
                case "public" -> {
                    if(!allowed(p,kind,"members")||(!args[args.length-1].equalsIgnoreCase("true")&&!args[args.length-1].equalsIgnoreCase("false"))){denied(p);return true;}
                    n.publiclyAccessible=Boolean.parseBoolean(args[args.length-1]);closeRevoked(n);structural();
                }
                case "sort" -> {
                    if(kind!=Network.Kind.CHEST||!allowed(p,kind,"sort")){denied(p);return true;}
                    n.sort=Network.Sort.valueOf(args[args.length-1].toUpperCase(Locale.ROOT));n.sortAll();structural();
                }
                default -> {p.sendMessage("/"+label+" help");return true;}
            }
            p.sendMessage("Network updated.");
        }catch(IllegalArgumentException ex){p.sendMessage("ChestFlow: "+ex.getMessage());}
        return true;
    }


    /** Validate only explicitly listed nodes in currently loaded chunks, without opening raw inventories.
     * The preview binds the exact physical block data as well as the resolved catalog. */
    private Map<String,String> migrationTopology(Catalog imported,CommandSender sender){
        Map<String,String> topology=new TreeMap<>();
        for(var e:imported.blocks.entrySet()){
            Network.Node node=e.getKey();Network network=e.getValue();Block block=node.loadedBlock();
            String invalid="Load the correct empty, unlocked legacy node to import safely: "+node.encode();
            if(block==null||!worldAllowed(block.getWorld()))throw new IllegalArgumentException(invalid);
            if(sender instanceof Player player&&!worldGuardProtection.canModify(player,block))
                throw new IllegalArgumentException("No build permission at legacy node: "+node.encode());
            if(network.kind==Network.Kind.CRAFT){
                if(block.getType()!=Material.CRAFTING_TABLE)throw new IllegalArgumentException(invalid);
            }else{
                var state=block.getState();
                if(!(state instanceof Chest||state instanceof Barrel)||!(state instanceof Container container)
                        ||container.isLocked()||!(state instanceof org.bukkit.loot.Lootable lootable)||lootable.getLootTable()!=null
                        ||!container.getSnapshotInventory().isEmpty())throw new IllegalArgumentException(invalid);
                if(state instanceof Chest){
                    if(!(block.getBlockData() instanceof org.bukkit.block.data.type.Chest data))
                        throw new IllegalArgumentException(invalid);
                    if(data.getType()!=org.bukkit.block.data.type.Chest.Type.SINGLE){
                        Block partner=doubleChests()?DoubleChests.reciprocal(block):null;
                        if(partner==null||imported.blocks.get(Network.Node.of(partner))!=network)
                            throw new IllegalArgumentException("Legacy double chest requires enabled reciprocal halves explicitly listed in the same group: "+node.encode());
                        // The other listed half is independently validated by this same loop, including raw stock,
                        // lock, loot, world restrictions and any applicable player build permission.
                    }
                }
            }
            topology.put(node.encode(),block.getBlockData().getAsString());
        }
        return Map.copyOf(topology);
    }

    private void migrate(CommandSender sender,boolean confirm){
        if(!sender.hasPermission("chestflow.admin.migrate")){denied(sender);return;}
        String actor=sender instanceof Player p?"player:"+p.getUniqueId():"console:"+sender.getName();
        long now=System.currentTimeMillis();
        migrationPreviews.values().removeIf(preview->preview.expires()<now);
        MigrationPreview preview=migrationPreviews.remove(actor);
        if(confirm&&preview==null){sender.sendMessage("Run /chestflow migrate first; a dry-run for this sender is required.");return;}
        if(getServer().getPluginManager().isPluginEnabled("ChestsPlusPlus")){sender.sendMessage("Disable the original plugin before importing.");return;}
        if(!catalog.groups.isEmpty()||!catalog.filterGroups.isEmpty()||!catalog.parties.isEmpty()||!catalog.trust.isEmpty()||catalog.legacyFingerprint!=null||catalog.lastRecoveryTransaction()!=null){sender.sendMessage("Import requires an empty, never-imported ChestFlow catalog.");return;}
        Path source=getDataFolder().toPath().getParent().resolve("ChestsPlusPlus").resolve("data").resolve("storage.yml");
        try{
            LegacyImport.Plan plan=LegacyImport.read(source);
            Map<String,String> topology=migrationTopology(plan.catalog(),sender);
            String finalSnapshot=plan.catalog().snapshot();
            Catalog verified=new Catalog();verified.loadSnapshot(finalSnapshot);
            if(!plan.catalog().sameState(verified))throw new IllegalArgumentException("Legacy state did not survive exact snapshot round-trip");
            if(!confirm){
                sender.sendMessage("Dry-run: "+plan.catalog().groups.size()+" groups, "+plan.catalog().blocks.size()+" nodes, "+plan.catalog().parties.size()+" parties. Source SHA-256 "+plan.fingerprint());
                for(String line:plan.report())sender.sendMessage(line);
                if(migrationPreviews.size()>=8)throw new IllegalArgumentException("Too many pending migration previews; retry when another preview expires");
                migrationPreviews.put(actor,new MigrationPreview(plan.fingerprint(),finalSnapshot,topology,now+600_000));
                sender.sendMessage("No data changed. Re-run /chestflow migrate confirm within ten minutes to import this exact preview. Keep an independent full server backup.");return;
            }
            Catalog previewState=new Catalog();previewState.loadSnapshot(preview.snapshot());
            if(!preview.sourceHash().equals(plan.fingerprint())||!previewState.sameState(verified)||!preview.physicalTopology().equals(topology))
                throw new IllegalArgumentException("Source, physical topology or resolved migration preview changed; run /chestflow migrate again");
            Path backup=getDataFolder().toPath().resolve("legacy-"+plan.fingerprint()+".yml");
            if(!Files.exists(backup))Files.write(backup,plan.original(),StandardOpenOption.CREATE_NEW);
            if(Files.size(backup)!=plan.original().length||!Arrays.equals(Files.readAllBytes(backup),plan.original()))throw new IllegalArgumentException("Backup does not match the source");
            if(!Files.isRegularFile(source)||Files.mismatch(source,backup)!=-1)throw new IllegalArgumentException("Source changed during migration; run another dry-run");
            try{store.flush(finalSnapshot);}catch(Exception ex){persistenceQuarantine(ex);throw ex;}
            catalog=verified;previous=verified.snapshot();depotEdges.clear();rebuild=true;dirty=false;migrationPreviews.clear();
            sender.sendMessage("Import completed. Original data was not modified; source copy stored in ChestFlow.");
        }catch(Exception e){getLogger().log(Level.WARNING,"Migration aborted safely",e);sender.sendMessage("Migration was not applied: "+e.getMessage());}
    }
    @Override public List<String> onTabComplete(CommandSender sender,Command cmd,String alias,String[] args){
        if(quarantined||!ready||args.length==0)return List.of();
        if(!(sender instanceof Player p))return List.of();List<String> candidates=new ArrayList<>();
        if(args.length==1)candidates.addAll(cmd.getName().equals("chestflow")?List.of("version","reload","trust","party","filter","migrate","help"):List.of("add","open","manage","menu","list","party","port","golem","cart","depot","furnace","hopper-rate","resize","pages","page","unlink","remove","rename","public","members","sort","batch","ingredients","remainders","overflow","help"));
        if(cmd.getName().equals("chestflow")&&getConfig().getBoolean("recovery.experimental-controlled-transfer",false)&&p.hasPermission("chestflow.experimental.transfer")){
            if(args.length==1)candidates.add("transfer");
            else if(args[0].equalsIgnoreCase("transfer")){
                if(args.length==2)candidates.addAll(List.of("deposit","withdraw"));
                else if(args.length==3){for(Network n:catalog.groups.values())if(n.kind==Network.Kind.CHEST&&n.owner.equals(p.getUniqueId()))candidates.add(n.id.toString());}
                else if(args.length==4)candidates.add("1");
                String prefix=args[args.length-1].toLowerCase(Locale.ROOT);
                return candidates.stream().filter(x->x.toLowerCase(Locale.ROOT).startsWith(prefix)).sorted().toList();
            }
        }
        if(args.length==2){
            if(args[0].equalsIgnoreCase("members")||args[0].equalsIgnoreCase("member"))candidates.addAll(List.of("add","remove","list","add-many","remove-many","add-to-all","remove-from-all"));
            else if(args[0].equalsIgnoreCase("trust"))candidates.addAll(List.of("add","remove","list","add-many","remove-many"));
            else if(args[0].equalsIgnoreCase("party"))candidates.addAll(List.of("create","invite","accept","leave","kick","delete","list","scope","grant","revoke","show","menu"));
            else if(args[0].equalsIgnoreCase("hopper-rate"))candidates.addAll(List.of("1","4","8","16","32","64"));
            else if(args[0].equalsIgnoreCase("resize")||args[0].equalsIgnoreCase("page"))for(int i=1;i<=configuredPageLimit();i++)candidates.add(Integer.toString(i));
            else if(args[0].equalsIgnoreCase("filter"))candidates.addAll(List.of("create","add","remove","show","list","delete","apply","clear","families","family"));
            else if(args[0].equalsIgnoreCase("furnace"))candidates.addAll(List.of("input","fuel","output","off","clear"));
            else if(args[0].equalsIgnoreCase("cart"))candidates.addAll(List.of("load","unload","off"));
            else if(args[0].equalsIgnoreCase("depot"))candidates.addAll(List.of("collect","dispense","off"));
            else if(args[0].equalsIgnoreCase("ingredients"))candidates.addAll(List.of("exact","choices"));
            else if(args[0].equalsIgnoreCase("remainders"))candidates.addAll(List.of("input","output"));
            else if(args[0].equalsIgnoreCase("batch"))candidates.addAll(List.of("1","4","16","32","64"));
            else {Network.Kind kind=cmd.getName().equals("autocraft")?Network.Kind.CRAFT:Network.Kind.CHEST;for(Network n:catalog.groups.values())if(n.kind==kind&&(args[0].equalsIgnoreCase("manage")?mayManage(p,n,true):access(p,n)))candidates.add(n.name);}
        }
        else if(args.length==3&&(args[0].equalsIgnoreCase("batch")||args[0].equalsIgnoreCase("ingredients")||args[0].equalsIgnoreCase("remainders"))){for(Network n:catalog.groups.values())if(n.kind==Network.Kind.CRAFT&&n.own(p))candidates.add(n.name);}
        else if(args.length==3&&(args[0].equalsIgnoreCase("cart")||args[0].equalsIgnoreCase("depot"))){for(Network n:catalog.groups.values())if(n.kind==Network.Kind.CHEST&&n.own(p))candidates.add(n.name);}
        else if(args.length==3&&args[0].equalsIgnoreCase("sort"))candidates.addAll(List.of("off","name","amount_asc","amount_desc"));
        else if(args.length==3&&args[0].equalsIgnoreCase("public"))candidates.addAll(List.of("true","false"));
        String prefix=args[args.length-1].toLowerCase(Locale.ROOT);return candidates.stream().filter(x->x.toLowerCase(Locale.ROOT).startsWith(prefix)).sorted().toList();
    }
}
