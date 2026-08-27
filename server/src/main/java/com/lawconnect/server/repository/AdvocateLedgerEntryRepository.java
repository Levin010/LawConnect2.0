package com.lawconnect.server.repository;

import com.lawconnect.server.model.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.util.List;

public interface AdvocateLedgerEntryRepository extends JpaRepository<AdvocateLedgerEntry, String> {
    @Query("select coalesce(sum(e.amount), 0) from AdvocateLedgerEntry e where e.advocate.id = :advocateId")
    BigDecimal availableBalance(@Param("advocateId") String advocateId);
    @Query("select coalesce(sum(e.amount), 0) from AdvocateLedgerEntry e where e.advocate.id = :advocateId and e.entryType = 'EARNING_CREDIT'")
    BigDecimal totalEarned(@Param("advocateId") String advocateId);
    List<AdvocateLedgerEntry> findTop100ByAdvocateIdOrderByCreatedAtDesc(String advocateId);
    boolean existsByPayoutIdAndEntryType(String payoutId, LedgerEntryType type);
}
