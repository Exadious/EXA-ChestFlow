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
        byte[] bytes;try(var stream=Files.newInputStream(source)){bytes=stream.readNBytes(32_000_001);}
        if(bytes.length>32_000_000)throw new IllegalArgumentException("Expected a v2 storage.yml under 32 MB");
        LoaderOptions options=new LoaderOptions();options.setAllowDuplicateKeys(false);options.setMaxAliasesForCollections(30);options.setCodePointLimit(32_000_000);options.setNestingDepthLimit(80);
        var root=map(new Yaml(new SafeConstructor(options)).load(new String(bytes,java.nio.charset.StandardCharsets.UTF_8)));
        fields(root,"legacy root","chests++");
        var storage=map(root.get("chests++"));fields(storage,"legacy storage","==","chests","autocraftingtables","parties");alias(storage,"ConfigStorage");
        if(!storage.containsKey("chests")&&!storage.containsKey("autocraftingtables")&&!storage.containsKey("parties"))throw new IllegalArgumentException("No recognized legacy storage sections");
        Catalog result=new Catalog();ArrayList<String> report=new ArrayList<>();
        importGroups(storage.get("chests"),Network.Kind.CHEST,result,report);
        importGroups(storage.get("autocraftingtables"),Network.Kind.CRAFT,result,report);
        if(storage.get("parties")!=null)for(var entry:map(storage.get("parties")).entrySet()){
            var partyStorage=map(entry.getValue());alias(partyStorage,"PlayerPartyStorage");
            fields(partyStorage,"legacy party owner","==","owner","ownedParties");
            UUID owner=UUID.fromString(entry.getKey());
            if(partyStorage.containsKey("owner")&&!owner.equals(uuid(partyStorage.get("owner"))))throw new IllegalArgumentException("Inconsistent legacy party owner");
            if(partyStorage.get("ownedParties")!=null)for(var named:map(partyStorage.get("ownedParties")).entrySet()){
                Map<String,Object> fields=map(named.getValue());alias(fields,"PlayerParty");fields(fields,"legacy party","==","owner","partyName","members");
                String name=Network.validName(named.getKey());
                if(fields.containsKey("owner")&&!owner.equals(uuid(fields.get("owner"))))throw new IllegalArgumentException("Inconsistent party owner");
                if(fields.containsKey("partyName")&&!name.equals(Network.validName(string(fields.get("partyName")))))throw new IllegalArgumentException("Conflicting party name");
                if(result.party(owner,name)!=null)throw new IllegalArgumentException("Duplicate legacy party name");
                Party party=new Party(UUID.nameUUIDFromBytes(("chestflow:v2:party:"+owner+":"+name).getBytes(java.nio.charset.StandardCharsets.UTF_8)),owner,name);
                for(Object member:list(fields.get("members")))party.members.add(uuid(member));
                result.parties.put(party.id,party);
                report.add("Party "+name+": "+party.members.size()+" members, all owner networks");
            }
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
                alias(fields,kind==Network.Kind.CHEST?"ChestLinkStorage":"AutoCraftingStorage");
                if(kind==Network.Kind.CHEST)fields(fields,"legacy chest","==","playerUUID","isPublic","members","inventory","locationInfo","locations","sortMethod","inventoryName");
                else fields(fields,"legacy crafter","==","playerUUID","isPublic","members","recipe","locationInfo","locations","identifier");
                UUID recorded=UUID.fromString(String.valueOf(fields.getOrDefault("playerUUID",outer.getKey())));
                if(!recorded.equals(owner))throw new IllegalArgumentException("Inconsistent owner UUID");
                String requested=entry.getKey(),name=Network.validName(requested);
                String nameField=kind==Network.Kind.CHEST?"inventoryName":"identifier";
                if(fields.containsKey(nameField)&&!name.equals(Network.validName(string(fields.get(nameField)))))throw new IllegalArgumentException("Conflicting legacy group name");
                Network n=new Network(UUID.nameUUIDFromBytes(("chestflow:v2:"+kind+":"+owner+":"+name).getBytes(java.nio.charset.StandardCharsets.UTF_8)),owner,kind,name);
                if(fields.containsKey("isPublic")&&!(fields.get("isPublic") instanceof Boolean))throw new IllegalArgumentException("Invalid legacy public flag");
                n.publiclyAccessible=Boolean.TRUE.equals(fields.get("isPublic"));
                for(Object m:list(fields.get("members")))n.members.add(uuid(m));
                if(kind==Network.Kind.CHEST){
                    if(!fields.containsKey("inventory")||!(fields.get("inventory") instanceof List<?>))throw new IllegalArgumentException("Missing legacy chest inventory "+name);
                    var items=list(fields.get("inventory")); if(items.size()>54)throw new IllegalArgumentException("Oversized legacy inventory "+name);
                    ItemStack[] slots=new ItemStack[54];for(int i=0;i<items.size();i++)slots[i]=decodeItem(items.get(i));n.inventory.setStorageContents(slots);if(!Arrays.equals(InventoryOps.copy(slots),InventoryOps.copy(n.inventory.getStorageContents())))throw new IllegalArgumentException("Legacy inventory cannot be preserved exactly: "+name);
                    Object sort=fields.get("sortMethod");if(sort!=null)n.sort=Network.Sort.valueOf(string(sort));
                }else {
                    if(fields.get("recipe")!=null)n.recipe=decodeRecipe(map(fields.get("recipe")));
                }
                out.add(n);
                if(fields.containsKey("locationInfo")&&fields.containsKey("locations")&&!Objects.equals(fields.get("locationInfo"),fields.get("locations")))throw new IllegalArgumentException("Conflicting legacy location lists for "+name);
                Object locations=fields.containsKey("locationInfo")?fields.get("locationInfo"):fields.get("locations");
                for(Object rawLoc:list(locations)){
                    Map<String,Object> wrapper=map(rawLoc);
                    if(wrapper.containsKey("Location")){alias(wrapper,"LocationInfo");fields(wrapper,"legacy node wrapper","==","Location");}
                    Map<String,Object> loc=wrapper.containsKey("Location")?map(wrapper.get("Location")):wrapper;
                    alias(loc,"org.bukkit.Location");fields(loc,"legacy node location","==","world","world_key","x","y","z","pitch","yaw");
                    String world=string(loc.getOrDefault("world",loc.get("world_key")));
                    World w=Bukkit.getWorld(world);if(w==null){NamespacedKey key=NamespacedKey.fromString(world);if(key!=null)w=Bukkit.getWorld(key);}
                    if(w==null)throw new IllegalArgumentException("Missing world "+world+" for "+name);
                    Network.Node node=new Network.Node(w.getUID(),coordinate(loc,"x"),coordinate(loc,"y"),coordinate(loc,"z"));
                    out.attach(n,node);
                }
                if(kind==Network.Kind.CRAFT&&fields.get("recipe")!=null){
                    Map<String,Object> recipe=map(fields.get("recipe"));
                    if(recipe.containsKey("namespace")||recipe.containsKey("key")){
                        NamespacedKey key=recipeKey(recipe);
                        if(Bukkit.getRecipe(key)==null)throw new IllegalArgumentException("Recipe not available: "+key);
                        Set<World> worlds=new LinkedHashSet<>();for(Network.Node node:n.nodes)worlds.add(Bukkit.getWorld(node.world()));
                        if(worlds.isEmpty())worlds.addAll(Bukkit.getWorlds());
                        for(World w:worlds){Recipe resolved=Bukkit.getCraftingRecipe(InventoryOps.copy(n.recipe),w);
                            if(!(resolved instanceof Keyed k)||!k.getKey().equals(key))throw new IllegalArgumentException("Legacy recipe sample does not retain registered key "+key);}
                    }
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
        Integer declared=null;
        for(String field:List.of("amount","count"))if(fields.containsKey(field)){
            Object value=fields.get(field);if(!(value instanceof Number number)||number.doubleValue()!=number.intValue()||number.intValue()<1)throw new IllegalArgumentException("Invalid legacy item quantity");
            if(declared!=null&&declared!=number.intValue())throw new IllegalArgumentException("Conflicting legacy item quantities");
            declared=number.intValue();
        }
        ItemStack item=ItemStack.deserialize(normalized);
        if(declared!=null&&item!=null&&item.getAmount()!=declared)throw new IllegalArgumentException("Legacy item quantity changed during deserialization");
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
        alias(recipe,"C++Recipe");fields(recipe,"legacy recipe","==","items","namespace","key");
        var items=list(recipe.get("items"));
        ItemStack[] slots=new ItemStack[9];
        if(!items.isEmpty()){
            if(items.size()>9)throw new IllegalArgumentException("Oversized recipe");
            for(int i=0;i<items.size();i++){ItemStack decoded=decodeItem(items.get(i));if(decoded!=null)slots[i]=InventoryOps.withAmount(decoded,1);}
            return slots;
        }
        NamespacedKey key=recipeKey(recipe);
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
        if(c instanceof RecipeChoice.ItemTypeChoice t)return InventoryOps.withAmount(t.getItemStack(),1);
        throw new IllegalArgumentException("Unsupported recipe choice");
    }
    private static NamespacedKey recipeKey(Map<String,Object> recipe){
        NamespacedKey key=NamespacedKey.fromString(string(recipe.get("namespace"))+":"+string(recipe.get("key")));
        if(key==null)throw new IllegalArgumentException("Invalid legacy recipe key");return key;
    }
    private static String string(Object value){if(!(value instanceof String text)||text.isBlank())throw new IllegalArgumentException("Expected nonempty string");return text;}
    private static UUID uuid(Object value){return UUID.fromString(string(value));}
    private static void alias(Map<String,Object> map,String expected){if(map.containsKey("==")&&!expected.equals(map.get("==")))throw new IllegalArgumentException("Unexpected legacy alias: "+map.get("=="));}
    private static void fields(Map<String,Object> map,String section,String... allowed){
        Set<String> names=Set.of(allowed);for(String field:map.keySet())if(!names.contains(field))throw new IllegalArgumentException("Unsupported field in "+section+": "+field);
    }
    private static List<?> list(Object o){if(o==null)return List.of();if(o instanceof List<?> l)return l;throw new IllegalArgumentException("Expected list");}
    private static Map<String,Object> map(Object o){
        if(!(o instanceof Map<?,?> m))throw new IllegalArgumentException("Expected map");
        Map<String,Object> result=new LinkedHashMap<>();
        for(var e:m.entrySet()){if(!(e.getKey() instanceof String key))throw new IllegalArgumentException("Expected string map key");result.put(key,e.getValue());}return result;
    }
}
