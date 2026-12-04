package com.subhit.email;

import com.subhit.subscription.DetectedSubscriptionRepository;
import com.subhit.user.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConnectionService {

    private final EmailConnectionRepository connectionRepository;
    private final ProcessedEmailRepository processedEmailRepository;
    private final DetectedSubscriptionRepository subscriptionRepository;
    private final GoogleOAuthService googleOAuthService;

    public ConnectionService(EmailConnectionRepository connectionRepository,
            ProcessedEmailRepository processedEmailRepository,
            DetectedSubscriptionRepository subscriptionRepository,
            GoogleOAuthService googleOAuthService) {
        this.connectionRepository = connectionRepository;
        this.processedEmailRepository = processedEmailRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.googleOAuthService = googleOAuthService;
    }

    @Transactional
    public void disconnect(User user, Long connectionId) {
        // only the owner can disconnect; anyone else's id looks like "not found"
        EmailConnection connection = connectionRepository.findById(connectionId)
                .filter(c -> c.getUser().getId().equals(user.getId()))
                .orElseThrow(() -> new IllegalArgumentException("Connection not found"));

        // 1) tell Google first (best effort - never block the disconnect on it)
        String token = connection.getRefreshToken() != null ? connection.getRefreshToken() : connection.getAccessToken();
        try {
            if (token != null) googleOAuthService.revokeToken(token);
        } catch (Exception e) {
            System.out.println("Could not revoke token at Google: " + e.getMessage());
        }

        // 2) forget everything learned from this inbox, then the connection itself
        subscriptionRepository.deleteByConnection(connection);
        processedEmailRepository.deleteByConnection(connection);
        connectionRepository.delete(connection);
    }
}