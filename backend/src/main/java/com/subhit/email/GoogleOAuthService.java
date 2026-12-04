package com.subhit.email;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Service
public class GoogleOAuthService {

    // Google says this inbox's refresh token is expired or revoked ("invalid_grant"): only a reconnect fixes it
    public static class GrantExpiredException extends IllegalStateException {
        public GrantExpiredException(String message) {
            super(message);
        }
    }

    @Value("${spring.security.oauth2.client.registration.google.client-id}")
    private String clientId;

    @Value("${spring.security.oauth2.client.registration.google.client-secret}")
    private String clientSecret;

    private final String redirectUri = "http://localhost:8080/api/email/callback";

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public String buildAuthUrl(String state) {
        return buildAuthUrl(state, null);
    }

    // loginHint (optional) pre-selects that Google account, used when reconnecting an inbox
    public String buildAuthUrl(String state, String loginHint) {
        String scope = URLEncoder.encode("https://www.googleapis.com/auth/gmail.readonly", StandardCharsets.UTF_8);
        String encodedRedirect = URLEncoder.encode(redirectUri, StandardCharsets.UTF_8);

        String url = "https://accounts.google.com/o/oauth2/v2/auth"
                + "?client_id=" + clientId
                + "&redirect_uri=" + encodedRedirect
                + "&response_type=code"
                + "&scope=" + scope
                + "&access_type=offline"
                + "&prompt=select_account%20consent"
                + "&state=" + state;

        if (loginHint != null && !loginHint.isBlank()) {
            url += "&login_hint=" + URLEncoder.encode(loginHint, StandardCharsets.UTF_8);
        }
        return url;
    }

    // best-effort: tells Google this app's access to that account is revoked
    public void revokeToken(String token) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://oauth2.googleapis.com/revoke"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("token=" + URLEncoder.encode(token, StandardCharsets.UTF_8)))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            System.out.println("Google revoke returned " + response.statusCode() + ": " + response.body());
        }
    }

    public JsonNode exchangeCodeForTokens(String code) throws Exception {
        String form = "code=" + URLEncoder.encode(code, StandardCharsets.UTF_8)
                + "&client_id=" + clientId
                + "&client_secret=" + clientSecret
                + "&redirect_uri=" + URLEncoder.encode(redirectUri, StandardCharsets.UTF_8)
                + "&grant_type=authorization_code";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://oauth2.googleapis.com/token"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        return objectMapper.readTree(response.body());
    }

    public String refreshAccessToken(String refreshToken) throws Exception {
        String form = "refresh_token=" + URLEncoder.encode(refreshToken, StandardCharsets.UTF_8)
                + "&client_id=" + clientId
                + "&client_secret=" + clientSecret
                + "&grant_type=refresh_token";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://oauth2.googleapis.com/token"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        JsonNode json = objectMapper.readTree(response.body());

        if (!json.has("access_token")) {
            if ("invalid_grant".equals(json.path("error").asText())) {
                throw new GrantExpiredException("Google no longer accepts this inbox's access (expired or revoked)");
            }
            throw new IllegalStateException("Token refresh failed: " + response.body());
        }
        return json.get("access_token").asText();
    }
}