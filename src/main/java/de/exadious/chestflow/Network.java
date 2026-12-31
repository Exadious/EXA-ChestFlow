package de.exadious.chestflow;

import java.util.*;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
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
        final UUID id;
        Inventory inventory;
        Holder(UUID id){this.id=id;}
        @Override public Inventory getInventory(){return inventory;}
    }
    final UUID id,owner;
    final Kind kind;
    String name;
    final Set<UUID> members=new LinkedHashSet<>();
    final Set<Node> nodes=new LinkedHashSet<>();
    boolean publiclyAccessible;
    Sort sort=Sort.OFF;
    final Inventory inventory;
    ItemStack[] recipe=new ItemStack[9];
    int minimumCraftOutput=1;
    UUID overflow;
    static int validateMinimumCraftOutput(int value){if(value<1||value>64)throw new IllegalArgumentException("Craft batch output must be between 1 and 64");return value;}
    Network(UUID id,UUID owner,Kind kind,String name) {
        this.id=id;this.owner=owner;this.kind=kind;this.name=name;
        if(kind==Kind.CHEST) {
            Holder h=new Holder(id);
            inventory=Bukkit.createInventory(h,54,Component.text("ChestFlow | "+name));
            h.inventory=inventory;
        }else inventory=null;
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
