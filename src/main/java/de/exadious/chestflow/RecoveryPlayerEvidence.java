package de.exadious.chestflow;

import java.io.*;
import java.nio.ByteBuffer;
import java.security.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/**
 * Read-only candidate for exact selected-player save evidence on pinned Paper
 * 26.3 (DataVersion 5023). Does not decode arbitrary versioned Minecraft data,
 * save, mutate, repair, classify a transfer or access files itself.
 */
final class RecoveryPlayerEvidence {
    static final int DATA_VERSION=5023, SLOTS=36, MAX_NBT=16<<20, MAX_CODEC=1<<20;
    private static final int MAX_NODES=200_000, MAX_DEPTH=48;
    record Evidence(UUID player,UUID marker,List<String> slots) {
        Evidence {Objects.requireNonNull(player);slots=List.copyOf(slots);if(slots.size()!=SLOTS)throw new IllegalArgumentException();}
    }
    private record Tag(int type,Object value){}
    private record NbtList(int child,List<Tag> values){}

    private RecoveryPlayerEvidence(){}
    private static class Reader {
        final DataInputStream in;
        int nodes;
        Reader(byte[] raw){in=new DataInputStream(new ByteArrayInputStream(raw));}
        int length(int unit)throws IOException{
            int n=in.readInt();
            if(n<0||n>MAX_NODES||((long)n)*unit>in.available())throw new IOException("NBT collection limit");
            return n;
        }
        byte[] exact(int n)throws IOException{byte[] b=in.readNBytes(n);if(b.length!=n)throw new EOFException("Incomplete NBT");return b;}
        Tag read(int type,int depth)throws IOException{
            if(depth>MAX_DEPTH||++nodes>MAX_NODES)throw new IOException("NBT complexity limit");
            return switch(type){
                case 1->new Tag(type,in.readByte());
                case 2->new Tag(type,in.readShort());
                case 3,5->new Tag(type,in.readInt()); // keep exact floating-point bits
                case 4,6->new Tag(type,in.readLong());
                case 7,11,12->{int unit=type==7?1:type==11?4:8;int n=length(unit);yield new Tag(type,exact(n*unit));}
                case 8->new Tag(type,in.readUTF());
                case 9->{
                    int child=in.readUnsignedByte(),n=length(0);
                    if(child<0||child>12||(child==0&&n!=0))throw new IOException("NBT list type");
                    ArrayList<Tag> values=new ArrayList<>(Math.min(n,1024));
                    for(int i=0;i<n;i++)values.add(read(child,depth+1));
                    yield new Tag(type,new NbtList(child,List.copyOf(values)));
                }
                case 10->{
                    TreeMap<String,Tag> map=new TreeMap<>();
                    for(int child;(child=in.readUnsignedByte())!=0;){
                        String name=in.readUTF();
                        if(map.containsKey(name))throw new IOException("Duplicate NBT key");
                        map.put(name,read(child,depth+1));
                    }
                    yield new Tag(type,Collections.unmodifiableSortedMap(map));
                }
                default->throw new IOException("Unknown NBT tag");
            };
        }
        Tag root()throws IOException {
            if(in.readUnsignedByte()!=10||!in.readUTF().isEmpty())throw new IOException("Unexpected NBT root");
            Tag root=read(10,0);
            if(in.read()!=-1)throw new IOException("Trailing NBT");
            return root;
        }
    }
    @SuppressWarnings("unchecked")
    private static SortedMap<String,Tag> compound(Tag tag)throws IOException{
        if(tag==null||tag.type()!=10)throw new IOException("Expected NBT compound");
        return (SortedMap<String,Tag>)tag.value();
    }
    private static Tag required(Map<String,Tag> map,String key,int type)throws IOException{
        Tag t=map.get(key);if(t==null||t.type()!=type)throw new IOException("Missing or invalid NBT field: "+key);return t;
    }
    private static UUID canonicalUuid(String raw)throws IOException{
        try{UUID id=UUID.fromString(raw);if(!id.toString().equals(raw))throw new IllegalArgumentException();return id;}
        catch(IllegalArgumentException ex){throw new IOException("Noncanonical transaction marker",ex);}
    }
    private static SortedMap<String,Tag> root(byte[] compressed,int limit)throws IOException{
        if(compressed.length>limit)throw new IOException("Compressed NBT size limit");
        byte[] raw;
        try(GZIPInputStream gzip=new GZIPInputStream(new ByteArrayInputStream(compressed))){
            raw=gzip.readNBytes(limit+1);
        }
        if(raw.length>limit)throw new IOException("Expanded NBT size limit");
        return compound(new Reader(raw).root());
    }
    private static void version(Map<String,Tag> tags)throws IOException{
        if(!required(tags,"DataVersion",3).value().equals(DATA_VERSION))throw new IOException("Unsupported DataVersion");
    }
    private static void writeCanonical(DataOutputStream out,Tag tag)throws IOException{
        out.writeByte(tag.type());
        switch(tag.type()){
            case 1->out.writeByte((byte)tag.value());case 2->out.writeShort((short)tag.value());
            case 3,5->out.writeInt((int)tag.value());case 4,6->out.writeLong((long)tag.value());
            case 7,11,12->{byte[] value=(byte[])tag.value();out.writeInt(value.length);out.write(value);}
            case 8->out.writeUTF((String)tag.value());
            case 9->{NbtList list=(NbtList)tag.value();out.writeByte(list.child());out.writeInt(list.values().size());for(Tag child:list.values())writeCanonical(out,child);}
            case 10->{SortedMap<String,Tag> map=compound(tag);out.writeInt(map.size());for(var entry:map.entrySet()){out.writeUTF(entry.getKey());writeCanonical(out,entry.getValue());}}
            default->throw new IOException("Unknown canonical NBT type");
        }
    }
    private static String itemDigest(SortedMap<String,Tag> item,String omit)throws IOException{
        TreeMap<String,Tag> normalized=new TreeMap<>(item);
        if(normalized.remove(omit)==null)throw new IOException("Missing item envelope field");
        // Preserve every item field and its tag type, including every nested
        // component. Refuse mixed representations rather than guessing.
        if(normalized.containsKey("Slot")||normalized.containsKey("DataVersion")
                ||!((String)required(normalized,"id",8).value()).matches("minecraft:[a-z0-9_./-]+")
                ||(int)required(normalized,"count",3).value()<1)throw new IOException("Unsupported item representation");
        try{
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            try(DataOutputStream out=new DataOutputStream(new DigestOutputStream(OutputStream.nullOutputStream(),digest))){
                writeCanonical(out,new Tag(10,normalized));
            }
            return HexFormat.of().formatHex(digest.digest());
        }catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    /** Compare only the 36 main slots; reject equipment/offhand in this first narrowly controlled scope. */
    static Evidence player(byte[] compressed,UUID expectedPlayer,String markerKey)throws IOException{
        SortedMap<String,Tag> root=root(compressed,MAX_NBT);version(root);
        byte[] uuid=(byte[])required(root,"UUID",11).value();
        if(uuid.length!=16)throw new IOException("Invalid player UUID");
        ByteBuffer b=ByteBuffer.wrap(uuid);UUID actual=new UUID(b.getLong(),b.getLong());
        if(!expectedPlayer.equals(actual))throw new IOException("Wrong player UUID");
        UUID marker=null;
        if(root.containsKey("BukkitValues")){
            SortedMap<String,Tag> values=compound(root.get("BukkitValues"));
            if(values.containsKey(markerKey))marker=canonicalUuid((String)required(values,markerKey,8).value());
        }
        // Paper 26.3 stores equipment in a separate compound, not the
        // main Inventory list. The initial operation refuses nonempty equipment.
        if(root.containsKey("equipment")&&!compound(root.get("equipment")).isEmpty())
            throw new IOException("Nonempty equipment outside initial scope");
        NbtList inventory=(NbtList)required(root,"Inventory",9).value();
        if(inventory.values().size()>SLOTS||(!inventory.values().isEmpty()&&inventory.child()!=10))
            throw new IOException("Unsupported inventory list");
        List<String> slots=new ArrayList<>(Collections.nCopies(SLOTS,"empty"));
        for(Tag entry:inventory.values()){
            SortedMap<String,Tag> item=compound(entry);int slot=(byte)required(item,"Slot",1).value();
            if(slot<0||slot>=SLOTS||!slots.get(slot).equals("empty"))throw new IOException("Unsupported or duplicate inventory slot");
            slots.set(slot,itemDigest(item,"Slot"));
        }
        return new Evidence(actual,marker,slots);
    }
    static List<String> paperBytes(byte[] encoded)throws IOException{return paperSlots(encoded,SLOTS);}
    static List<String> paperSlots(byte[] encoded,int slotsExpected)throws IOException{
        if(slotsExpected!=36&&slotsExpected!=54)throw new IOException("Unsupported participant size");
        if(encoded.length>MAX_CODEC)throw new IOException("Codec size limit");
        ArrayList<String> slots=new ArrayList<>(slotsExpected);
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(encoded))){
            if(in.readUnsignedByte()!=1||in.readInt()!=slotsExpected)throw new IOException("Unsupported Paper item-array envelope");
            for(int i=0;i<slotsExpected;i++){
                int length=in.readInt();
                if(length<0||length>MAX_CODEC||length>in.available())throw new IOException("Invalid Paper item size");
                if(length==0)slots.add("empty");
                else{
                    SortedMap<String,Tag> item=root(in.readNBytes(length),MAX_CODEC);version(item);
                    slots.add(itemDigest(item,"DataVersion"));
                }
            }
            if(in.read()!=-1)throw new IOException("Trailing Paper item bytes");
        }
        return List.copyOf(slots);
    }
}
