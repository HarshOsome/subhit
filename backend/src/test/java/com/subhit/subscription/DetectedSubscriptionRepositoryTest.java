package com.subhit.subscription;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class DetectedSubscriptionRepositoryTest {

    @Autowired
    private DetectedSubscriptionRepository repository;

    @Test
    void savesAndRetrievesSubscription() {
        DetectedSubscription sub = new DetectedSubscription("Netflix", new BigDecimal("15.99"), "USD", "MONTHLY");

        DetectedSubscription saved = repository.save(sub);

        List<DetectedSubscription> all = repository.findAll();

        assertTrue(all.stream().anyMatch(s ->
                s.getId().equals(saved.getId()) && s.getMerchantName().equals("Netflix")));
    }
}