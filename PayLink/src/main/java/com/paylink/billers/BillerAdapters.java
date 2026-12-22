package com.paylink.billers;

import com.paylink.shared.BillerId;
import java.util.Map;

/**
 * Factory that gives payments the adapter of a biller. Adding a biller means
 * registering one more adapter, nothing else changes.
 */
public class BillerAdapters {

    private final Map<BillerId, BillerAdapter> adapters;

    public BillerAdapters(Map<BillerId, BillerAdapter> adapters) {
        this.adapters = Map.copyOf(adapters);
    }

    public BillerAdapter forBiller(BillerId billerId) {
        BillerAdapter adapter = adapters.get(billerId);
        if (adapter == null) {
            throw new UnknownBillerException(billerId);
        }
        return adapter;
    }
}
