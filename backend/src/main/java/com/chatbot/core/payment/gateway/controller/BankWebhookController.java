package com.chatbot.core.payment.gateway.controller;

import com.chatbot.core.payment.gateway.config.PaymentBankApiConfig;
import com.chatbot.core.payment.gateway.port.BankPaymentPort;
import com.chatbot.shared.dto.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.util.Base64;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RestController
@RequestMapping({"/api/webhooks/simple-payment/bank", "/api/public/simple-payment/webhook"})
@RequiredArgsConstructor
@Slf4j
public class BankWebhookController {
    private final BankPaymentPort bankPaymentPort;
    private final PaymentBankApiConfig bankApiConfig;
    private final ObjectMapper objectMapper;

    @PostMapping
    public ResponseEntity<ApiResponse<Map<String, Object>>> receive(
            @RequestBody String rawBody,
            @RequestHeader(value = "X-Signature", required = false) String signature,
            @RequestHeader(value = "X-Sepay-Signature", required = false) String sepaySignature,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Api-Key", required = false) String apiKey,
            @RequestHeader(value = "Apikey", required = false) String apikey) {
        if (!verifyRequest(rawBody, signature, sepaySignature, authorization, apiKey, apikey)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error("Invalid webhook signature"));
        }
        try {
            Map<String, Object> payload = objectMapper.readValue(
                rawBody, new TypeReference<Map<String, Object>>() {});
            Object data = payload.get("data");
            if (data instanceof Map<?, ?> nested) {
                payload = objectMapper.convertValue(nested, new TypeReference<Map<String, Object>>() {});
            } else if (payload.get("records") instanceof java.util.List<?> records) {
                if (records.size() != 1 || !(records.get(0) instanceof Map<?, ?>)) {
                    return ResponseEntity.badRequest()
                        .body(ApiResponse.error("Exactly one bank transaction is required per webhook request"));
                }
                payload = objectMapper.convertValue(records.get(0), new TypeReference<Map<String, Object>>() {});
            }

            String referenceCode = extractString(payload,
                "referenceCode", "reference_code", "code", "description", "content", "memo");
            String bankTransactionId = extractString(payload,
                "transactionId", "transaction_id", "id", "tid");
            BigDecimal amount = extractAmount(payload);
            if (amount == null || amount.signum() <= 0) {
                return ResponseEntity.badRequest().body(ApiResponse.error("Positive transaction amount is required"));
            }
            if (bankTransactionId == null || bankTransactionId.isBlank()) {
                return ResponseEntity.badRequest().body(ApiResponse.error("Bank transaction ID is required"));
            }
            bankTransactionId = bankTransactionId.trim();

            Matcher matcher = Pattern.compile("PAY[A-Z0-9]{12}")
                .matcher(referenceCode == null ? "" : referenceCode);
            if (!matcher.find()) {
                return ResponseEntity.badRequest().body(ApiResponse.error("Payment reference not found"));
            }
            String ref = matcher.group();
            var payment = bankPaymentPort.findByReference(ref)
                    .orElse(null);
            if (payment == null) {
                return ResponseEntity.badRequest().body(ApiResponse.error("Payment not found"));
            }
            if (payment.amount().compareTo(amount) != 0) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error("Payment amount mismatch"));
            }
            if (payment.completed()
                    && bankTransactionId.equals(payment.bankTransactionId())) {
                return ResponseEntity.ok(ApiResponse.success(Map.of(
                    "referenceCode", ref,
                    "status", "COMPLETED"
                )));
            }
            if (!bankPaymentPort.completePayment(ref, bankTransactionId)) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error("Payment is no longer pending"));
            }
            return ResponseEntity.ok(ApiResponse.success(Map.of(
                "referenceCode", ref,
                "status", "COMPLETED"
            )));
        } catch (Exception e) {
            log.warn("Rejected bank webhook: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error("Invalid bank webhook"));
        }
    }

    private boolean verifyRequest(String rawBody, String signature, String sepaySignature,
                                  String authorization, String apiKey, String apikey) {
        String secret = bankApiConfig.getWebhookSecret();
        String configuredApiKey = bankApiConfig.getApiKey();

        if (apiKey != null
                && (constantTimeEquals(apiKey, configuredApiKey)
                    || constantTimeEquals(apiKey, secret))) {
            return true;
        }
        if (apikey != null
                && (constantTimeEquals(apikey, configuredApiKey)
                    || constantTimeEquals(apikey, secret))) {
            return true;
        }
        if (authorization != null && authorization.regionMatches(true, 0, "Apikey ", 0, 7)) {
            String suppliedKey = authorization.substring(7).trim();
            if (constantTimeEquals(suppliedKey, configuredApiKey)
                    || constantTimeEquals(suppliedKey, secret)) {
                return true;
            }
        }

        if (secret == null || secret.isBlank()) {
            return false;
        }
        String candidate = signature != null ? signature :
            sepaySignature != null ? sepaySignature :
            apiKey != null ? apiKey :
            apikey != null ? apikey :
            authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7)
                ? authorization.substring(7).trim()
                : authorization != null && authorization.regionMatches(true, 0, "Apikey ", 0, 7)
                    ? authorization.substring(7).trim()
                    : null;
        if (candidate == null) return false;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String hex = bytesToHex(mac.doFinal(rawBody.getBytes(StandardCharsets.UTF_8)));
            candidate = candidate.trim();
            if (candidate.startsWith("sha256=")) candidate = candidate.substring(7);
            return constantTimeEquals(candidate, hex)
                || constantTimeEquals(candidate, Base64.getEncoder().encodeToString(
                    mac.doFinal(rawBody.getBytes(StandardCharsets.UTF_8))));
        } catch (Exception e) {
            return false;
        }
    }

    private boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null || a.length() != b.length()) return false;
        int result = 0;
        for (int i = 0; i < a.length(); i++) result |= a.charAt(i) ^ b.charAt(i);
        return result == 0;
    }

    private String bytesToHex(byte[] bytes) {
        StringBuilder result = new StringBuilder();
        for (byte value : bytes) result.append(String.format("%02x", value));
        return result.toString();
    }

    private String extractString(Map<String, Object> payload, String... keys) {
        for (String key : keys) {
            Object value = payload.get(key);
            if (value != null && !String.valueOf(value).isBlank()) return String.valueOf(value);
        }
        return null;
    }

    private BigDecimal extractAmount(Map<String, Object> payload) {
        for (String key : new String[]{"amount", "transferAmount", "transfer_amount", "inAmount", "creditAmount"}) {
            Object value = payload.get(key);
            if (value != null) {
                try {
                    return new BigDecimal(String.valueOf(value).replace(",", "").replace("\"", ""));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return null;
    }
}
