package com.lawconnect.server.repository;

import com.lawconnect.server.model.CaseStatus;
import com.lawconnect.server.model.LegalCase;
import com.lawconnect.server.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LegalCaseRepository extends JpaRepository<LegalCase, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from LegalCase c where c.id = :id")
    Optional<LegalCase> findByIdForUpdate(@Param("id") String id);
    List<LegalCase> findByAdvocate(User advocate);
    List<LegalCase> findByClient(User client);
    List<LegalCase> findByAdvocateAndStatus(User advocate, com.lawconnect.server.model.CaseStatus status);
    long countByAdvocate(User advocate);
    long countByAdvocateAndStatus(User advocate, CaseStatus status);
    long countDistinctClientByAdvocateAndStatus(User advocate, CaseStatus status);
    long countByClient(User client);
    long countByClientAndStatus(User client, CaseStatus status);
}
