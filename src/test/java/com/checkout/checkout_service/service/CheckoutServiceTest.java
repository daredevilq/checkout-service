package com.checkout.checkout_service.service;

import com.checkout.checkout_service.dto.CheckoutSessionDto;
import com.checkout.checkout_service.dto.ReceiptDto;
import com.checkout.checkout_service.dto.ReceiptItemDto;
import com.checkout.checkout_service.exception.CheckoutNotFoundException;
import com.checkout.checkout_service.exception.InvalidItemException;
import com.checkout.checkout_service.model.BundleDiscount;
import com.checkout.checkout_service.model.PricingRule;
import com.checkout.checkout_service.model.Product;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CheckoutService Unit Tests")
class CheckoutServiceTest {

    private CheckoutService checkoutService;
    private PricingCalculationService pricingCalculationService;

    @BeforeEach
    void setUp() {
        pricingCalculationService = new PricingCalculationService();
        checkoutService = new CheckoutService(pricingCalculationService);

        checkoutService.registerProduct(new Product("A", "Product A", new BigDecimal("40")));
        checkoutService.registerProduct(new Product("B", "Product B", new BigDecimal("10")));
        checkoutService.registerProduct(new Product("C", "Product C", new BigDecimal("30")));
        checkoutService.registerProduct(new Product("D", "Product D", new BigDecimal("25")));

        // (FORMULA:) Item A: Buy 3 for 90 total (30 each = 10 discount per item)
        checkoutService.registerPricingRule(new PricingRule("A", 3, new BigDecimal("90")));
        checkoutService.registerPricingRule(new PricingRule("B", 2, new BigDecimal("15")));
        checkoutService.registerPricingRule(new PricingRule("C", 4, new BigDecimal("80")));
        checkoutService.registerPricingRule(new PricingRule("D", 2, new BigDecimal("47")));
    }

    @Test
    @DisplayName("Should create checkout session successfully")
    void testCreateCheckoutSession() {
        String checkoutId = checkoutService.createCheckoutSession();
        
        assertNotNull(checkoutId);
        assertFalse(checkoutId.isEmpty());
    }

    @Test
    @DisplayName("Should scan single item successfully")
    void testScanSingleItem() {
        String checkoutId = checkoutService.createCheckoutSession();
        
        CheckoutSessionDto session = checkoutService.scanItem(checkoutId, "A");
        
        assertNotNull(session);
        assertEquals(checkoutId, session.getCheckoutId());
        assertEquals(1, session.getTotalItems());
        assertEquals(new BigDecimal("40.00"), session.getCurrentTotal());
        assertTrue(session.getScannedItems().containsKey("A"));
        assertEquals(1, session.getScannedItems().get("A"));
    }

    @Test
    @DisplayName("Should scan multiple items successfully")
    void testScanMultipleItems() {
        String checkoutId = checkoutService.createCheckoutSession();
        
        checkoutService.scanItem(checkoutId, "A");
        checkoutService.scanItem(checkoutId, "B");
        CheckoutSessionDto session = checkoutService.scanItem(checkoutId, "A");
        
        assertEquals(3, session.getTotalItems());
        assertEquals(2, session.getScannedItems().get("A"));
        assertEquals(1, session.getScannedItems().get("B"));
    }

    @Test
    @DisplayName("Should throw exception for invalid item code")
    void testScanInvalidItem() {
        String checkoutId = checkoutService.createCheckoutSession();
        
        assertThrows(InvalidItemException.class, () -> {
            checkoutService.scanItem(checkoutId, "Z");
        });
    }

    @Test
    @DisplayName("Should throw exception for invalid checkout ID")
    void testInvalidCheckoutId() {
        assertThrows(CheckoutNotFoundException.class, () -> {
            checkoutService.scanItem("invalid-id", "A");
        });
    }

