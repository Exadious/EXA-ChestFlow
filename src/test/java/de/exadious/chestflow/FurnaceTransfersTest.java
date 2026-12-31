package de.exadious.chestflow;

import java.lang.reflect.Proxy;
import java.util.*;
import org.bukkit.Material;
import org.bukkit.inventory.*;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import static org.junit.jupiter.api.Assertions.*;

class FurnaceTransfersTest {
    @BeforeEach void setup(){MockBukkit.mock();}
    @AfterEach void teardown(){MockBukkit.unmock();}
    @Test void roleBindingsRejectOtherOwnersAndOutputLoop(){
        UUID owner=UUID.randomUUID();var input=new FurnaceTransfers.Binding(owner,UUID.randomUUID());var output=new FurnaceTransfers.Binding(owner,UUID.randomUUID());
        assertEquals(input,FurnaceTransfers.Binding.decode(input.encode()));
        assertThrows(IllegalArgumentException.class,()->FurnaceTransfers.Binding.decode("broken"));
        var bindings=new EnumMap<FurnaceTransfers.Role,FurnaceTransfers.Binding>(FurnaceTransfers.Role.class);
        bindings.put(FurnaceTransfers.Role.INPUT,input);bindings.put(FurnaceTransfers.Role.OUTPUT,input);
        assertFalse(FurnaceTransfers.compatible(bindings,owner));
        bindings.put(FurnaceTransfers.Role.OUTPUT,output);assertTrue(FurnaceTransfers.compatible(bindings,owner));
        bindings.put(FurnaceTransfers.Role.FUEL,new FurnaceTransfers.Binding(UUID.randomUUID(),UUID.randomUUID()));assertFalse(FurnaceTransfers.compatible(bindings,owner));
    }
    @Test void ingredientPlanSkipsWrongMaterialAndRechecksSnapshots(){
        Inventory input=MockBukkit.getMock().createInventory(null,9);
        input.setItem(0,new ItemStack(Material.DIRT,3));input.setItem(1,new ItemStack(Material.RAW_IRON,4));
        ItemStack[] slots={null,null,new ItemStack(Material.IRON_INGOT,2)};FurnaceInventory furnace=furnace(slots);
        var plan=FurnaceTransfers.plan(input,furnace,FurnaceTransfers.Role.INPUT,x->x.getType()==Material.RAW_IRON);
        assertNotNull(plan);assertEquals(Material.RAW_IRON,plan.item().getType());assertEquals(4,input.getItem(1).getAmount());assertNull(slots[0]);
        slots[2]=new ItemStack(Material.IRON_INGOT,3);assertFalse(plan.commit(input,furnace));assertEquals(4,input.getItem(1).getAmount());
        var next=FurnaceTransfers.plan(input,furnace,FurnaceTransfers.Role.INPUT,x->x.getType()==Material.RAW_IRON);
        assertTrue(next.commit(input,furnace));assertEquals(3,input.getItem(1).getAmount());assertEquals(1,slots[0].getAmount());assertEquals(3,slots[2].getAmount());
        assertEquals(3,input.getItem(0).getAmount());
        slots[0]=new ItemStack(Material.RAW_IRON,64);assertNull(FurnaceTransfers.plan(input,furnace,FurnaceTransfers.Role.INPUT,x->true));
    }
    @Test void fuelAndOutputUseCorrectSlotsRespectCapacityAndBuckets(){
        Inventory source=MockBukkit.getMock().createInventory(null,9);
        source.setItem(0,new ItemStack(Material.DIRT));source.setItem(1,new ItemStack(Material.COAL,2));
        ItemStack[] slots={new ItemStack(Material.RAW_IRON),null,new ItemStack(Material.IRON_INGOT,3)};FurnaceInventory furnace=furnace(slots);
        var fuel=FurnaceTransfers.plan(source,furnace,FurnaceTransfers.Role.FUEL,x->false);
        assertNotNull(fuel);assertTrue(fuel.commit(source,furnace));assertEquals(Material.COAL,slots[1].getType());assertEquals(1,source.getItem(1).getAmount());
        Inventory target=MockBukkit.getMock().createInventory(null,9);
        for(int i=0;i<9;i++)target.setItem(i,new ItemStack(Material.DIRT,64));
        assertNull(FurnaceTransfers.plan(target,furnace,FurnaceTransfers.Role.OUTPUT,x->false));assertEquals(3,slots[2].getAmount());
        target.setItem(0,null);var result=FurnaceTransfers.plan(target,furnace,FurnaceTransfers.Role.OUTPUT,x->false);
        assertTrue(result.commit(target,furnace));assertEquals(2,slots[2].getAmount());assertEquals(Material.IRON_INGOT,target.getItem(0).getType());assertEquals(Material.COAL,slots[1].getType());
        slots[1]=new ItemStack(Material.BUCKET);slots[2]=null;target.setItem(1,null);
        var bucket=FurnaceTransfers.plan(target,furnace,FurnaceTransfers.Role.OUTPUT,x->false);assertTrue(bucket.commit(target,furnace));assertNull(slots[1]);assertEquals(Material.BUCKET,target.getItem(1).getType());assertEquals(Material.RAW_IRON,slots[0].getType());
    }
    @Test void commandDispatchRequiresOwnedNetworkAndValidRole()throws Exception{
        var server=MockBukkit.getMock();ChestFlow plugin=MockBukkit.load(ChestFlow.class);server.addSimpleWorld("test");
        var owner=server.addPlayer("Owner");var other=server.addPlayer("Other");owner.setOp(false);other.setOp(false);
        var field=ChestFlow.class.getDeclaredField("catalog");field.setAccessible(true);Catalog c=(Catalog)field.get(plugin);
        c.add(new Network(UUID.randomUUID(),owner.getUniqueId(),Network.Kind.CHEST,"Ore Feed"));
        var pending=ChestFlow.class.getDeclaredField("pendingFurnaces");pending.setAccessible(true);
        assertTrue(server.dispatchCommand(other,"chestlink furnace input Owner:Ore Feed"));assertFalse(((Map<?,?>)pending.get(plugin)).containsKey(other.getUniqueId()));
        assertTrue(server.dispatchCommand(owner,"chestlink furnace input Ore Feed"));assertTrue(((Map<?,?>)pending.get(plugin)).containsKey(owner.getUniqueId()));
    }
    private FurnaceInventory furnace(ItemStack[] slots){
        return (FurnaceInventory)Proxy.newProxyInstance(FurnaceInventory.class.getClassLoader(),new Class<?>[]{FurnaceInventory.class},(p,m,a)->switch(m.getName()){
            case "getStorageContents","getContents" -> InventoryOps.copy(slots);
            case "getMaxStackSize" -> 64;
            case "isFuel" -> ((ItemStack)a[0]).getType()==Material.COAL;
            case "setItem" -> {slots[(int)a[0]]=a[1]==null?null:((ItemStack)a[1]).clone();yield null;}
            case "equals" -> p==a[0];
            case "hashCode" -> System.identityHashCode(p);
            default -> throw new UnsupportedOperationException(m.getName());
        });
    }
}
