package de.exadious.chestflow;

import java.nio.file.*;
import java.security.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.configuration.serialization.ConfigurationSerialization;
import org.bukkit.inventory.*;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/** Independent, deliberately conservative reader for the documented v2 storage format.
 * Never writes to the original plugin directory. Unknown format or missing recipe aborts the whole import.
 */
final class LegacyImport {
    record Plan(Catalog catalog,String fingerprint,byte[] original,List<String> report) {}
    private LegacyImport(){}
    static Plan read(Path source) throws Exception {
        if(!Files.isRegularFile(source)||Files.size(source)>32_000_000)throw new IllegalArgumentException("Expected a v2 storage.yml under 32 MB");
        byte[] bytes=Files.readAllBytes(source);
        LoaderOptions options=new LoaderOptions();options.setAllowDuplicateKeys(false);options.setMaxAliasesForCollections(30);options.setCodePointLimit(32_000_000);options.setNestingDepthLimit(80);
        var root=map(new Yaml(new SafeConstructor(options)).load(new String(bytes,java.nio.charset.StandardCharsets.UTF_8)));
        var storage=map(root.get("chests++"));
        Catalog result=new Catalog();ArrayList<String> report=new ArrayList<>();
        importGroups(storage.get("chests"),Network.Kind.CHEST,result,report);
        importGroups(storage.get("autocraftingtables"),Network.Kind.CRAFT,result,report);
        if(storage.get("parties")!=null)for(var entry:map(storage.get("parties")).entrySet()){
            var partyStorage=map(entry.getValue());
            UUID owner=UUID.fromString(String.valueOf(partyStorage.getOrDefault("owner",entry.getKey())));
            var members=result.trust.computeIfAbsent(owner,k->new LinkedHashSet<>());
            if(partyStorage.get("ownedParties")!=null)for(Object party:map(partyStorage.get("ownedParties")).values())for(Object member:list(map(party).get("members")))members.add(UUID.fromString(member.toString()));
        }
        String digest=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        result.legacyFingerprint=digest;
        return new Plan(result,digest,bytes,List.copyOf(report));
    }
    private static void importGroups(Object raw,Network.Kind kind,Catalog out,List<String> report){
        if(raw==null)return;
        for(var outer:map(raw).entrySet()) {
            UUID owner=UUID.fromString(outer.getKey());
            // v2 groups are stored under owner UUID -> group name.
            for(var entry:map(outer.getValue()).entrySet()){
                Map<String,Object> fields=map(entry.getValue());
                UUID recorded=UUID.fromString(String.valueOf(fields.getOrDefault("playerUUID",outer.getKey())));
                if(!recorded.equals(owner))throw new IllegalArgumentException("Inconsistent owner UUID");
                String requested=entry.getKey(),name=Network.validName(requested);
                Network n=new Network(UUID.nameUUIDFromBytes(("chestflow:v2:"+kind+":"+owner+":"+name).getBytes(java.nio.charset.StandardCharsets.UTF_8)),owner,kind,name);
                n.publiclyAccessible=Boolean.TRUE.equals(fields.get("isPublic"));
                for(Object m:list(fields.get("members")))n.members.add(UUID.fromString(m.toString()));
                if(kind==Network.Kind.CHEST){
                    var items=list(fields.get("inventory")); if(items.size()>54)throw new IllegalArgumentException("Oversized legacy inventory "+name);
                    ItemStack[] slots=new ItemStack[54];for(int i=0;i<items.size();i++)slots[i]=decodeItem(items.get(i));n.inventory.setStorageContents(slots);
                    Object sort=fields.get("sortMethod");if(sort!=null)try{n.sort=Network.Sort.valueOf(sort.toString());}catch(IllegalArgumentException ex){report.add("Sort mode not mapped for "+name+": "+sort);}
                }else {
                    if(fields.get("recipe")!=null)n.recipe=decodeRecipe(map(fields.get("recipe")));
                }
                out.add(n);
                Object locations=fields.containsKey("locationInfo")?fields.get("locationInfo"):fields.get("locations");
                for(Object rawLoc:list(locations)){
                    Map<String,Object> wrapper=map(rawLoc);
                    Map<String,Object> loc=wrapper.containsKey("Location")?map(wrapper.get("Location")):wrapper;
                    String world=String.valueOf(loc.getOrDefault("world",loc.get("world_key")));
                    World w=Bukkit.getWorld(world);if(w==null){NamespacedKey key=NamespacedKey.fromString(world);if(key!=null)w=Bukkit.getWorld(key);}
                    if(w==null)throw new IllegalArgumentException("Missing world "+world+" for "+name);
                    Network.Node node=new Network.Node(w.getUID(),coordinate(loc,"x"),coordinate(loc,"y"),coordinate(loc,"z"));
                    out.attach(n,node);
                }
                report.add(kind+" "+name+": "+n.nodes.size()+" nodes, "+n.members.size()+" members");
            }
        }
    }
    private static int coordinate(Map<String,Object> loc,String k){Object o=loc.get(k);if(!(o instanceof Number n)||!Double.isFinite(n.doubleValue())||n.doubleValue()<Integer.MIN_VALUE||n.doubleValue()>Integer.MAX_VALUE)throw new IllegalArgumentException("Invalid "+k+" coordinate");return (int)Math.floor(n.doubleValue());}
    static ItemStack decodeItem(Object obj){
        if(obj==null)return null;
        Map<String,Object> fields=map(obj);
        Object alias=fields.get("==");
        if(alias!=null&&!String.valueOf(alias).equals("org.bukkit.inventory.ItemStack"))throw new IllegalArgumentException("Unknown item alias "+alias);
        Map<String,Object> normalized=new LinkedHashMap<>();
        for(var e:fields.entrySet())if(!e.getKey().equals("=="))normalized.put(e.getKey(),normalizeMeta(e.getValue()));
        ItemStack item=ItemStack.deserialize(normalized);
        if(item==null||item.getAmount()<1||item.isEmpty())throw new IllegalArgumentException("Invalid legacy item");
        return item;
    }
    private static Object normalizeMeta(Object o){
        if(o instanceof Map<?,?> raw){
            Map<String,Object> x=new LinkedHashMap<>();for(var e:map(raw).entrySet())x.put(e.getKey(),normalizeMeta(e.getValue()));
            Object alias=x.get("==");if(alias==null)return x;
            if(!Set.of("ItemMeta","org.bukkit.Color","org.bukkit.FireworkEffect","org.bukkit.attribute.AttributeModifier","org.bukkit.potion.PotionEffect","org.bukkit.block.banner.Pattern","org.bukkit.inventory.meta.trim.ArmorTrim","org.bukkit.inventory.ItemStack").contains(alias.toString()))throw new IllegalArgumentException("Unknown serialized metadata "+alias);
            Object result=ConfigurationSerialization.deserializeObject(x);
            if(result==null)throw new IllegalArgumentException("Metadata deserialization failed: "+alias);
            return result;
        }
        if(o instanceof List<?> list)return list.stream().map(LegacyImport::normalizeMeta).toList();
        return o;
    }
    private static ItemStack[] decodeRecipe(Map<String,Object> recipe){
        var items=list(recipe.get("items"));
        ItemStack[] slots=new ItemStack[9];
        if(!items.isEmpty()){
            if(items.size()>9)throw new IllegalArgumentException("Oversized recipe");
            for(int i=0;i<items.size();i++){ItemStack decoded=decodeItem(items.get(i));if(decoded!=null)slots[i]=InventoryOps.withAmount(decoded,1);}
            return slots;
        }
        NamespacedKey key=NamespacedKey.fromString(recipe.get("namespace")+":"+recipe.get("key"));
        Recipe r=key==null?null:Bukkit.getRecipe(key);
        if(r instanceof ShapedRecipe shaped){
            String[] shape=shaped.getShape();var choices=shaped.getChoiceMap();
            for(int y=0;y<shape.length;y++)for(int x=0;x<shape[y].length();x++){
                RecipeChoice choice=choices.get(shape[y].charAt(x));if(choice!=null)slots[y*3+x]=choiceSample(choice);
            }
        }else if(r instanceof ShapelessRecipe shapeless){
            int i=0;for(RecipeChoice choice:shapeless.getChoiceList()){if(i>=9)throw new IllegalArgumentException("Oversized recipe");slots[i++]=choiceSample(choice);}
        }else throw new IllegalArgumentException("Recipe not available or dynamic: "+key);
        return slots;
    }
    private static ItemStack choiceSample(RecipeChoice c){
        if(c instanceof RecipeChoice.MaterialChoice m)return new ItemStack(m.getChoices().getFirst(),1);
        if(c instanceof RecipeChoice.ExactChoice e)return InventoryOps.withAmount(e.getChoices().getFirst(),1);
        throw new IllegalArgumentException("Unsupported recipe choice");
    }
    private static List<?> list(Object o){if(o==null)return List.of();if(o instanceof List<?> l)return l;throw new IllegalArgumentException("Expected list");}
    private static Map<String,Object> map(Object o){
        if(!(o instanceof Map<?,?> m))throw new IllegalArgumentException("Expected map");
        Map<String,Object> result=new LinkedHashMap<>();
        for(var e:m.entrySet())result.put(String.valueOf(e.getKey()),e.getValue());return result;
    }
}
