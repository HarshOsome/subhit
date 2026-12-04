package com.subhit.parsing;

import org.junit.jupiter.api.Test;

import com.subhit.parsing.ParsedSubscription;
import com.subhit.parsing.ParsingService;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;

class ParsingServiceTest {

    @Test
    void parsesNetflixEmailCorrectly() {
        ParsingService service = new ParsingService();
        String sampleEmail = "Your Netflix subscription of $15.99 will renew monthly.";

        ParsedSubscription result = service.parse(sampleEmail);

        assertEquals("Netflix", result.getMerchantName());
        assertEquals(new BigDecimal("15.99"), result.getAmount());
        assertEquals("USD", result.getCurrency());
        assertEquals("MONTHLY", result.getBillingCycle());
    }
    @Test
    void parsesSpotifyEmailWithRupees() {
        ParsingService service = new ParsingService();
        String sampleEmail = "Your Spotify Premium subscription of ₹119 renews yearly.";

        ParsedSubscription result = service.parse(sampleEmail);

        assertEquals("Spotify", result.getMerchantName());
        assertEquals(new BigDecimal("119"), result.getAmount());
        assertEquals("INR", result.getCurrency());
        assertEquals("YEARLY", result.getBillingCycle());
    }
}