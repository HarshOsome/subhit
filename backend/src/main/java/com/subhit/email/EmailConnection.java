package com.subhit.email;

import jakarta.persistence.*;
import com.subhit.user.User;
import java.time.LocalDateTime;

@Entity
@Table(name = "email_connections")
public class EmailConnection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "user_id")
    private User user;

    private String provider;

    // which Gmail address this connection is (read from Gmail's profile endpoint)
    private String googleEmail;

    @Column(length = 2000)
    private String accessToken;

    @Column(length = 2000)
    private String refreshToken;

    private LocalDateTime connectedAt;

    private LocalDateTime lastSyncedAt;

    // true once Google refuses to refresh this inbox's access (expired or revoked): the user must reconnect.
    // A Boolean (not boolean) so rows saved before this column existed (null) still load; null counts as false.
    private Boolean needsReconnect;

    public EmailConnection() {
    }

    public EmailConnection(User user, String provider, String googleEmail, String accessToken, String refreshToken) {
        this.user = user;
        this.provider = provider;
        this.googleEmail = googleEmail;
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
        this.connectedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public String getProvider() { return provider; }
    public String getGoogleEmail() { return googleEmail; }
    public String getAccessToken() { return accessToken; }
    public String getRefreshToken() { return refreshToken; }
    public LocalDateTime getConnectedAt() { return connectedAt; }
    public LocalDateTime getLastSyncedAt() { return lastSyncedAt; }
    public boolean isNeedsReconnect() { return Boolean.TRUE.equals(needsReconnect); }

    public void setGoogleEmail(String googleEmail) { this.googleEmail = googleEmail; }
    public void setAccessToken(String accessToken) { this.accessToken = accessToken; }
    public void setLastSyncedAt(LocalDateTime lastSyncedAt) { this.lastSyncedAt = lastSyncedAt; }
    public void setRefreshToken(String refreshToken) { this.refreshToken = refreshToken; }
    public void setNeedsReconnect(boolean needsReconnect) { this.needsReconnect = needsReconnect; }
}