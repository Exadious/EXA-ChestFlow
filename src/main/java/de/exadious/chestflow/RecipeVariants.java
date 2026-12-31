package de.exadious.chestflow;

import java.util.*;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.inventory.*;

/** Opt-in use of registered ingredient choices without changing the saved result. */
final class RecipeVariants {
    private RecipeVariants(){}
    record Binding(NamespacedKey key,ItemStack result) {
        Binding {
            Objects.requireNonNull(key);
            if(InventoryOps.empty(result))throw new IllegalArgumentException("Invalid recipe variant result");
            result=result.clone();
        }
        @Override public ItemStack result(){return result.clone();}
    }
    static Binding bind(ItemStack[] sample,World world){
        Recipe recipe=Bukkit.getCraftingRecipe(InventoryOps.copy(sample),world);
        if(!(recipe instanceof ShapedRecipe||recipe instanceof ShapelessRecipe)||!(recipe instanceof Keyed keyed)||choices(recipe,sample)==null)
            throw new IllegalArgumentException("Only a registered shaped or shapeless recipe with supported ingredient choices can use variants");
        ItemStack result=Bukkit.craftItemResult(InventoryOps.copy(sample),world).getResult();
        return new Binding(keyed.getKey(),result);
    }
    static boolean sameKey(Recipe recipe,Binding binding){
        return recipe instanceof Keyed keyed&&keyed.getKey().equals(binding.key());
    }
    static boolean sameResult(ItemStack actual,Binding binding){
        return !InventoryOps.empty(actual)&&actual.equals(binding.result);
    }
    static RecipeChoice[] currentChoices(Binding binding,ItemStack[] sample,World world){
        try{
            Recipe recipe=Bukkit.getCraftingRecipe(InventoryOps.copy(sample),world);
            if(!sameKey(recipe,binding)||!sameResult(Bukkit.craftItemResult(InventoryOps.copy(sample),world).getResult(),binding))return null;
            return choices(recipe,sample);
        }catch(RuntimeException invalid){return null;}
    }
    private static boolean supported(RecipeChoice choice){
        return choice instanceof RecipeChoice.MaterialChoice||choice instanceof RecipeChoice.ItemTypeChoice||choice instanceof RecipeChoice.ExactChoice;
    }
    private static boolean matches(RecipeChoice choice,ItemStack sample){
        return supported(choice)&&!InventoryOps.empty(sample)&&choice.test(InventoryOps.withAmount(sample,1));
    }

    /** Resolve the ghost grid to choice positions, including shifted and mirrored shaped recipes. */
    static RecipeChoice[] choices(Recipe recipe,ItemStack[] sample){
        if(sample.length!=9)return null;
        if(recipe instanceof ShapedRecipe shaped){
            String[] shape=shaped.getShape();var map=shaped.getChoiceMap();
            if(shape.length==0||shape.length>3)return null;
            int width=shape[0].length();if(width<1||width>3)return null;
            for(String row:shape)if(row.length()!=width)return null;
            for(int y=0;y<=3-shape.length;y++)for(int x=0;x<=3-width;x++)for(boolean mirror:new boolean[]{false,true}){
                RecipeChoice[] result=new RecipeChoice[9];boolean valid=true;
                for(int pos=0;pos<9&&valid;pos++){
                    int px=pos%3-x,py=pos/3-y;char symbol=' ';
                    if(px>=0&&px<width&&py>=0&&py<shape.length)symbol=shape[py].charAt(mirror?width-1-px:px);
                    if(symbol==' '){if(!InventoryOps.empty(sample[pos]))valid=false;}
                    else {RecipeChoice choice=map.get(symbol);if(!matches(choice,sample[pos]))valid=false;else result[pos]=choice;}
                }
                if(valid)return result;
            }
        }else if(recipe instanceof ShapelessRecipe shapeless){
            List<RecipeChoice> list=shapeless.getChoiceList();
            List<Integer> positions=new ArrayList<>();for(int i=0;i<9;i++)if(!InventoryOps.empty(sample[i]))positions.add(i);
            if(list.size()!=positions.size()||list.isEmpty()||list.stream().anyMatch(c->!supported(c)))return null;
            RecipeChoice[] result=new RecipeChoice[9];boolean[] used=new boolean[list.size()];
            if(assignSamples(sample,positions,list,0,used,result))return result;
        }
        return null;
    }
    private static boolean assignSamples(ItemStack[] sample,List<Integer> positions,List<RecipeChoice> choices,int index,boolean[] used,RecipeChoice[] result){
        if(index==positions.size())return true;
        int pos=positions.get(index);
        for(int i=0;i<choices.size();i++)if(!used[i]&&matches(choices.get(i),sample[pos])){
            used[i]=true;result[pos]=choices.get(i);
            if(assignSamples(sample,positions,choices,index+1,used,result))return true;
            used[i]=false;result[pos]=null;
        }
        return false;
    }

    private record Unit(int inventory,int slot,int mask,int preferred){}
    /** Bipartite matching of at most nine recipe positions to detached source units.
     * Each stack contributes at most nine units; augmenting paths avoid greedy failure
     * when a flexible ingredient competes with an exact one. No real inventory is changed.
     */
    static ItemStack[] select(RecipeChoice[] choices,ItemStack[] sample,List<ItemStack[]> sources){
        if(choices.length!=9||sample.length!=9)return null;
        List<Integer> positions=new ArrayList<>();for(int pos=0;pos<9;pos++)if(choices[pos]!=null)positions.add(pos);
        if(positions.isEmpty())return null;
        List<Unit> units=new ArrayList<>();int[] available=new int[9];
        for(int i=0;i<sources.size();i++){
            ItemStack[] source=sources.get(i);
            for(int j=0;j<source.length;j++){
                ItemStack stack=source[j];if(InventoryOps.empty(stack))continue;
                int mask=0,preferred=0;ItemStack one=InventoryOps.withAmount(stack,1);
                for(int pos:positions)if(matches(choices[pos],one)){
                    mask|=1<<pos;if(one.isSimilar(sample[pos]))preferred|=1<<pos;
                }
                if(mask==0)continue;
                int count=Math.min(positions.size(),stack.getAmount());
                for(int c=0;c<count;c++)units.add(new Unit(i,j,mask,preferred));
                for(int pos:positions)if((mask&(1<<pos))!=0)available[pos]+=count;
            }
        }
        positions.sort(Comparator.comparingInt(pos->available[pos]));
        int[] owner=new int[units.size()],assignment=new int[9];Arrays.fill(owner,-1);Arrays.fill(assignment,-1);
        for(int pos:positions)if(!augment(pos,units,owner,assignment,new boolean[units.size()]))return null;
        ItemStack[] matrix=new ItemStack[9];
        for(int pos:positions){
            Unit unit=units.get(assignment[pos]);ItemStack[] source=sources.get(unit.inventory);
            ItemStack stack=source[unit.slot];matrix[pos]=InventoryOps.withAmount(stack,1);source[unit.slot]=InventoryOps.withAmount(stack,stack.getAmount()-1);
        }
        return matrix;
    }
    private static boolean augment(int pos,List<Unit> units,int[] owner,int[] assignment,boolean[] seen){
        int bit=1<<pos;
        for(int preference=0;preference<2;preference++)for(int i=0;i<units.size();i++){
            Unit u=units.get(i);if(seen[i]||(u.mask&bit)==0||(preference==0&&(u.preferred&bit)==0))continue;
            seen[i]=true;
            if(owner[i]<0||augment(owner[i],units,owner,assignment,seen)){owner[i]=pos;assignment[pos]=i;return true;}
        }
        return false;
    }
}
