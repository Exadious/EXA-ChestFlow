package de.exadious.chestflow;

import java.util.List;
import java.util.Locale;
import org.bukkit.Material;
import org.bukkit.block.data.Rail;
import org.bukkit.entity.minecart.RideableMinecart;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** Native plain minecart conversion. Plans touch exactly one virtual slot. */
final class DepotTransfers {
    enum Mode { COLLECT, DISPENSE, OFF;
        static Mode parse(String value){
            if(value==null)return OFF;
            try{return valueOf(value.toUpperCase(Locale.ROOT));}catch(IllegalArgumentException ex){return OFF;}
        }
    }
    record Binding(Mode mode,Network.Node rail){
        Binding{if(mode==null||mode==Mode.OFF||rail==null)throw new IllegalArgumentException("Invalid depot binding");}
        String encode(){return mode.name()+";"+rail.encode();}
        static Binding decode(String value){
            if(value==null)return null;
            try{
                String[] parts=value.split(";",-1);
                return parts.length==2?new Binding(Mode.parse(parts[0]),Network.Node.decode(parts[1])):null;
            }catch(RuntimeException invalid){return null;}
        }
    }
    record Edge(Binding binding,boolean powered){
        boolean rising(Binding next,boolean high){return binding.equals(next)&&!powered&&high;}
    }
    record Slot(Inventory inventory,int index,ItemStack before,ItemStack after){
        boolean unchanged(){return java.util.Objects.equals(before,InventoryOps.empty(inventory.getItem(index))?null:inventory.getItem(index));}
        boolean applied(){return java.util.Objects.equals(after,InventoryOps.empty(inventory.getItem(index))?null:inventory.getItem(index));}
        void apply(){inventory.setItem(index,after==null?null:after.clone());}
        void undo(){inventory.setItem(index,before==null?null:before.clone());}
    }
    private DepotTransfers(){}
    static boolean straight(Rail rail){return rail.getShape()==Rail.Shape.NORTH_SOUTH||rail.getShape()==Rail.Shape.EAST_WEST;}
    static boolean plain(ItemStack item){return !InventoryOps.empty(item)&&item.isSimilar(new ItemStack(Material.MINECART));}
    static boolean plain(RideableMinecart cart){
        return cart.isValid()&&!cart.isDead()&&cart.isPersistent()&&cart.getPassengers().isEmpty()&&!cart.isInsideVehicle()
            &&cart.customName()==null&&!cart.isCustomNameVisible()&&cart.getPersistentDataContainer().isEmpty()
            &&cart.getScoreboardTags().isEmpty()&&cart.getDisplayBlockData().getMaterial().isAir()
            &&cart.getDisplayBlockOffset()==6&&!cart.isInvulnerable()&&!cart.isGlowing()&&!cart.isSilent()&&cart.hasGravity()
            &&cart.getDamage()==0.0;
    }
    static Slot plan(List<Inventory> pages,boolean collect){
        // A regular minecart is nonstackable, but preserve API limits if vanilla changes.
        ItemStack single=new ItemStack(Material.MINECART);
        for(Inventory inv:pages){
            ItemStack[] slots=inv.getStorageContents();
            for(int i=0;i<slots.length;i++){
                ItemStack old=slots[i];
                if(collect){
                    if(InventoryOps.empty(old)&&Math.min(inv.getMaxStackSize(),single.getMaxStackSize())>=1)return new Slot(inv,i,null,single.clone());
                    if(plain(old)&&old.getAmount()<Math.min(inv.getMaxStackSize(),old.getMaxStackSize()))return new Slot(inv,i,old.clone(),InventoryOps.withAmount(old,old.getAmount()+1));
                }else if(plain(old))return new Slot(inv,i,old.clone(),InventoryOps.withAmount(old,old.getAmount()-1));
            }
        }
        return null;
    }
}
