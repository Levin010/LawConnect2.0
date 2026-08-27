package com.lawconnect.server.repository;

import com.lawconnect.server.model.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.OffsetDateTime;
import java.util.*;

public interface MpesaPaymentAttemptRepository extends JpaRepository<MpesaPaymentAttempt, String> {
    Optional<MpesaPaymentAttempt> findByClientIdAndIdempotencyKey(String clientId, String key);
    Optional<MpesaPaymentAttempt> findFirstByBillIdAndStatusInOrderByInitiatedAtDesc(String billId, Collection<PaymentAttemptStatus> statuses);
    Optional<MpesaPaymentAttempt> findFirstByBillIdAndStatusOrderByCompletedAtDesc(String billId, PaymentAttemptStatus status);
    Optional<MpesaPaymentAttempt> findFirstByBillIdOrderByInitiatedAtDesc(String billId);
    Optional<MpesaPaymentAttempt> findByCheckoutRequestId(String checkoutRequestId);
    List<MpesaPaymentAttempt> findTop50ByStatusInAndInitiatedAtBeforeOrderByInitiatedAtAsc(Collection<PaymentAttemptStatus> statuses, OffsetDateTime before);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from MpesaPaymentAttempt p where p.id = :id")
    Optional<MpesaPaymentAttempt> findByIdForUpdate(@Param("id") String id);
}
