package de.exadious.chestflow;

import java.nio.file.*;
import java.util.*;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

final class Catalog {
    String legacyFingerprint;
    // Format 2 binds the last storage-side transaction identity to the same
    // snapshot as its contents. It does not assert that a player save committed.
    private UUID lastRecoveryTransaction;
    UUID lastRecoveryTransaction(){return lastRecoveryTransaction;}
    void recordRecoveryTransaction(UUID id){
        Objects.requireNonNull(id,"Recovery transaction ID");
        if(id.equals(lastRecoveryTransaction))throw new IllegalArgumentException("Recovery transaction ID already recorded");
        lastRecoveryTransaction=id;
    }
    final Map<UUID,Party> parties=new LinkedHashMap<>();
    final Map<UUID,FilterGroup> filterGroups=new LinkedHashMap<>();
    final Map<UUID,Network> groups=new LinkedHashMap<>();
    final Map<Network.Node,Network> blocks=new HashMap<>();
    final Map<UUID,Set<UUID>> trust=new HashMap<>();
    boolean partyAccess(Network network,UUID viewer){return groups.get(network.id)==network&&parties.values().stream().anyMatch(p->p.allows(network,viewer));}
    void partyGrant(Party party,Network network,boolean allow){
        if(parties.get(party.id)!=party||groups.get(network.id)!=network||!party.owner.equals(network.owner))throw new IllegalArgumentException("Only your own networks may be shared to this party");
        if(party.scope!=Party.Scope.SELECTED)throw new IllegalArgumentException("Set party scope to selected first");
        if(allow)party.networks.add(network.id);else party.networks.remove(network.id);
    }
    Party party(UUID owner,String name){return parties.values().stream().filter(p->p.owner.equals(owner)&&p.name.equalsIgnoreCase(name)).findFirst().orElse(null);}
    Network find(UUID owner,Network.Kind kind,String name){
        for(Network g:groups.values())if(g.owner.equals(owner)&&g.kind==kind&&g.name.equalsIgnoreCase(name))return g;
        return null;
    }
    FilterGroup filterGroup(UUID owner,String name){return filterGroups.values().stream().filter(g->g.owner.equals(owner)&&g.name.equalsIgnoreCase(name)).findFirst().orElse(null);}
    void addFilterGroup(FilterGroup g){
        if(filterGroup(g.owner,g.name)!=null||filterGroups.containsKey(g.id))throw new IllegalArgumentException("Duplicate filter group");
        if(filterGroups.values().stream().filter(x->x.owner.equals(g.owner)).count()>=FilterGroup.MAX_GROUPS)throw new IllegalArgumentException("Filter group limit reached");
        filterGroups.put(g.id,g);
    }
    void setOverflow(Network source,Network target){
        if(groups.get(source.id)!=source||source.kind!=Network.Kind.CHEST)throw new IllegalArgumentException("Invalid overflow source");
        if(target==null){source.overflow=null;return;}
        if(groups.get(target.id)!=target||target.kind!=Network.Kind.CHEST||!source.owner.equals(target.owner))throw new IllegalArgumentException("Overflow must target your own chest network");
        Set<UUID> seen=new HashSet<>();seen.add(source.id);
        for(Network next=target;next!=null;next=next.overflow==null?null:groups.get(next.overflow)){
            if(!seen.add(next.id))throw new IllegalArgumentException("Overflow cycle");
            if(next.overflow!=null&&(!groups.containsKey(next.overflow)||groups.get(next.overflow).kind!=Network.Kind.CHEST||!source.owner.equals(groups.get(next.overflow).owner)))throw new IllegalArgumentException("Invalid overflow chain");
        }
        source.overflow=target.id;
    }
    void add(Network n){if(groups.putIfAbsent(n.id,n)!=null)throw new IllegalArgumentException("Duplicate group");}
    void attach(Network n,Network.Node node){
        if(blocks.putIfAbsent(node,n)!=null)throw new IllegalArgumentException("Block already linked");
        n.nodes.add(node);
    }
    void detach(Network.Node node){Network n=blocks.remove(node);if(n!=null)n.nodes.remove(node);}
    void delete(Network n){for(Network.Node node:new ArrayList<>(n.nodes))detach(node);groups.remove(n.id);for(Network other:groups.values())if(n.id.equals(other.overflow))other.overflow=null;for(Party party:parties.values())party.networks.remove(n.id);}
    private static ItemStack[] array(List<?> l,int expected){
        if(l==null)return new ItemStack[expected];
        if(l.size()!=expected)throw new IllegalArgumentException("Unexpected inventory length "+l.size());
        ItemStack[] x=new ItemStack[expected];
        for(int i=0;i<expected;i++){Object v=l.get(i);if(v!=null&&!(v instanceof ItemStack))throw new IllegalArgumentException("Invalid item");if(v instanceof ItemStack it)x[i]=it.clone();}
        return x;
    }
    void load(Path path)throws Exception{
        if(!Files.exists(path))return;
        YamlConfiguration y=new YamlConfiguration();y.load(path.toFile());load(y);
    }
    void loadSnapshot(String snapshot)throws Exception{
        YamlConfiguration y=new YamlConfiguration();y.loadFromString(snapshot);load(y);
    }
    private void load(YamlConfiguration y)throws Exception{
        if(!y.isInt("format"))throw new IllegalArgumentException("Unknown state format");
        int format=y.getInt("format");
        if(format!=1&&format!=2)throw new IllegalArgumentException("Unknown state format");
        if(format==1){
            if(y.contains("last-recovery-transaction"))throw new IllegalArgumentException("Unexpected recovery marker in format 1");
            lastRecoveryTransaction=null;
        }else{
            if(!y.isString("last-recovery-transaction"))throw new IllegalArgumentException("Missing format 2 recovery transaction ID");
            String raw=y.getString("last-recovery-transaction");
            UUID id=UUID.fromString(Objects.requireNonNull(raw));
            if(!id.toString().equals(raw))throw new IllegalArgumentException("Non-canonical recovery transaction ID");
            lastRecoveryTransaction=id;
        }
        legacyFingerprint=y.getString("legacy-fingerprint");
        ConfigurationSection section=y.getConfigurationSection("networks");
        if(section!=null)for(String key:section.getKeys(false)){
            String at="networks."+key+".";
            Network n=new Network(UUID.fromString(key),UUID.fromString(Objects.requireNonNull(y.getString(at+"owner"))),Network.Kind.valueOf(y.getString(at+"kind")),Network.validName(y.getString(at+"name")));
            if(find(n.owner,n.kind,n.name)!=null)throw new IllegalArgumentException("Duplicate network name");
            n.publiclyAccessible=y.getBoolean(at+"public");n.sort=Network.Sort.valueOf(y.getString(at+"sort","OFF"));
            for(String member:y.getStringList(at+"members"))n.members.add(UUID.fromString(member));
            if(n.kind==Network.Kind.CHEST){
                String count=at+"pages";if(y.contains(count)&&!y.isInt(count))throw new IllegalArgumentException("Invalid storage page count");
                String rate=at+"hopper-rate";if(y.contains(rate)&&!y.isInt(rate))throw new IllegalArgumentException("Invalid hopper rate");n.hopperRate=Network.validateHopperRate(y.getInt(rate,1));
                n.resize(y.getInt(count,1));if(n.pageCount()>1&&!y.isList(at+"items"))throw new IllegalArgumentException("Missing paginated inventory");n.setContents(array(y.getList(at+"items"),Network.PAGE_SIZE*n.pageCount()));
            }
            else {n.recipe=array(y.getList(at+"recipe"),9);String batch=at+"min-craft-output";if(y.contains(batch)&&!y.isInt(batch))throw new IllegalArgumentException("Invalid craft batch threshold");n.minimumCraftOutput=Network.validateMinimumCraftOutput(y.getInt(batch,1));
                String remainders=at+"remainders-to-output";if(y.contains(remainders)&&!y.isBoolean(remainders))throw new IllegalArgumentException("Invalid craft remainder policy");
                n.remaindersToOutput=y.getBoolean(remainders,false);
                String variantKey=at+"recipe-variant-key",variantResult=at+"recipe-variant-result";
                if(y.contains(variantKey)||y.contains(variantResult)){
                    if(!y.isString(variantKey)||!y.isItemStack(variantResult))throw new IllegalArgumentException("Invalid recipe variant binding");
                    org.bukkit.NamespacedKey recipeKey=org.bukkit.NamespacedKey.fromString(y.getString(variantKey));
                    if(recipeKey==null)throw new IllegalArgumentException("Invalid recipe variant key");
                    n.recipeVariants=new RecipeVariants.Binding(recipeKey,y.getItemStack(variantResult));
                }
            }
            if(y.contains(at+"overflow")){if(n.kind!=Network.Kind.CHEST||!y.isString(at+"overflow"))throw new IllegalArgumentException("Invalid overflow");n.overflow=UUID.fromString(y.getString(at+"overflow"));}
            add(n);for(String p:y.getStringList(at+"nodes"))attach(n,Network.Node.decode(p));
        }
        for(Network n:groups.values())if(n.overflow!=null){Network target=groups.get(n.overflow);if(target==null)throw new IllegalArgumentException("Missing overflow target");setOverflow(n,target);}
        ConfigurationSection fs=y.getConfigurationSection("filter-groups");
        if(y.contains("filter-groups")&&fs==null)throw new IllegalArgumentException("Invalid filter group section");
        if(fs!=null)for(String id:fs.getKeys(false)){
            String at="filter-groups."+id+".";
            FilterGroup g=new FilterGroup(UUID.fromString(id),UUID.fromString(y.getString(at+"owner")),y.getString(at+"name"));
            if(!y.isList(at+"materials"))throw new IllegalArgumentException("Invalid filter group materials");
            for(Object entry:y.getList(at+"materials")){if(!(entry instanceof String item))throw new IllegalArgumentException("Invalid material");g.add(FilterGroup.material(item));}
            addFilterGroup(g);
        }
        ConfigurationSection ps=y.getConfigurationSection("parties");
        if(ps!=null)for(String id:ps.getKeys(false)){String at="parties."+id+".";Party p=new Party(UUID.fromString(id),UUID.fromString(y.getString(at+"owner")),y.getString(at+"name"));if(party(p.owner,p.name)!=null)throw new IllegalArgumentException("Duplicate party");for(String member:y.getStringList(at+"members"))p.members.add(UUID.fromString(member));for(String invite:y.getStringList(at+"invites"))p.invites.add(UUID.fromString(invite));
            if(y.contains(at+"scope")&&!y.isString(at+"scope"))throw new IllegalArgumentException("Invalid party scope");
            p.scope=Party.Scope.valueOf(y.getString(at+"scope","ALL"));
            if(y.contains(at+"networks")&&!y.isList(at+"networks"))throw new IllegalArgumentException("Invalid scoped party networks");
            if(y.isList(at+"networks"))for(Object value:y.getList(at+"networks")){
                if(!(value instanceof String idText))throw new IllegalArgumentException("Invalid scoped party network ID");
                UUID networkId=UUID.fromString(idText);Network n=groups.get(networkId);
                if(n==null||!n.owner.equals(p.owner))throw new IllegalArgumentException("Invalid scoped party network");
                p.networks.add(networkId);
            }
            parties.put(p.id,p);}
        ConfigurationSection t=y.getConfigurationSection("trust");
        if(t!=null)for(String k:t.getKeys(false)){
            Set<UUID> ids=new LinkedHashSet<>();for(String v:t.getStringList(k))ids.add(UUID.fromString(v));
            trust.put(UUID.fromString(k),ids);
        }
    }
    /** Equality of all stored fields and actual item stacks, independent of YAML key order. */
    boolean sameState(Catalog other){
        if(!Objects.equals(legacyFingerprint,other.legacyFingerprint)||!Objects.equals(lastRecoveryTransaction,other.lastRecoveryTransaction)||!groups.keySet().equals(other.groups.keySet())
                ||!parties.keySet().equals(other.parties.keySet())||!filterGroups.keySet().equals(other.filterGroups.keySet())
                ||!trust.equals(other.trust)||!blocks.keySet().equals(other.blocks.keySet()))return false;
        for(var entry:groups.entrySet()){
            Network a=entry.getValue(),b=other.groups.get(entry.getKey());
            if(!a.owner.equals(b.owner)||a.kind!=b.kind||!a.name.equals(b.name)||a.publiclyAccessible!=b.publiclyAccessible
                    ||a.sort!=b.sort||!a.members.equals(b.members)||!a.nodes.equals(b.nodes)||a.pageCount()!=b.pageCount()
                    ||a.hopperRate!=b.hopperRate||!Objects.equals(a.overflow,b.overflow)||a.minimumCraftOutput!=b.minimumCraftOutput||a.remaindersToOutput!=b.remaindersToOutput
                    ||!Objects.equals(a.recipeVariants,b.recipeVariants))return false;
            if(a.kind==Network.Kind.CHEST&&!Arrays.equals(InventoryOps.copy(a.contents()),InventoryOps.copy(b.contents())))return false;
            if(a.kind==Network.Kind.CRAFT&&!Arrays.equals(InventoryOps.copy(a.recipe),InventoryOps.copy(b.recipe)))return false;
        }
        for(var entry:blocks.entrySet())if(!entry.getValue().id.equals(other.blocks.get(entry.getKey()).id))return false;
        for(var entry:parties.entrySet()){
            Party a=entry.getValue(),b=other.parties.get(entry.getKey());
            if(!a.owner.equals(b.owner)||!a.name.equals(b.name)||a.scope!=b.scope||!a.members.equals(b.members)||!a.invites.equals(b.invites)||!a.networks.equals(b.networks))return false;
        }
        for(var entry:filterGroups.entrySet()){
            FilterGroup a=entry.getValue(),b=other.filterGroups.get(entry.getKey());
            if(!a.owner.equals(b.owner)||!a.name.equals(b.name)||!a.materials.equals(b.materials))return false;
        }
        return true;
    }
    String snapshot(){return snapshotWithRecoveryMarker(lastRecoveryTransaction);}
    /** Detached resolution proof only; does not mutate the catalog marker. */
    String snapshotWithRecoveryMarker(UUID marker){
        YamlConfiguration y=new YamlConfiguration(); y.set("format",marker==null?1:2);if(marker!=null)y.set("last-recovery-transaction",marker.toString());if(legacyFingerprint!=null)y.set("legacy-fingerprint",legacyFingerprint); y.createSection("networks"); y.createSection("trust"); y.createSection("parties");y.createSection("filter-groups");
        for(Network n:groups.values()){
            String at="networks."+n.id+".";
            y.set(at+"owner",n.owner.toString());y.set(at+"kind",n.kind.name());y.set(at+"name",n.name);
            y.set(at+"public",n.publiclyAccessible);y.set(at+"sort",n.sort.name());
            y.set(at+"members",n.members.stream().map(UUID::toString).toList());
            y.set(at+"nodes",n.nodes.stream().map(Network.Node::encode).toList());
            if(n.overflow!=null)y.set(at+"overflow",n.overflow.toString());
            if(n.kind==Network.Kind.CRAFT){y.set(at+"min-craft-output",n.minimumCraftOutput);if(n.remaindersToOutput)y.set(at+"remainders-to-output",true);if(n.recipeVariants!=null){y.set(at+"recipe-variant-key",n.recipeVariants.key().toString());y.set(at+"recipe-variant-result",n.recipeVariants.result());}}else {y.set(at+"pages",n.pageCount());y.set(at+"hopper-rate",n.hopperRate);}
            y.set(at+(n.kind==Network.Kind.CHEST?"items":"recipe"),Arrays.asList(InventoryOps.copy(n.kind==Network.Kind.CHEST?n.contents():n.recipe)));
        }
        for(FilterGroup g:filterGroups.values()){String at="filter-groups."+g.id+".";y.set(at+"owner",g.owner.toString());y.set(at+"name",g.name);y.set(at+"materials",g.materials.stream().map(Material::name).toList());}
        for(Party p:parties.values()){String at="parties."+p.id+".";y.set(at+"owner",p.owner.toString());y.set(at+"name",p.name);y.set(at+"members",p.members.stream().map(UUID::toString).toList());y.set(at+"invites",p.invites.stream().map(UUID::toString).toList());y.set(at+"scope",p.scope.name());y.set(at+"networks",p.networks.stream().map(UUID::toString).toList());}
        for(var e:trust.entrySet())y.set("trust."+e.getKey(),e.getValue().stream().map(UUID::toString).toList());
        return y.saveToString();
    }
}
