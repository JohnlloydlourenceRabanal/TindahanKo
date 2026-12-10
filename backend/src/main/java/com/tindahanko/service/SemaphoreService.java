package com.tindahanko.service;

import com.tindahanko.config.HttpClientConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

@Service
public class SemaphoreService {

    private static final Logger logger = LoggerFactory.getLogger(SemaphoreService.class);
    private static final String SEMAPHORE_API_URL = "https://api.semaphore.co/api/v4/messages";

    @Value("${semaphore.api.key:${SEMAPHORE_API_KEY:}}")
    private String apiKey;

    @Value("${semaphore.sender.name:${SEMAPHORE_SENDER_NAME:}}")
    private String senderName;

    private RestTemplate restTemplate;

    public SemaphoreService() {
        this.restTemplate = HttpClientConfig.buildTimeoutBoundedRestTemplate(5000, 5000);
    }

    @Autowired
    public SemaphoreService(RestTemplate externalApiRestTemplate) {
        this.restTemplate = externalApiRestTemplate;
    }

    public void setRestTemplate(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    /**
     * Checks if a live Semaphore API key is configured.
     */
    public boolean isLiveConfigured() {
        return apiKey != null
                && !apiKey.trim().isEmpty()
                && !apiKey.trim().equalsIgnoreCase("your_semaphore_api_key_here")
                && !apiKey.trim().equalsIgnoreCase("your_semaphore_api_key");
    }

    /**
     * Result of an SMS dispatch attempt via Semaphore API or resilient fallback.
     */
    public record SmsDispatchResult(String status, String providerResponse) {}

    /**
     * Generic SMS dispatch used by Feature 5 (Utang Alert, Due Reminder, Low Stock Alert, Payment Receipt).
     * Enforces connect/read timeouts via externalApiRestTemplate, logs external errors, and degrades gracefully
     * without crashing store operations if Semaphore is slow or unreachable.
     */
    public SmsDispatchResult dispatchSms(String mobileNumber, String messageText) {
        String cleanNumber = mobileNumber.trim().replaceAll("[\\s\\-\\(\\)]", "");
        if (cleanNumber.startsWith("+63")) {
            cleanNumber = "0" + cleanNumber.substring(3);
        }

        if (isLiveConfigured()) {
            try {
                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

                MultiValueMap<String, String> formData = new LinkedMultiValueMap<>();
                formData.add("apikey", apiKey.trim());
                formData.add("number", cleanNumber);
                formData.add("message", messageText);
                if (senderName != null && !senderName.trim().isEmpty() && !senderName.trim().equalsIgnoreCase("SEMAPHORE")) {
                    formData.add("sendername", senderName.trim());
                }

                HttpEntity<MultiValueMap<String, String>> requestEntity = new HttpEntity<>(formData, headers);
                ResponseEntity<String> response = restTemplate.postForEntity(SEMAPHORE_API_URL, requestEntity, String.class);

                String body = response.getBody() != null ? response.getBody() : "HTTP " + response.getStatusCode();
                if (body.length() > 480) {
                    body = body.substring(0, 480);
                }
                logger.info("[SEMAPHORE API] SMS dispatched to {}: {}", cleanNumber, response.getStatusCode());
                return new SmsDispatchResult("SENT", body);
            } catch (Exception e) {
                String err = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                if (err.length() > 420) {
                    err = err.substring(0, 420);
                }
                logger.error("[EXTERNAL API ERROR - SEMAPHORE SMS] Outbound SMS to {} failed ({}): {}",
                        cleanNumber, e.getClass().getSimpleName(), err);
                return new SmsDispatchResult(
                        "FAILED",
                        "SMS gateway temporarily unavailable (" + err + "); notification logged for fallback."
                );
            }
        } else {
            logger.info("[TindahanKo SMS SIMULATED -> {}]: {}", cleanNumber, messageText);
            return new SmsDispatchResult("SIMULATED", "Logged to server console (SEMAPHORE_API_KEY not configured)");
        }
    }

    /**
     * Sends password reset verification code via Semaphore SMS API with graceful fallback on timeout or error.
     */
    public boolean sendVerificationSms(String mobileNumber, String recipientName, String verificationCode, int expiryMinutes) {
        String cleanNumber = mobileNumber.trim().replaceAll("[\\s\\-\\(\\)]", "");
        if (cleanNumber.startsWith("+63")) {
            cleanNumber = "0" + cleanNumber.substring(3);
        }

        String smsText = String.format(
                "TindahanKo Security: Hello %s, your password reset verification code is: %s. Valid for %d minutes. Never share this code.",
                recipientName,
                verificationCode,
                expiryMinutes
        );

        if (isLiveConfigured()) {
            try {
                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

                MultiValueMap<String, String> formData = new LinkedMultiValueMap<>();
                formData.add("apikey", apiKey.trim());
                formData.add("number", cleanNumber);
                formData.add("message", smsText);
                if (senderName != null && !senderName.trim().isEmpty() && !senderName.trim().equalsIgnoreCase("SEMAPHORE")) {
                    formData.add("sendername", senderName.trim());
                }

                HttpEntity<MultiValueMap<String, String>> requestEntity = new HttpEntity<>(formData, headers);
                ResponseEntity<String> response = restTemplate.postForEntity(SEMAPHORE_API_URL, requestEntity, String.class);

                logger.info("[SEMAPHORE API] Verification SMS dispatched to {}! Status: {}", cleanNumber, response.getStatusCode());
                return true;
            } catch (Exception e) {
                logger.error("[EXTERNAL API ERROR - SEMAPHORE SMS] Verification SMS to {} failed ({}): {}",
                        cleanNumber, e.getClass().getSimpleName(), e.getMessage());
                logSimulatedSms(cleanNumber, recipientName, verificationCode, expiryMinutes,
                        "SEMAPHORE API CALL FAILED (" + e.getMessage() + ")");
                return false;
            }
        } else {
            logSimulatedSms(cleanNumber, recipientName, verificationCode, expiryMinutes, "SEMAPHORE_API_KEY not configured in .env");
            return false;
        }
    }

    private void logSimulatedSms(String number, String name, String code, int expiryMinutes, String reason) {
        logger.info("[TINDANDANKO SMS FALLBACK] Phone: {}, Recipient: {}, Validity: {}m, Mode: {}",
                number, name, expiryMinutes, reason);
        System.out.println("\n================================================================================");
        System.out.println("[TINDANDANKO SMS DISPATCH - SEMAPHORE GATEWAY FALLBACK]");
        System.out.println("  Recipient Phone  : " + number);
        System.out.println("  Recipient Name   : " + name);
        System.out.println("  Verification Code: " + code);
        System.out.println("  Validity Period  : " + expiryMinutes + " minutes (Single-use)");
        System.out.println("  Dispatch Mode    : Local Server Fallback (" + reason + ")");
        System.out.println("================================================================================\n");
    }
}
