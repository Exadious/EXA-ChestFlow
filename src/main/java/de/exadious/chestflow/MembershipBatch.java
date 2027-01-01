package de.exadious.chestflow;

import java.util.*;
import java.util.function.Function;

/** Prepare an all-or-none bounded direct membership/trust change.
 * No catalog, permissions, player lookup service or persistence side effects. */
final class MembershipBatch {
    static final int MAX_PLAYERS=32;
    record Selection(String group,List<String> players){
        Selection{if(group.isBlank())throw new IllegalArgumentException("Expected a group name");players=List.copyOf(players);}
    }
    private MembershipBatch(){}
    static Selection group(String[] args){
        int arrow=-1;
        for(int i=2;i<args.length;i++)if(args[i].equals("->")){
            if(arrow>=0)throw new IllegalArgumentException("Use one -> separator");
            arrow=i;
        }
        if(arrow<=2||arrow==args.length-1)
            throw new IllegalArgumentException("Use members add-many|remove-many <name> -> <player> [player ...]");
        return new Selection(CommandWords.join(args,2,arrow),List.of(Arrays.copyOfRange(args,arrow+1,args.length)));
    }
    static Set<UUID> plan(Set<UUID> current,UUID owner,List<String> inputs,
                         Function<String,UUID> resolve,boolean add){
        Objects.requireNonNull(current);Objects.requireNonNull(owner);Objects.requireNonNull(resolve);
        if(inputs.isEmpty()||inputs.size()>MAX_PLAYERS)throw new IllegalArgumentException("Choose 1–"+MAX_PLAYERS+" player names or UUIDs");
        Set<UUID> selected=new LinkedHashSet<>();
        for(String raw:inputs){
            if(raw==null||raw.isBlank()||raw.chars().anyMatch(Character::isWhitespace))
                throw new IllegalArgumentException("Player names or UUIDs must be individual command words");
            UUID id=resolve.apply(raw);
            if(id==null||id.equals(owner))throw new IllegalArgumentException("Unknown player or own ID: "+raw);
            if(raw.indexOf('-')>=0&&!id.toString().equalsIgnoreCase(raw))
                throw new IllegalArgumentException("Use a full canonical player UUID: "+raw);
            if(!selected.add(id))throw new IllegalArgumentException("Repeated player: "+raw);
            if(add==current.contains(id))throw new IllegalArgumentException(add?"Player is already included: "+raw:"Player is not included: "+raw);
        }
        Set<UUID> desired=new LinkedHashSet<>(current);
        if(add)desired.addAll(selected);else desired.removeAll(selected);
        return Collections.unmodifiableSet(desired);
    }
}
