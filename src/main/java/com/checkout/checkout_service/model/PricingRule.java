package com.checkout.checkout_service.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PricingRule {
    private String itemCode;
    private int requiredQuantity;
    private BigDecimal specialPrice;
}
