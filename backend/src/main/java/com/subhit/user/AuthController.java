package com.subhit.user;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final AuthService authService;

	public AuthController(AuthService authService) {
		this.authService = authService;
	}

	@PostMapping("/signup")
	public ResponseEntity<?> signup(@RequestBody SignupRequest request) {
		try {
			User user = authService.signup(request.getEmail(), request.getPassword());
			return ResponseEntity.ok("User created with id: " + user.getId());
		} catch (IllegalArgumentException e) {
			return ResponseEntity.badRequest().body(e.getMessage());
		}
	}

	@PostMapping("/login")
	public ResponseEntity<?> login(@RequestBody SignupRequest request) {
		try {
			String token = authService.login(request.getEmail(), request.getPassword());
			return ResponseEntity.ok(java.util.Map.of("token", token));
		} catch (IllegalArgumentException e) {
			return ResponseEntity.status(401).body(e.getMessage());
		}
	}

}