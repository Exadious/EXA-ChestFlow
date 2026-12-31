package de.exadious.chestflow;

import java.util.*;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.inventory.*;

/** A one-craft transaction across inventory snapshots, including container remainders. */
final class Crafting {
    private Crafting(){}
    static boolean craft(Network network,World world,List<Inventory> sources,Inventory output){
        return craft(network,world,sources,output,item->true);
    }
    static boolean craft(Network network,World world,List<Inventory> sources,Inventory output,java.util.function.Predicate<ItemStack> allowedResult){
        if(network.kind!=Network.Kind.CRAFT||sources.isEmpty()||output==null)return false;
        ArrayList<Inventory> unique=new ArrayList<>();
        for(Inventory i:sources)if(!i.equals(output)&&unique.stream().noneMatch(i::equals))unique.add(i);
        if(unique.isEmpty())return false;
        List<ItemStack[]> before=new ArrayList<>(), after=new ArrayList<>();
        for(Inventory i:unique){ItemStack[] a=InventoryOps.copy(i.getStorageContents());before.add(a);after.add(InventoryOps.copy(a));}
        ItemStack[] matrix=new ItemStack[9];
        boolean configured=false;
        for(int p=0;p<9;p++){
            ItemStack desired=network.recipe[p];if(InventoryOps.empty(desired))continue;configured=true;
            boolean found=false;
            outer:for(ItemStack[] a:after)for(int j=0;j<a.length;j++){
                ItemStack x=a[j];
                if(InventoryOps.empty(x)||!x.isSimilar(desired))continue;
                matrix[p]=InventoryOps.withAmount(x,1);a[j]=InventoryOps.withAmount(x,x.getAmount()-1);found=true;break outer;
            }
            if(!found)return false;
        }
        if(!configured)return false;
        Recipe recipe=Bukkit.getCraftingRecipe(matrix,world);
        // Only well-defined shaped/shapeless recipes; dynamic recipes need dedicated validation.
        if(!(recipe instanceof ShapedRecipe||recipe instanceof ShapelessRecipe))return false;
        ItemCraftResult craft=Bukkit.craftItemResult(InventoryOps.copy(matrix),world);
        ItemStack result=craft.getResult();
        if(InventoryOps.empty(result)||!allowedResult.test(result))return false;
        ItemStack[] originalOutput=InventoryOps.copy(output.getStorageContents()), nextOutput=InventoryOps.copy(originalOutput);
        if(InventoryOps.insert(nextOutput,result,result.getAmount(),output.getMaxStackSize())!=0)return false;
        List<ItemStack> leftovers=new ArrayList<>(Arrays.asList(craft.getResultingMatrix()));leftovers.addAll(craft.getOverflowItems());
        // Crafting containers/remaining ingredients go back to inputs or, if full, output.
        for(ItemStack rem:leftovers) {
            if(InventoryOps.empty(rem))continue;
            int left=rem.getAmount();
            for(int i=0;i<after.size()&&left>0;i++)left=InventoryOps.insert(after.get(i),rem,left,unique.get(i).getMaxStackSize());
            if(left>0&&InventoryOps.insert(nextOutput,rem,left,output.getMaxStackSize())!=0)return false;
        }
        try{for(int i=0;i<unique.size();i++)unique.get(i).setStorageContents(after.get(i));output.setStorageContents(nextOutput);}
        catch(RuntimeException e){for(int i=0;i<unique.size();i++)unique.get(i).setStorageContents(before.get(i));output.setStorageContents(originalOutput);throw e;}
        return true;
    }
}