    @Test
    @DisplayName("Should calculate correct price without discounts")
    void testPriceWithoutDiscounts() {
        String checkoutId = checkoutService.createCheckoutSession();
        
        checkoutService.scanItem(checkoutId, "A"); // 40
        checkoutService.scanItem(checkoutId, "B"); // 10
        
        ReceiptDto receipt = checkoutService.checkout(checkoutId);
        
        assertEquals(new BigDecimal("50.00"), receipt.getTotalAmount());
        assertEquals(new BigDecimal("0.00"), receipt.getTotalDiscount());
    }

    @Test
    @DisplayName("Should apply multi-price discount for item A (3 for 30 each)")
    void testMultiPriceDiscountItemA() {
        String checkoutId = checkoutService.createCheckoutSession();
        
        // Scan 3 items A: should be 3 x 30 = 90 instead of 3 x 40 = 120
        checkoutService.scanItem(checkoutId, "A");
        checkoutService.scanItem(checkoutId, "A");
        checkoutService.scanItem(checkoutId, "A");
        
        ReceiptDto receipt = checkoutService.checkout(checkoutId);
        
        assertEquals(new BigDecimal("90.00"), receipt.getTotalAmount());
        assertEquals(new BigDecimal("30.00"), receipt.getTotalDiscount());
    }

    @Test
    @DisplayName("Should apply multi-price discount for item B (2 for 7.5 each)")
    void testMultiPriceDiscountItemB() {
        String checkoutId = checkoutService.createCheckoutSession();
        
        // Scan 2 items B: should be 2 x 7.5 = 15 instead of 2 x 10 = 20
        checkoutService.scanItem(checkoutId, "B");
        checkoutService.scanItem(checkoutId, "B");
        
        ReceiptDto receipt = checkoutService.checkout(checkoutId);
        
        assertEquals(new BigDecimal("15.00"), receipt.getTotalAmount());
        assertEquals(new BigDecimal("5.00"), receipt.getTotalDiscount());
    }

    @Test
    @DisplayName("Should apply multi-price discount for item C (4 for 20 each)")
    void testMultiPriceDiscountItemC() {
        String checkoutId = checkoutService.createCheckoutSession();
        
        // Scan 4 items C: should be 4 x 20 = 80 instead of 4 x 30 = 120
        checkoutService.scanItem(checkoutId, "C");
        checkoutService.scanItem(checkoutId, "C");
        checkoutService.scanItem(checkoutId, "C");
        checkoutService.scanItem(checkoutId, "C");
        
        ReceiptDto receipt = checkoutService.checkout(checkoutId);
        
        assertEquals(new BigDecimal("80.00"), receipt.getTotalAmount());
        assertEquals(new BigDecimal("40.00"), receipt.getTotalDiscount());
    }

    @Test
    @DisplayName("Should apply multi-price discount for item D (2 for 23.5 each)")
    void testMultiPriceDiscountItemD() {
        String checkoutId = checkoutService.createCheckoutSession();
        
        // Scan 2 items D: should be 2 x 23.5 = 47 instead of 2 x 25 = 50
        checkoutService.scanItem(checkoutId, "D");
        checkoutService.scanItem(checkoutId, "D");
        
        ReceiptDto receipt = checkoutService.checkout(checkoutId);
        
        assertEquals(new BigDecimal("47.00"), receipt.getTotalAmount());
        assertEquals(new BigDecimal("3.00"), receipt.getTotalDiscount());
    }

    @Test
    @DisplayName("Should handle partial multi-price discount application")
    void testPartialMultiPriceDiscount() {
        String checkoutId = checkoutService.createCheckoutSession();
        
        // Scan 5 items A: 3 at discount (90) + 2 at regular (80) = 170
        for (int i = 0; i < 5; i++) {
            checkoutService.scanItem(checkoutId, "A");
        }
        
        ReceiptDto receipt = checkoutService.checkout(checkoutId);
        
        assertEquals(new BigDecimal("170.00"), receipt.getTotalAmount());
        assertEquals(new BigDecimal("30.00"), receipt.getTotalDiscount()); // Saved 30 on first 3 items
    }

