package com.subhit.parsing;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;

@SpringBootTest
class AiExtractionServiceTest {

    @Autowired
    private AiExtractionService aiExtractionService;

    @Test
    void extractsUnknownMerchantEmailCorrectly() {
        String sampleEmail = "Hi there, your Zomato Gold membership has been renewed for ₹749, valid for 3 months.";

        
        ParsedSubscription result = aiExtractionService.extract(sampleEmail);

        System.out.println(result);

        assertNotEquals("Unknown Merchant", result.getMerchantName());
        assertTrue(result.getAmount().compareTo(java.math.BigDecimal.ZERO) > 0);
    }
    @Test
    void extractsFreeNewsletterSignupCorrectly() {
        String sampleEmail = "Welcome! You've successfully subscribed to our weekly newsletter. No payment required.";

        ParsedSubscription result = aiExtractionService.extract(sampleEmail);

        System.out.println(result);

        assertEquals("NONE", result.getCurrency());
        assertEquals(0, result.getAmount().compareTo(BigDecimal.ZERO));
    }

    @Test
    void extractsWeirdFormatEmailCorrectly() {
        String sampleEmail = "Payment confirmation: Rs. 1499/- debited for your Audible membership. Next billing in 30 days.";

        ParsedSubscription result = aiExtractionService.extract(sampleEmail);

        System.out.println(result);

        assertNotEquals("Unknown Merchant", result.getMerchantName());
        assertEquals("INR", result.getCurrency());
    }

    @Test
    void extractsAnnualSubscriptionCorrectly() {
        String sampleEmail = "Thank you for renewing your Adobe Creative Cloud plan. $599.88 charged for your annual subscription.";

        ParsedSubscription result = aiExtractionService.extract(sampleEmail);

        System.out.println(result);

        assertEquals("YEARLY", result.getBillingCycle());
        assertEquals("USD", result.getCurrency());
    }
}