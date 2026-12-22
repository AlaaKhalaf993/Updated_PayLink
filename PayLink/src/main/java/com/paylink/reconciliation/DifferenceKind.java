package com.paylink.reconciliation;

/** The difference types the ER allows, plus UNKNOWN_REFERENCE for a line we cannot place. */
public enum DifferenceKind {
SETTLED_BUT_FAILED,
UNKNOWN_NOT_IN_FILE,
AMOUNT_MISMATCH,
UNKNOWN_REFERENCE,
LINE_NOT_SETTLED
}