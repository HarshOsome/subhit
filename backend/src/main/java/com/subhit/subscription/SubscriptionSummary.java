package com.subhit.subscription;

import java.math.BigDecimal;
import java.util.List;

public record SubscriptionSummary(
        int activeCount,
        int lapsedCount,
        int cancelledCount,
        List<CurrencyTotal> monthlyByCurrency) {

    public record CurrencyTotal(String currency, BigDecimal monthlyTotal, BigDecimal yearlyTotal) {}
}