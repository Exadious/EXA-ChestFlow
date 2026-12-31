package de.exadious.chestflow;

import java.util.*;
import org.bukkit.Material;

/** Owner-local reusable material sets. References use immutable IDs, never names. */
final class FilterGroup {
    static final int MAX_GROUPS=64, MAX_MATERIALS=128;
    final UUID id,owner;
    final String name;
    final Set<Material> materials=new LinkedHashSet<>();
    FilterGroup(UUID id,UUID owner,String name){this.id=Objects.requireNonNull(id);this.owner=Objects.requireNonNull(owner);this.name=Network.validName(name);}
    static Material material(String name){
        Material m=Material.matchMaterial(name);
        if(m==null||!m.isItem()||m.isAir())throw new IllegalArgumentException("Invalid item material: "+name);
        return m;
    }
    void add(Material item){
        if(!item.isItem()||item.isAir())throw new IllegalArgumentException("Invalid item material");
        if(!materials.contains(item)&&materials.size()>=MAX_MATERIALS)throw new IllegalArgumentException("Filter group material limit reached");
        materials.add(item);
    }
}
