package de.exadious.chestflow;
import java.util.*;

final class Party {
    final UUID id,owner;
    final String name;
    final Set<UUID> members=new LinkedHashSet<>(), invites=new LinkedHashSet<>();
    Party(UUID id,UUID owner,String name){this.id=id;this.owner=owner;this.name=Network.validName(name);}
}
