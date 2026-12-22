package com.paylink.billers;

import com.paylink.billers.topupnet.TopUpNetCallbackHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires the callback handler. Until payments provides its own
 * BillerCallbackListener, a placeholder only logs the result.
 */
@Configuration
public class CallbackConfig {

    private static final Logger LOG = LoggerFactory.getLogger(CallbackConfig.class);

    @Bean
    @ConditionalOnMissingBean(BillerCallbackListener.class)
    public BillerCallbackListener loggingBillerCallbackListener() {
        return (reference, outcome) ->
                LOG.info("Biller result for {}: {}", reference.value(), outcome);
    }

    @Bean
    public TopUpNetCallbackHandler topUpNetCallbackHandler(BillerCallbackListener listener) {
        return new TopUpNetCallbackHandler(listener);
    }
}
