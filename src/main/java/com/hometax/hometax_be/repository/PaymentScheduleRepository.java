package com.hometax.hometax_be.repository;

import com.hometax.hometax_be.domain.entity.PaymentSchedule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;

public interface PaymentScheduleRepository extends JpaRepository<PaymentSchedule, Long> {
    @Query("SELECT COUNT(p) FROM PaymentSchedule p WHERE p.user.id = :userId AND p.isPaid = false AND p.deadline <= :deadline")
    int countUpcomingDeadlines(@Param("userId") Long userId, @Param("deadline") LocalDate deadline);

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM PaymentSchedule p WHERE p.user.id = :userId AND p.isPaid = false AND p.amount IS NOT NULL")
    Long sumAmountDue(@Param("userId") Long userId);
}
