package com.subhit.email;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Set;

@Service
public class GmailFetchService {

    private static final int PAGE_SIZE = 100;
    private static final int MAX_PAGES = 5; // look through at most ~500 matching ids per scan

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public String fetchProfileEmail(String accessToken) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://gmail.googleapis.com/gmail/v1/users/me/profile"))
                .header("Authorization", "Bearer " + accessToken)
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IllegalStateException("Gmail profile failed: " + response.statusCode() + " " + response.body());
        }
        JsonNode root = objectMapper.readTree(response.body());
        return root.get("emailAddress").asText().toLowerCase();
    }

    // old behaviour (newest N, nothing skipped, blank bodies dropped) - kept so other callers still work
    public List<EmailContent> fetchEmails(String accessToken, String query, int maxResults) throws Exception {
        List<EmailContent> all = fetchNewEmails(accessToken, query, maxResults, Set.of());
        return all.stream().filter(e -> !e.body().isBlank()).toList();
    }

    // up to maxNew emails whose Gmail id is NOT in alreadyProcessed. Blank-body emails are still returned
    // (so the caller can mark them processed and never see them again).
    public List<EmailContent> fetchNewEmails(String accessToken, String query, int maxNew,
            Set<String> alreadyProcessed) throws Exception {
        List<String> ids = listNewMessageIds(accessToken, query, maxNew, alreadyProcessed);
        List<EmailContent> emails = new ArrayList<>();
        for (String id : ids) {
            EmailContent email = fetchEmail(accessToken, id);
            if (email != null) {
                emails.add(email);
            }
        }
        return emails;
    }

    private List<String> listNewMessageIds(String accessToken, String query, int maxNew,
            Set<String> alreadyProcessed) throws Exception {
        List<String> fresh = new ArrayList<>();
        String pageToken = null;

        for (int page = 0; page < MAX_PAGES && fresh.size() < maxNew; page++) {
            String url = "https://gmail.googleapis.com/gmail/v1/users/me/messages"
                    + "?maxResults=" + PAGE_SIZE
                    + "&q=" + URLEncoder.encode(query, StandardCharsets.UTF_8)
                    + (pageToken != null ? "&pageToken=" + URLEncoder.encode(pageToken, StandardCharsets.UTF_8) : "");

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Authorization", "Bearer " + accessToken)
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 401) {
                throw new GmailAuthException("Gmail access token expired or invalid");
            }
            if (response.statusCode() != 200) {
                throw new IllegalStateException("Gmail list failed: " + response.statusCode() + " " + response.body());
            }

            JsonNode root = objectMapper.readTree(response.body());
            if (root.has("messages")) {
                for (JsonNode msg : root.get("messages")) {
                    String id = msg.get("id").asText();
                    if (!alreadyProcessed.contains(id) && fresh.size() < maxNew) {
                        fresh.add(id);
                    }
                }
            }

            pageToken = root.has("nextPageToken") ? root.get("nextPageToken").asText() : null;
            if (pageToken == null) break; // no more pages
        }
        return fresh;
    }

    private EmailContent fetchEmail(String accessToken, String messageId) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://gmail.googleapis.com/gmail/v1/users/me/messages/" + messageId + "?format=full"))
                .header("Authorization", "Bearer " + accessToken)
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        JsonNode root = objectMapper.readTree(response.body());

        if (!root.has("internalDate")) return null; // error response: skip now, retry on a later scan

        String snippet = root.has("snippet") ? root.get("snippet").asText() : "";
        String fullBody = extractPlainTextBody(root.get("payload"));
        String body = fullBody != null && !fullBody.isBlank() ? fullBody : snippet;

        long millis = Long.parseLong(root.get("internalDate").asText());
        LocalDateTime receivedAt = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault());

        return new EmailContent(body, receivedAt, messageId);
    }

    private String extractPlainTextBody(JsonNode payload) {
        if (payload == null) return null;

        String mimeType = payload.has("mimeType") ? payload.get("mimeType").asText() : "";

        if (mimeType.equals("text/plain") && payload.has("body") && payload.get("body").has("data")) {
            return decodeBase64Url(payload.get("body").get("data").asText());
        }

        if (payload.has("parts")) {
            for (JsonNode part : payload.get("parts")) {
                String result = extractPlainTextBody(part);
                if (result != null) return result;
            }
        }

        return null;
    }

    private String decodeBase64Url(String data) {
        byte[] decoded = Base64.getUrlDecoder().decode(data);
        return new String(decoded, StandardCharsets.UTF_8);
    }
}