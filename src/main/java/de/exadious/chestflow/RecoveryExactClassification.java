package de.exadious.chestflow;

import java.io.IOException;
import java.util.*;

/** Read-only classification of exact typed participant evidence for the narrow
 * single-stack protocol. It does not choose, perform or authorize recovery. */
final class RecoveryExactClassification {
    enum Side { BEFORE, AFTER, UNKNOWN }
    enum Assessment { BOTH_BEFORE, BOTH_AFTER, MIXED_REVIEW, UNKNOWN_RETAIN }
    record Storage(UUID group,int page,UUID marker,List<String> slots){
        Storage {Objects.requireNonNull(group);slots=List.copyOf(slots);}
    }
    record Result(UUID transaction,Side player,Side storage,Assessment assessment){}
    record Expected(List<String> playerBefore,List<String> playerAfter,
                    List<String> storageBefore,List<String> storageAfter,
                    int playerSlot,int storageSlot){
        Expected {playerBefore=List.copyOf(playerBefore);playerAfter=List.copyOf(playerAfter);
            storageBefore=List.copyOf(storageBefore);storageAfter=List.copyOf(storageAfter);}
    }
    private RecoveryExactClassification(){}

    /** Refuse structurally valid but semantically non-conserving intents: a
     * known codec alone does not establish one exact full stack moved. */
    static Expected expected(RecoveryIntentJournal.Intent intent)throws IOException{
        if(!"paper-26.3-item-bytes-v1".equals(intent.codec())||intent.page()!=0)
            throw new IOException("Unqualified controlled intent codec/page");
        var pb=RecoveryPlayerEvidence.paperSlots(intent.player().before(),36);
        var pa=RecoveryPlayerEvidence.paperSlots(intent.player().after(),36);
        var sb=RecoveryPlayerEvidence.paperSlots(intent.storage().before(),54);
        var sa=RecoveryPlayerEvidence.paperSlots(intent.storage().after(),54);
        int p=singleDifference(pb,pa),s=singleDifference(sb,sa);
        if(intent.direction()==RecoveryIntentJournal.Direction.DEPOSIT){
            if(!moved(pb.get(p),pa.get(p),sb.get(s),sa.get(s)))
                throw new IOException("Intent does not describe one exact deposit");
        }else if(!moved(sb.get(s),sa.get(s),pb.get(p),pa.get(p))){
            throw new IOException("Intent does not describe one exact withdrawal");
        }
        return new Expected(pb,pa,sb,sa,p,s);
    }
    private static int singleDifference(List<String> before,List<String> after)throws IOException{
        int changed=-1;
        if(before.size()!=after.size())throw new IOException("Participant length differs");
        for(int i=0;i<before.size();i++)if(!before.get(i).equals(after.get(i))){
            if(changed>=0)throw new IOException("More than one slot changed");
            changed=i;
        }
        if(changed<0)throw new IOException("Participant did not change");
        return changed;
    }
    private static boolean moved(String sourceBefore,String sourceAfter,String targetBefore,String targetAfter){
        return !"empty".equals(sourceBefore)&&"empty".equals(sourceAfter)&&"empty".equals(targetBefore)
                &&sourceBefore.equals(targetAfter);
    }
    private static Side side(UUID actualId,UUID intendedId,UUID marker,UUID prior,UUID tx,
                             List<String> actual,List<String> before,List<String> after){
        if(!Objects.equals(actualId,intendedId))return Side.UNKNOWN;
        boolean isBefore=Objects.equals(marker,prior)&&before.equals(actual);
        boolean isAfter=Objects.equals(marker,tx)&&after.equals(actual);
        return isBefore==isAfter?Side.UNKNOWN:isBefore?Side.BEFORE:Side.AFTER;
    }
    static Result classify(RecoveryIntentJournal.Intent intent,RecoveryPlayerEvidence.Evidence player,Storage storage)throws IOException{
        Expected e=expected(intent);UUID tx=intent.transaction();
        Side pe=player==null?Side.UNKNOWN:side(player.player(),intent.player().id(),player.marker(),intent.player().priorMarker(),tx,player.slots(),e.playerBefore(),e.playerAfter());
        Side se=storage==null||storage.page()!=intent.page()?Side.UNKNOWN:side(storage.group(),intent.storage().id(),storage.marker(),intent.storage().priorMarker(),tx,storage.slots(),e.storageBefore(),e.storageAfter());
        Assessment a=pe==Side.UNKNOWN||se==Side.UNKNOWN?Assessment.UNKNOWN_RETAIN:pe==Side.BEFORE&&se==Side.BEFORE?Assessment.BOTH_BEFORE:
                pe==Side.AFTER&&se==Side.AFTER?Assessment.BOTH_AFTER:Assessment.MIXED_REVIEW;
        return new Result(tx,pe,se,a);
    }
}
