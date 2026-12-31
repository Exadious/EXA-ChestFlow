package de.exadious.chestflow;

import org.junit.jupiter.api.Test;
import java.io.*;
import java.util.*;
import java.util.zip.GZIPOutputStream;
import static org.junit.jupiter.api.Assertions.*;

class RecoveryPlayerEvidenceTest {
    private static final UUID PLAYER=UUID.fromString("c0136c95-fd10-36b9-b14f-0d5454b95692");
    private static final UUID MARKER=UUID.fromString("e9ed110e-bf6c-4c3a-a9c2-62cc80fd7abe");
    private static final String KEY="exa-chestflow:transfer-marker";
    interface Writer {void write(DataOutputStream out)throws IOException;}
    private byte[] bytes(Writer writer)throws IOException{
        var raw=new ByteArrayOutputStream();
        try(var out=new DataOutputStream(raw)){writer.write(out);}
        return raw.toByteArray();
    }
    private void tag(DataOutputStream out,int type,String name,Writer w)throws IOException{out.writeByte(type);out.writeUTF(name);w.write(out);}
    private void item(DataOutputStream out,int type,int count,boolean reorder)throws IOException{
        Writer id=o->tag(o,8,"id",v->v.writeUTF("minecraft:diamond"));
        Writer amount=o->tag(o,type,"count",v->{if(type==3)v.writeInt(count);else v.writeByte(count);});
        Writer components=o->tag(o,10,"components",v->{tag(v,10,"minecraft:custom_data",z->{tag(z,3,"fixture",x->x.writeInt(7));z.writeByte(0);});v.writeByte(0);});
        if(reorder){components.write(out);amount.write(out);id.write(out);}
        else{id.write(out);amount.write(out);components.write(out);}
    }
    private byte[] gzipRoot(Writer body)throws IOException{
        var raw=new ByteArrayOutputStream();
        try(var out=new DataOutputStream(new GZIPOutputStream(raw))){
            out.writeByte(10);out.writeUTF("");body.write(out);out.writeByte(0);
        }
        return raw.toByteArray();
    }
    private byte[] player(UUID player,String marker,int version,int slot,int count,boolean equipment,boolean duplicate,boolean duplicateSlot)throws IOException{
        return gzipRoot(out->{
            tag(out,3,"DataVersion",v->v.writeInt(version));
            tag(out,11,"UUID",v->{v.writeInt(4);v.writeLong(player.getMostSignificantBits());v.writeLong(player.getLeastSignificantBits());});
            tag(out,9,"Inventory",v->{v.writeByte(10);v.writeInt(duplicateSlot?2:1);for(int i=0;i<(duplicateSlot?2:1);i++){tag(v,1,"Slot",z->z.writeByte(slot));item(v,3,count,false);v.writeByte(0);}});
            if(marker!=null)tag(out,10,"BukkitValues",v->{tag(v,8,KEY,x->x.writeUTF(marker));v.writeByte(0);});
            if(equipment)tag(out,10,"equipment",v->{tag(v,10,"offhand",x->{item(x,3,1,false);x.writeByte(0);});v.writeByte(0);});
            if(duplicate)tag(out,3,"DataVersion",v->v.writeInt(version));
        });
    }
    private byte[] normal()throws IOException{return player(PLAYER,MARKER.toString(),5023,5,16,false,false,false);}
    private byte[] codec(int type,int count,int slot,int size,boolean trailing)throws IOException{
        byte[] data=gzipRoot(o->{tag(o,3,"DataVersion",v->v.writeInt(5023));item(o,type,count,true);});
        return bytes(o->{o.writeByte(1);o.writeInt(size);for(int i=0;i<size;i++){if(i==slot){o.writeInt(data.length);o.write(data);}else o.writeInt(0);}if(trailing)o.writeByte(1);});
    }
    private RecoveryPlayerEvidence.Evidence read(byte[] raw)throws IOException{return RecoveryPlayerEvidence.player(raw,PLAYER,KEY);}
    @Test void exactComponentsMatchDespiteCompoundKeyOrder()throws IOException{
        var proof=read(normal());
        assertEquals(PLAYER,proof.player());assertEquals(MARKER,proof.marker());
        assertEquals(RecoveryPlayerEvidence.paperBytes(codec(3,16,5,36,false)),proof.slots());
        assertEquals("empty",proof.slots().get(0));
    }
    @Test void alteredCountAndSlotDoNotMatch()throws IOException{
        assertNotEquals(read(normal()).slots(),RecoveryPlayerEvidence.paperBytes(codec(3,15,5,36,false)));
        assertNotEquals(read(normal()).slots(),RecoveryPlayerEvidence.paperBytes(codec(3,16,6,36,false)));
    }
    @Test void exactNumericTypeRequired()throws IOException{assertThrows(IOException.class,()->RecoveryPlayerEvidence.paperBytes(codec(1,16,5,36,false)));}
    @Test void wrongVersionAndIdentityRefused()throws IOException{
        assertThrows(IOException.class,()->read(player(PLAYER,MARKER.toString(),5022,5,16,false,false,false)));
        assertThrows(IOException.class,()->read(player(UUID.randomUUID(),MARKER.toString(),5023,5,16,false,false,false)));
    }
    @Test void canonicalMarkerOrAbsence()throws IOException{
        assertNull(read(player(PLAYER,null,5023,5,16,false,false,false)).marker());
        assertThrows(IOException.class,()->read(player(PLAYER,MARKER.toString().toUpperCase(Locale.ROOT),5023,5,16,false,false,false)));
    }
    @Test void duplicatesAndUnsupportedSlotsRefused()throws IOException{
        assertThrows(IOException.class,()->read(player(PLAYER,MARKER.toString(),5023,5,16,false,true,false)));
        assertThrows(IOException.class,()->read(player(PLAYER,MARKER.toString(),5023,5,16,false,false,true)));
        assertThrows(IOException.class,()->read(player(PLAYER,MARKER.toString(),5023,40,16,false,false,false)));
    }
    @Test void realSeparateEquipmentNamespaceRefused()throws IOException{
        assertThrows(IOException.class,()->read(player(PLAYER,MARKER.toString(),5023,5,16,true,false,false)));
    }
    @Test void truncatedOversizedAndTrailingPayloadsRefused()throws IOException{
        byte[] raw=normal();
        assertThrows(IOException.class,()->read(Arrays.copyOf(raw,raw.length-5)));
        assertThrows(IOException.class,()->read(new byte[RecoveryPlayerEvidence.MAX_NBT+1]));
        assertThrows(IOException.class,()->RecoveryPlayerEvidence.paperBytes(codec(3,16,5,36,true)));
        assertThrows(IOException.class,()->RecoveryPlayerEvidence.paperBytes(codec(3,16,5,35,false)));
        assertThrows(IOException.class,()->RecoveryPlayerEvidence.paperBytes(new byte[RecoveryPlayerEvidence.MAX_CODEC+1]));
    }
    @Test void pageSlotsRequireExact54Envelope()throws IOException{
        assertEquals(54,RecoveryPlayerEvidence.paperSlots(codec(3,16,53,54,false),54).size());
        assertThrows(IOException.class,()->RecoveryPlayerEvidence.paperSlots(codec(3,16,5,36,false),54));
        assertThrows(IOException.class,()->RecoveryPlayerEvidence.paperSlots(codec(3,16,5,36,false),53));
    }
}
