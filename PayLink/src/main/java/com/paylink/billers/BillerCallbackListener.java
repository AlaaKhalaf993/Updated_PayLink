package com.paylink.billers;

import com.paylink.shared.Reference;

/**
 * Implemented by payments. billers calls it when a biller sends a late result
 * (TopUpNet callback) or a re-query gives an answer.
 */
public interface BillerCallbackListener {

    void onBillerResult(Reference reference, BillerOutcome outcome);
}