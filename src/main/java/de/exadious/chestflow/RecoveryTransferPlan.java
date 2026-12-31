package de.exadious.chestflow;

import org.bukkit.inventory.ItemStack;
import java.io.IOException;
import java.util.*;

/**
 * Detached strict one-stack proof. No permissions, server mutation, journal or
 * save performed here. Caller must separately freeze and revalidate participants.
 * Deliberately supports only an empty explicit destination slot, no merging.
 */
final class RecoveryTransferPlan {
    enum Direction { DEPOSIT, WITHDRAW }
    private final Direction direction;
    private final int playerSlot,storageSlot;
    private final ItemStack[] playerBefore,playerAfter,storageBefore,storageAfter;
    private RecoveryTransferPlan(Direction direction,int playerSlot,int storageSlot,
                                 ItemStack[] playerBefore,ItemStack[] storageBefore){
        this.direction=Objects.requireNonNull(direction);this.playerSlot=playerSlot;this.storageSlot=storageSlot;
        if(playerSlot<0||playerSlot>=36||storageSlot<0||storageSlot>=54
                ||playerBefore.length!=36||storageBefore.length!=54)
            throw new IllegalArgumentException("Invalid explicit slot/page size");
        this.playerBefore=copy(playerBefore);this.storageBefore=copy(storageBefore);
        playerAfter=copy(this.playerBefore);storageAfter=copy(this.storageBefore);
        ItemStack[] source=direction==Direction.DEPOSIT?playerAfter:storageAfter,
                target=direction==Direction.DEPOSIT?storageAfter:playerAfter;
        int from=direction==Direction.DEPOSIT?playerSlot:storageSlot,to=direction==Direction.DEPOSIT?storageSlot:playerSlot;
        ItemStack item=source[from];
        if(item==null||item.getAmount()<1||item.getAmount()>item.getMaxStackSize()||target[to]!=null)
            throw new IllegalArgumentException("Source must be one legal stack and target explicitly empty");
        target[to]=item.clone();source[from]=null;
    }
    private static ItemStack[] copy(ItemStack[] input){
        ItemStack[] result=new ItemStack[input.length];
        for(int i=0;i<result.length;i++)if(input[i]!=null&&!input[i].isEmpty())result[i]=input[i].clone();
        return result;
    }
    static RecoveryTransferPlan plan(Direction direction,int playerSlot,int storageSlot,ItemStack[] player,ItemStack[] storage){
        return new RecoveryTransferPlan(direction,playerSlot,storageSlot,player,storage);
    }
    ItemStack[] playerBefore(){return copy(playerBefore);}
    ItemStack[] playerAfter(){return copy(playerAfter);}
    ItemStack[] storageBefore(){return copy(storageBefore);}
    ItemStack[] storageAfter(){return copy(storageAfter);}
    Direction direction(){return direction;}
    int playerSlot(){return playerSlot;}
    int storageSlot(){return storageSlot;}
    boolean stillBefore(ItemStack[] player,ItemStack[] storage){
        return Arrays.equals(playerBefore,copy(player))&&Arrays.equals(storageBefore,copy(storage));
    }
    boolean storageAfterPlayerBefore(ItemStack[] player,ItemStack[] storage){
        return Arrays.equals(playerBefore,copy(player))&&Arrays.equals(storageAfter,copy(storage));
    }
    boolean exactAfter(ItemStack[] player,ItemStack[] storage){
        return Arrays.equals(playerAfter,copy(player))&&Arrays.equals(storageAfter,copy(storage));
    }
    /** Each array is entirely round-tripped through the pinned Paper codec;
     * no bytes should be used for a transaction unless all four checks pass. */
    static byte[] encode(ItemStack[] expected)throws IOException{
        if(expected.length!=36&&expected.length!=54)throw new IOException("Unexpected participant slot count");
        byte[] bytes=ItemStack.serializeItemsAsBytes(copy(expected));
        if(bytes.length>RecoveryPlayerEvidence.MAX_CODEC)throw new IOException("Participant codec limit");
        if(!Arrays.equals(copy(expected),copy(ItemStack.deserializeItemsFromBytes(bytes))))
            throw new IOException("Participant item codec is not exact");
        RecoveryPlayerEvidence.paperSlots(bytes,expected.length);
        return bytes;
    }
}
