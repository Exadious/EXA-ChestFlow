package de.exadious.chestflow;

import java.util.*;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.TileState;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.Rotation;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.entity.ItemFrame;
import org.bukkit.inventory.ItemStack;

/** Frame rules use the documented rotations; deny rules take precedence. */
final class Filters {
    private Filters(){}
    static final NamespacedKey RULES=Objects.requireNonNull(NamespacedKey.fromString("exadious_chestflow:filter-rules"));
    static final NamespacedKey TOKEN=Objects.requireNonNull(NamespacedKey.fromString("exadious_chestflow:filter-token"));
    static final NamespacedKey GROUP=Objects.requireNonNull(NamespacedKey.fromString("exadious_chestflow:filter-group"));
    record Binding(UUID group,UUID owner,boolean deny){
        String encode(){return group+":"+owner+":"+(deny?"deny":"allow");}
        static Binding decode(String text){
            String[] parts=text.split(":",-1);
            if(parts.length!=3||(!parts[2].equals("allow")&&!parts[2].equals("deny")))throw new IllegalArgumentException("Invalid filter group binding");
            return new Binding(UUID.fromString(parts[0]),UUID.fromString(parts[1]),parts[2].equals("deny"));
        }
    }
    static Binding binding(TileState tile){
        var pdc=tile.getPersistentDataContainer();
        if(!pdc.has(GROUP))return null;
        return Binding.decode(Objects.requireNonNull(pdc.get(GROUP,PersistentDataType.STRING)));
    }
    static List<Rule> groupRules(Binding binding,Catalog catalog){
        if(binding==null)return List.of();
        FilterGroup group=catalog.filterGroups.get(binding.group());
        if(group==null||!group.owner.equals(binding.owner())||group.materials.isEmpty())return List.of(new Rule(null,true,true));
        return List.of(new Rule(null,binding.deny(),false,Set.copyOf(group.materials)));
    }
    static boolean bind(TileState tile,Binding binding){
        if(binding==null)tile.getPersistentDataContainer().remove(GROUP);
        else tile.getPersistentDataContainer().set(GROUP,PersistentDataType.STRING,binding.encode());
        return tile.update();
    }
    record Rule(ItemStack sample,boolean deny,boolean family,Set<Material> materialGroup){
        Rule(ItemStack sample,boolean deny,boolean family){this(sample,deny,family,null);}
    }
    static List<Rule> read(Block hopper,Catalog catalog){
        if(hopper==null||hopper.getType()!=Material.HOPPER)return List.of();
        var list=new ArrayList<Rule>();
        try{list.addAll(readStored(hopper));if(hopper.getState() instanceof TileState tile)list.addAll(groupRules(binding(tile),catalog));}catch(RuntimeException invalid){return List.of(new Rule(null,true,true));}
        var center=hopper.getLocation().add(.5,.5,.5);
        for(var e:hopper.getWorld().getNearbyEntities(center,1.5,1.5,1.5, e->e instanceof ItemFrame)){
            ItemFrame frame=(ItemFrame)e;
            if(!frame.getLocation().getBlock().getRelative(frame.getAttachedFace()).equals(hopper))continue;
            var item=frame.getItem();if(InventoryOps.empty(item))continue;
            Rotation r=frame.getRotation();
            int mode=r.ordinal()%4;list.add(new Rule(item.clone(),mode==1||mode==3,mode>=2));
        }
        return list;
    }

    static List<Rule> readStored(Block b){
        if(!(b.getState() instanceof TileState tile))return List.of();
        String text=tile.getPersistentDataContainer().get(RULES,PersistentDataType.STRING);
        if(text==null||text.isBlank())return List.of();
        var out=new ArrayList<Rule>();
        for(String row:text.split("\n")){
            var split=row.split(":",2);int mode=Integer.parseInt(split[0]);
            if(mode<0||mode>3||out.size()>=8)throw new IllegalArgumentException("Invalid filter");
            ItemStack stack=ItemStack.deserializeBytes(Base64.getDecoder().decode(split[1]));
            if(InventoryOps.empty(stack))throw new IllegalArgumentException("Empty filter");
            out.add(new Rule(InventoryOps.withAmount(stack,1),mode==1||mode==3,mode>=2));
        }
        return out;
    }
    static boolean saveStored(TileState tile,List<Rule> rules){
        StringJoiner text=new StringJoiner("\n");
        for(Rule r:rules){
            int mode=(r.family()?2:0)+(r.deny()?1:0);
            text.add(mode+":"+Base64.getEncoder().encodeToString(InventoryOps.withAmount(r.sample(),1).serializeAsBytes()));
        }
        // Rules and revision belong to the same block-state update. An older
        // open editor cannot overwrite this saved set using a stale token.
        var data=tile.getPersistentDataContainer();
        data.set(RULES,PersistentDataType.STRING,text.toString());
        data.set(TOKEN,PersistentDataType.STRING,UUID.randomUUID().toString());
        return tile.update();
    }
    static boolean accepts(List<Rule> rules,ItemStack item){
        if(InventoryOps.empty(item))return false;
        boolean allows=false,matched=false;
        for(var r:rules){
            boolean match=r.materialGroup()!=null?r.materialGroup().contains(item.getType()):r.sample()==null||(r.family()?family(r.sample().getType(),item.getType()):r.sample().isSimilar(item));
            if(r.deny()&&match)return false;
            if(!r.deny()){allows=true;if(match)matched=true;}
        }
        return !allows||matched;
    }
    static List<Tag<Material>> families(){return List.of(Tag.LOGS,Tag.PLANKS,Tag.WOODEN_DOORS,Tag.WOODEN_TRAPDOORS,Tag.WOODEN_FENCES,Tag.FENCE_GATES,Tag.WOODEN_STAIRS,Tag.WOODEN_SLABS,Tag.WOOL,Tag.WOOL_CARPETS,Tag.BEDS);}
    static List<String> familyNames(){return families().stream().map(t->t.getKey().asString()).sorted().toList();}
    static List<String> familyMembers(String name){
        Tag<Material> tag=families().stream().filter(t->t.getKey().asString().equalsIgnoreCase(name)||t.getKey().getKey().equalsIgnoreCase(name)).findFirst().orElseThrow(()->new IllegalArgumentException("Unknown filter family"));
        return tag.getValues().stream().filter(m->m.isItem()&&!m.isAir()).map(m->m.getKey().asString()).sorted().toList();
    }
    static boolean family(Material a,Material b){
        if(a==b)return true;
        for(Tag<Material> tag:families()){
            if(tag.isTagged(a)&&tag.isTagged(b))return true;
        }
        return false;
    }
}
