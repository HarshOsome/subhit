package com.subhit.subscription;

import com.subhit.parsing.ParsingService;
import com.subhit.user.User;
import com.subhit.user.UserRepository;
import com.subhit.parsing.ParsedSubscription;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;

@SpringBootTest
@Transactional
class SubscriptionStorageServiceTest {

    @Autowired
    private SubscriptionStorageService storageService;

    @Autowired
    private DetectedSubscriptionRepository repository;
    
    @Autowired
    private UserRepository userRepository;

    // inside the test:
  
    // ...
   

    @Test
    void parsesAndSavesEmailEndToEnd() {
        ParsingService parser = new ParsingService();
        User user = userRepository.save(new User("storage-test@example.com", "not-a-real-hash"));
        
        String sampleEmail = "Your Netflix subscription of $15.99 will renew monthly.";

        ParsedSubscription parsed = parser.parse(sampleEmail);
        LocalDateTime when = LocalDateTime.now();
        DetectedSubscription saved = storageService.save(parsed, user, when);
        assertNotNull(saved);
        assertEquals("Netflix", saved.getMerchantName());

        boolean skippedDuplicate = storageService.save(parsed, user, when) == null;
        assertTrue(skippedDuplicate);
    }
}