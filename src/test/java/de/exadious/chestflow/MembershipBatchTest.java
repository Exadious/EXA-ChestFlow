package de.exadious.chestflow;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MembershipBatchTest {
    private final UUID owner=new UUID(0,1), first=new UUID(0,2), second=new UUID(0,3), existing=new UUID(0,4);
    private UUID resolve(String word){return switch(word){case "Owner"->owner;case "First"->first;case "Second"->second;case "Existing"->existing;default-> {try{yield UUID.fromString(word);}catch(IllegalArgumentException ex){yield null;}}};}
    @Test void parsesMultiwordGroupAndRejectsBadSeparators(){
        var selection=MembershipBatch.group(new String[]{"members","add-many","Bulk","Vault","->","First","Second"});
        assertEquals("Bulk Vault",selection.group());assertEquals(List.of("First","Second"),selection.players());
        for(String[] invalid:List.of(new String[]{"members","add-many","Vault","First"},new String[]{"members","add-many","->","First"},new String[]{"members","add-many","Vault","->"},new String[]{"members","add-many","Vault","->","First","->","Second"}))assertThrows(IllegalArgumentException.class,()->MembershipBatch.group(invalid));
    }
    @Test void addRemoveAreDetachedAndKeepIndependentEntries(){
        var original=new LinkedHashSet<>(Set.of(existing));var added=MembershipBatch.plan(original,owner,List.of("First","Second"),this::resolve,true);
        assertEquals(Set.of(existing,first,second),added);assertEquals(Set.of(existing),original);
        assertEquals(Set.of(existing),MembershipBatch.plan(added,owner,List.of("First","Second"),this::resolve,false));assertThrows(UnsupportedOperationException.class,()->added.remove(existing));
    }
    @Test void rejectsEntireInvalidBatchBeforeMutatingOriginal(){
        var original=new LinkedHashSet<>(Set.of(existing));
        for(var invalid:List.of(List.of("First","Unknown"),List.of("First",first.toString()),List.of("First","Owner"),List.of("First","Existing"),List.of("First",""),List.of("First","0-0-0-0-3"),List.<String>of(),Collections.nCopies(33,"First"))){
            assertThrows(IllegalArgumentException.class,()->MembershipBatch.plan(original,owner,invalid,this::resolve,true));assertEquals(Set.of(existing),original);
        }
        assertThrows(IllegalArgumentException.class,()->MembershipBatch.plan(original,owner,List.of("Existing","Second"),this::resolve,false));assertEquals(Set.of(existing),original);
    }
    @Test void denyOnlyLegacyMapKeepsCanonicalAndAdminSemantics(){
        var node=LegacyPermissionDenials.node(Network.Kind.CHEST,"remote");assertEquals("chestlink.remote-open",node);
        assertEquals("chestlink.autocraft.remote-open",LegacyPermissionDenials.node(Network.Kind.CRAFT,"remote"));assertEquals("chestlink.party.accept_invite",LegacyPermissionDenials.partyNode("accept"));
        assertNull(LegacyPermissionDenials.node(Network.Kind.CRAFT,"members"));
        assertTrue(LegacyPermissionDenials.allows(true,false,false,node,x->true,x->false));
        assertFalse(LegacyPermissionDenials.allows(true,false,true,node,x->true,x->false));
        assertTrue(LegacyPermissionDenials.allows(true,false,true,node,x->false,x->false));
        assertTrue(LegacyPermissionDenials.allows(true,false,true,node,x->true,x->true));
        assertFalse(LegacyPermissionDenials.allows(false,false,true,node,x->true,x->true));
        assertTrue(LegacyPermissionDenials.allows(false,true,true,node,x->true,x->false));
    }
}
