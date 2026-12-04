package com.subhit.user;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.subhit.config.JwtUtil;

@Service
public class AuthService {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;

	private final JwtUtil jwtUtil;

	public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtUtil jwtUtil) {
	    this.userRepository = userRepository;
	    this.passwordEncoder = passwordEncoder;
	    this.jwtUtil = jwtUtil;
	}

	public User signup(String email, String rawPassword) {
		if (userRepository.existsByEmail(email)) {
			throw new IllegalArgumentException("Email already registered");
		}

		String hashedPassword = passwordEncoder.encode(rawPassword);
		User newUser = new User(email, hashedPassword);

		return userRepository.save(newUser);
	}

	public String login(String email, String rawPassword) {
		User user = userRepository.findByEmail(email)
				.orElseThrow(() -> new IllegalArgumentException("Invalid email or password"));

		if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
			throw new IllegalArgumentException("Invalid email or password");
		}

		return jwtUtil.generateToken(user.getEmail());
	}
}