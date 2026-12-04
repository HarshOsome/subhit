package com.subhit.user;

import jakarta.persistence.*;

// the name a user wants SubHit to call them (asked once, right after the first login)
@Entity
@Table(name = "user_profiles")
public class UserProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne
    @JoinColumn(name = "user_id", unique = true)
    private User user;

    private String displayName;

    public UserProfile() {
    }

    public UserProfile(User user, String displayName) {
        this.user = user;
        this.displayName = displayName;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public String getDisplayName() { return displayName; }

    public void setDisplayName(String displayName) { this.displayName = displayName; }
}