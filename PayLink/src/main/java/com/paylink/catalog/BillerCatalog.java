package com.paylink.catalog;

import java.util.List;
import java.util.Optional;

/**
 * Holds the billers PayLink can pay and the services they offer.
 */
public class BillerCatalog {

    private final List<Biller> billers;
    private final List<BillerService> services;

    public BillerCatalog(List<Biller> billers) {
        this(billers, List.of());
    }

    public BillerCatalog(List<Biller> billers, List<BillerService> services) {
        this.billers = List.copyOf(billers);
        this.services = List.copyOf(services);
    }

    public Optional<Biller> findBiller(String code) {
        return billers.stream()
                .filter(biller -> biller.code().equals(code))
                .findFirst();
    }

    public Optional<Biller> findActiveBiller(String code) {
        return findBiller(code).filter(Biller::active);
    }

    public Optional<BillerService> findActiveService(String billerCode, String serviceCode) {
        if (findActiveBiller(billerCode).isEmpty()) {
            return Optional.empty();
        }
        return services.stream()
                .filter(service -> service.billerCode().equals(billerCode))
                .filter(service -> service.code().equals(serviceCode))
                .filter(BillerService::active)
                .findFirst();
    }
}