    @Test
    @DisplayName("Should apply multiple multi-price discounts correctly")
    void testMultipleMultiPriceDiscounts() {
        String checkoutId = checkoutService.createCheckoutSession();
        
        // 6 items A: 2 sets of 3 = 2 x 90 = 180 (saved 60)
        for (int i = 0; i < 6; i++) {
            checkoutService.scanItem(checkoutId, "A");
        }
        
        ReceiptDto receipt = checkoutService.checkout(checkoutId);
        
        assertEquals(new BigDecimal("180.00"), receipt.getTotalAmount());
        assertEquals(new BigDecimal("60.00"), receipt.getTotalDiscount());
    }

    @Test
    @DisplayName("Should apply bundle discount when items bought together")
    void testBundleDiscount() {
        checkoutService.registerBundleDiscount(
            new BundleDiscount("A", "B", new BigDecimal("5"), "Buy A with B and save 5")
        );
        
        String checkoutId = checkoutService.createCheckoutSession();
        
        checkoutService.scanItem(checkoutId, "A"); // 40
        checkoutService.scanItem(checkoutId, "B"); // 10
        
        ReceiptDto receipt = checkoutService.checkout(checkoutId);
        
        // 40 + 10 - 5 (bundle) = 45
        assertEquals(new BigDecimal("45.00"), receipt.getTotalAmount());
        assertEquals(new BigDecimal("5.00"), receipt.getTotalDiscount());
    }

    @Test
    @DisplayName("Should apply bundle discount multiple times")
    void testMultipleBundleDiscounts() {
        checkoutService.registerBundleDiscount(
            new BundleDiscount("A", "B", new BigDecimal("5"), "Buy A with B and save 5")
        );
        
        String checkoutId = checkoutService.createCheckoutSession();
        
        checkoutService.scanItem(checkoutId, "A");
        checkoutService.scanItem(checkoutId, "A");
        checkoutService.scanItem(checkoutId, "B");
        checkoutService.scanItem(checkoutId, "B");
        
        ReceiptDto receipt = checkoutService.checkout(checkoutId);
        
        // 2A (no multiprice, we need 3): 2 x 40 = 80
        // 2B (multiprice): 2 for 15 total
        // Bundle discount: 2 bundles x 5 = 10
        // Total: 80 + 15 - 10 = 85
        assertEquals(new BigDecimal("85.00"), receipt.getTotalAmount());
        assertEquals(new BigDecimal("15.00"), receipt.getTotalDiscount()); // 5 (B discount) + 10 (bundle)
    }

    @Test
    @DisplayName("Should apply both multi-price and bundle discounts")
    void testCombinedDiscounts() {
        checkoutService.registerBundleDiscount(
            new BundleDiscount("A", "B", new BigDecimal("5"), "Buy A with B and save 5")
        );
        
        String checkoutId = checkoutService.createCheckoutSession();
        
        // 3 items A (multi-price: 90) + 2 items B (multi price: 15) - bundle discount (2x5) = 95
        checkoutService.scanItem(checkoutId, "A");
        checkoutService.scanItem(checkoutId, "A");
        checkoutService.scanItem(checkoutId, "A");
        checkoutService.scanItem(checkoutId, "B");
        checkoutService.scanItem(checkoutId, "B");
        
        ReceiptDto receipt = checkoutService.checkout(checkoutId);
        
        // 3A: 90 (save 30 from 120)
        // 2B: 15 (save 5 from 20)
        // Bundle: min(3,2)=2 bundles x 5 = 10
        // Total: 90 + 15 - 10 = 95
        assertEquals(new BigDecimal("95.00"), receipt.getTotalAmount());

        // Multi price: 30 (A) + 5 (B) + 10 (bundle) = 45
        assertEquals(new BigDecimal("45.00"), receipt.getTotalDiscount());
    }

