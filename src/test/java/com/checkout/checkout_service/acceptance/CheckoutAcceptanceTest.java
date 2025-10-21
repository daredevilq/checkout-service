package com.checkout.checkout_service.acceptance;

import com.checkout.checkout_service.dto.ScanItemRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Checkout System Acceptance Tests")
class CheckoutAcceptanceTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String createCheckoutSession() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/checkout/session"))
                .andExpect(status().isCreated())
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("checkoutId").asText();
    }

    private void scanItem(String checkoutId, String itemCode) throws Exception {
        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/scan")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ScanItemRequest(itemCode))))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Acceptance: Customer buys single items without discounts")
    void testSingleItemsWithoutDiscounts() throws Exception {
        String checkoutId = createCheckoutSession();

        scanItem(checkoutId, "A");
        scanItem(checkoutId, "B");

        // complete checkout
        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtotal").value(50.0))
                .andExpect(jsonPath("$.totalDiscount").value(5.0)) // Bundle discount
                .andExpect(jsonPath("$.totalAmount").value(45.0));
    }

    @Test
    @DisplayName("Acceptance: Customer gets multi-price discount on item A")
    void testMultiPriceDiscountA() throws Exception {
        String checkoutId = createCheckoutSession();

        // Buy 3 x A to get discount (3 for 30 each = 90 instead of 120)
        scanItem(checkoutId, "A");
        scanItem(checkoutId, "A");
        scanItem(checkoutId, "A");

        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtotal").value(120.0))
                .andExpect(jsonPath("$.totalDiscount").value(30.0))
                .andExpect(jsonPath("$.totalAmount").value(90.0));
    }

    @Test
    @DisplayName("Acceptance: Customer gets multi-price discount on item B")
    void testMultiPriceDiscountB() throws Exception {
        String checkoutId = createCheckoutSession();

        // Buy 2 B's to get discount (2 for 7.5 each = 15 instead of 20)
        scanItem(checkoutId, "B");
        scanItem(checkoutId, "B");

        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtotal").value(20.0))
                .andExpect(jsonPath("$.totalDiscount").value(5.0))
                .andExpect(jsonPath("$.totalAmount").value(15.0));
    }

    @Test
    @DisplayName("Acceptance: Customer gets multi-price discount on item C")
    void testMultiPriceDiscountC() throws Exception {
        String checkoutId = createCheckoutSession();

        // Buy 4 x C to get discount (4 for 20 each = 80 instead of 120)
        scanItem(checkoutId, "C");
        scanItem(checkoutId, "C");
        scanItem(checkoutId, "C");
        scanItem(checkoutId, "C");

        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtotal").value(120.0))
                .andExpect(jsonPath("$.totalDiscount").value(40.0))
                .andExpect(jsonPath("$.totalAmount").value(80.0));
    }

    @Test
    @DisplayName("Acceptance: Customer gets multi-price discount on item D")
    void testMultiPriceDiscountD() throws Exception {
        String checkoutId = createCheckoutSession();

        // Buy 2x D to get discount (2 for 23.5 each = 47 instead of 50)
        scanItem(checkoutId, "D");
        scanItem(checkoutId, "D");

        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtotal").value(50.0))
                .andExpect(jsonPath("$.totalDiscount").value(3.0))
                .andExpect(jsonPath("$.totalAmount").value(47.0));
    }

    @Test
    @DisplayName("Acceptance: Customer gets bundle discount")
    void testBundleDiscount() throws Exception {
        String checkoutId = createCheckoutSession();

        // Buy A and B together to get bundle discount
        scanItem(checkoutId, "A");
        scanItem(checkoutId, "B");

        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtotal").value(50.0))
                .andExpect(jsonPath("$.totalDiscount").value(5.0))
                .andExpect(jsonPath("$.totalAmount").value(45.0));
    }

    @Test
    @DisplayName("Acceptance: Large shopping cart with multiple discounts")
    void testLargeShoppingCart() throws Exception {
        String checkoutId = createCheckoutSession();

        // Complex scenario: 5 A's, 6 B's, 4 C's, 3 D's
        for (int i = 0; i < 5; i++) scanItem(checkoutId, "A");
        for (int i = 0; i < 6; i++) scanItem(checkoutId, "B");
        for (int i = 0; i < 4; i++) scanItem(checkoutId, "C");
        for (int i = 0; i < 3; i++) scanItem(checkoutId, "D");

        // check session state before checkout
        mockMvc.perform(get("/api/checkout/session/" + checkoutId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(18));

        // complete checkout
        // A: 3x30 + 2x40 = 170 (saved 30)
        // B: 3 sets of 2x7.5 = 45 (saved 15)
        // C: 4x20 = 80 (saved 40)
        // D: 2x23.5 + 1x25 = 72 (saved 3)
        // Bundle: 5 (min(5A, 6B) = 5 bundles * 5 = 25)
        // Total: 170 + 45 + 80 + 72 - 25 = 342
        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value(342.0));
    }

    @Test
    @DisplayName("Acceptance: Customer scans items incrementally and checks total")
    void testIncrementalScanning() throws Exception {
        String checkoutId = createCheckoutSession();

        // ccan first item
        scanItem(checkoutId, "A");
        mockMvc.perform(get("/api/checkout/session/" + checkoutId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentTotal").value(40.0));

        // scan second item
        scanItem(checkoutId, "B");
        mockMvc.perform(get("/api/checkout/session/" + checkoutId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentTotal").value(45.0)); // 40 + 10 - 5 (bundle)

        // scan more A to trigger multi price
        scanItem(checkoutId, "A");
        scanItem(checkoutId, "A");
        mockMvc.perform(get("/api/checkout/session/" + checkoutId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentTotal").value(95.0)); // 3@30 + 1@10 - 5 = 95
    }

    @Test
    @DisplayName("Acceptance: Customer abandons checkout and starts new one")
    void testAbandonCheckout() throws Exception {
        String checkoutId1 = createCheckoutSession();

        // scan some items
        scanItem(checkoutId1, "A");
        scanItem(checkoutId1, "B");

        // delete session
        mockMvc.perform(delete("/api/checkout/session/" + checkoutId1))
                .andExpect(status().isOk());

        // verify session is gone
        mockMvc.perform(get("/api/checkout/session/" + checkoutId1))
                .andExpect(status().isNotFound());

        //start new session
        String checkoutId2 = createCheckoutSession();
        scanItem(checkoutId2, "C");

        mockMvc.perform(get("/api/checkout/session/" + checkoutId2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1));
    }

    @Test
    @DisplayName("Acceptance: Customer tries to scan invalid item")
    void testInvalidItemScanning() throws Exception {
        String checkoutId = createCheckoutSession();

        // try to scan invalid item
        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/scan")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ScanItemRequest("X"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid item code: X"));

        // session should still exist
        mockMvc.perform(get("/api/checkout/session/" + checkoutId))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Acceptance: View product catalog before shopping")
    void testViewProductCatalog() throws Exception {
        mockMvc.perform(get("/api/checkout/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].itemCode").exists())
                .andExpect(jsonPath("$[0].name").exists())
                .andExpect(jsonPath("$[0].normalPrice").exists());
    }

    @Test
    @DisplayName("Acceptance: Empty cart checkout")
    void testEmptyCartCheckout() throws Exception {
        String checkoutId = createCheckoutSession();

        // Complete checkout without scanning anything
        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value(0.0))
                .andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    @DisplayName("Acceptance: Receipt contains all necessary information")
    void testReceiptCompleteness() throws Exception {
        String checkoutId = createCheckoutSession();

        scanItem(checkoutId, "A");
        scanItem(checkoutId, "B");
        scanItem(checkoutId, "C");

        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkoutId").exists())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.items[0].itemCode").exists())
                .andExpect(jsonPath("$.items[0].itemName").exists())
                .andExpect(jsonPath("$.items[0].quantity").exists())
                .andExpect(jsonPath("$.items[0].unitPrice").exists())
                .andExpect(jsonPath("$.items[0].totalPrice").exists())
                .andExpect(jsonPath("$.subtotal").exists())
                .andExpect(jsonPath("$.totalDiscount").exists())
                .andExpect(jsonPath("$.totalAmount").exists());
    }

    @Test
    @DisplayName("Acceptance: Multiple customers can checkout simultaneously")
    void testConcurrentCheckouts() throws Exception {
        // create multiple sessions
        String checkoutId1 = createCheckoutSession();
        String checkoutId2 = createCheckoutSession();
        String checkoutId3 = createCheckoutSession();

        // different items for each customer
        scanItem(checkoutId1, "A");
        scanItem(checkoutId1, "A");

        scanItem(checkoutId2, "B");
        scanItem(checkoutId2, "B");
        scanItem(checkoutId2, "B");

        scanItem(checkoutId3, "C");
        scanItem(checkoutId3, "D");

        // complete checkouts independently
        mockMvc.perform(post("/api/checkout/session/" + checkoutId1 + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value(80.0));

        mockMvc.perform(post("/api/checkout/session/" + checkoutId2 + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value(25.0)); // 3B: (2 for 15) + (1 for 10) = 25

        mockMvc.perform(post("/api/checkout/session/" + checkoutId3 + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value(55.0));
    }

    @Test
    @DisplayName("Acceptance: Customer tries to use completed session")
    void testUseCompletedSession() throws Exception {
        String checkoutId = createCheckoutSession();

        scanItem(checkoutId, "A");

        // complete checkout
        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/complete"))
                .andExpect(status().isOk());

        // try to scan another item in completed session
        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/scan")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ScanItemRequest("B"))))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Acceptance: Mixed discount scenario from requirements table")
    void testRequirementsScenario() throws Exception {
        String checkoutId = createCheckoutSession();

        // scenario 1: 3 x A = 90
        scanItem(checkoutId, "A");
        scanItem(checkoutId, "A");
        scanItem(checkoutId, "A");

        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value(90.0));

        // scenario 2: 2 x B = 15
        checkoutId = createCheckoutSession();
        scanItem(checkoutId, "B");
        scanItem(checkoutId, "B");

        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value(15.0));

        // scenario 3: 4 x C = 80
        checkoutId = createCheckoutSession();
        scanItem(checkoutId, "C");
        scanItem(checkoutId, "C");
        scanItem(checkoutId, "C");
        scanItem(checkoutId, "C");

        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value(80.0));

        //scenario 4: 2 x D = 47
        checkoutId = createCheckoutSession();
        scanItem(checkoutId, "D");
        scanItem(checkoutId, "D");

        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value(47.0));
    }
}
