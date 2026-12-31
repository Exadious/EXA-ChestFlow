package de.exadious.chestflow;

import java.nio.file.*;
import java.util.*;
import org.bukkit.Material;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import static org.junit.jupiter.api.Assertions.*;

class LegacySafetyTest {
    @TempDir Path temp;
    private static final UUID OWNER=UUID.fromString("12345678-1234-1234-1234-123456789012");
    private static final UUID MEMBER=UUID.fromString("12345678-1234-1234-1234-123456789013");
    @BeforeEach void setup(){MockBukkit.mock();MockBukkit.getMock().addSimpleWorld("world");}
    @AfterEach void teardown(){MockBukkit.unmock();}
    private Path fixture(String text)throws Exception{Path path=temp.resolve("legacy.yml");Files.writeString(path,text);return path;}
    private String chest(String fields){
        return "chests++:\n  ==: ConfigStorage\n  chests:\n    "+OWNER+":\n      Warehouse:\n        ==: ChestLinkStorage\n        inventoryName: Warehouse\n        playerUUID: "+OWNER+"\n"+fields;
    }
    @Test void importsNamedOwnerWidePartyAndExactFields()throws Exception{
        String yaml=chest("        inventory: []\n        isPublic: false\n        sortMethod: AMOUNT_DESC\n        locationInfo:\n        - ==: LocationInfo\n          Location: {'==': org.bukkit.Location, world: world, x: -1.0, y: 64.0, z: 3.0}\n")
                +"  parties:\n    "+OWNER+":\n      ==: PlayerPartyStorage\n      owner: "+OWNER+"\n      ownedParties:\n        Farm Workers:\n          ==: PlayerParty\n          owner: "+OWNER+"\n          partyName: Farm Workers\n          members: ["+MEMBER+"]\n";
        Path f=fixture(yaml);LegacyImport.Plan first=LegacyImport.read(f),second=LegacyImport.read(f);
        Network n=first.catalog().find(OWNER,Network.Kind.CHEST,"Warehouse");assertNotNull(n);assertEquals(Network.Sort.AMOUNT_DESC,n.sort);
        Party party=first.catalog().party(OWNER,"Farm Workers");assertNotNull(party);assertEquals(Party.Scope.ALL,party.scope);assertTrue(first.catalog().partyAccess(n,MEMBER));
        assertEquals(first.catalog().snapshot(),second.catalog().snapshot());assertEquals(yaml,Files.readString(f));
        Catalog roundtrip=new Catalog();roundtrip.loadSnapshot(first.catalog().snapshot());assertTrue(roundtrip.partyAccess(roundtrip.groups.get(n.id),MEMBER));
    }
    @Test void unknownAndAmbiguousLegacyFieldsFailClosed()throws Exception{
        for(String suffix:List.of(
                "        items: []\n",
                "        inventory: []\n        unknownField: 42\n",
                "        inventory: []\n        isPublic: 'true'\n",
                "        inventory: []\n        locationInfo: []\n        locations: [{world: world, x: 1, y: 64, z: 1}]\n")){
            String yaml=chest(suffix);Path f=fixture(yaml);assertThrows(IllegalArgumentException.class,()->LegacyImport.read(f));assertEquals(yaml,Files.readString(f));
        }
    }
    @Test void refusesUnrecognizedRootAndUnknownSortRatherThanMarkingImported()throws Exception{
        Path f=fixture("chests++:\n  something: []\n");assertThrows(IllegalArgumentException.class,()->LegacyImport.read(f));
        Path unknownSort=fixture(chest("        inventory: []\n        sortMethod: UNKNOWN\n"));assertThrows(IllegalArgumentException.class,()->LegacyImport.read(unknownSort));
    }
    @Test void refusesInvalidItemAmountsAliasesAndConflicts(){
        assertThrows(IllegalArgumentException.class,()->LegacyImport.decodeItem(Map.of("==","wrong.Item","type","DIAMOND")));
        for(Object value:List.of(0,-1,1.5,"7",Long.MAX_VALUE))
            assertThrows(IllegalArgumentException.class,()->LegacyImport.decodeItem(Map.of("type","DIAMOND","amount",value)));
        assertThrows(IllegalArgumentException.class,()->LegacyImport.decodeItem(Map.of("type","DIAMOND","amount",2,"count",3)));
    }
    @Test void confirmRequiresPreviewFromSameSenderAndSameSource()throws Exception{
        var server=MockBukkit.getMock();ChestFlow plugin=MockBukkit.load(ChestFlow.class);
        var console=server.getConsoleSender();
        Path source=plugin.getDataFolder().toPath().getParent().resolve("ChestsPlusPlus/data/storage.yml");
        Files.createDirectories(source.getParent());
        Files.writeString(source,chest("        inventory: []\n"));
        var field=ChestFlow.class.getDeclaredField("catalog");field.setAccessible(true);
        server.dispatchCommand(console,"chestflow migrate confirm");assertTrue(((Catalog)field.get(plugin)).groups.isEmpty());
        server.dispatchCommand(console,"chestflow migrate");
        Files.writeString(source,chest("        inventory: []\n        isPublic: true\n"));
        server.dispatchCommand(console,"chestflow migrate confirm");assertTrue(((Catalog)field.get(plugin)).groups.isEmpty());
        server.dispatchCommand(console,"chestflow migrate");server.dispatchCommand(console,"chestflow migrate confirm");
        assertEquals(1,((Catalog)field.get(plugin)).groups.size());assertTrue(((Catalog)field.get(plugin)).find(OWNER,Network.Kind.CHEST,"Warehouse").publiclyAccessible);
    }
}
