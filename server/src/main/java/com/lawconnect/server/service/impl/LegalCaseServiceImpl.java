package com.lawconnect.server.service.impl;

import com.lawconnect.server.dto.DashboardStats;
import com.lawconnect.server.dto.LegalCaseDto;
import com.lawconnect.server.model.CaseStatus;
import com.lawconnect.server.model.LegalCase;
import com.lawconnect.server.model.User;
import com.lawconnect.server.repository.LegalCaseRepository;
import com.lawconnect.server.repository.UserRepository;
import com.lawconnect.server.service.LegalCaseService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;
import com.lawconnect.server.exception.DomainException;
import org.springframework.http.HttpStatus;

@Service
public class LegalCaseServiceImpl implements LegalCaseService {

    @Autowired
    private LegalCaseRepository legalCaseRepository;

    @Autowired
    private UserRepository userRepository;

    @Override
    public LegalCase createCase(String advocateUsername, LegalCaseDto dto) {
        User advocate = userRepository.findByUsername(advocateUsername)
                .orElseThrow(() -> new UsernameNotFoundException("Advocate not found"));

        LegalCase legalCase = new LegalCase();
        legalCase.setAdvocate(advocate);
        legalCase.setCaseName(dto.getCaseName());
        legalCase.setCaseNumber(dto.getCaseNumber());
        legalCase.setClientRole(dto.getClientRole());
        legalCase.setCaseDescription(dto.getCaseDescription());

        if (dto.getClientUsername() != null && !dto.getClientUsername().isBlank()) {
            User client = userRepository.findByUsername(dto.getClientUsername())
                    .orElseThrow(() -> new UsernameNotFoundException("Client not found"));
            legalCase.setClient(client);
        }

        return legalCaseRepository.save(legalCase);
    }

    @Override
    public LegalCase updateCase(String caseId, String advocateUsername, LegalCaseDto dto) {
        LegalCase legalCase = legalCaseRepository.findById(caseId)
                .orElseThrow(() -> new RuntimeException("Case not found"));

        if (!legalCase.getAdvocate().getUsername().equals(advocateUsername)) {
            throw new RuntimeException("Unauthorized to update this case");
        }

        legalCase.setCaseName(dto.getCaseName());
        legalCase.setCaseNumber(dto.getCaseNumber());
        legalCase.setClientRole(dto.getClientRole());
        legalCase.setCaseDescription(dto.getCaseDescription());

        return legalCaseRepository.save(legalCase);
    }

    @Override
    public LegalCase closeCase(String caseId, String advocateUsername) {
        LegalCase legalCase = legalCaseRepository.findById(caseId)
                .orElseThrow(() -> new RuntimeException("Case not found"));

        if (!legalCase.getAdvocate().getUsername().equals(advocateUsername)) {
            throw new RuntimeException("Unauthorized to close this case");
        }

        legalCase.setStatus(CaseStatus.CLOSED);
        return legalCaseRepository.save(legalCase);
    }

    @Override
    public LegalCase reopenCase(String caseId, String advocateUsername) {
        LegalCase legalCase = legalCaseRepository.findById(caseId)
                .orElseThrow(() -> new RuntimeException("Case not found"));

        if (!legalCase.getAdvocate().getUsername().equals(advocateUsername)) {
            throw new RuntimeException("Unauthorized to reopen this case");
        }

        legalCase.setStatus(CaseStatus.OPEN);
        return legalCaseRepository.save(legalCase);
    }

    @Override
    public List<LegalCase> getCasesByAdvocate(String advocateUsername) {
        User advocate = userRepository.findByUsername(advocateUsername)
                .orElseThrow(() -> new UsernameNotFoundException("Advocate not found"));
        return legalCaseRepository.findByAdvocate(advocate);
    }

    @Override
    public List<LegalCase> getCasesByClient(String clientUsername) {
        User client = userRepository.findByUsername(clientUsername)
                .orElseThrow(() -> new UsernameNotFoundException("Client not found"));
        return legalCaseRepository.findByClient(client);
    }

    @Override
    public LegalCase getCaseById(String caseId, String username) {
        LegalCase legalCase = legalCaseRepository.findById(caseId)
                .orElseThrow(() -> new RuntimeException("Case not found"));
        boolean advocate = legalCase.getAdvocate().getUsername().equals(username);
        boolean client = legalCase.getClient() != null && legalCase.getClient().getUsername().equals(username);
        User requester = userRepository.findByUsername(username).orElseThrow(() -> new UsernameNotFoundException("User not found"));
        boolean admin = requester.getRole().name().equals("ADMIN");
        if (!advocate && !client && !admin) throw new DomainException("CASE_ACCESS_DENIED", "You do not have access to this case", HttpStatus.FORBIDDEN);
        return legalCase;
    }

    @Override
    public DashboardStats getAdvocateDashboardStats(String advocateUsername) {
        User advocate = userRepository.findByUsername(advocateUsername)
                .orElseThrow(() -> new UsernameNotFoundException("Advocate not found"));

        long totalCases = legalCaseRepository.countByAdvocate(advocate);
        long activeCases = legalCaseRepository.countByAdvocateAndStatus(advocate, CaseStatus.OPEN);
        long closedCases = legalCaseRepository.countByAdvocateAndStatus(advocate, CaseStatus.CLOSED);
        long activeClients = legalCaseRepository.countDistinctClientByAdvocateAndStatus(advocate, CaseStatus.OPEN);

        return new DashboardStats(totalCases, activeClients, activeCases, closedCases);
    }

    @Override
    public DashboardStats getClientDashboardStats(String clientUsername) {
        User client = userRepository.findByUsername(clientUsername)
                .orElseThrow(() -> new UsernameNotFoundException("Client not found"));

        long totalCases = legalCaseRepository.countByClient(client);
        long activeCases = legalCaseRepository.countByClientAndStatus(client, CaseStatus.OPEN);
        long closedCases = legalCaseRepository.countByClientAndStatus(client, CaseStatus.CLOSED);

        return new DashboardStats(totalCases, 0, activeCases, closedCases);
    }
}
