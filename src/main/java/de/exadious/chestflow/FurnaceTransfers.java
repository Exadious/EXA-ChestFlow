package de.exadious.chestflow;

import java.util.*;
import java.util.function.Predicate;
import org.bukkit.Material;
import org.bukkit.inventory.*;
import org.bukkit.block.BlockFace;

/** Direct explicitly granted one-item transfers; the real furnace performs cooking. */
final class FurnaceTransfers {
    private FurnaceTransfers(){}
    enum Role {
        INPUT(0,List.of(BlockFace.UP)), FUEL(1,List.of(BlockFace.NORTH,BlockFace.EAST,BlockFace.SOUTH,BlockFace.WEST)), OUTPUT(2,List.of(BlockFace.DOWN));
        final int slot;
        final List<BlockFace> faces;
        Role(int slot,List<BlockFace> faces){this.slot=slot;this.faces=faces;}
    }
    record Binding(UUID owner,UUID network){
        Binding{Objects.requireNonNull(owner);Objects.requireNonNull(network);}
        String encode(){return owner+":"+network;}
        static Binding decode(String value){
            String[] parts=value.split(":",-1);
            if(parts.length!=2)throw new IllegalArgumentException("Invalid furnace binding");
            return new Binding(UUID.fromString(parts[0]),UUID.fromString(parts[1]));
        }
    }
    static boolean compatible(Map<Role,Binding> bindings,UUID owner){
        if(bindings.values().stream().anyMatch(b->!b.owner().equals(owner)))return false;
        Binding output=bindings.get(Role.OUTPUT);
        return output==null||(!output.equals(bindings.get(Role.INPUT))&&!output.equals(bindings.get(Role.FUEL)));
    }
    static boolean supported(Material m){return m==Material.FURNACE||m==Material.BLAST_FURNACE||m==Material.SMOKER;}
    static boolean recipeType(Material m,Recipe recipe){
        return switch(m){case FURNACE -> recipe instanceof FurnaceRecipe;case BLAST_FURNACE -> recipe instanceof BlastingRecipe;case SMOKER -> recipe instanceof SmokingRecipe;default -> false;};
    }
    record Plan(Role role,int furnaceSlot,ItemStack item,ItemStack[] virtualBefore,ItemStack[] virtualAfter,ItemStack[] furnaceBefore,ItemStack furnaceAfter){
        boolean commit(Inventory virtual,FurnaceInventory furnace){
            if(!Arrays.equals(virtualBefore,InventoryOps.copy(virtual.getStorageContents()))||!Arrays.equals(furnaceBefore,InventoryOps.copy(furnace.getStorageContents())))return false;
            try{virtual.setStorageContents(virtualAfter);furnace.setItem(furnaceSlot,furnaceAfter);}
            catch(RuntimeException e){virtual.setStorageContents(virtualBefore);furnace.setItem(furnaceSlot,furnaceBefore[furnaceSlot]);throw e;}
            return true;
        }
    }
    static Plan plan(Inventory virtual,FurnaceInventory furnace,Role role,Predicate<ItemStack> smeltable){
        ItemStack[] before=InventoryOps.copy(virtual.getStorageContents()),after=InventoryOps.copy(before),slots=InventoryOps.copy(furnace.getStorageContents());
        if(slots.length!=3)return null;
        if(role==Role.OUTPUT){
            // Vanilla bottom extraction can also collect empty buckets left by lava fuel.
            for(int i:new int[]{2,1}){
                ItemStack sample=slots[i];
                if(InventoryOps.empty(sample)||(i==1&&sample.getType()!=Material.BUCKET))continue;
                ItemStack[] dest=InventoryOps.copy(before);
                if(InventoryOps.insert(dest,sample,1,virtual.getMaxStackSize())==0)
                    return new Plan(role,i,InventoryOps.withAmount(sample,1),before,dest,slots,InventoryOps.withAmount(sample,sample.getAmount()-1));
            }
            return null;
        }
        ItemStack existing=slots[role.slot];
        for(int i=0;i<after.length;i++){
            ItemStack item=after[i];
            if(InventoryOps.empty(item)||(!InventoryOps.empty(existing)&&!existing.isSimilar(item)))continue;
            if(role==Role.INPUT?!smeltable.test(item):!furnace.isFuel(item))continue;
            int amount=InventoryOps.empty(existing)?0:existing.getAmount();
            if(amount>=Math.min(furnace.getMaxStackSize(),item.getMaxStackSize()))continue;
            after[i]=InventoryOps.withAmount(item,item.getAmount()-1);
            return new Plan(role,role.slot,InventoryOps.withAmount(item,1),before,after,slots,InventoryOps.withAmount(item,amount+1));
        }
        return null;
    }
}
