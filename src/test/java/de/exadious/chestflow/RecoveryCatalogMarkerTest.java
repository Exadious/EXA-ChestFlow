package de.exadious.chestflow;

import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;

import static org.junit.jupiter.api.Assertions.*;

class RecoveryCatalogMarkerTest {
    @BeforeEach void setup(){MockBukkit.mock();}
    @AfterEach void teardown(){MockBukkit.unmock();}

    @Test void formatOneRemainsUnchangedBeforeFirstMarker()throws Exception{
        Catalog old=new Catalog();
        String snapshot=old.snapshot();
        assertTrue(snapshot.startsWith("format: 1"));
        assertFalse(snapshot.contains("last-recovery-transaction"));
        Catalog restored=new Catalog();restored.loadSnapshot(snapshot);
        assertNull(restored.lastRecoveryTransaction());
        assertTrue(old.sameState(restored));
    }

    @Test void formatTwoStoresMarkerWithExactVirtualStackAndPersistsAcrossLaterSnapshots()throws Exception{
        Catalog c=new Catalog();
        UUID owner=UUID.randomUUID(),id=UUID.randomUUID(),txn=UUID.randomUUID();
        Network n=new Network(id,owner,Network.Kind.CHEST,"Vault");
        c.add(n);n.inventory.setItem(4,new ItemStack(Material.DIAMOND,17));
        c.recordRecoveryTransaction(txn);
        String snapshot=c.snapshot();
        assertTrue(snapshot.startsWith("format: 2"));
        assertTrue(snapshot.contains("last-recovery-transaction: "+txn));
        Catalog restored=new Catalog();restored.loadSnapshot(snapshot);
        assertEquals(txn,restored.lastRecoveryTransaction());
        assertTrue(c.sameState(restored));
        assertEquals(17,restored.groups.get(id).inventory.getItem(4).getAmount());
        restored.groups.get(id).name="Renamed";
        Catalog after=new Catalog();after.loadSnapshot(restored.snapshot());
        assertEquals(txn,after.lastRecoveryTransaction());
        assertTrue(restored.sameState(after));
    }

    @Test void formatTwoCannotBeDecodedWithoutCanonicalMarker()throws Exception{
        String old=new Catalog().snapshot();
        String base=old.replace("format: 1","format: 2");
        assertThrows(IllegalArgumentException.class,()->new Catalog().loadSnapshot(base));
        assertThrows(IllegalArgumentException.class,()->new Catalog().loadSnapshot(base+"last-recovery-transaction: 1-1-1-1-1\n"));
        assertThrows(IllegalArgumentException.class,()->new Catalog().loadSnapshot(base+"last-recovery-transaction: 7\n"));
        assertThrows(IllegalArgumentException.class,()->new Catalog().loadSnapshot(base+"last-recovery-transaction: '"+"E9ED110E-BF6C-4C3A-A9C2-62CC80FD7ABE"+"'\n"));
        assertThrows(IllegalArgumentException.class,()->new Catalog().loadSnapshot(old+"last-recovery-transaction: "+UUID.randomUUID()+"\n"));
    }

    @Test void markerCannotBeClearedOrReusedAndParticipatesInEquality(){
        Catalog a=new Catalog(),b=new Catalog();
        UUID txn=UUID.randomUUID();
        a.recordRecoveryTransaction(txn);
        assertFalse(a.sameState(b));
        b.recordRecoveryTransaction(txn);
        assertTrue(a.sameState(b));
        assertThrows(NullPointerException.class,()->a.recordRecoveryTransaction(null));
        assertThrows(IllegalArgumentException.class,()->a.recordRecoveryTransaction(txn));
        assertEquals(txn,a.lastRecoveryTransaction());
    }
}
