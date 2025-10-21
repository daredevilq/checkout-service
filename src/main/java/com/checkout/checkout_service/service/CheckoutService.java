package com.checkout.checkout_service.service;

import com.checkout.checkout_service.dto.CheckoutSessionDto;
import com.checkout.checkout_service.dto.ReceiptDto;
import com.checkout.checkout_service.dto.ReceiptItemDto;
import com.checkout.checkout_service.exception.CheckoutNotFoundException;
import com.checkout.checkout_service.exception.InvalidItemException;
import com.checkout.checkout_service.model.BundleDiscount;
import com.checkout.checkout_service.model.PricingRule;
import com.checkout.checkout_service.model.Product;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
public class CheckoutService {

    private final PricingCalculationService pricingCalculationService;

    // in memory storage - in normal application it should be replaced with JPA repositories
    private final Map<String, Product> productCatalog = new ConcurrentHashMap<>();
    private final Map<String, PricingRule> pricingRules = new ConcurrentHashMap<>();
    private final List<BundleDiscount> bundleDiscounts = new ArrayList<>();
    
    // session storage - it should be replaced with Redis/database for distributed deployment
    private final Map<String, CheckoutSession> activeSessions = new ConcurrentHashMap<>();

    public CheckoutService(PricingCalculationService pricingCalculationService) {
        this.pricingCalculationService = pricingCalculationService;
    }


    // it is internal class to maintain checkout session state, in production this would be a JPA @Entity
    private static class CheckoutSession {
        private final String checkoutId;
        private final Map<String, Integer> scannedItems = new HashMap<>();
        private final LocalDateTime createdAt;

        public CheckoutSession(String checkoutId) {
            this.checkoutId = checkoutId;
            this.createdAt = LocalDateTime.now();
        }

        public void scanItem(String itemCode) {
            scannedItems.merge(itemCode, 1, Integer::sum);
        }

        public Map<String, Integer> getScannedItems() {
            return new HashMap<>(scannedItems);
        }

        public String getCheckoutId() {
            return checkoutId;
        }

    }

    public void registerProduct(Product product) {
        productCatalog.put(product.getItemCode(), product);
        log.info("Registered product: {}", product.getItemCode());
    }

    public void registerPricingRule(PricingRule rule) {
        pricingRules.put(rule.getItemCode(), rule);
        log.info("Registered pricing rule for item {}: buy {} for {} total", 
                 rule.getItemCode(), rule.getRequiredQuantity(), rule.getSpecialPrice());
    }

    public void registerBundleDiscount(BundleDiscount discount) {
        bundleDiscounts.add(discount);
        log.info("Registered bundle discount: {} + {} save {}", 
                 discount.getItemCode1(), discount.getItemCode2(), discount.getDiscountAmount());
    }

    public String createCheckoutSession() {
        String checkoutId = UUID.randomUUID().toString();
        CheckoutSession session = new CheckoutSession(checkoutId);
        activeSessions.put(checkoutId, session);
        log.info("Created checkout session: {}", checkoutId);
        return checkoutId;
    }

    public CheckoutSessionDto scanItem(String checkoutId, String itemCode) {
        CheckoutSession session = getSession(checkoutId);

        if (!productCatalog.containsKey(itemCode)) {
            throw new InvalidItemException("Invalid item code: " + itemCode);
        }

        session.scanItem(itemCode);
        log.info("Scanned item {} in session {}", itemCode, checkoutId);

        return buildSessionDto(session);
    }

    public CheckoutSessionDto getCheckoutSession(String checkoutId) {
        CheckoutSession session = getSession(checkoutId);
        return buildSessionDto(session);
    }

    public ReceiptDto checkout(String checkoutId) {
        CheckoutSession session = getSession(checkoutId);
        
        Map<String, Integer> items = session.getScannedItems();
        List<ReceiptItemDto> receiptItems = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal totalDiscount = BigDecimal.ZERO;

        // build receipt items with multi price discounts
        for (Map.Entry<String, Integer> entry : items.entrySet()) {
            String itemCode = entry.getKey();
            int quantity = entry.getValue();
            Product product = productCatalog.get(itemCode);
            PricingRule rule = pricingRules.get(itemCode);

            ReceiptItemDto receiptItem = pricingCalculationService.buildReceiptItem(product, quantity, rule);
            receiptItems.add(receiptItem);

            subtotal = subtotal.add(product.getNormalPrice().multiply(BigDecimal.valueOf(quantity)));
            totalDiscount = totalDiscount.add(receiptItem.getDiscount());
        }

        // apply bundle discounts
        BigDecimal bundleDiscountTotal = pricingCalculationService.applyBundleDiscounts(
                items, bundleDiscounts, receiptItems);
        totalDiscount = totalDiscount.add(bundleDiscountTotal);

        BigDecimal totalAmount = subtotal.subtract(totalDiscount);

        ReceiptDto receipt = ReceiptDto.builder()
                .checkoutId(checkoutId)
                .timestamp(LocalDateTime.now())
                .items(receiptItems)
                .subtotal(subtotal.setScale(2, RoundingMode.HALF_UP))
                .totalDiscount(totalDiscount.setScale(2, RoundingMode.HALF_UP))
                .totalAmount(totalAmount.setScale(2, RoundingMode.HALF_UP))
                .build();

        // Rwe are removing session after checkout
        activeSessions.remove(checkoutId);
        log.info("Completed checkout for session {}, total: {}", checkoutId, totalAmount);

        return receipt;
    }

    public BigDecimal getCurrentTotal(String checkoutId) {
        CheckoutSession session = getSession(checkoutId);
        Map<String, Integer> items = session.getScannedItems();
        
        return pricingCalculationService.calculateTotal(
                items, productCatalog, pricingRules, bundleDiscounts);
    }

    public List<Product> listProducts() {
        return new ArrayList<>(productCatalog.values());
    }

    public List<PricingRule> listPricingRules() {
        return new ArrayList<>(pricingRules.values());
    }

    public List<BundleDiscount> listBundleDiscounts() {
        return new ArrayList<>(bundleDiscounts);
    }

    public List<CheckoutSessionDto> listActiveSessions() {
        return activeSessions.values().stream()
                .map(this::buildSessionDto)
                .toList();
    }

    public void deleteCheckoutSession(String checkoutId) {
        if (activeSessions.remove(checkoutId) != null) {
            log.info("Deleted checkout session: {}", checkoutId);
        } else {
            throw new CheckoutNotFoundException("Checkout session not found: " + checkoutId);
        }
    }

    private CheckoutSession getSession(String checkoutId) {
        CheckoutSession session = activeSessions.get(checkoutId);
        if (session == null) {
            throw new CheckoutNotFoundException("Checkout session not found: " + checkoutId);
        }
        return session;
    }

    private CheckoutSessionDto buildSessionDto(CheckoutSession session) {
        int totalItems = session.getScannedItems().values().stream()
                .mapToInt(Integer::intValue)
                .sum();

        return CheckoutSessionDto.builder()
                .checkoutId(session.getCheckoutId())
                .scannedItems(session.getScannedItems())
                .currentTotal(getCurrentTotal(session.getCheckoutId()))
                .totalItems(totalItems)
                .build();
    }
}
