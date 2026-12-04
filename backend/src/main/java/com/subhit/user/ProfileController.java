package com.subhit.user;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    private static final int MAX_NAME = 40;

    // displayName is null until the user has picked one
    public record ProfileResponse(String email, String displayName) {
    }

    public record ProfileRequest(String displayName) {
    }

    private final UserRepository userRepository;
    private final UserProfileRepository profileRepository;

    public ProfileController(UserRepository userRepository, UserProfileRepository profileRepository) {
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
    }

    @GetMapping
    public ProfileResponse get(Authentication authentication) {
        User user = findUser(authentication);
        String name = profileRepository.findByUser(user).map(UserProfile::getDisplayName).orElse(null);
        return new ProfileResponse(authentication.getName(), name);
    }

    // POST (not PUT) so it works with the CORS setup that already allows POST
    @PostMapping
    public ResponseEntity<?> save(Authentication authentication, @RequestBody ProfileRequest request) {
        String name = request.displayName() == null ? "" : request.displayName().trim().replaceAll("\\s+", " ");
        if (name.isEmpty() || name.length() > MAX_NAME) {
            return ResponseEntity.badRequest().body("Enter a name between 1 and " + MAX_NAME + " characters.");
        }

        User user = findUser(authentication);
        UserProfile profile = profileRepository.findByUser(user).orElseGet(() -> new UserProfile(user, name));
        profile.setDisplayName(name);
        profileRepository.save(profile);
        return ResponseEntity.ok(new ProfileResponse(authentication.getName(), name));
    }

    private User findUser(Authentication authentication) {
        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
    }
}