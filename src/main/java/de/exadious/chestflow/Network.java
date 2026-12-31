package de.exadious.chestflow;

import java.util.*;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.entity.HumanEntity;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import net.kyori.adventure.text.Component;

/** Access and inventory state is owned exclusively by the server thread. */
final class Network {
    enum Kind { CHEST, CRAFT }
    enum Sort { OFF, NAME, AMOUNT_ASC, AMOUNT_DESC }
    record Node(UUID world, int x, int y, int z) {
        static Node of(Block b) { return new Node(b.getWorld().getUID(),b.getX(),b.getY(),b.getZ()); }
        static Node of(Location l) { return l == null || l.getWorld() == null ? null : new Node(l.getWorld().getUID(),l.getBlockX(),l.getBlockY(),l.getBlockZ()); }
        Block loadedBlock() {
            World w=Bukkit.getWorld(world);
            return w != null && w.isChunkLoaded(x>>4,z>>4) && y>=w.getMinHeight() && y<w.getMaxHeight() ? w.getBlockAt(x,y,z) : null;
        }
        String encode() {return world+":"+x+":"+y+":"+z;}
        static Node decode(String s) {
            var a=s.split(":",-1);
            if(a.length!=4)throw new IllegalArgumentException("Invalid node");
            return new Node(UUID.fromString(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2]),Integer.parseInt(a[3]));
        }
    }
    static final class Holder implements InventoryHolder {
        final UUID id;final int page;
        Inventory inventory;
        Holder(UUID id,int page){this.id=id;this.page=page;}
        @Override public Inventory getInventory(){return inventory;}
    }
    final UUID id,owner;
    final Kind kind;
    String name;
    final Set<UUID> members=new LinkedHashSet<>();
    final Set<Node> nodes=new LinkedHashSet<>();
    boolean publiclyAccessible;
    Sort sort=Sort.OFF;
    static final int PAGE_SIZE=54,MAX_PAGES=8;
    final Inventory inventory; // First real page, retained for legacy imports and tests.
    private final List<Inventory> pages=new ArrayList<>();
    ItemStack[] recipe=new ItemStack[9];
    RecipeVariants.Binding recipeVariants;
    int minimumCraftOutput=1;
    boolean remaindersToOutput; // false preserves input-first legacy behavior
    UUID overflow;
    int hopperRate=1;
    static int validateHopperRate(int value){if(value<1||value>64)throw new IllegalArgumentException("Hopper transfer rate must be 1–64");return value;}
    static int validateMinimumCraftOutput(int value){if(value<1||value>64)throw new IllegalArgumentException("Craft batch output must be between 1 and 64");return value;}
    Network(UUID id,UUID owner,Kind kind,String name) {
        this.id=id;this.owner=owner;this.kind=kind;this.name=name;
        if(kind==Kind.CHEST) {
            inventory=createPage(0);pages.add(inventory);
        }else inventory=null;
    }
    private Inventory createPage(int index){
        Holder h=new Holder(id,index);Inventory page=Bukkit.createInventory(h,PAGE_SIZE,Component.text("ChestFlow | "+name));h.inventory=page;return page;
    }
    List<Inventory> pages(){return List.copyOf(pages);}
    int pageCount(){return pages.size();}
    Inventory page(int index){return index>=0&&index<pages.size()?pages.get(index):null;}
    boolean containsPage(Inventory candidate){return candidate!=null&&pages.stream().anyMatch(candidate::equals);}
    List<HumanEntity> viewers(){return pages.stream().flatMap(p->p.getViewers().stream()).distinct().toList();}
    boolean empty(){return pages.stream().allMatch(Inventory::isEmpty);}
    boolean full(){return !pages.isEmpty()&&pages.stream().allMatch(Overflow::full);}
    void resize(int count){
        if(kind!=Kind.CHEST||count<1||count>MAX_PAGES)throw new IllegalArgumentException("Storage pages must be 1–"+MAX_PAGES);
        if(count<pages.size()){
            for(int i=count;i<pages.size();i++)if(!pages.get(i).isEmpty()||!pages.get(i).getViewers().isEmpty())throw new IllegalArgumentException("Empty and close the pages being removed first");
            pages.subList(count,pages.size()).clear();
        }else if(count>pages.size()){
            List<Inventory> added=new ArrayList<>();
            for(int i=pages.size();i<count;i++)added.add(createPage(i));
            pages.addAll(added);
        }
    }
    ItemStack[] contents(){
        ItemStack[] out=new ItemStack[pages.size()*PAGE_SIZE];
        for(int i=0;i<pages.size();i++)System.arraycopy(InventoryOps.copy(pages.get(i).getStorageContents()),0,out,i*PAGE_SIZE,PAGE_SIZE);
        return out;
    }
    void setContents(ItemStack[] items){
        if(items.length!=pages.size()*PAGE_SIZE)throw new IllegalArgumentException("Invalid virtual storage length");
        ItemStack[] before=contents();
        try{for(int i=0;i<pages.size();i++)pages.get(i).setStorageContents(InventoryOps.copy(Arrays.copyOfRange(items,i*PAGE_SIZE,(i+1)*PAGE_SIZE)));}
        catch(RuntimeException failure){for(int i=0;i<pages.size();i++)pages.get(i).setStorageContents(Arrays.copyOfRange(before,i*PAGE_SIZE,(i+1)*PAGE_SIZE));throw failure;}
    }
    void sortAll(){
        if(kind!=Kind.CHEST||sort==Sort.OFF)return;
        ItemStack[] sorted=InventoryOps.sorted(contents(),sort,inventory.getMaxStackSize());if(sorted!=null)setContents(sorted);
    }
    /** A positive distance limit applies to every pair of nodes, without loading chunks. */
    boolean withinLinkDistance(Node candidate,double max){
        if(max<0)return true;
        double maxSquared=max*max;
        for(Node other:nodes){
            if(!other.world().equals(candidate.world()))return false;
            double dx=(double)other.x()-candidate.x(),dy=(double)other.y()-candidate.y(),dz=(double)other.z()-candidate.z();
            if(dx*dx+dy*dy+dz*dz>maxSquared)return false;
        }
        return true;
    }
    static String validName(String s){
        String n=s.strip();
        if(n.length()<1||n.length()>32||!n.matches("[A-Za-z0-9_-]+(?: [A-Za-z0-9_-]+)*"))throw new IllegalArgumentException("Use 1–32 letters, digits, spaces, _ or -.");
        return n;
    }
    boolean own(Player p){return owner.equals(p.getUniqueId()) || p.hasPermission("chestflow.admin.bypass");}
    boolean accessible(Player p,Map<UUID,Set<UUID>> trust){return own(p)||publiclyAccessible||members.contains(p.getUniqueId())||trust.getOrDefault(owner,Set.of()).contains(p.getUniqueId());}
}
