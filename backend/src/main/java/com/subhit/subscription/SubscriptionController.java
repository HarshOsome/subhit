package com.subhit.subscription;

import com.subhit.email.EmailConnection;
import com.subhit.user.User;
import com.subhit.user.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@RestController
@RequestMapping("/api/subscriptions")
public class SubscriptionController {

    private static final int GRACE_DAYS = 5;

    private final DetectedSubscriptionRepository repository;
    private final UserRepository userRepository;

    public SubscriptionController(DetectedSubscriptionRepository repository, UserRepository userRepository) {
        this.repository = repository;
        this.userRepository = userRepository;
    }

    // all of the user's subscriptions, or only those from one Gmail (?connectionId=5)
    private List<DetectedSubscription> subsFor(User user, Long connectionId) {
        List<DetectedSubscription> all = repository.findByOwner(user);
        if (connectionId == null) return all;
        return all.stream()
                .filter(s -> s.getConnection() != null && s.getConnection().getId().equals(connectionId))
                .toList();
    }

    @GetMapping
    public List<SubscriptionResponse> list(Authentication authentication,
            @RequestParam(required = false) Long connectionId) {
        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        LocalDateTime now = LocalDateTime.now();

        return subsFor(user, connectionId).stream()
                .map(s -> {
                    EmailConnection c = s.getConnection();
                    return new SubscriptionResponse(
                            s.getId(), s.getMerchantName(), s.getAmount(), s.getCurrency(),
                            s.getBillingCycle(), s.getLastChargeAt(), s.getCancelledAt(),
                            statusOf(s, now),
                            c == null ? null : c.getId(),
                            c == null ? null : c.getGoogleEmail());
                })
                .toList();
    }

    @GetMapping("/summary")
    public SubscriptionSummary summary(Authentication authentication,
            @RequestParam(required = false) Long connectionId) {
        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        LocalDateTime now = LocalDateTime.now();

        int active = 0, lapsed = 0, cancelled = 0;
        Map<String, BigDecimal> monthlyByCurrency = new TreeMap<>();

        for (DetectedSubscription s : subsFor(user, connectionId)) {
            switch (statusOf(s, now)) {
                case "ACTIVE" -> {
                    active++;
                    monthlyByCurrency.merge(s.getCurrency(), monthlyEquivalent(s), BigDecimal::add);
                }
                case "LAPSED" -> lapsed++;
                case "CANCELLED" -> cancelled++;
                default -> { }
            }
        }

        List<SubscriptionSummary.CurrencyTotal> totals = monthlyByCurrency.entrySet().stream()
                .map(e -> new SubscriptionSummary.CurrencyTotal(
                        e.getKey(),
                        e.getValue().setScale(2, RoundingMode.HALF_UP),
                        e.getValue().multiply(BigDecimal.valueOf(12)).setScale(2, RoundingMode.HALF_UP)))
                .toList();

        return new SubscriptionSummary(active, lapsed, cancelled, totals);
    }

    private BigDecimal monthlyEquivalent(DetectedSubscription s) {
        BigDecimal amount = s.getAmount();
        return switch (s.getBillingCycle()) {
            case "WEEKLY" -> amount.multiply(BigDecimal.valueOf(52)).divide(BigDecimal.valueOf(12), 4, RoundingMode.HALF_UP);
            case "QUARTERLY" -> amount.divide(BigDecimal.valueOf(3), 4, RoundingMode.HALF_UP);
            case "YEARLY" -> amount.divide(BigDecimal.valueOf(12), 4, RoundingMode.HALF_UP);
            default -> amount; // MONTHLY
        };
    }

    private String statusOf(DetectedSubscription s, LocalDateTime now) {
        LocalDateTime last = s.getLastChargeAt();
        LocalDateTime cancelled = s.getCancelledAt();

        if (cancelled != null && (last == null || !cancelled.isBefore(last))) return "CANCELLED";
        if (last == null) return "UNKNOWN";

        long cycleDays = switch (s.getBillingCycle()) {
            case "WEEKLY" -> 7;
            case "MONTHLY" -> 30;
            case "QUARTERLY" -> 90;
            case "YEARLY" -> 365;
            default -> -1;
        };
        if (cycleDays < 0) return "UNKNOWN";

        long daysSince = ChronoUnit.DAYS.between(last, now);
        return daysSince <= cycleDays + GRACE_DAYS ? "ACTIVE" : "LAPSED";
    }
}