package de.exadious.chestflow;

import java.util.*;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** Plan changes against detached copies, then apply them once on the primary thread. */
final class InventoryOps {
    private InventoryOps(){}
    static boolean empty(ItemStack a){return a==null||a.isEmpty()||a.getAmount()<=0;}
    static ItemStack[] copy(ItemStack[] a){
        ItemStack[] result=new ItemStack[a.length];
        for(int i=0;i<a.length;i++) if(!empty(a[i])) result[i]=a[i].clone();
        return result;
    }
    static ItemStack withAmount(ItemStack a,int count){
        if(count<=0)return null;
        ItemStack c=a.clone(); c.setAmount(count); return c;
    }
    /** Returns the amount left over; mutates only the supplied detached slots. */
    static int insert(ItemStack[] slots,ItemStack item,int amount,int inventoryMax) {
        if(empty(item)||amount<=0)return 0;
        int remaining=amount;
        for(int i=0;i<slots.length&&remaining>0;i++){
            ItemStack old=slots[i];
            if(!empty(old)&&old.isSimilar(item)){
                int cap=Math.max(0,Math.min(inventoryMax,old.getMaxStackSize())-old.getAmount());
                int n=Math.min(remaining,cap);
                if(n>0){slots[i]=withAmount(old,old.getAmount()+n);remaining-=n;}
            }
        }
        for(int i=0;i<slots.length&&remaining>0;i++){
            if(!empty(slots[i]))continue;
            int n=Math.min(remaining,Math.min(inventoryMax,item.getMaxStackSize()));
            if(n>0){slots[i]=withAmount(item,n);remaining-=n;}
        }
        return remaining;
    }
    static int transfer(Inventory src,Inventory dst,int max,java.util.function.Predicate<ItemStack> permits,ItemStack requested) {
        if(src==dst||src.equals(dst)||max<=0)return 0;
        var beforeSource=copy(src.getStorageContents());var beforeDest=copy(dst.getStorageContents());
        var from=copy(beforeSource);var to=copy(beforeDest);
        for(int i=0;i<from.length;i++){
            ItemStack x=from[i];if(empty(x)||!permits.test(x)||(requested!=null&&!requested.isSimilar(x)))continue;
            int n=Math.min(max,x.getAmount());
            int moved=n-insert(to,x,n,dst.getMaxStackSize());
            if(moved<=0)continue;
            from[i]=withAmount(x,x.getAmount()-moved);
            try {src.setStorageContents(from); dst.setStorageContents(to);}
            catch(RuntimeException e){src.setStorageContents(beforeSource);dst.setStorageContents(beforeDest);throw e;}
            return moved;
        }
        return 0;
    }
    static void sort(Inventory inv,Network.Sort mode){
        if(mode==Network.Sort.OFF)return;
        List<ItemStack> items=new ArrayList<>();
        for(var x:inv.getStorageContents()) if(!empty(x))items.add(x.clone());
        Comparator<ItemStack> byName=Comparator.comparing(x->x.getType().getKey().asString());
        if(mode==Network.Sort.AMOUNT_ASC) byName=Comparator.comparingInt(ItemStack::getAmount).thenComparing(byName);
        if(mode==Network.Sort.AMOUNT_DESC) byName=Comparator.comparingInt(ItemStack::getAmount).reversed().thenComparing(byName);
        items.sort(byName);
        ItemStack[] result=new ItemStack[inv.getStorageContents().length];
        for(var x:items)if(insert(result,x,x.getAmount(),inv.getMaxStackSize())!=0)return;
        inv.setStorageContents(result);
    }
}
