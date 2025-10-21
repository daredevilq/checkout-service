package com.checkout.checkout_service.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Map;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class CheckoutSessionDto {
    private String checkoutId;
    private Map<String, Integer> scannedItems;
    private BigDecimal currentTotal;
    private int totalItems;
}
