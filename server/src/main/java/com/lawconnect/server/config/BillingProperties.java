package com.lawconnect.server.config;

import jakarta.annotation.PostConstruct;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;

@Component
@Getter
public class BillingProperties {
    @Value("${billing.platform-fee-bps:1000}") private int platformFeeBps;
    @Value("${billing.min-amount-kes:1000}") private BigDecimal minimumBillAmount;
    @Value("${billing.min-withdrawal-kes:100}") private BigDecimal minimumWithdrawalAmount;
    @Value("${mpesa.enabled:false}") private boolean mpesaEnabled;
    @Value("${mpesa.environment:sandbox}") private String environment;
    @Value("${mpesa.base-url:https://sandbox.safaricom.co.ke}") private String baseUrl;
    @Value("${mpesa.consumer-key:}") private String consumerKey;
    @Value("${mpesa.consumer-secret:}") private String consumerSecret;
    @Value("${mpesa.stk-shortcode:}") private String stkShortcode;
    @Value("${mpesa.stk-passkey:}") private String stkPasskey;
    @Value("${mpesa.callback-base-url:}") private String callbackBaseUrl;
    @Value("${mpesa.callback-token:}") private String callbackToken;
    @Value("${mpesa.confirmation-mode:STATUS_QUERY}") private String confirmationMode;
    @Value("${mpesa.b2c-shortcode:}") private String b2cShortcode;
    @Value("${mpesa.b2c-initiator-name:}") private String b2cInitiatorName;
    @Value("${mpesa.b2c-security-credential:}") private String b2cSecurityCredential;
    @Value("${mpesa.tariff-version:SAFARICOM_2026_08_VERIFIED}") private String tariffVersion;

    @PostConstruct
    void validate() {
        if (!mpesaEnabled) return;
        if (!"sandbox".equalsIgnoreCase(environment) || !"https://sandbox.safaricom.co.ke".equals(baseUrl)) {
            throw new IllegalStateException("This release is locked to the Daraja sandbox");
        }
        require(consumerKey, "MPESA_CONSUMER_KEY"); require(consumerSecret, "MPESA_CONSUMER_SECRET");
        require(stkShortcode, "MPESA_STK_SHORTCODE"); require(stkPasskey, "MPESA_STK_PASSKEY");
        require(callbackBaseUrl, "MPESA_CALLBACK_BASE_URL"); require(callbackToken, "MPESA_CALLBACK_TOKEN");
        require(b2cShortcode, "MPESA_B2C_SHORTCODE"); require(b2cInitiatorName, "MPESA_B2C_INITIATOR_NAME");
        require(b2cSecurityCredential, "MPESA_B2C_SECURITY_CREDENTIAL");
    }

    private void require(String value, String name) {
        if (value == null || value.isBlank()) throw new IllegalStateException(name + " is required when MPESA_ENABLED=true");
    }
}
