package de.exadious.chestflow;
import java.io.*;
import java.util.*;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RecoveryExactClassificationTest {
    private static final UUID PLAYER=UUID.randomUUID(), GROUP=UUID.randomUUID(), PRIOR_PLAYER=UUID.randomUUID(), PRIOR_STORAGE=UUID.randomUUID(), TX=UUID.randomUUID();
    private static final String CODEC="paper-26.3-item-bytes-v1";
    private byte[] item(int count,int meta)throws IOException{
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        try(DataOutputStream o=new DataOutputStream(new GZIPOutputStream(b))){
            o.writeByte(10);o.writeUTF("");o.writeByte(3);o.writeUTF("DataVersion");o.writeInt(5023);
            o.writeByte(8);o.writeUTF("id");o.writeUTF("minecraft:diamond");o.writeByte(3);o.writeUTF("count");o.writeInt(count);
            o.writeByte(10);o.writeUTF("components");o.writeByte(10);o.writeUTF("minecraft:custom_data");o.writeByte(3);o.writeUTF("fixture");o.writeInt(meta);
            o.writeByte(0);o.writeByte(0);o.writeByte(0);
        }return b.toByteArray();
    }
    private byte[] codec(int n,Map<Integer,byte[]> stacks)throws IOException{
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        try(DataOutputStream o=new DataOutputStream(b)){o.writeByte(1);o.writeInt(n);for(int i=0;i<n;i++){byte[] slot=stacks.get(i);if(slot==null)o.writeInt(0);else{o.writeInt(slot.length);o.write(slot);}}}return b.toByteArray();
    }
    private RecoveryIntentJournal.Intent intent(RecoveryIntentJournal.Direction dir,int page,String codec,byte[] pb,byte[] pa,byte[] sb,byte[] sa){
        return new RecoveryIntentJournal.Intent(TX,codec,dir,page,
                new RecoveryIntentJournal.Participant(PLAYER,PRIOR_PLAYER,pb,pa),
                new RecoveryIntentJournal.Participant(GROUP,PRIOR_STORAGE,sb,sa));
    }
    private RecoveryIntentJournal.Intent deposit()throws IOException{return intent(RecoveryIntentJournal.Direction.DEPOSIT,0,CODEC,
            codec(36,Map.of(3,item(16,7))),codec(36,Map.of()),codec(54,Map.of()),codec(54,Map.of(10,item(16,7))));}
    private RecoveryPlayerEvidence.Evidence pe(UUID id,UUID m,List<String> items){return new RecoveryPlayerEvidence.Evidence(id,m,items);}
    private RecoveryExactClassification.Storage se(UUID id,int page,UUID m,List<String> items){return new RecoveryExactClassification.Storage(id,page,m,items);}
    @Test void exactBothAndMixedClassification()throws IOException{
        var i=deposit();var e=RecoveryExactClassification.expected(i);
        assertEquals(3,e.playerSlot());assertEquals(10,e.storageSlot());
        var beforeP=pe(PLAYER,PRIOR_PLAYER,e.playerBefore());var afterP=pe(PLAYER,TX,e.playerAfter());
        var beforeS=se(GROUP,0,PRIOR_STORAGE,e.storageBefore());var afterS=se(GROUP,0,TX,e.storageAfter());
        assertEquals(RecoveryExactClassification.Assessment.BOTH_BEFORE,RecoveryExactClassification.classify(i,beforeP,beforeS).assessment());
        assertEquals(RecoveryExactClassification.Assessment.BOTH_AFTER,RecoveryExactClassification.classify(i,afterP,afterS).assessment());
        assertEquals(RecoveryExactClassification.Assessment.MIXED_REVIEW,RecoveryExactClassification.classify(i,beforeP,afterS).assessment());
        assertEquals(RecoveryExactClassification.Assessment.MIXED_REVIEW,RecoveryExactClassification.classify(i,afterP,beforeS).assessment());
    }
    @Test void wrongMarkerIdentityPageOrAbsentParticipantUnknown()throws IOException{
        var i=deposit();var e=RecoveryExactClassification.expected(i);var afterP=pe(PLAYER,TX,e.playerAfter());var afterS=se(GROUP,0,TX,e.storageAfter());
        assertEquals(RecoveryExactClassification.Assessment.UNKNOWN_RETAIN,RecoveryExactClassification.classify(i,pe(PLAYER,TX,e.playerBefore()),afterS).assessment());
        assertEquals(RecoveryExactClassification.Assessment.UNKNOWN_RETAIN,RecoveryExactClassification.classify(i,pe(UUID.randomUUID(),TX,e.playerAfter()),afterS).assessment());
        assertEquals(RecoveryExactClassification.Assessment.UNKNOWN_RETAIN,RecoveryExactClassification.classify(i,afterP,se(GROUP,1,TX,e.storageAfter())).assessment());
        assertEquals(RecoveryExactClassification.Assessment.UNKNOWN_RETAIN,RecoveryExactClassification.classify(i,null,afterS).assessment());
        assertEquals(RecoveryExactClassification.Assessment.UNKNOWN_RETAIN,RecoveryExactClassification.classify(i,afterP,null).assessment());
    }
    @Test void sameMaterialCountButDifferentTypedComponentUnknown()throws IOException{
        var i=deposit();var e=RecoveryExactClassification.expected(i);
        var changed=se(GROUP,0,TX,RecoveryPlayerEvidence.paperSlots(codec(54,Map.of(10,item(16,8))),54));
        assertEquals(RecoveryExactClassification.Assessment.UNKNOWN_RETAIN,RecoveryExactClassification.classify(i,pe(PLAYER,TX,e.playerAfter()),changed).assessment());
    }
    @Test void nonConservingBeforeAfterIntentRefusedEvenWithValidFrame()throws IOException{
        var i=deposit();byte[] pb=i.player().before(),pa=i.player().after(),sb=i.storage().before(),sa=i.storage().after();
        var dir=i.direction();
        assertThrows(IOException.class,()->RecoveryExactClassification.expected(intent(dir,0,CODEC,pb,pa,sb,codec(54,Map.of(10,item(15,7))))));
        assertThrows(IOException.class,()->RecoveryExactClassification.expected(intent(dir,0,CODEC,pb,pa,sb,codec(54,Map.of(10,item(16,8))))));
        assertThrows(IOException.class,()->RecoveryExactClassification.expected(intent(dir,0,CODEC,codec(36,Map.of(3,item(16,7),4,item(16,7))),pa,sb,sa)));
        assertThrows(IOException.class,()->RecoveryExactClassification.expected(intent(dir,0,CODEC,pb,pa,codec(54,Map.of(10,item(15,7))),sa)));
    }
    @Test void exactReverseLegitimateAndWrongDirectionRejected()throws IOException{
        var i=deposit();var dir=RecoveryIntentJournal.Direction.WITHDRAW;
        var reverse=intent(dir,0,CODEC,i.player().after(),i.player().before(),i.storage().after(),i.storage().before());
        var e=RecoveryExactClassification.expected(reverse);assertEquals(3,e.playerSlot());assertEquals(10,e.storageSlot());
        assertThrows(IOException.class,()->RecoveryExactClassification.expected(intent(dir,0,CODEC,i.player().before(),i.player().after(),i.storage().before(),i.storage().after())));
    }
    @Test void unsupportedCodecAndMultiPageRefused()throws IOException{
        var i=deposit();
        assertThrows(IOException.class,()->RecoveryExactClassification.expected(intent(i.direction(),0,"unknown",i.player().before(),i.player().after(),i.storage().before(),i.storage().after())));
        assertThrows(IOException.class,()->RecoveryExactClassification.expected(intent(i.direction(),1,CODEC,i.player().before(),i.player().after(),i.storage().before(),i.storage().after())));
    }
    @Test void v2BindingPreservesSameExactItemEvidence()throws IOException{
        var i=deposit();var bound=new RecoveryIntentJournal.Intent(i.transaction(),i.codec(),i.direction(),i.page(),i.player(),i.storage(),
                new RecoveryIntentJournal.Binding("world/players/data/"+PLAYER+".dat","1".repeat(64),"2".repeat(64),"3".repeat(64)));
        assertEquals(RecoveryExactClassification.expected(i),RecoveryExactClassification.expected(bound));
    }
}
