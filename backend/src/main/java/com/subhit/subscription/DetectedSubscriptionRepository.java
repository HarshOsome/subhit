package com.subhit.subscription;

import org.springframework.data.jpa.repository.JpaRepository;

import com.subhit.email.EmailConnection;
import com.subhit.user.User;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface DetectedSubscriptionRepository extends JpaRepository<DetectedSubscription, Long> {
    boolean existsByMerchantNameAndAmount(String merchantName, BigDecimal amount);

    // old lookup, still used by existing tests
    Optional<DetectedSubscription> findFirstByOwnerAndMerchantName(User owner, String merchantName);

    // new upsert key: owner + which Gmail + merchant
    Optional<DetectedSubscription> findFirstByOwnerAndConnectionAndMerchantName(
            User owner, EmailConnection connection, String merchantName);

    // rows saved before multi-Gmail (no connection)
    Optional<DetectedSubscription> findFirstByOwnerAndConnectionIsNullAndMerchantName(
            User owner, String merchantName);

    List<DetectedSubscription> findByOwner(User owner);

    List<DetectedSubscription> findByOwnerAndConnection(User owner, EmailConnection connection);
    
    void deleteByConnection(EmailConnection connection);
}