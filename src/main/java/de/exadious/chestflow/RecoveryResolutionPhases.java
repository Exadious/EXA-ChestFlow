package de.exadious.chestflow;

/** Exact outer-executable-envelope phase labels. No inner-plan replay API. */
final class RecoveryResolutionPhases {
    enum Phase { ORIGINAL_CATALOG, TARGET_CATALOG, RESOLUTION_RECEIPT_WITH_INTENT, RESOLUTION_RECEIPT_AFTER_INTENT_REMOVAL, UNKNOWN_RETAIN }
    private RecoveryResolutionPhases(){}
}
