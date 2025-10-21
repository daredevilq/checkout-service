package com.checkout.checkout_service.config;

import com.checkout.checkout_service.model.BundleDiscount;
import com.checkout.checkout_service.model.PricingRule;
import com.checkout.checkout_service.model.Product;
import com.checkout.checkout_service.service.CheckoutService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;;

import java.math.BigDecimal;

@Configuration
@RequiredArgsConstructor
@Slf4j
public class CheckoutConfiguration {

    private final CheckoutService checkoutService;

    @Bean
    public CommandLineRunner initializeCatalog() {
        return args -> {
            log.info("Initializing product catalog and pricing rules...");

            // products registration
            checkoutService.registerProduct(new Product("A", "Product A", new BigDecimal("40")));
            checkoutService.registerProduct(new Product("B", "Product B", new BigDecimal("10")));
            checkoutService.registerProduct(new Product("C", "Product C", new BigDecimal("30")));
            checkoutService.registerProduct(new Product("D", "Product D", new BigDecimal("25")));

            // pricing rules registration
            checkoutService.registerPricingRule(new PricingRule("A", 3, new BigDecimal("90")));
            checkoutService.registerPricingRule(new PricingRule("B", 2, new BigDecimal("15")));
            checkoutService.registerPricingRule(new PricingRule("C", 4, new BigDecimal("80")));
            checkoutService.registerPricingRule(new PricingRule("D", 2, new BigDecimal("47")));

            // bundle discount registration
            checkoutService.registerBundleDiscount(
                new BundleDiscount("A", "B", new BigDecimal("5"), "Buy A with B and save 5")
            );

            log.info("Product catalog and pricing rules initialized successfully");
        };
    }
}
