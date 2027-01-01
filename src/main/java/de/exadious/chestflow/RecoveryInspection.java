package de.exadious.chestflow;

import java.util.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.command.CommandSender;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** Read-only, bounded-output diagnostics for quarantined state. Does not reconcile or unlock it. */
final class RecoveryInspection {
    static final int PAGE_SIZE=20;
    private RecoveryInspection(){}
    private record Stock(int occupied,long items){}
    private static Stock stock(Inventory inventory){
        int occupied=0;long items=0;
        for(ItemStack item:inventory.getStorageContents())if(item!=null&&!item.getType().isAir()&&item.getAmount()>0){occupied++;items+=item.getAmount();}
        return new Stock(occupied,items);
    }
    private static int page(String raw,int count){
        int max=Math.max(1,(count+PAGE_SIZE-1)/PAGE_SIZE);
        int page;
        try{page=Integer.parseInt(raw);}catch(NumberFormatException e){throw new IllegalArgumentException("Invalid page: use 1–"+max);}
        if(page<1||page>max)throw new IllegalArgumentException("Invalid page: use 1–"+max);
        return page;
    }
    private static String totals(Network n){
        long items=0;int occupied=0;
        for(Inventory inventory:n.pages()){Stock s=stock(inventory);occupied+=s.occupied();items+=s.items();}
        return "pages="+n.pages().size()+" slots="+occupied+" items="+items;
    }
    private static String nodeStatus(Network.Node node,Network group,Catalog catalog){
        World world=Bukkit.getWorld(node.world());
        if(world==null)return "WORLD_MISSING";
        if(node.y()<world.getMinHeight()||node.y()>=world.getMaxHeight())return "OUT_OF_BOUNDS";
        Block block=node.loadedBlock();
        if(block==null)return "CHUNK_UNLOADED";
        if(group.kind==Network.Kind.CRAFT)return block.getType()==Material.CRAFTING_TABLE?"CRAFTING_TABLE":"TYPE_MISMATCH "+block.getType();
        BlockState state=block.getState();
        if(!(state instanceof Chest||state instanceof Barrel))return "TYPE_MISMATCH "+block.getType();
        Container container=(Container)state;
        String pairing="";
        if(state instanceof Chest&&block.getBlockData() instanceof org.bukkit.block.data.type.Chest d&&d.getType()!=org.bukkit.block.data.type.Chest.Type.SINGLE){
            Block peer=DoubleChests.reciprocal(block);
            pairing=peer!=null&&catalog.blocks.get(Network.Node.of(peer))==group?" PAIRED_SAME_GROUP":" PAIR_UNRESOLVED";
        }
        // Never open a live inventory or resolve a pending loot table. A chest
        // snapshot describes that individual half, not the combined inventory.
        if(state instanceof org.bukkit.loot.Lootable loot&&loot.getLootTable()!=null)
            return block.getType()+" LOOT_TABLE_NOT_INSPECTED"+(container.isLocked()?" LOCKED":"")+pairing;
        Stock raw=stock(container.getSnapshotInventory());
        return block.getType()+" "+(raw.occupied()==0?"RAW_EMPTY":"RAW_ITEMS")+" slots="+raw.occupied()+" items="+raw.items()
                +(container.isLocked()?" LOCKED":"")+pairing;
    }
    static void reportIntent(CommandSender sender,java.nio.file.Path directory){
        try{
            RecoveryIntentJournal.Intent intent=RecoveryIntentJournal.load(directory);
            sender.sendMessage("Pending intent envelope: valid checksum and structure; transaction="+intent.transaction()
                    +" player="+intent.player().id()+" group="+intent.storage().id()+" page="+(intent.page()+1)
                    +" direction="+intent.direction()+" codec="+intent.codec()+" format="+(intent.binding()==null?1:2)+". Participant consistency NOT verified.");
        }catch(java.io.IOException|RuntimeException ex){
            sender.sendMessage("Pending intent envelope: unreadable, unsupported or corrupt; preserve it unchanged. No replay.");
        }
    }
    static void reportCompletion(CommandSender sender,java.nio.file.Path directory,UUID storageMarker){
        try{
            var witness=RecoveryReceiptEvidence.load(directory);
            if(witness==null){sender.sendMessage("Completion witness: absent; storage marker "+(storageMarker==null?"absent":"present")+".");return;}
            sender.sendMessage("Completion witness: valid checksum; transaction="+witness.transaction()
                    +"; type="+witness.kind()+"; storage marker "+(witness.transaction().equals(storageMarker)?"matches":"DOES NOT MATCH")
                    +". Later state and player changes NOT verified; no replay.");
        }catch(java.io.IOException|RuntimeException ex){sender.sendMessage("Completion witness: unreadable, unsupported or corrupt; preserve it unchanged. No replay.");}
    }
    static void report(CommandSender sender,Catalog catalog,boolean startupSnapshot,String[] args){
        sender.sendMessage("ChestFlow recovery: READ ONLY; quarantine remains enabled. No items or files will be changed.");
        sender.sendMessage(startupSnapshot?"Source: catalog loaded at startup, NOT a reconciliation with world or player files."
                :"Source: frozen in-memory catalog; may differ from the last durable state.yml.");
        if(catalog.lastRecoveryTransaction()!=null)
            sender.sendMessage("Recorded storage transaction ID: "+catalog.lastRecoveryTransaction()+"; not proof of a matching player save.");
        try{
            if(args.length>=2&&args[1].equalsIgnoreCase("list")&&args.length<=3){
                List<Network> groups=catalog.groups.values().stream().sorted(java.util.Comparator.comparing(n->n.id)).toList();
                int p=page(args.length==3?args[2]:"1",groups.size());
                sender.sendMessage("Recovery groups: "+groups.size()+"; page "+p+"/"+Math.max(1,(groups.size()+PAGE_SIZE-1)/PAGE_SIZE));
                for(Network n:groups.subList((p-1)*PAGE_SIZE,Math.min(p*PAGE_SIZE,groups.size())))
                    sender.sendMessage(n.id+" "+n.kind+" name="+n.name+" owner="+n.owner+" nodes="+n.nodes.size()+" "+totals(n));
            }else if(args.length>=3&&args[1].equalsIgnoreCase("inspect")&&args.length<=4){
                UUID id;
                try{id=UUID.fromString(args[2]);}catch(IllegalArgumentException ex){throw new IllegalArgumentException("Expected a network UUID from recovery list.");}
                Network n=catalog.groups.get(id);if(n==null)throw new IllegalArgumentException("Unknown network UUID.");
                List<Network.Node> nodes=n.nodes.stream().sorted(java.util.Comparator.comparing(Network.Node::encode)).toList();
                int p=page(args.length==4?args[3]:"1",nodes.size());
                sender.sendMessage("Recovery network "+n.id+" "+n.kind+" name="+n.name+" "+totals(n)+" nodes="+nodes.size()+" page "+p+"/"+Math.max(1,(nodes.size()+PAGE_SIZE-1)/PAGE_SIZE));
                for(Network.Node node:nodes.subList((p-1)*PAGE_SIZE,Math.min(p*PAGE_SIZE,nodes.size()))){
                    String status;
                    try{status=nodeStatus(node,n,catalog);}catch(RuntimeException ex){status="INSPECTION_FAILED "+ex.getClass().getSimpleName();}
                    sender.sendMessage(node.encode()+" "+status);
                }
            }else sender.sendMessage("Usage: chestflow recovery list [page] | chestflow recovery inspect <network UUID> [page] | chestflow recovery classify [relative player UUID.dat]");
        }catch(IllegalArgumentException ex){sender.sendMessage("Recovery inspection: "+ex.getMessage());}
        sender.sendMessage("Keep state.running. Back up plugin, world and player data with the server stopped; inspect unresolved nodes offline. A clean-looking report does not prove item conservation.");
    }
}
