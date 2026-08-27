package com.lawconnect.server.scheduler;

import com.lawconnect.server.config.BillingProperties;
import com.lawconnect.server.model.*;
import com.lawconnect.server.repository.MpesaPaymentAttemptRepository;
import com.lawconnect.server.service.MpesaPaymentService;
import lombok.RequiredArgsConstructor;
import org.slf4j.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.OffsetDateTime;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class MpesaReconciliationScheduler {
    private static final Logger log = LoggerFactory.getLogger(MpesaReconciliationScheduler.class);
    private final BillingProperties properties; private final MpesaPaymentAttemptRepository repository; private final MpesaPaymentService service;
    @Scheduled(fixedDelayString = "${mpesa.reconciliation-delay-ms:60000}")
    public void reconcile() {
        if (!properties.isMpesaEnabled()) return;
        repository.findTop50ByStatusInAndInitiatedAtBeforeOrderByInitiatedAtAsc(Set.of(PaymentAttemptStatus.SUBMITTED, PaymentAttemptStatus.TIMED_OUT), OffsetDateTime.now().minusSeconds(30))
                .forEach(attempt -> { try { service.reconcile(attempt); } catch (Exception ex) { log.warn("MPESA_RECONCILIATION_FAILED attemptId={}", attempt.getId()); } });
    }
}
