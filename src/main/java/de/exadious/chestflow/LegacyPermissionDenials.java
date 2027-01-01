package de.exadious.chestflow;

import java.util.Map;
import java.util.function.Predicate;

/** Opt-in, deny-only compatibility with documented legacy permission nodes.
 * Never interprets a legacy grant as a new ChestFlow grant or admin bypass. */
final class LegacyPermissionDenials {
    private static final Map<String,String> CHEST=Map.of(
            "create","chestlink.add","open","chestlink.open","remote","chestlink.remote-open",
            "menu","chestlink.menu","remove","chestlink.remove","members","chestlink.member","sort","chestlink.sort");
    private static final Map<String,String> CRAFT=Map.of(
            "create","chestlink.autocraft.add","open","chestlink.autocraft.open",
            "remote","chestlink.autocraft.remote-open","remove","chestlink.autocraft.remove");
    private static final Map<String,String> PARTY=Map.of(
            "create","chestlink.party.create","invite","chestlink.party.invite","accept","chestlink.party.accept_invite");
    private LegacyPermissionDenials(){}
    static String node(Network.Kind k,String op){return (k==Network.Kind.CHEST?CHEST:CRAFT).get(op);}
    static String partyNode(String op){return PARTY.get(op);}
    static boolean allows(boolean canonical,boolean bypass,boolean enabled,String legacy,Predicate<String> set,Predicate<String> value){
        // Preserve the existing canonical admin bypass; no old node can grant it.
        if(bypass)return true;
        if(!canonical)return false;
        return !enabled||legacy==null||!set.test(legacy)||value.test(legacy);
    }
}