    @Test
    @DisplayName("Should generate correct receipt structure")
    void testReceiptStructure() {
        String checkoutId = checkoutService.createCheckoutSession();
        
        checkoutService.scanItem(checkoutId, "A");
        checkoutService.scanItem(checkoutId, "B");
        
        ReceiptDto receipt = checkoutService.checkout(checkoutId);
        
        assertNotNull(receipt);
        assertEquals(checkoutId, receipt.getCheckoutId());
        assertNotNull(receipt.getTimestamp());
        assertNotNull(receipt.getItems());
        assertFalse(receipt.getItems().isEmpty());
        assertEquals(2, receipt.getItems().size());

        ReceiptItemDto itemA = receipt.getItems().stream()
            .filter(item -> "A".equals(item.getItemCode()))
            .findFirst()
            .orElse(null);
        
        assertNotNull(itemA);
        assertEquals("Product A", itemA.getItemName());
        assertEquals(1, itemA.getQuantity());
        assertEquals(new BigDecimal("40"), itemA.getUnitPrice());
    }

    @Test
    @DisplayName("Should list all products")
    void testListProducts() {
        List<Product> products = checkoutService.listProducts();
        
        assertNotNull(products);
        assertEquals(4, products.size());
    }

    @Test
    @DisplayName("Should delete checkout session")
    void testDeleteCheckoutSession() {
        String checkoutId = checkoutService.createCheckoutSession();
        
        checkoutService.deleteCheckoutSession(checkoutId);
        
        assertThrows(CheckoutNotFoundException.class, () -> {
            checkoutService.getCheckoutSession(checkoutId);
        });
    }

    @Test
    @DisplayName("Should remove session after checkout completion")
    void testSessionRemovedAfterCheckout() {
        String checkoutId = checkoutService.createCheckoutSession();
        
        checkoutService.scanItem(checkoutId, "A");
        checkoutService.checkout(checkoutId);

        assertThrows(CheckoutNotFoundException.class, () -> {
            checkoutService.getCheckoutSession(checkoutId);
        });
    }

    @Test
    @DisplayName("Should calculate current total correctly")
    void testGetCurrentTotal() {
        String checkoutId = checkoutService.createCheckoutSession();
        
        checkoutService.scanItem(checkoutId, "A");
        checkoutService.scanItem(checkoutId, "B");
        
        BigDecimal total = checkoutService.getCurrentTotal(checkoutId);
        
        assertEquals(new BigDecimal("50.00"), total);
    }

    @Test
    @DisplayName("Should handle empty checkout")
    void testEmptyCheckout() {
        String checkoutId = checkoutService.createCheckoutSession();
        
        ReceiptDto receipt = checkoutService.checkout(checkoutId);
        
        assertNotNull(receipt);
        assertTrue(receipt.getItems().isEmpty());
        assertEquals(new BigDecimal("0.00"), receipt.getTotalAmount());
    }

    @Test
    @DisplayName("Should handle complex scenario with all discount types")
    void testComplexScenario() {
        checkoutService.registerBundleDiscount(
            new BundleDiscount("A", "D", new BigDecimal("10"), "Buy A with D and save 10")
        );
        
        String checkoutId = checkoutService.createCheckoutSession();
        
        // scan scenario: 4 x A product; 4 x B product, 2 x D product
        for (int i = 0; i < 4; i++) {
            checkoutService.scanItem(checkoutId, "A");
        }
        for (int i = 0; i < 4; i++) {
            checkoutService.scanItem(checkoutId, "B");
        }
        for (int i = 0; i < 2; i++) {
            checkoutService.scanItem(checkoutId, "D");
        }
        
        ReceiptDto receipt = checkoutService.checkout(checkoutId);
        
        // A: 3 at 30 + 1 at 40 = 130 (saved 30)
        // B: 2 at 7.5 + 2 at 7.5 = 30 (saved 10)
        // D: 2 at 23.5 = 47 (saved 3)
        // Bundle: 2 x 10 = 20 (A with D, min(4,2) = 2)
        // Total: 130 + 30 + 47 - 20 = 187
        // Total discount: 30 + 10 + 3 + 20 = 63
        
        assertEquals(new BigDecimal("187.00"), receipt.getTotalAmount());
        assertEquals(new BigDecimal("63.00"), receipt.getTotalDiscount());
    }
}
