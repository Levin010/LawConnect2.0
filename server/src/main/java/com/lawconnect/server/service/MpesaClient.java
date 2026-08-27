package com.lawconnect.server.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.lawconnect.server.config.BillingProperties;
import com.lawconnect.server.exception.DomainException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import java.net.http.HttpClient;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@RequiredArgsConstructor
public class MpesaClient {
    private final BillingProperties properties;
    private String cachedToken;
    private Instant tokenExpiresAt = Instant.EPOCH;

    public JsonNode initiateStk(String phone, BigDecimal amount, String billId) {
        ensureEnabled();
        String timestamp = LocalDateTime.now(ZoneId.of("Africa/Nairobi")).format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String password = Base64.getEncoder().encodeToString((properties.getStkShortcode() + properties.getStkPasskey() + timestamp).getBytes(StandardCharsets.UTF_8));
        Map<String,Object> body = new LinkedHashMap<>();
        body.put("BusinessShortCode", properties.getStkShortcode()); body.put("Password", password); body.put("Timestamp", timestamp);
        body.put("TransactionType", "CustomerPayBillOnline"); body.put("Amount", amount.toBigIntegerExact());
        body.put("PartyA", phone); body.put("PartyB", properties.getStkShortcode()); body.put("PhoneNumber", phone);
        body.put("CallBackURL", callbackUrl("stk-callback")); body.put("AccountReference", "LAW-" + billId.substring(0, Math.min(12, billId.length())));
        body.put("TransactionDesc", "LawConnect case bill");
        return post("/mpesa/stkpush/v1/processrequest", body);
    }

    public JsonNode queryStk(String checkoutRequestId) {
        ensureEnabled();
        String timestamp = LocalDateTime.now(ZoneId.of("Africa/Nairobi")).format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String password = Base64.getEncoder().encodeToString((properties.getStkShortcode() + properties.getStkPasskey() + timestamp).getBytes(StandardCharsets.UTF_8));
        return post("/mpesa/stkpushquery/v1/query", Map.of("BusinessShortCode", properties.getStkShortcode(), "Password", password, "Timestamp", timestamp, "CheckoutRequestID", checkoutRequestId));
    }

    public JsonNode initiateB2c(String phone, BigDecimal amount, String payoutId) {
        ensureEnabled();
        Map<String,Object> body = new LinkedHashMap<>();
        body.put("InitiatorName", properties.getB2cInitiatorName()); body.put("SecurityCredential", properties.getB2cSecurityCredential());
        body.put("CommandID", "BusinessPayment"); body.put("Amount", amount.toBigIntegerExact()); body.put("PartyA", properties.getB2cShortcode()); body.put("PartyB", phone);
        body.put("Remarks", "LawConnect advocate payout"); body.put("QueueTimeOutURL", callbackUrl("b2c-timeout")); body.put("ResultURL", callbackUrl("b2c-result"));
        body.put("Occasion", "PAYOUT-" + payoutId.substring(0, Math.min(12, payoutId.length())));
        return post("/mpesa/b2c/v1/paymentrequest", body);
    }

    private JsonNode post(String path, Object body) {
        try {
            return client().post().uri(path)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken()).contentType(MediaType.APPLICATION_JSON)
                    .body(body).retrieve().body(JsonNode.class);
        } catch (Exception ex) {
            throw new DomainException("MPESA_TEMPORARILY_UNAVAILABLE", "M-Pesa sandbox is temporarily unavailable", HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    private synchronized String accessToken() {
        if (cachedToken != null && Instant.now().isBefore(tokenExpiresAt.minusSeconds(30))) return cachedToken;
        String basic = Base64.getEncoder().encodeToString((properties.getConsumerKey() + ":" + properties.getConsumerSecret()).getBytes(StandardCharsets.UTF_8));
        try {
            JsonNode response = client().get()
                    .uri("/oauth/v1/generate?grant_type=client_credentials").header(HttpHeaders.AUTHORIZATION, "Basic " + basic)
                    .retrieve().body(JsonNode.class);
            cachedToken = response.path("access_token").asText();
            tokenExpiresAt = Instant.now().plusSeconds(response.path("expires_in").asLong(3599));
            if (cachedToken.isBlank()) throw new IllegalStateException("Missing token");
            return cachedToken;
        } catch (Exception ex) {
            throw new DomainException("MPESA_TEMPORARILY_UNAVAILABLE", "Unable to authenticate with M-Pesa sandbox", HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    private String callbackUrl(String operation) { return properties.getCallbackBaseUrl().replaceAll("/$", "") + "/payments/mpesa/" + operation + "/" + properties.getCallbackToken(); }
    private RestClient client() {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
        factory.setReadTimeout(Duration.ofSeconds(20));
        return RestClient.builder().baseUrl(properties.getBaseUrl()).requestFactory(factory).build();
    }
    private void ensureEnabled() { if (!properties.isMpesaEnabled()) throw new DomainException("MPESA_DISABLED", "M-Pesa sandbox payments are not enabled", HttpStatus.SERVICE_UNAVAILABLE); }
}
