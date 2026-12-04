    package com.subhit.parsing;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

@Service
public class AiExtractionService {

	@Value("${groq.api.key}")
	private String apiKey;

	private final HttpClient httpClient = HttpClient.newHttpClient();
	private final ObjectMapper objectMapper = new ObjectMapper();

	public ParsedSubscription extract(String emailBody) {
	    String prompt = buildPrompt(truncate(emailBody));
	    String requestBody = buildRequestJson(prompt);

	    HttpRequest request = HttpRequest.newBuilder()
	            .uri(URI.create("https://api.groq.com/openai/v1/chat/completions"))
	            .header("Authorization", "Bearer " + apiKey)
	            .header("Content-Type", "application/json")
	            .POST(HttpRequest.BodyPublishers.ofString(requestBody))
	            .build();

	    for (int attempt = 1; attempt <= 3; attempt++) {
	        try {
	            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

	            if (response.statusCode() == 429) {
	                double waitSeconds = response.headers().firstValue("retry-after")
	                        .map(Double::parseDouble).orElse(5.0);
	                System.out.println("Groq rate limit hit, waiting " + waitSeconds + "s (attempt " + attempt + " of 3)");
	                Thread.sleep((long) (Math.min(waitSeconds, 30) * 1000));
	                continue;
	            }
	            if (response.statusCode() != 200) {
	                throw new IllegalStateException("Groq returned " + response.statusCode() + ": " + response.body());
	            }
	            return parseGroqResponse(response.body());
	        } catch (IllegalStateException e) {
	            throw e;
	        } catch (Exception e) {
	            throw new IllegalStateException("AI extraction failed: " + e.getMessage(), e);
	        }
	    }
	    throw new IllegalStateException("Groq kept rate-limiting this request");
	}

	private String truncate(String text) {
	    return text.length() > 3000 ? text.substring(0, 3000) : text; // the amount is almost always near the top
	}
	private String buildPrompt(String emailBody) {
	    return "Extract subscription details from this email. " +
	           "Detect the actual currency used in the email (₹ = INR, $ = USD, € = EUR, £ = GBP) — do not default to USD. " +
	           "Respond with ONLY a JSON object, no other text, in this exact format: " +
	           "{\"merchantName\": \"...\", \"amount\": 0.00, \"currency\": \"...\", \"billingCycle\": \"MONTHLY\", \"emailType\": \"RECEIPT\"}. " +
	           "emailType must be one of: RECEIPT (the email confirms a payment was actually charged), " +
	           "SUBSCRIPTION_START (a welcome or confirmation email for a new subscription or plan that states the plan price and billing period, even if no charge is shown yet), " +
	           "CANCELLATION (the email confirms a subscription was cancelled or ended), " +
	           "OTHER (anything else, including promotions and notifications). " +
	           "For SUBSCRIPTION_START, amount is the plan price per billing period (for example 199 for a plan listed as 199/month). " +
	           "If it's a free signup/newsletter with no charge, set amount to 0 and currency to \"NONE\". " +
	           "billingCycle must be one of: MONTHLY, YEARLY, WEEKLY, QUARTERLY, UNKNOWN. " +
	           "Email content: " + emailBody;
	}

	private String buildRequestJson(String prompt) {
	    String escapedPrompt = prompt
	        .replace("\\", "\\\\")
	        .replace("\"", "\\\"")
	        .replace("\n", "\\n")
	        .replace("\r", "\\r")
	        .replace("\t", "\\t");

	    return "{"
	        + "\"model\": \"openai/gpt-oss-20b\","
	        + "\"max_tokens\": 600,"
	        + "\"reasoning_effort\": \"low\","
	        + "\"messages\": [{\"role\": \"user\", \"content\": \"" + escapedPrompt + "\"}]"
	        + "}";
	}

	private ParsedSubscription parseGroqResponse(String responseBody) throws Exception {
		JsonNode root = objectMapper.readTree(responseBody);
		String aiText = root.get("choices").get(0).get("message").get("content").asText();
		if (aiText.isBlank()) throw new IllegalStateException("AI returned an empty answer");
		JsonNode extracted = objectMapper.readTree(aiText);

		String merchant = extracted.get("merchantName").asText();
		BigDecimal amount = new BigDecimal(extracted.get("amount").asText());
		String currency = extracted.get("currency").asText();
		String cycle = extracted.get("billingCycle").asText();
		String emailType = extracted.has("emailType") ? extracted.get("emailType").asText().toUpperCase() : "OTHER";
		return new ParsedSubscription(merchant, amount, currency, cycle, emailType);	
		}
}