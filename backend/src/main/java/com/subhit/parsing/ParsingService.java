package com.subhit.parsing;

import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ParsingService {

    // Matches "$15.99", "₹499", "€9.99" etc.
    private static final Pattern AMOUNT_PATTERN =
        Pattern.compile("[$₹€£]\\s?(\\d+(?:\\.\\d{1,2})?)");

    public ParsedSubscription parse(String emailBody) {
        String merchant = detectMerchant(emailBody);
        BigDecimal amount = extractAmount(emailBody);
        String currency = detectCurrency(emailBody);
        String cycle = detectBillingCycle(emailBody);

        return new ParsedSubscription(merchant, amount, currency, cycle);
    }

    private String detectMerchant(String emailBody) {
        String lower = emailBody.toLowerCase();

        if (lower.contains("netflix")) return "Netflix";
        if (lower.contains("spotify")) return "Spotify";
        if (lower.contains("amazon prime")) return "Amazon Prime";
        if (lower.contains("youtube premium")) return "YouTube Premium";

        return "Unknown Merchant";
    }

    private BigDecimal extractAmount(String emailBody) {
        Matcher matcher = AMOUNT_PATTERN.matcher(emailBody);

        if (matcher.find()) {
            return new BigDecimal(matcher.group(1));
        }

        return BigDecimal.ZERO;
    }

    private String detectCurrency(String emailBody) {
        if (emailBody.contains("$")) return "USD";
        if (emailBody.contains("₹")) return "INR";
        if (emailBody.contains("€")) return "EUR";
        if (emailBody.contains("£")) return "GBP";

        return "UNKNOWN";
    }

    private String detectBillingCycle(String emailBody) {
        String lower = emailBody.toLowerCase();

        if (lower.contains("monthly") || lower.contains("per month") || lower.contains("/month")) {
            return "MONTHLY";
        }
        if (lower.contains("annual") || lower.contains("yearly") || lower.contains("/year")) {
            return "YEARLY";
        }
        if (lower.contains("weekly") || lower.contains("/week")) {
            return "WEEKLY";
        }

        return "UNKNOWN";
    }
}
