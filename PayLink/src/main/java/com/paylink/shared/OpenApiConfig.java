package com.paylink.shared;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

  @Bean
  public OpenAPI payLinkOpenApi() {
    return new OpenAPI().info(new Info()
        .title("PayLink API")
        .version("2.0")
        .description("Digital wallet and bill payment backend: accounts, wallets, catalog, "
            + "fees, fraud limits, payments, refunds, reconciliation and admin reports. "
            + "The acting account travels in the X-Actor header until authentication exists."));
  }
}
