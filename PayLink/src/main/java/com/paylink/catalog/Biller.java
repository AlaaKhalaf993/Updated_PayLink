package com.paylink.catalog;

/**
 * A company that issues bills (ElectroCo, AquaCo, TopUpNet, NetCo).
 */
public record Biller(String code, String name, boolean active) {
}
