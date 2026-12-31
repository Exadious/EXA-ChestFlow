package de.exadious.chestflow;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Chest;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import static org.junit.jupiter.api.Assertions.*;

class DoubleChestsTest {
    @BeforeEach void setup(){MockBukkit.mock();}
    @AfterEach void teardown(){MockBukkit.unmock();}

    private void configure(Block block,Material type,BlockFace facing,Chest.Type half){
        block.setType(type);
        Chest data=(Chest)block.getBlockData();
        data.setFacing(facing);data.setType(half);block.setBlockData(data);
    }
    @Test void reciprocalGeometryForEachFacingAndOrdinaryPairMaterial(){
        var world=MockBukkit.getMock().addSimpleWorld("pairs");
        world.loadChunk(0,0);
        Block center=world.getBlockAt(8,70,8);
        for(Material material:new Material[]{Material.CHEST,Material.TRAPPED_CHEST}){
            for(BlockFace facing:new BlockFace[]{BlockFace.NORTH,BlockFace.EAST,BlockFace.SOUTH,BlockFace.WEST}){
                BlockFace side=switch(facing){case NORTH->BlockFace.EAST;case EAST->BlockFace.SOUTH;case SOUTH->BlockFace.WEST;default->BlockFace.NORTH;};
                Block mate=center.getRelative(side);
                configure(center,material,facing,Chest.Type.LEFT);
                configure(mate,material,facing,Chest.Type.RIGHT);
                assertEquals(Network.Node.of(mate),DoubleChests.partnerNode(center));
                assertEquals(Network.Node.of(center),DoubleChests.partnerNode(mate));
                assertEquals(mate,DoubleChests.reciprocal(center));
                assertEquals(center,DoubleChests.reciprocal(mate));
                configure(mate,material,facing,Chest.Type.SINGLE);
                assertNull(DoubleChests.reciprocal(center));
                assertNull(DoubleChests.partnerNode(mate));
            }
        }
    }
    @Test void missingNeighborDoesNotLoadAnotherChunk(){
        var world=MockBukkit.getMock().addSimpleWorld("border");
        Block left=world.getBlockAt(15,70,8);
        configure(left,Material.CHEST,BlockFace.NORTH,Chest.Type.LEFT);
        if(world.isChunkLoaded(1,0))world.unloadChunk(1,0,false);
        assertFalse(world.isChunkLoaded(1,0));
        assertEquals(new Network.Node(world.getUID(),16,70,8),DoubleChests.partnerNode(left));
        assertNull(DoubleChests.reciprocal(left));
        assertFalse(world.isChunkLoaded(1,0));
    }
}
