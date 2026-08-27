package com.lawconnect.server.repository;

import com.lawconnect.server.model.CaseBill;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;

public interface CaseBillRepository extends JpaRepository<CaseBill, String> {
    List<CaseBill> findByLegalCaseIdOrderByCreatedAtDesc(String caseId);
    Optional<CaseBill> findByAdvocateIdAndIdempotencyKey(String advocateId, String key);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from CaseBill b where b.id = :id")
    Optional<CaseBill> findByIdForUpdate(@Param("id") String id);
}
