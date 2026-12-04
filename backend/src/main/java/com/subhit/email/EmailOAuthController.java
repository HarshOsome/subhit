package com.subhit.email;

import com.fasterxml.jackson.databind.JsonNode;
import com.subhit.config.JwtUtil;
import com.subhit.parsing.AiExtractionService;
import com.subhit.parsing.ParsedSubscription;
import com.subhit.subscription.DetectedSubscription;
import com.subhit.subscription.SubscriptionStorageService;
import com.subhit.user.User;
import com.subhit.user.UserRepository;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

@RestController
@RequestMapping("/api/email")
public class EmailOAuthController {

	private final GoogleOAuthService googleOAuthService;
	private final EmailConnectionRepository emailConnectionRepository;
	private final ProcessedEmailRepository processedEmailRepository;
	private final UserRepository userRepository;
	private final JwtUtil jwtUtil;
	private final GmailFetchService gmailFetchService;
	private final SubscriptionStorageService subscriptionStorageService;
	private final AiExtractionService aiExtractionService;

	public EmailOAuthController(GoogleOAuthService googleOAuthService,
			EmailConnectionRepository emailConnectionRepository, ProcessedEmailRepository processedEmailRepository,
			UserRepository userRepository, JwtUtil jwtUtil, GmailFetchService gmailFetchService,
			SubscriptionStorageService subscriptionStorageService, AiExtractionService aiExtractionService) {
		this.googleOAuthService = googleOAuthService;
		this.emailConnectionRepository = emailConnectionRepository;
		this.processedEmailRepository = processedEmailRepository;
		this.userRepository = userRepository;
		this.jwtUtil = jwtUtil;
		this.gmailFetchService = gmailFetchService;
		this.subscriptionStorageService = subscriptionStorageService;
		this.aiExtractionService = aiExtractionService;
	}

	// ?hint=name@gmail.com pre-selects that account on Google's screen (used by "Reconnect")
	@GetMapping("/connect")
	public String connect(@RequestHeader("Authorization") String authHeader,
			@RequestParam(required = false) String hint) {
		String token = authHeader.substring(7); // strip "Bearer "
		return googleOAuthService.buildAuthUrl(token, hint);
	}

	@Value("${app.frontend-url}")
	private String frontendUrl;

