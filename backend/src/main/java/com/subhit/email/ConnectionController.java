package com.subhit.email;

import com.subhit.user.User;
import com.subhit.user.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/email")
public class ConnectionController {

    private final ConnectionService connectionService;
    private final UserRepository userRepository;

    public ConnectionController(ConnectionService connectionService, UserRepository userRepository) {
        this.connectionService = connectionService;
        this.userRepository = userRepository;
    }

    @DeleteMapping("/connections/{id}")
    public ResponseEntity<Void> disconnect(Authentication authentication, @PathVariable Long id) {
        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        connectionService.disconnect(user, id);
        return ResponseEntity.noContent().build();
    }
}