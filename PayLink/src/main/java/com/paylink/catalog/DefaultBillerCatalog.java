package com.paylink.catalog;

import java.math.BigDecimal;
import java.util.List;

public final  class DefaultBillerCatalog {
private static final BigDecimal MIN_AMOUNT = new BigDecimal("5.00");
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("10000.00");

    private DefaultBillerCatalog() {
    }

    public static BillerCatalog create() {
        List<Biller> billers = List.of(
                new Biller("ELECTROCO", "ElectroCo", true),
                new Biller("AQUACO", "AquaCo", true),
                new Biller("TOPUPNET", "TopUpNet", true),
                new Biller("NETCO", "NetCo", true));

        List<BillerService> services = List.of(
                service("ELECTRICITY", "Electricity bill", "ELECTROCO", "meterNumber"),
                service("WATER", "Water bill", "AQUACO", "accountNumber"),
                service("MOBILE_TOP_UP", "Mobile top-up", "TOPUPNET", "phoneNumber"),
                service("INTERNET", "Internet bill", "NETCO", "accountNumber"));

        return new BillerCatalog(billers, services);
    }

    private static BillerService service(
            String code, String name, String billerCode, String inputField) {
        return new BillerService(
                code, name, billerCode, List.of(inputField),
                MIN_AMOUNT, MAX_AMOUNT, true);
    }
}