	@GetMapping("/callback")
	public ResponseEntity<Void> callback(@RequestParam(required = false) String code,
			@RequestParam(required = false) String state) {
		String result = "connected";
		try {
			if (code == null || state == null) {
				throw new IllegalArgumentException("Consent was not granted");
			}
			String userEmail = jwtUtil.extractEmail(state);
			User user = userRepository.findByEmail(userEmail)
					.orElseThrow(() -> new IllegalArgumentException("User not found"));

			JsonNode tokens = googleOAuthService.exchangeCodeForTokens(code);
			String accessToken = tokens.get("access_token").asText();
			String refreshToken = tokens.has("refresh_token") ? tokens.get("refresh_token").asText() : null;

			String googleEmail = gmailFetchService.fetchProfileEmail(accessToken);

			List<EmailConnection> mine = emailConnectionRepository.findByUser(user);

			EmailConnection connection = mine.stream()
					.filter(c -> googleEmail.equalsIgnoreCase(c.getGoogleEmail()))
					.findFirst()
					.orElseGet(() -> mine.stream()
							.filter(c -> c.getGoogleEmail() == null)
							.findFirst()
							.orElse(null));

			if (connection != null) {
				connection.setGoogleEmail(googleEmail);
				connection.setAccessToken(accessToken);
				if (refreshToken != null) {
					connection.setRefreshToken(refreshToken);
				}
			} else {
				connection = new EmailConnection(user, "google", googleEmail, accessToken, refreshToken);
			}
			connection.setNeedsReconnect(false); // fresh consent, so any "needs reconnect" flag is cleared
			emailConnectionRepository.save(connection);
		} catch (Exception e) {
			System.out.println("Gmail callback failed: " + e.getMessage());
			result = "error";
		}

		return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(frontendUrl + "/dashboard?gmail=" + result))
				.build();
	}

	private static final String BILLING_QUERY =
			"newer_than:1y (subject:(receipt OR invoice OR subscription OR renewal OR renewed OR billing OR payment "
			+ "OR membership OR welcome OR joining OR \"thanks for\" OR trial OR plan OR autopay OR mandate "
			+ "OR cancel OR cancelled OR canceled OR cancellation) "
			+ "OR \"UPI AutoPay\" OR \"auto-renew\" OR \"next billing\" OR category:purchases)";
	private static final int MAX_NEW_PER_SCAN = 25;

	// scan one connection (?connectionId=5) or all of them (no param)
	@GetMapping("/scan")
	public ScanResult scan(Authentication authentication,
			@RequestParam(required = false) Long connectionId) throws Exception {
		User user = userRepository.findByEmail(authentication.getName())
				.orElseThrow(() -> new IllegalArgumentException("User not found"));

		List<EmailConnection> connections = emailConnectionRepository.findByUser(user);
		if (connectionId != null) {
			connections = connections.stream().filter(c -> c.getId().equals(connectionId)).toList();
		}
		if (connections.isEmpty()) {
			throw new IllegalArgumentException("No Gmail connection found");
		}

		int scanned = 0, changed = 0, failed = 0, alreadyRead = 0;
		List<String> reconnect = new ArrayList<>(); // inboxes Google no longer lets us read
		for (EmailConnection connection : connections) {
			try {
				ScanResult r = scanConnection(connection, user);
				scanned += r.scanned();
				changed += r.changed();
				failed += r.failed();
				alreadyRead += r.alreadyRead();
			} catch (GoogleOAuthService.GrantExpiredException e) {
				connection.setNeedsReconnect(true);
				emailConnectionRepository.save(connection);
				reconnect.add(connection.getGoogleEmail() != null ? connection.getGoogleEmail() : "A Gmail account");
				System.out.println("Needs reconnect: " + connection.getGoogleEmail() + " (" + e.getMessage() + ")");
			} catch (Exception e) {
				failed++;
				System.out.println("Scan failed for " + connection.getGoogleEmail() + ": " + e.getMessage());
			}
		}
		return new ScanResult(scanned, changed, failed, reconnect, alreadyRead);
	}

	// "scanned" = NEW emails read this time (already-processed ones are skipped)
	private ScanResult scanConnection(EmailConnection connection, User user) throws Exception {
		Set<String> done = new HashSet<>(processedEmailRepository.findMessageIdsByConnection(connection));

		List<EmailContent> emails;
		try {
			emails = gmailFetchService.fetchNewEmails(connection.getAccessToken(), BILLING_QUERY, MAX_NEW_PER_SCAN, done);
		} catch (GmailAuthException e) {
			if (connection.getRefreshToken() == null) {
				throw new GoogleOAuthService.GrantExpiredException("No refresh token saved - reconnect this Gmail");
			}
			String newToken = googleOAuthService.refreshAccessToken(connection.getRefreshToken());
			connection.setAccessToken(newToken);
			emailConnectionRepository.save(connection);
			emails = gmailFetchService.fetchNewEmails(newToken, BILLING_QUERY, MAX_NEW_PER_SCAN, done);
		}

		emails.sort(Comparator.comparing(EmailContent::receivedAt)); // oldest first

		Set<Long> touched = new HashSet<>();
		int failed = 0;
		for (EmailContent email : emails) {
			try {
				boolean markDone = true;

				if (!email.body().isBlank()) {
					ParsedSubscription parsed = aiExtractionService.extract(email.body());
					System.out.println("SCAN [" + connection.getGoogleEmail() + "]: " + parsed + " type="
							+ parsed.getEmailType() + " worth saving: " + worthSaving(parsed));
					if (worthSaving(parsed)) {
						DetectedSubscription saved = subscriptionStorageService.save(parsed, user, connection,
								email.receivedAt());
						if (saved != null) touched.add(saved.getId());
						// a cancellation with no matching subscription yet may belong to a charge in an
						// older batch we haven't read - leave it unmarked so a later scan retries it
						if ("CANCELLATION".equals(parsed.getEmailType()) && saved == null) markDone = false;
					}
				}

				if (markDone) {
					processedEmailRepository.save(new ProcessedEmail(connection, email.messageId()));
				}
				Thread.sleep(500);
			} catch (Exception e) {
				// not marked as processed, so the next scan retries it
				failed++;
				System.out.println("Could not process one email: " + e.getMessage());
			}
		}
		connection.setNeedsReconnect(false); // we just read this inbox, so access is fine
		connection.setLastSyncedAt(LocalDateTime.now());
		emailConnectionRepository.save(connection);
		return new ScanResult(emails.size(), touched.size(), failed, List.of(), done.size());
	}

	public record GmailStatus(boolean connected, LocalDateTime lastSyncedAt) {
	}

	@GetMapping("/status")
	public GmailStatus status(Authentication authentication) {
		User user = userRepository.findByEmail(authentication.getName())
				.orElseThrow(() -> new IllegalArgumentException("User not found"));
		List<EmailConnection> connections = emailConnectionRepository.findByUser(user);
		LocalDateTime latest = connections.stream()
				.map(EmailConnection::getLastSyncedAt)
				.filter(t -> t != null)
				.max(Comparator.naturalOrder())
				.orElse(null);
		return new GmailStatus(!connections.isEmpty(), latest);
	}

	public record ConnectionInfo(Long id, String googleEmail, LocalDateTime connectedAt, LocalDateTime lastSyncedAt,
			boolean needsReconnect) {
	}

	@GetMapping("/connections")
	public List<ConnectionInfo> connections(Authentication authentication) {
		User user = userRepository.findByEmail(authentication.getName())
				.orElseThrow(() -> new IllegalArgumentException("User not found"));
		return emailConnectionRepository.findByUser(user).stream()
				.map(c -> new ConnectionInfo(c.getId(), c.getGoogleEmail(), c.getConnectedAt(), c.getLastSyncedAt(),
						c.isNeedsReconnect()))
				.toList();
	}

	// reconnect = inboxes that Google no longer lets us read (their access expired or was revoked)
	// alreadyRead = billing emails read in earlier scans, so "0 new" can be told apart from "none found"
	public record ScanResult(int scanned, int changed, int failed, List<String> reconnect, int alreadyRead) {
	}

	private boolean worthSaving(ParsedSubscription p) {
		String merchant = p.getMerchantName();
		if (merchant == null || merchant.isBlank() || merchant.equals("Unknown Merchant"))
			return false;
		if (p.getEmailType().equals("CANCELLATION"))
			return true;
		boolean chargeLike = p.getEmailType().equals("RECEIPT") || p.getEmailType().equals("SUBSCRIPTION_START");
		return chargeLike && p.getAmount().compareTo(java.math.BigDecimal.ZERO) > 0
				&& !p.getBillingCycle().equals("UNKNOWN");
	}

}