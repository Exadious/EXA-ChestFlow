package de.exadious.chestflow;
import java.util.*;

final class Party {
    final UUID id,owner;
    final String name;
    enum Scope { ALL, SELECTED }
    Scope scope=Scope.ALL;
    final Set<UUID> networks=new LinkedHashSet<>();
    final Set<UUID> members=new LinkedHashSet<>(), invites=new LinkedHashSet<>();
    boolean allows(Network n,UUID viewer){return owner.equals(n.owner)&&members.contains(viewer)&&(scope==Scope.ALL||networks.contains(n.id));}
    Party(UUID id,UUID owner,String name){this.id=id;this.owner=owner;this.name=Network.validName(name);}
}
