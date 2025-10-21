package com.checkout.checkout_service.controller;

import com.checkout.checkout_service.dto.ScanItemRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("CheckoutController Integration Tests")
class CheckoutControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        // intialization in CheckoutConfiguration
    }

    @Test
    @DisplayName("Should create checkout session via API")
    void testCreateCheckoutSession() throws Exception {
        mockMvc.perform(post("/api/checkout/session"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.checkoutId").exists())
                .andExpect(jsonPath("$.checkoutId").isNotEmpty())
                .andExpect(jsonPath("$.message").value("Checkout session created successfully"));
    }

    @Test
    @DisplayName("Should get checkout session via API")
    void testGetCheckoutSession() throws Exception {
        // create session
        MvcResult result = mockMvc.perform(post("/api/checkout/session"))
                .andExpect(status().isCreated())
                .andReturn();

        String response = result.getResponse().getContentAsString();
        String checkoutId = objectMapper.readTree(response).get("checkoutId").asText();

        // get session
        mockMvc.perform(get("/api/checkout/session/" + checkoutId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkoutId").value(checkoutId))
                .andExpect(jsonPath("$.totalItems").value(0))
                .andExpect(jsonPath("$.currentTotal").value(0.0))
                .andExpect(jsonPath("$.scannedItems").isEmpty());
    }

    @Test
    @DisplayName("Should scan item via API")
    void testScanItem() throws Exception {
        // create session
        MvcResult result = mockMvc.perform(post("/api/checkout/session"))
                .andExpect(status().isCreated())
                .andReturn();

        String response = result.getResponse().getContentAsString();
        String checkoutId = objectMapper.readTree(response).get("checkoutId").asText();

        // scan item
        ScanItemRequest scanRequest = new ScanItemRequest("A");

        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/scan")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(scanRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkoutId").value(checkoutId))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.currentTotal").value(40.0))
                .andExpect(jsonPath("$.scannedItems.A").value(1));
    }

    @Test
    @DisplayName("Should scan multiple items via API")
    void testScanMultipleItems() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/checkout/session"))
                .andExpect(status().isCreated())
                .andReturn();

        String checkoutId = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("checkoutId").asText();

        //scan items
        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/scan")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ScanItemRequest("A"))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/scan")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ScanItemRequest("B"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.currentTotal").value(45.0)); // A(40) + B(10) - bundle(5) = 45
    }

    @Test
    @DisplayName("Should return 400 for invalid item code")
    void testScanInvalidItem() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/checkout/session"))
                .andExpect(status().isCreated())
                .andReturn();

        String checkoutId = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("checkoutId").asText();

        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/scan")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ScanItemRequest("Z"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Invalid item code: Z"));
    }

    @Test
    @DisplayName("Should return 404 for invalid checkout session")
    void testInvalidCheckoutSession() throws Exception {
        mockMvc.perform(get("/api/checkout/session/invalid-id"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Checkout session not found: invalid-id"));
    }

    @Test
    @DisplayName("Should complete checkout and return receipt via API")
    void testCompleteCheckout() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/checkout/session"))
                .andExpect(status().isCreated())
                .andReturn();

        String checkoutId = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("checkoutId").asText();

        // scan items
        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/scan")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new ScanItemRequest("A"))));

        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/scan")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new ScanItemRequest("B"))));

        // complete
        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkoutId").value(checkoutId))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.items", hasSize(greaterThanOrEqualTo(2))))
                .andExpect(jsonPath("$.subtotal").value(50.0))
                .andExpect(jsonPath("$.totalDiscount").value(5.0))
                .andExpect(jsonPath("$.totalAmount").value(45.0));
    }

    @Test
    @DisplayName("Should list all products via API")
    void testListProducts() throws Exception {
        mockMvc.perform(get("/api/checkout/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[*].itemCode", containsInAnyOrder("A", "B", "C", "D")));
    }

    @Test
    @DisplayName("Should delete checkout session via API")
    void testDeleteCheckoutSession() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/checkout/session"))
                .andExpect(status().isCreated())
                .andReturn();

        String checkoutId = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("checkoutId").asText();

        mockMvc.perform(delete("/api/checkout/session/" + checkoutId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Checkout session deleted successfully"));

        mockMvc.perform(get("/api/checkout/session/" + checkoutId))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Should apply multi-price discount correctly")
    void testMultiPriceDiscountViaAPI() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/checkout/session"))
                .andExpect(status().isCreated())
                .andReturn();

        String checkoutId = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("checkoutId").asText();

        // Sscan 3 items of A (should get multi-price discount)
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/scan")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(new ScanItemRequest("A"))));
        }

        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtotal").value(120.0)) // 3 x 40
                .andExpect(jsonPath("$.totalDiscount").value(30.0)) // Discount
                .andExpect(jsonPath("$.totalAmount").value(90.0)); // 3 x 30
    }

    @Test
    @DisplayName("Should verify session is removed after checkout")
    void testSessionRemovedAfterCheckout() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/checkout/session"))
                .andExpect(status().isCreated())
                .andReturn();

        String checkoutId = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("checkoutId").asText();

        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/scan")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new ScanItemRequest("A"))));

        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/complete"))
                .andExpect(status().isOk());

        // session should be removed after /complete
        mockMvc.perform(get("/api/checkout/session/" + checkoutId))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Should handle empty checkout")
    void testEmptyCheckout() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/checkout/session"))
                .andExpect(status().isCreated())
                .andReturn();

        String checkoutId = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("checkoutId").asText();

        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.totalAmount").value(0.0));
    }

    @Test
    @DisplayName("Should list all pricing rules via API")
    void testListPricingRules() throws Exception {
        mockMvc.perform(get("/api/checkout/pricing-rules"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$", hasSize(greaterThan(0))))
                .andExpect(jsonPath("$[*].itemCode").exists())
                .andExpect(jsonPath("$[*].requiredQuantity").exists())
                .andExpect(jsonPath("$[*].specialPrice").exists());
    }

    @Test
    @DisplayName("Should list all bundle discounts via API")
    void testListBundleDiscounts() throws Exception {
        mockMvc.perform(get("/api/checkout/bundle-discounts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$", hasSize(greaterThan(0))))
                .andExpect(jsonPath("$[*].itemCode1").exists())
                .andExpect(jsonPath("$[*].itemCode2").exists())
                .andExpect(jsonPath("$[*].discountAmount").exists())
                .andExpect(jsonPath("$[*].description").exists());
    }

    @Test
    @DisplayName("Should verify pricing rules contain expected discounts")
    void testPricingRulesContent() throws Exception {
        mockMvc.perform(get("/api/checkout/pricing-rules"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.itemCode == 'A')].requiredQuantity").value(hasItem(3)))
                .andExpect(jsonPath("$[?(@.itemCode == 'A')].specialPrice").value(hasItem(90)));
    }

    @Test
    @DisplayName("Should verify bundle discounts contain expected offers")
    void testBundleDiscountsContent() throws Exception {
        mockMvc.perform(get("/api/checkout/bundle-discounts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].itemCode1").value("A"))
                .andExpect(jsonPath("$[0].itemCode2").value("B"))
                .andExpect(jsonPath("$[0].discountAmount").value(5.0));
    }

    @Test
    @DisplayName("Should list all active checkout sessions")
    void testListActiveSessions() throws Exception {
        MvcResult initialResult = mockMvc.perform(get("/api/checkout/sessions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andReturn();

        int initialCount = objectMapper.readTree(initialResult.getResponse().getContentAsString()).size();

        // creating two sessions
        MvcResult result1 = mockMvc.perform(post("/api/checkout/session"))
                .andExpect(status().isCreated())
                .andReturn();
        String checkoutId1 = objectMapper.readTree(result1.getResponse().getContentAsString())
                .get("checkoutId").asText();

        MvcResult result2 = mockMvc.perform(post("/api/checkout/session"))
                .andExpect(status().isCreated())
                .andReturn();
        String checkoutId2 = objectMapper.readTree(result2.getResponse().getContentAsString())
                .get("checkoutId").asText();

        // scan items in first session
        mockMvc.perform(post("/api/checkout/session/" + checkoutId1 + "/scan")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new ScanItemRequest("A"))));

        // list active sessions, should have at least 2 more than initially
        mockMvc.perform(get("/api/checkout/sessions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(greaterThanOrEqualTo(initialCount + 2)))
                .andExpect(jsonPath("$[*].checkoutId").exists())
                .andExpect(jsonPath("$[*].totalItems").exists())
                .andExpect(jsonPath("$[*].currentTotal").exists());

        mockMvc.perform(delete("/api/checkout/session/" + checkoutId1));
        mockMvc.perform(delete("/api/checkout/session/" + checkoutId2));
    }

    @Test
    @DisplayName("Should show session state in active sessions list")
    void testActiveSessionsShowState() throws Exception {
        MvcResult createResult = mockMvc.perform(post("/api/checkout/session"))
                .andExpect(status().isCreated())
                .andReturn();
        String checkoutId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .get("checkoutId").asText();

        // scanning multiple items
        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/scan")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new ScanItemRequest("A"))));
        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/scan")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new ScanItemRequest("A"))));
        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/scan")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new ScanItemRequest("B"))));

        // verify session appars in active sessions with correct state
        mockMvc.perform(get("/api/checkout/sessions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.checkoutId == '" + checkoutId + "')].totalItems").value(hasItem(3)))
                .andExpect(jsonPath("$[?(@.checkoutId == '" + checkoutId + "')].scannedItems.A").value(hasItem(2)))
                .andExpect(jsonPath("$[?(@.checkoutId == '" + checkoutId + "')].scannedItems.B").value(hasItem(1)));

        mockMvc.perform(delete("/api/checkout/session/" + checkoutId));
    }

    @Test
    @DisplayName("Should verify session removed from active list after checkout completion")
    void testSessionRemovedFromActiveListAfterCheckout() throws Exception {
        // Create session
        MvcResult createResult = mockMvc.perform(post("/api/checkout/session"))
                .andExpect(status().isCreated())
                .andReturn();
        String checkoutId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .get("checkoutId").asText();

        // scan an item
        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/scan")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new ScanItemRequest("A"))));

        // verify session is in active list
        MvcResult beforeCheckout = mockMvc.perform(get("/api/checkout/sessions"))
                .andExpect(status().isOk())
                .andReturn();
        
        String sessionsJson = beforeCheckout.getResponse().getContentAsString();
        boolean foundBefore = sessionsJson.contains(checkoutId);
        assert foundBefore : "Session should be in active list before checkout";

        // complete checkout
        mockMvc.perform(post("/api/checkout/session/" + checkoutId + "/complete"))
                .andExpect(status().isOk());

        // verify session is NOT in active list anymore
        MvcResult afterCheckout = mockMvc.perform(get("/api/checkout/sessions"))
                .andExpect(status().isOk())
                .andReturn();
        
        String sessionsAfterJson = afterCheckout.getResponse().getContentAsString();
        boolean foundAfter = sessionsAfterJson.contains(checkoutId);
        assert !foundAfter : "Session should NOT be in active list after checkout";
    }
}
