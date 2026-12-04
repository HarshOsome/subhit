package com.subhit.subscription;

import com.subhit.email.EmailConnection;
import com.subhit.parsing.ParsedSubscription;
import com.subhit.user.User;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.stereotype.Service;

@Service
public class SubscriptionStorageService {

    private final DetectedSubscriptionRepository repository;

    public SubscriptionStorageService(DetectedSubscriptionRepository repository) {
        this.repository = repository;
    }

    // old signature, kept so existing tests compile (saves with no source Gmail)
    public DetectedSubscription save(ParsedSubscription parsed, User owner, LocalDateTime receivedAt) {
        return save(parsed, owner, null, receivedAt);
    }

    public DetectedSubscription save(ParsedSubscription parsed, User owner, EmailConnection connection,
            LocalDateTime receivedAt) {

        Optional<DetectedSubscription> existing = (connection == null)
                ? repository.findFirstByOwnerAndConnectionIsNullAndMerchantName(owner, parsed.getMerchantName())
                : repository.findFirstByOwnerAndConnectionAndMerchantName(owner, connection, parsed.getMerchantName());

        if ("CANCELLATION".equals(parsed.getEmailType())) {
            if (existing.isEmpty()) return null; // never saw a charge for it, nothing to cancel
            DetectedSubscription sub = existing.get();
            if (sub.getCancelledAt() != null && !receivedAt.isAfter(sub.getCancelledAt())) return null;
            sub.setCancelledAt(receivedAt);
            return repository.save(sub);
        }

        if (existing.isEmpty()) {
            DetectedSubscription sub = new DetectedSubscription(
                    parsed.getMerchantName(), parsed.getAmount(),
                    parsed.getCurrency(), parsed.getBillingCycle());
            sub.setOwner(owner);
            sub.setConnection(connection);
            sub.setLastChargeAt(receivedAt);
            return repository.save(sub);
        }

        DetectedSubscription sub = existing.get();
        if (sub.getLastChargeAt() != null && !receivedAt.isAfter(sub.getLastChargeAt())) return null; // same or older receipt
        sub.setLastChargeAt(receivedAt);
        sub.setAmount(parsed.getAmount());       // picks up price changes
        sub.setCurrency(parsed.getCurrency());
        sub.setBillingCycle(parsed.getBillingCycle());
        return repository.save(sub);
    }
}