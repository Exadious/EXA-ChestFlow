package de.exadious.chestflow;

import java.nio.file.Path;
import java.util.*;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import static org.junit.jupiter.api.Assertions.*;

class RecipeVariantsTest {
    @TempDir Path temp;
    @BeforeEach void setup(){MockBukkit.mock();}
    @AfterEach void teardown(){MockBukkit.unmock();}
    @Test void shiftedMirroredShapedSamplesMapToCorrectChoices(){
        ShapedRecipe shaped=new ShapedRecipe(new NamespacedKey("qa","mirrored"),new ItemStack(Material.TORCH,4));
        shaped.shape("AB");shaped.setIngredient('A',new RecipeChoice.MaterialChoice(Material.COAL,Material.CHARCOAL));
        shaped.setIngredient('B',new RecipeChoice.MaterialChoice(Material.STICK));
        ItemStack[] sample=new ItemStack[9];sample[4]=new ItemStack(Material.STICK);sample[5]=new ItemStack(Material.COAL);
        RecipeChoice[] choices=RecipeVariants.choices(shaped,sample);
        assertNotNull(choices);assertTrue(choices[4].test(new ItemStack(Material.STICK)));assertTrue(choices[5].test(new ItemStack(Material.CHARCOAL)));
        sample[0]=new ItemStack(Material.DIRT);assertNull(RecipeVariants.choices(shaped,sample));
    }
    @Test void matchingDoesNotConsumeFlexibleIngredientNeededByExactSlot(){
        ItemStack[] sample=new ItemStack[9];sample[0]=new ItemStack(Material.OAK_PLANKS);sample[1]=new ItemStack(Material.OAK_PLANKS);
        RecipeChoice[] choices=new RecipeChoice[9];choices[0]=new RecipeChoice.MaterialChoice(Material.OAK_PLANKS,Material.BIRCH_PLANKS);
        choices[1]=RecipeChoice.exactChoice(new ItemStack(Material.OAK_PLANKS));
        ItemStack[] source={new ItemStack(Material.OAK_PLANKS),new ItemStack(Material.BIRCH_PLANKS)};
        ItemStack[] matrix=RecipeVariants.select(choices,sample,Collections.singletonList(source));
        assertNotNull(matrix);assertEquals(Material.BIRCH_PLANKS,matrix[0].getType());assertEquals(Material.OAK_PLANKS,matrix[1].getType());
        assertTrue(Arrays.stream(source).allMatch(InventoryOps::empty));
        ItemStack[] missing={new ItemStack(Material.BIRCH_PLANKS,2)};
        assertNull(RecipeVariants.select(choices,sample,Collections.singletonList(missing)));assertEquals(2,missing[0].getAmount());
    }
    @Test void variantsPersistKeyAndExactResultAndFailClosedOnMalformedState()throws Exception{
        Network n=new Network(UUID.randomUUID(),UUID.randomUUID(),Network.Kind.CRAFT,"QA");
        Catalog c=new Catalog();c.add(n);n.recipe[0]=new ItemStack(Material.COAL);
        n.recipeVariants=new RecipeVariants.Binding(new NamespacedKey("qa","test"),new ItemStack(Material.TORCH,4));
        Path file=temp.resolve("state.yml");StateFile.write(file,c.snapshot());
        Catalog loaded=new Catalog();loaded.load(file);assertEquals(n.recipeVariants,loaded.groups.get(n.id).recipeVariants);
        assertTrue(RecipeVariants.sameResult(new ItemStack(Material.TORCH,4),n.recipeVariants));
        assertFalse(RecipeVariants.sameResult(new ItemStack(Material.TORCH,3),n.recipeVariants));
        var yaml=new org.bukkit.configuration.file.YamlConfiguration();yaml.loadFromString(c.snapshot());
        yaml.set("networks."+n.id+".recipe-variant-result",null);StateFile.write(file,yaml.saveToString());
        assertThrows(IllegalArgumentException.class,()->new Catalog().load(file));
    }
    @Test void legacyCraftsRemainExactByDefault()throws Exception{
        Network n=new Network(UUID.randomUUID(),UUID.randomUUID(),Network.Kind.CRAFT,"Legacy");
        Catalog c=new Catalog();c.add(n);Path file=temp.resolve("legacy.yml");StateFile.write(file,c.snapshot());Catalog loaded=new Catalog();loaded.load(file);assertNull(loaded.groups.get(n.id).recipeVariants);
    }
    @Test void ownerMayReturnToExactModeWhileForeignPlayerCannot()throws Exception{
        var server=MockBukkit.getMock();ChestFlow plugin=MockBukkit.load(ChestFlow.class);server.addSimpleWorld("test");
        var owner=server.addPlayer("Owner");var other=server.addPlayer("Other");owner.setOp(false);other.setOp(false);
        var field=ChestFlow.class.getDeclaredField("catalog");field.setAccessible(true);Catalog c=(Catalog)field.get(plugin);
        Network n=new Network(UUID.randomUUID(),owner.getUniqueId(),Network.Kind.CRAFT,"QA Choices");c.add(n);
        n.recipeVariants=new RecipeVariants.Binding(new NamespacedKey("qa","test"),new ItemStack(Material.TORCH,4));
        server.dispatchCommand(other,"autocraft ingredients exact Owner:QA Choices");assertNotNull(n.recipeVariants);
        server.dispatchCommand(owner,"autocraft ingredients exact QA Choices");assertNull(n.recipeVariants);
    }
}
