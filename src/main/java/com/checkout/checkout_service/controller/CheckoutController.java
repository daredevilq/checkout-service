package com.checkout.checkout_service.controller;

import com.checkout.checkout_service.dto.CheckoutSessionDto;
import com.checkout.checkout_service.dto.ReceiptDto;
import com.checkout.checkout_service.dto.ScanItemRequest;
import com.checkout.checkout_service.model.Product;
import com.checkout.checkout_service.service.CheckoutService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;


@RestController
@RequestMapping("/api/checkout")
@RequiredArgsConstructor
@Slf4j
public class CheckoutController {

    private final CheckoutService checkoutService;

    @PostMapping("/session")
    public ResponseEntity<Map<String, String>> createCheckoutSession() {
        String checkoutId = checkoutService.createCheckoutSession();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("checkoutId", checkoutId, 
                           "message", "Checkout session created successfully"));
    }

    @GetMapping("/session/{checkoutId}")
    public ResponseEntity<CheckoutSessionDto> getCheckoutSession(@PathVariable String checkoutId) {
        CheckoutSessionDto session = checkoutService.getCheckoutSession(checkoutId);
        return ResponseEntity.ok(session);
    }

    @PostMapping("/session/{checkoutId}/scan")
    public ResponseEntity<CheckoutSessionDto> scanItem(
            @PathVariable String checkoutId,
            @RequestBody ScanItemRequest request) {
        CheckoutSessionDto session = checkoutService.scanItem(checkoutId, request.getItemCode());
        return ResponseEntity.ok(session);
    }

    @PostMapping("/session/{checkoutId}/complete")
    public ResponseEntity<ReceiptDto> completeCheckout(@PathVariable String checkoutId) {
        ReceiptDto receipt = checkoutService.checkout(checkoutId);
        return ResponseEntity.ok(receipt);
    }

    @DeleteMapping("/session/{checkoutId}")
    public ResponseEntity<Map<String, String>> deleteCheckoutSession(@PathVariable String checkoutId) {
        checkoutService.deleteCheckoutSession(checkoutId);
        return ResponseEntity.ok(Map.of("message", "Checkout session deleted successfully"));
    }

    @GetMapping("/products")
    public ResponseEntity<List<Product>> listProducts() {
        List<Product> products = checkoutService.listProducts();
        return ResponseEntity.ok(products);
    }

    @GetMapping("/pricing-rules")
    public ResponseEntity<List<com.checkout.checkout_service.model.PricingRule>> listPricingRules() {
        List<com.checkout.checkout_service.model.PricingRule> rules = checkoutService.listPricingRules();
        return ResponseEntity.ok(rules);
    }

    @GetMapping("/bundle-discounts")
    public ResponseEntity<List<com.checkout.checkout_service.model.BundleDiscount>> listBundleDiscounts() {
        List<com.checkout.checkout_service.model.BundleDiscount> discounts = checkoutService.listBundleDiscounts();
        return ResponseEntity.ok(discounts);
    }

    @GetMapping("/sessions")
    public ResponseEntity<List<CheckoutSessionDto>> listActiveSessions() {
        List<CheckoutSessionDto> sessions = checkoutService.listActiveSessions();
        return ResponseEntity.ok(sessions);
    }
}
