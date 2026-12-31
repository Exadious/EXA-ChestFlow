package de.exadious.chestflow;

import java.util.LinkedHashSet;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.inventory.DoubleChestInventory;
import org.bukkit.inventory.Inventory;

/** Geometry and raw inventory identities of ordinary wooden chest pairs.
 * Partner lookup never loads a chunk; reciprocal type/facing is mandatory. */
final class DoubleChests {
    private DoubleChests(){}
    static Network.Node partnerNode(Block block){
        if(block==null||(block.getType()!=Material.CHEST&&block.getType()!=Material.TRAPPED_CHEST)
                ||!(block.getBlockData() instanceof org.bukkit.block.data.type.Chest data)
                ||data.getType()==org.bukkit.block.data.type.Chest.Type.SINGLE)return null;
        BlockFace side=switch(data.getFacing()){
            case NORTH -> BlockFace.EAST;
            case EAST -> BlockFace.SOUTH;
            case SOUTH -> BlockFace.WEST;
            case WEST -> BlockFace.NORTH;
            default -> null;
        };
        if(side==null)return null;
        if(data.getType()==org.bukkit.block.data.type.Chest.Type.RIGHT)side=side.getOppositeFace();
        return new Network.Node(block.getWorld().getUID(),block.getX()+side.getModX(),block.getY(),block.getZ()+side.getModZ());
    }
    static Block reciprocal(Block block){
        Network.Node node=partnerNode(block);if(node==null)return null;
        Block other=node.loadedBlock();
        return other!=null&&other.getType()==block.getType()&&Network.Node.of(block).equals(partnerNode(other))
                &&block.getBlockData() instanceof org.bukkit.block.data.type.Chest first
                &&other.getBlockData() instanceof org.bukkit.block.data.type.Chest second
                &&first.getFacing()==second.getFacing()&&first.getType()!=second.getType()?other:null;
    }
    static boolean emptyHalf(Block block){
        return block.getState() instanceof Chest chest&&!chest.isLocked()&&chest.getLootTable()==null&&chest.getBlockInventory().isEmpty();
    }
    static Set<Network.Node> rawNodes(Inventory inventory){
        Set<Network.Node> nodes=new LinkedHashSet<>();
        if(inventory instanceof DoubleChestInventory pair){
            Network.Node left=Network.Node.of(pair.getLeftSide().getLocation()),right=Network.Node.of(pair.getRightSide().getLocation());
            if(left!=null)nodes.add(left);if(right!=null)nodes.add(right);
        }
        Network.Node normal=Network.Node.of(inventory.getLocation());if(normal!=null)nodes.add(normal);
        return nodes;
    }
}
