package com.subhit.subscription;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record SubscriptionResponse(
        Long id,
        String merchantName,
        BigDecimal amount,
        String currency,
        String billingCycle,
        LocalDateTime lastChargeAt,
        LocalDateTime cancelledAt,
        String status,
        Long connectionId,
        String sourceEmail) {}