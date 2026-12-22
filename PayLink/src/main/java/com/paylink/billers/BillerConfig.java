package com.paylink.billers;

import com.paylink.billers.aquaco.AquaCoAdapter;
import com.paylink.billers.electroco.ElectroCoAdapter;
import com.paylink.billers.topupnet.TopUpNetAdapter;
import com.paylink.shared.BillerId;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires the biller adapters. Adding a biller means one more adapter and one
 * more line in the map; nothing else changes (hard case 8).
 * Urls, timeout and secret come from application.properties.
 */
@Configuration
public class BillerConfig {

    @Bean
    public BillerAdapters billerAdapters(
            @Value("${paylink.billers.timeout}") Duration timeout,
            @Value("${paylink.billers.aquaco.base-url}") String aquaCoUrl,
            @Value("${paylink.billers.electroco.base-url}") String electroCoUrl,
            @Value("${paylink.billers.electroco.secret}") String electroCoSecret,
            @Value("${paylink.billers.topupnet.base-url}") String topUpNetUrl) {
        return new BillerAdapters(Map.of(
                new BillerId("AQUACO"), new AquaCoAdapter(aquaCoUrl, timeout),
                new BillerId("ELECTROCO"),
                new ElectroCoAdapter(electroCoUrl, timeout, electroCoSecret),
                new BillerId("TOPUPNET"), new TopUpNetAdapter(topUpNetUrl, timeout)));
    }
}