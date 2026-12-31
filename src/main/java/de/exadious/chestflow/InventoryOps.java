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
    record Choice(Inventory source,Inventory destination,ItemStack item){}
    static Choice choose(List<Inventory> sources,List<Inventory> destinations,java.util.function.Predicate<ItemStack> permits,ItemStack requested){
        // Cache each destination's slots once; a completely full destination cannot accept any item.
        Map<Inventory,ItemStack[]> candidates=new LinkedHashMap<>();
        for(Inventory dst:destinations){ItemStack[] slots=dst.getStorageContents();
            if(Arrays.stream(slots).anyMatch(x->empty(x)||x.getAmount()<Math.min(dst.getMaxStackSize(),x.getMaxStackSize())))candidates.put(dst,slots);
        }
        if(candidates.isEmpty())return null;
        for(Inventory src:sources)for(ItemStack item:src.getStorageContents()){
            if(empty(item)||!permits.test(item)||(requested!=null&&!requested.isSimilar(item)))continue;
            for(var entry:candidates.entrySet()){
                Inventory dst=entry.getKey();if(src.equals(dst))continue;
                for(ItemStack slot:entry.getValue())if(empty(slot)?Math.min(dst.getMaxStackSize(),item.getMaxStackSize())>0:slot.isSimilar(item)&&slot.getAmount()<Math.min(dst.getMaxStackSize(),slot.getMaxStackSize()))
                    return new Choice(src,dst,withAmount(item,1));
            }
        }
        return null;
    }
    record TransferPlan(Inventory source,Inventory destination,ItemStack item,ItemStack[] sourceBefore,ItemStack[] destinationBefore,ItemStack[] sourceAfter,ItemStack[] destinationAfter){
        boolean commit(){
            if(!Arrays.equals(sourceBefore,copy(source.getStorageContents()))||!Arrays.equals(destinationBefore,copy(destination.getStorageContents())))return false;
            try{source.setStorageContents(sourceAfter);destination.setStorageContents(destinationAfter);}
            catch(RuntimeException failure){source.setStorageContents(sourceBefore);destination.setStorageContents(destinationBefore);throw failure;}
            return true;
        }
    }
    static TransferPlan planPages(List<Inventory> sources,List<Inventory> destinations,int max,java.util.function.Predicate<ItemStack> permits){
        if(max<=0)return null;
        Choice choice=choose(sources,destinations,permits,null);if(choice==null)return null;
        Inventory src=choice.source(),dst=choice.destination();
        ItemStack[] beforeSrc=copy(src.getStorageContents()),beforeDst=copy(dst.getStorageContents()),from=copy(beforeSrc),to=copy(beforeDst);
        for(int i=0;i<from.length;i++){
            ItemStack item=from[i];if(empty(item)||!choice.item().isSimilar(item)||!permits.test(item))continue;
            int amount=Math.min(max,item.getAmount()),moved=amount-insert(to,item,amount,dst.getMaxStackSize());if(moved<=0)continue;
            from[i]=withAmount(item,item.getAmount()-moved);
            return new TransferPlan(src,dst,withAmount(item,moved),beforeSrc,beforeDst,from,to);
        }
        return null;
    }
    static int transferPages(List<Inventory> sources,List<Inventory> destinations,int max,java.util.function.Predicate<ItemStack> permits,ItemStack requested){
        Choice choice=choose(sources,destinations,permits,requested);
        return choice==null?0:transfer(choice.source(),choice.destination(),max,permits,choice.item());
    }
    static void sort(Inventory inv,Network.Sort mode){
        if(mode==Network.Sort.OFF)return;
        ItemStack[] result=sorted(inv.getStorageContents(),mode,inv.getMaxStackSize());if(result!=null)inv.setStorageContents(result);
    }
    static ItemStack[] sorted(ItemStack[] contents,Network.Sort mode,int max){
        if(mode==Network.Sort.OFF)return copy(contents);
        List<ItemStack> items=new ArrayList<>();
        for(var x:contents) if(!empty(x))items.add(x.clone());
        Comparator<ItemStack> byName=Comparator.comparing(x->x.getType().getKey().asString());
        if(mode==Network.Sort.AMOUNT_ASC) byName=Comparator.comparingInt(ItemStack::getAmount).thenComparing(byName);
        if(mode==Network.Sort.AMOUNT_DESC) byName=Comparator.comparingInt(ItemStack::getAmount).reversed().thenComparing(byName);
        items.sort(byName);
        ItemStack[] result=new ItemStack[contents.length];
        for(var x:items)if(insert(result,x,x.getAmount(),max)!=0)return null;
        return result;
    }
}
