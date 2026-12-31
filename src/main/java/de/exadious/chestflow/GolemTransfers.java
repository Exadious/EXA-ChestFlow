package de.exadious.chestflow;

import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.EntityEquipment;

/** Server-thread transfers between a virtual network and a real golem hand.
 * No staging items are placed in the physical chest. */
final class GolemTransfers {
    private GolemTransfers() {}
    static boolean copperChest(Material material) {
        return switch (material) {
            case COPPER_CHEST, EXPOSED_COPPER_CHEST, WEATHERED_COPPER_CHEST, OXIDIZED_COPPER_CHEST,
                 WAXED_COPPER_CHEST, WAXED_EXPOSED_COPPER_CHEST, WAXED_WEATHERED_COPPER_CHEST,
                 WAXED_OXIDIZED_COPPER_CHEST -> true;
            default -> false;
        };
    }
    static boolean receives(Material material) { return material == Material.CHEST || material == Material.TRAPPED_CHEST; }
    static boolean canDeposit(Inventory destination, ItemStack held) {
        if (InventoryOps.empty(held)) return false;
        return canDeposit(destination.getStorageContents(),held,destination.getMaxStackSize());
    }
    static boolean canDeposit(Network destination,ItemStack held){return canDeposit(destination.contents(),held,destination.inventory.getMaxStackSize());}
    private static boolean canDeposit(ItemStack[] contents,ItemStack held,int max){
        if(InventoryOps.empty(held))return false;
        ItemStack[] slots=InventoryOps.copy(contents);
        boolean empty = true, matches = false;
        for (ItemStack item : slots) {
            if (InventoryOps.empty(item)) continue;
            empty = false;
            if (item.isSimilar(held)) matches = true;
        }
        // Follow vanilla-style sorting: empty network or a matching stack.
        return (empty || matches) && InventoryOps.insert(slots, held, held.getAmount(), max) == 0;
    }
    /** Native transport preserves picked-up equipment on death, even for
     * non-player kills. Paper 26.3 uses values above one for preserved gear.
     * Use the API, not an additional manual entity-death drop. */
    static void preserveCarriedItem(EntityEquipment equipment){
        if(!(equipment.getItemInMainHandDropChance()>1.0f))equipment.setItemInMainHandDropChance(2.0f);
    }
    static boolean transfer(Inventory network, EntityEquipment equipment, boolean pickup) {
        return transfer(network.getStorageContents(),network.getMaxStackSize(),network::setStorageContents,equipment,pickup);
    }
    static boolean transfer(Network network,EntityEquipment equipment,boolean pickup){
        return transfer(network.contents(),network.inventory.getMaxStackSize(),network::setContents,equipment,pickup);
    }
    private static boolean transfer(ItemStack[] contents,int max,java.util.function.Consumer<ItemStack[]> write,EntityEquipment equipment,boolean pickup){
        ItemStack current = equipment.getItemInMainHand();
        ItemStack held = InventoryOps.empty(current) ? null : current.clone();
        ItemStack[] before = InventoryOps.copy(contents);
        ItemStack[] after = InventoryOps.copy(before);
        ItemStack next;
        if (pickup) {
            if (held != null) return false;
            next = null;
            for (int i = 0; i < after.length; i++) {
                ItemStack stack = after[i];
                if (InventoryOps.empty(stack)) continue;
                int amount = Math.min(16, Math.min(stack.getAmount(), stack.getMaxStackSize()));
                next = InventoryOps.withAmount(stack, amount);
                after[i] = InventoryOps.withAmount(stack, stack.getAmount() - amount);
                break;
            }
            if (next == null) return false;
        } else {
            if (!canDeposit(before, held,max)) return false;
            if (InventoryOps.insert(after, held, held.getAmount(), max) != 0) return false;
            next = null;
        }
        float priorChance=pickup?equipment.getItemInMainHandDropChance():0f;
        try {
            // Match vanilla's preserved equipment semantics before granting virtual items.
            if(pickup)preserveCarriedItem(equipment);
            write.accept(after);
            equipment.setItemInMainHand(next == null ? new ItemStack(Material.AIR) : next, true);
            return true;
        } catch (RuntimeException error) {
            write.accept(before);
            equipment.setItemInMainHand(held == null ? new ItemStack(Material.AIR) : held, true);
            if(pickup)equipment.setItemInMainHandDropChance(priorChance);
            throw error;
        }
    }
}
