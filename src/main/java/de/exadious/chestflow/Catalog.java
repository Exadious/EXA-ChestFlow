package de.exadious.chestflow;

import java.nio.file.*;
import java.util.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

final class Catalog {
    String legacyFingerprint;
    final Map<UUID,Party> parties=new LinkedHashMap<>();
    final Map<UUID,Network> groups=new LinkedHashMap<>();
    final Map<Network.Node,Network> blocks=new HashMap<>();
    final Map<UUID,Set<UUID>> trust=new HashMap<>();
    boolean partyAccess(UUID owner,UUID viewer){return parties.values().stream().anyMatch(p->p.owner.equals(owner)&&p.members.contains(viewer));}
    Party party(UUID owner,String name){return parties.values().stream().filter(p->p.owner.equals(owner)&&p.name.equalsIgnoreCase(name)).findFirst().orElse(null);}
    Network find(UUID owner,Network.Kind kind,String name){
        for(Network g:groups.values())if(g.owner.equals(owner)&&g.kind==kind&&g.name.equalsIgnoreCase(name))return g;
        return null;
    }
    void add(Network n){if(groups.putIfAbsent(n.id,n)!=null)throw new IllegalArgumentException("Duplicate group");}
    void attach(Network n,Network.Node node){
        if(blocks.putIfAbsent(node,n)!=null)throw new IllegalArgumentException("Block already linked");
        n.nodes.add(node);
    }
    void detach(Network.Node node){Network n=blocks.remove(node);if(n!=null)n.nodes.remove(node);}
    void delete(Network n){for(Network.Node node:new ArrayList<>(n.nodes))detach(node);groups.remove(n.id);}
    private static ItemStack[] array(List<?> l,int expected){
        if(l==null)return new ItemStack[expected];
        if(l.size()!=expected)throw new IllegalArgumentException("Unexpected inventory length "+l.size());
        ItemStack[] x=new ItemStack[expected];
        for(int i=0;i<expected;i++){Object v=l.get(i);if(v!=null&&!(v instanceof ItemStack))throw new IllegalArgumentException("Invalid item");if(v instanceof ItemStack it)x[i]=it.clone();}
        return x;
    }
    void load(Path path)throws Exception{
        if(!Files.exists(path))return;
        YamlConfiguration y=new YamlConfiguration();y.load(path.toFile());
        if(y.getInt("format",-1)!=1)throw new IllegalArgumentException("Unknown state format");
        legacyFingerprint=y.getString("legacy-fingerprint");
        ConfigurationSection section=y.getConfigurationSection("networks");
        if(section!=null)for(String key:section.getKeys(false)){
            String at="networks."+key+".";
            Network n=new Network(UUID.fromString(key),UUID.fromString(Objects.requireNonNull(y.getString(at+"owner"))),Network.Kind.valueOf(y.getString(at+"kind")),Network.validName(y.getString(at+"name")));
            if(find(n.owner,n.kind,n.name)!=null)throw new IllegalArgumentException("Duplicate network name");
            n.publiclyAccessible=y.getBoolean(at+"public");n.sort=Network.Sort.valueOf(y.getString(at+"sort","OFF"));
            for(String member:y.getStringList(at+"members"))n.members.add(UUID.fromString(member));
            if(n.kind==Network.Kind.CHEST)n.inventory.setStorageContents(array(y.getList(at+"items"),54));
            else {n.recipe=array(y.getList(at+"recipe"),9);String batch=at+"min-craft-output";if(y.contains(batch)&&!y.isInt(batch))throw new IllegalArgumentException("Invalid craft batch threshold");n.minimumCraftOutput=Network.validateMinimumCraftOutput(y.getInt(batch,1));}
            add(n);for(String p:y.getStringList(at+"nodes"))attach(n,Network.Node.decode(p));
        }
        ConfigurationSection ps=y.getConfigurationSection("parties");
        if(ps!=null)for(String id:ps.getKeys(false)){String at="parties."+id+".";Party p=new Party(UUID.fromString(id),UUID.fromString(y.getString(at+"owner")),y.getString(at+"name"));if(party(p.owner,p.name)!=null)throw new IllegalArgumentException("Duplicate party");for(String member:y.getStringList(at+"members"))p.members.add(UUID.fromString(member));for(String invite:y.getStringList(at+"invites"))p.invites.add(UUID.fromString(invite));parties.put(p.id,p);}
        ConfigurationSection t=y.getConfigurationSection("trust");
        if(t!=null)for(String k:t.getKeys(false)){
            Set<UUID> ids=new LinkedHashSet<>();for(String v:t.getStringList(k))ids.add(UUID.fromString(v));
            trust.put(UUID.fromString(k),ids);
        }
    }
    String snapshot(){
        YamlConfiguration y=new YamlConfiguration(); y.set("format",1);if(legacyFingerprint!=null)y.set("legacy-fingerprint",legacyFingerprint); y.createSection("networks"); y.createSection("trust"); y.createSection("parties");
        for(Network n:groups.values()){
            String at="networks."+n.id+".";
            y.set(at+"owner",n.owner.toString());y.set(at+"kind",n.kind.name());y.set(at+"name",n.name);
            y.set(at+"public",n.publiclyAccessible);y.set(at+"sort",n.sort.name());
            y.set(at+"members",n.members.stream().map(UUID::toString).toList());
            y.set(at+"nodes",n.nodes.stream().map(Network.Node::encode).toList());
            if(n.kind==Network.Kind.CRAFT)y.set(at+"min-craft-output",n.minimumCraftOutput);
            y.set(at+(n.kind==Network.Kind.CHEST?"items":"recipe"),Arrays.asList(InventoryOps.copy(n.kind==Network.Kind.CHEST?n.inventory.getStorageContents():n.recipe)));
        }
        for(Party p:parties.values()){String at="parties."+p.id+".";y.set(at+"owner",p.owner.toString());y.set(at+"name",p.name);y.set(at+"members",p.members.stream().map(UUID::toString).toList());y.set(at+"invites",p.invites.stream().map(UUID::toString).toList());}
        for(var e:trust.entrySet())y.set("trust."+e.getKey(),e.getValue().stream().map(UUID::toString).toList());
        return y.saveToString();
    }
}
