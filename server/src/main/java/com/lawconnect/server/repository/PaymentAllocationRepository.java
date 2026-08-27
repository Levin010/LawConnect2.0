package com.lawconnect.server.repository;

import com.lawconnect.server.model.PaymentAllocation;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentAllocationRepository extends JpaRepository<PaymentAllocation, String> {
    boolean existsByBillId(String billId);
}
