package de.exadious.chestflow;

import java.util.Locale;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** Native rail stations use explicit one-way grants, not simulated raw chests. */
final class CartTransfers {
    enum Mode {
        LOAD, UNLOAD, OFF;
        static Mode parse(String value) {
            if(value==null)return OFF;
            try{return valueOf(value.toUpperCase(Locale.ROOT));}
            catch(IllegalArgumentException ex){return OFF;}
        }
    }
    private CartTransfers(){}
    /**
     * Select a single transferable item but do not modify either inventory.
     * Source sampling and actual mutation happen on the server thread.
     */
    static ItemStack candidate(Inventory source, Inventory destination){
        if(source==destination||source.equals(destination))return null;
        ItemStack[] slots=destination.getStorageContents();
        int max=destination.getMaxStackSize();
        for(ItemStack item:source.getStorageContents()){
            if(InventoryOps.empty(item))continue;
            for(ItemStack slot:slots){
                if(InventoryOps.empty(slot)&&Math.min(max,item.getMaxStackSize())>0)return InventoryOps.withAmount(item,1);
                if(!InventoryOps.empty(slot)&&slot.isSimilar(item)&&slot.getAmount()<Math.min(max,slot.getMaxStackSize()))return InventoryOps.withAmount(item,1);
            }
        }
        return null;
    }
}
