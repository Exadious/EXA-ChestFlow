package de.exadious.chestflow;

import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;

/** Presence or indeterminate status of pending intent evidence blocks a clean run.
 * No journal is created, removed, interpreted or replayed by this gate. */
final class RecoveryIntentGate {
    static final String PENDING_NAME="transfer-intent.pending";
    private RecoveryIntentGate(){}
    static boolean pending(Path dataDirectory){
        return !Files.notExists(dataDirectory.resolve(PENDING_NAME),LinkOption.NOFOLLOW_LINKS);
    }
}
