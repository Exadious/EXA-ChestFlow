package de.exadious.chestflow;

import java.io.IOException;
import java.security.MessageDigest;
import java.util.Objects;

/** Explicit-resume phase inspection of the full executable envelope.
 * Never writes a file or authorizes a recovery action. */
final class RecoveryResolutionExecutionPhases {
    private RecoveryResolutionExecutionPhases(){}
    private static String hash(byte[] bytes){return bytes==null?null:RecoveryCompletionReceipt.sha256(bytes);}
    static RecoveryResolutionPhases.Phase inspect(RecoveryResolutionExecutionEnvelope.Bound envelope,byte[] frame,
            byte[] dirty,byte[] player,byte[] catalog,byte[] originalIntent,byte[] latestReceipt)throws IOException{
        var unknown=RecoveryResolutionPhases.Phase.UNKNOWN_RETAIN;
        if(!MessageDigest.isEqual(frame,RecoveryResolutionExecutionEnvelope.encode(envelope))
                ||!envelope.dirtySha256().equals(hash(dirty)))return unknown;
        var plan=envelope.plan();
        if(!plan.playerFileSha256().equals(hash(player))||catalog==null)return unknown;
        boolean source=plan.originalCatalogSha256().equals(hash(catalog)),target=plan.targetCatalogSha256().equals(hash(catalog));
        if(!source&&!target)return unknown;
        if(originalIntent!=null&&!MessageDigest.isEqual(originalIntent,envelope.originalIntent()))return unknown;
        boolean prior=Objects.equals(plan.priorReceiptSha256(),hash(latestReceipt));
        byte[] expected=RecoveryResolutionWitness.encode(RecoveryResolutionExecutionEnvelope.receipt(envelope,frame));
        boolean resolved=latestReceipt!=null&&MessageDigest.isEqual(latestReceipt,expected);
        if(resolved&&target)return originalIntent==null
                ?RecoveryResolutionPhases.Phase.RESOLUTION_RECEIPT_AFTER_INTENT_REMOVAL
                :RecoveryResolutionPhases.Phase.RESOLUTION_RECEIPT_WITH_INTENT;
        if(!prior||originalIntent==null)return unknown;
        if(target)return RecoveryResolutionPhases.Phase.TARGET_CATALOG;
        if(source)return RecoveryResolutionPhases.Phase.ORIGINAL_CATALOG;
        return unknown;
    }
}
