package com.lawconnect.server.repository;

import com.lawconnect.server.model.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.util.*;

public interface AdvocatePayoutRepository extends JpaRepository<AdvocatePayout, String> {
    Optional<AdvocatePayout> findByAdvocateIdAndIdempotencyKey(String advocateId, String key);
    List<AdvocatePayout> findByAdvocateIdOrderByRequestedAtDesc(String advocateId);
    Optional<AdvocatePayout> findByConversationIdOrOriginatorConversationId(String conversationId, String originatorConversationId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from AdvocatePayout p where p.id = :id")
    Optional<AdvocatePayout> findByIdForUpdate(@Param("id") String id);
    @Query("select coalesce(sum(p.walletDebitAmount), 0) from AdvocatePayout p where p.advocate.id = :advocateId and p.status in ('REQUESTED','SUBMITTED','TIMED_OUT')")
    BigDecimal processingAmount(@Param("advocateId") String advocateId);
}
