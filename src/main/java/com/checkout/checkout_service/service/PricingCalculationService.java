package com.checkout.checkout_service.service;

import com.checkout.checkout_service.dto.ReceiptItemDto;
import com.checkout.checkout_service.model.BundleDiscount;
import com.checkout.checkout_service.model.PricingRule;
import com.checkout.checkout_service.model.Product;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;


@Service
@Slf4j
public class PricingCalculationService {

    public BigDecimal calculateTotal(Map<String, Integer> items, Map<String, Product> productCatalog,
            Map<String, PricingRule> pricingRules,
            List<BundleDiscount> bundleDiscounts) {
        
        BigDecimal total = BigDecimal.ZERO;

        for (Map.Entry<String, Integer> entry : items.entrySet()) {
            String itemCode = entry.getKey();
            int quantity = entry.getValue();
            Product product = productCatalog.get(itemCode);

            BigDecimal itemTotal = calculateItemTotal(product, quantity, pricingRules.get(itemCode));
            total = total.add(itemTotal);
        }

        BigDecimal bundleDiscountTotal = calculateBundleDiscountTotal(items, bundleDiscounts);
        total = total.subtract(bundleDiscountTotal);

        return total.setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal calculateItemTotal(Product product, int quantity, PricingRule rule) {
        BigDecimal itemTotal = product.getNormalPrice().multiply(BigDecimal.valueOf(quantity));

        if (rule != null && quantity >= rule.getRequiredQuantity()) {
            int discountedSets = quantity / rule.getRequiredQuantity();
            int remainingItems = quantity % rule.getRequiredQuantity();
            
            BigDecimal discountedPrice = rule.getSpecialPrice().multiply(BigDecimal.valueOf(discountedSets));
            BigDecimal remainingPrice = product.getNormalPrice().multiply(BigDecimal.valueOf(remainingItems));
            itemTotal = discountedPrice.add(remainingPrice);
        }
        
        return itemTotal;
    }

    public ReceiptItemDto buildReceiptItem(Product product, int quantity, PricingRule rule) {
        
        BigDecimal itemSubtotal = product.getNormalPrice().multiply(BigDecimal.valueOf(quantity));
        BigDecimal itemDiscount = BigDecimal.ZERO;
        String discountReason = null;

        if (rule != null && quantity >= rule.getRequiredQuantity()) {
            int discountedSets = quantity / rule.getRequiredQuantity();
            int remainingItems = quantity % rule.getRequiredQuantity();
            
            BigDecimal discountedPrice = rule.getSpecialPrice().multiply(BigDecimal.valueOf(discountedSets));
            BigDecimal remainingPrice = product.getNormalPrice().multiply(BigDecimal.valueOf(remainingItems));
            BigDecimal totalWithDiscount = discountedPrice.add(remainingPrice);
            
            itemDiscount = itemSubtotal.subtract(totalWithDiscount);
            discountReason = String.format("Buy %d for %s", rule.getRequiredQuantity(), rule.getSpecialPrice());
        }

        BigDecimal finalPrice = itemSubtotal.subtract(itemDiscount);
        
        return ReceiptItemDto.builder()
                .itemCode(product.getItemCode())
                .itemName(product.getName())
                .quantity(quantity)
                .unitPrice(product.getNormalPrice())
                .totalPrice(finalPrice)
                .discount(itemDiscount)
                .discountReason(discountReason)
                .build();
    }

    public BigDecimal applyBundleDiscounts(Map<String, Integer> items, List<BundleDiscount> bundleDiscounts, List<ReceiptItemDto> receiptItems) {
        
        BigDecimal totalBundleDiscount = BigDecimal.ZERO;

        for (BundleDiscount bundle : bundleDiscounts) {
            String item1 = bundle.getItemCode1();
            String item2 = bundle.getItemCode2();

            if (items.containsKey(item1) && items.containsKey(item2)) {
                int count1 = items.get(item1);
                int count2 = items.get(item2);
                int bundleCount = Math.min(count1, count2);

                if (bundleCount > 0) {
                    BigDecimal bundleDiscount = bundle.getDiscountAmount()
                            .multiply(BigDecimal.valueOf(bundleCount));
                    totalBundleDiscount = totalBundleDiscount.add(bundleDiscount);

                    receiptItems.add(ReceiptItemDto.builder()
                            .itemCode("BUNDLE")
                            .itemName("Bundle Discount")
                            .quantity(bundleCount)
                            .unitPrice(bundle.getDiscountAmount().negate())
                            .totalPrice(bundleDiscount.negate())
                            .discount(bundleDiscount)
                            .discountReason(bundle.getDescription())
                            .build());

                    log.info("Applied bundle discount: {} x {} for {} bundles = {}", 
                             item1, item2, bundleCount, bundleDiscount);
                }
            }
        }

        return totalBundleDiscount;
    }

    private BigDecimal calculateBundleDiscountTotal(
            Map<String, Integer> items,
            List<BundleDiscount> bundleDiscounts) {
        
        BigDecimal total = BigDecimal.ZERO;
        
        for (BundleDiscount bundle : bundleDiscounts) {
            String item1 = bundle.getItemCode1();
            String item2 = bundle.getItemCode2();

            if (items.containsKey(item1) && items.containsKey(item2)) {
                int count1 = items.get(item1);
                int count2 = items.get(item2);
                int bundleCount = Math.min(count1, count2);
                
                if (bundleCount > 0) {
                    BigDecimal bundleDiscount = bundle.getDiscountAmount()
                            .multiply(BigDecimal.valueOf(bundleCount));
                    total = total.add(bundleDiscount);
                }
            }
        }
        
        return total;
    }
}
