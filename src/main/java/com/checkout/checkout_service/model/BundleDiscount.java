package com.checkout.checkout_service.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class BundleDiscount {
    private String itemCode1;
    private String itemCode2;
    private BigDecimal discountAmount;
    private String description;
}
