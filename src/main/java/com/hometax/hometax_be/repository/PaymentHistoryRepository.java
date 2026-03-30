package com.hometax.hometax_be.repository;

import com.hometax.hometax_be.domain.entity.PaymentHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;

public interface PaymentHistoryRepository extends JpaRepository<PaymentHistory, Long> {

    Page<PaymentHistory> findAllByUser_Id(Long userId, Pageable pageable);

    Page<PaymentHistory> findAllByUser_IdAndPaymentType(Long userId, String paymentType, Pageable pageable);

    @Query("SELECT COUNT(h) FROM PaymentHistory h WHERE h.user.id = :userId AND h.actedAt BETWEEN :from AND :to")
    int countCompletedThisMonth(@Param("userId") Long userId, @Param("from") LocalDate from, @Param("to") LocalDate to);
}
