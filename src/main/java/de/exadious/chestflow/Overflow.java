package de.exadious.chestflow;

import org.bukkit.inventory.Inventory;

/** A full source may release one stack, using detached plans and conserving items. */
final class Overflow {
    private Overflow(){}
    static boolean full(Inventory inventory){
        for(var item:inventory.getStorageContents())if(InventoryOps.empty(item)||item.getAmount()<Math.min(inventory.getMaxStackSize(),item.getMaxStackSize()))return false;
        return true;
    }
    static int transfer(Inventory source,Inventory destination){
        if(!full(source))return 0;
        return InventoryOps.transfer(source,destination,64,x->true,null);
    }
}
