package de.exadious.chestflow;

import java.util.*;
import java.util.function.Predicate;
import java.util.function.BooleanSupplier;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.inventory.*;

/** Detached craft/batch planning, then one server-thread inventory commit.
 * No partial batch is committed if the configured output threshold cannot be met. */
final class Crafting {
    private Crafting(){}
    static boolean craft(Network network,World world,List<Inventory> sources,Inventory output){
        return craft(network,world,sources,output,item->true);
    }
    static boolean craft(Network network,World world,List<Inventory> sources,Inventory output,Predicate<ItemStack> allowedResult){
        return craft(network,world,sources,output,allowedResult,()->true);
    }
    static boolean craft(Network network,World world,List<Inventory> sources,Inventory output,Predicate<ItemStack> allowedResult,BooleanSupplier stillAllowed){
        return craft(network,world,sources,output,allowedResult,stillAllowed,item->true);
    }
    static boolean craft(Network network,World world,List<Inventory> sources,Inventory output,Predicate<ItemStack> allowedResult,BooleanSupplier stillAllowed,Predicate<ItemStack> allowedOutput){
        if(network.kind!=Network.Kind.CRAFT||sources.isEmpty()||output==null||!stillAllowed.getAsBoolean())return false;
        int minimum=Network.validateMinimumCraftOutput(network.minimumCraftOutput);
        ArrayList<Inventory> unique=new ArrayList<>();
        for(Inventory i:sources)if(!i.equals(output)&&unique.stream().noneMatch(i::equals))unique.add(i);
        if(unique.isEmpty())return false;
        List<ItemStack[]> before=new ArrayList<>(), after=new ArrayList<>();
        for(Inventory i:unique){ItemStack[] a=InventoryOps.copy(i.getStorageContents());before.add(a);after.add(InventoryOps.copy(a));}
        ItemStack[] configuredRecipe=InventoryOps.copy(network.recipe);
        if(Arrays.stream(configuredRecipe).allMatch(InventoryOps::empty))return false;
        ItemStack[] originalOutput=InventoryOps.copy(output.getStorageContents()), nextOutput=InventoryOps.copy(originalOutput);
        List<ItemStack> addedToOutput=new ArrayList<>();
        ItemStack expected=null;
        long produced=0;
        // A result has at least one item. Thus no more than 'minimum' iterations
        // are needed, even for one-item recipes; the configured limit is 64.
        for(int batch=0;batch<minimum&&produced<minimum;batch++){
            ItemStack[] matrix=new ItemStack[9];
            for(int p=0;p<9;p++){
                ItemStack desired=configuredRecipe[p];if(InventoryOps.empty(desired))continue;
                boolean found=false;
                outer:for(ItemStack[] a:after)for(int j=0;j<a.length;j++){
                    ItemStack x=a[j];
                    if(InventoryOps.empty(x)||!x.isSimilar(desired))continue;
                    matrix[p]=InventoryOps.withAmount(x,1);a[j]=InventoryOps.withAmount(x,x.getAmount()-1);found=true;break outer;
                }
                if(!found)return false;
            }
            Recipe recipe=Bukkit.getCraftingRecipe(matrix,world);
            if(!(recipe instanceof ShapedRecipe||recipe instanceof ShapelessRecipe))return false;
            ItemCraftResult craft=Bukkit.craftItemResult(InventoryOps.copy(matrix),world);
            ItemStack result=craft.getResult();
            if(InventoryOps.empty(result)||!allowedResult.test(result))return false;
            if(expected==null)expected=result.clone();else if(!expected.isSimilar(result)||expected.getAmount()!=result.getAmount())return false;
            if(!allowedOutput.test(result)||InventoryOps.insert(nextOutput,result,result.getAmount(),output.getMaxStackSize())!=0)return false;
            addedToOutput.add(result.clone());
            List<ItemStack> leftovers=new ArrayList<>(Arrays.asList(craft.getResultingMatrix()));leftovers.addAll(craft.getOverflowItems());
            for(ItemStack rem:leftovers) {
                if(InventoryOps.empty(rem))continue;
                int left=rem.getAmount();
                for(int i=0;i<after.size()&&left>0;i++)left=InventoryOps.insert(after.get(i),rem,left,unique.get(i).getMaxStackSize());
                if(left>0){if(!allowedOutput.test(rem)||InventoryOps.insert(nextOutput,rem,left,output.getMaxStackSize())!=0)return false;addedToOutput.add(rem.clone());}
            }
            produced+=result.getAmount();
        }
        if(produced<minimum||expected==null||!stillAllowed.getAsBoolean()||!allowedResult.test(expected)||network.minimumCraftOutput!=minimum
                ||!Arrays.equals(configuredRecipe,InventoryOps.copy(network.recipe))||addedToOutput.stream().anyMatch(x->!allowedOutput.test(x)))return false;
        // Bukkit recipe callbacks or other plugins may have changed a real inventory
        // while the plan was computed. Refuse rather than overwrite any such change.
        for(int i=0;i<unique.size();i++)if(!Arrays.equals(before.get(i),InventoryOps.copy(unique.get(i).getStorageContents())))return false;
        if(!Arrays.equals(originalOutput,InventoryOps.copy(output.getStorageContents())))return false;
        try{for(int i=0;i<unique.size();i++)unique.get(i).setStorageContents(after.get(i));output.setStorageContents(nextOutput);}
        catch(RuntimeException e){for(int i=0;i<unique.size();i++)unique.get(i).setStorageContents(before.get(i));output.setStorageContents(originalOutput);throw e;}
        return true;
    }
}
