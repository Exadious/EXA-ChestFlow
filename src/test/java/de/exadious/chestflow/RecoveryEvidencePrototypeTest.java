package de.exadious.chestflow;

import org.junit.jupiter.api.Test;

import java.util.Objects;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Executable design specification only. No plugin code consumes this prototype;
 * even a matched mixed state is marked for review, never replayed or cleared.
 *
 * A future journal must first prove a durable transaction id and a complete,
 * canonical participating-inventory fingerprint in each actual saved record.
 * The hashes below are synthetic evidence, not fingerprints of YAML/NBT bytes.
 */
class RecoveryEvidencePrototypeTest {
    private static final UUID PLAYER=UUID.fromString("c0136c95-fd10-36b9-b14f-0d5454b95692");
    private static final UUID GROUP=UUID.fromString("4259f351-4d15-445b-bccc-666666666662");
    private static final UUID TX=UUID.fromString("e9ed110e-bf6c-4c3a-a9c2-62cc80fd7abe");
    private static final UUID OLD_PLAYER=UUID.fromString("f5fa828f-82e3-4368-9d4c-9ab9bb7b26cb");
    private static final UUID OLD_GROUP=UUID.fromString("2a11410f-2ac0-49f7-8abc-5af200c4937f");

    private enum Side { BEFORE, AFTER, UNKNOWN }
    private enum Review {
        BOTH_BEFORE, BOTH_AFTER, PLAYER_AFTER_GROUP_BEFORE, PLAYER_BEFORE_GROUP_AFTER, AMBIGUOUS
    }

    private record Evidence(UUID participant,UUID marker,String fingerprint) {
        Evidence {
            Objects.requireNonNull(participant);
            if(fingerprint==null||!fingerprint.matches("[0-9a-f]{64}"))
                throw new IllegalArgumentException("Expected exact SHA-256 fingerprint");
        }
    }

    private record Participant(Evidence before,Evidence after,UUID transaction) {
        Participant {
            Objects.requireNonNull(before);Objects.requireNonNull(after);Objects.requireNonNull(transaction);
            if(!before.participant().equals(after.participant())
                    ||transaction.equals(before.marker())||!transaction.equals(after.marker())
                    ||before.fingerprint().equals(after.fingerprint()))
                throw new IllegalArgumentException("Ambiguous participant intent");
        }
        Side classify(Evidence observed) {
            if(before.equals(observed))return Side.BEFORE;
            if(after.equals(observed))return Side.AFTER;
            return Side.UNKNOWN;
        }
    }

    private record Intent(Participant player,Participant group) {
        Intent {
            Objects.requireNonNull(player);Objects.requireNonNull(group);
            if(!player.transaction().equals(group.transaction())
                    ||player.before().participant().equals(group.before().participant()))
                throw new IllegalArgumentException("Intent must bind two different participants to one transaction");
        }
        Review inspect(Evidence actualPlayer,Evidence actualGroup) {
            Side p=player.classify(actualPlayer),g=group.classify(actualGroup);
            if(p==Side.UNKNOWN||g==Side.UNKNOWN)return Review.AMBIGUOUS;
            if(p==Side.BEFORE)return g==Side.BEFORE?Review.BOTH_BEFORE:Review.PLAYER_BEFORE_GROUP_AFTER;
            return g==Side.BEFORE?Review.PLAYER_AFTER_GROUP_BEFORE:Review.BOTH_AFTER;
        }
    }

    private static Evidence ev(UUID id,UUID marker,String n){return new Evidence(id,marker,n.repeat(64));}
    private final Evidence preP=ev(PLAYER,OLD_PLAYER,"1"),postP=ev(PLAYER,TX,"2");
    private final Evidence preG=ev(GROUP,OLD_GROUP,"3"),postG=ev(GROUP,TX,"4");
    private final Intent intent=new Intent(new Participant(preP,postP,TX),new Participant(preG,postG,TX));

    @Test void fourPairedSaveCombinationsAreDistinguishedWithoutRepair(){
        assertEquals(Review.BOTH_BEFORE,intent.inspect(preP,preG));
        assertEquals(Review.PLAYER_AFTER_GROUP_BEFORE,intent.inspect(postP,preG));
        assertEquals(Review.PLAYER_BEFORE_GROUP_AFTER,intent.inspect(preP,postG));
        assertEquals(Review.BOTH_AFTER,intent.inspect(postP,postG));
    }
    @Test void newMarkerWithOldContentNeverCountsAsAfter(){
        assertEquals(Review.AMBIGUOUS,intent.inspect(ev(PLAYER,TX,"1"),postG));
    }
    @Test void newContentWithOldMarkerNeverCountsAsAfter(){
        assertEquals(Review.AMBIGUOUS,intent.inspect(postP,ev(GROUP,OLD_GROUP,"4")));
    }
    @Test void unrelatedLaterMarkerOrFingerprintIsAmbiguous(){
        assertEquals(Review.AMBIGUOUS,intent.inspect(ev(PLAYER,UUID.randomUUID(),"2"),postG));
        assertEquals(Review.AMBIGUOUS,intent.inspect(preP,ev(GROUP,TX,"9")));
    }
    @Test void missingOrSwappedParticipantEvidenceIsAmbiguous(){
        assertEquals(Review.AMBIGUOUS,intent.inspect(null,postG));
        assertEquals(Review.AMBIGUOUS,intent.inspect(postG,postP));
    }
    @Test void differentParticipantWithMatchingMarkerAndFingerprintIsAmbiguous(){
        assertEquals(Review.AMBIGUOUS,intent.inspect(ev(UUID.randomUUID(),TX,"2"),postG));
    }
    @Test void absentPreMarkerCanBeExplicitButAbsentAfterMarkerCannot(){
        Evidence noPrior=ev(PLAYER,null,"1");
        Participant p=new Participant(noPrior,postP,TX);
        assertEquals(Side.BEFORE,p.classify(noPrior));
        assertEquals(Side.UNKNOWN,p.classify(ev(PLAYER,null,"2")));
        assertThrows(IllegalArgumentException.class,()->new Participant(preP,ev(PLAYER,null,"2"),TX));
    }
    @Test void noOpOrReusedTransactionMarkerIsRejected(){
        assertThrows(IllegalArgumentException.class,()->new Participant(preP,ev(PLAYER,TX,"1"),TX));
        assertThrows(IllegalArgumentException.class,()->new Participant(ev(PLAYER,TX,"1"),postP,TX));
    }
    @Test void transactionIdsAndParticipantIdentitiesMustMatchIntent(){
        UUID other=UUID.randomUUID();
        assertThrows(IllegalArgumentException.class,()->new Participant(preP,postG,TX));
        assertThrows(IllegalArgumentException.class,()->new Intent(
                new Participant(preP,postP,TX),new Participant(preG,ev(GROUP,other,"4"),other)));
        assertThrows(IllegalArgumentException.class,()->new Intent(
                new Participant(preP,postP,TX),new Participant(ev(PLAYER,OLD_GROUP,"3"),ev(PLAYER,TX,"4"),TX)));
    }
    @Test void invalidFingerprintsAreRejectedInsteadOfGuessed(){
        assertThrows(IllegalArgumentException.class,()->new Evidence(PLAYER,TX,"short"));
        assertThrows(IllegalArgumentException.class,()->new Evidence(PLAYER,TX,null));
        assertThrows(IllegalArgumentException.class,()->ev(PLAYER,TX,"z"));
    }
}
