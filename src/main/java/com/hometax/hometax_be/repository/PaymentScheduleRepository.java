package com.hometax.hometax_be.repository;

import com.hometax.hometax_be.domain.entity.PaymentSchedule;
import com.hometax.hometax_be.domain.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface PaymentScheduleRepository extends JpaRepository<PaymentSchedule, Long> {
    List<PaymentSchedule> findByUser_IdAndIsPaidFalseOrderByDeadlineAsc(Long userId);

    @Query("SELECT COUNT(p) FROM PaymentSchedule p WHERE p.user.id = :userId AND p.isPaid = false AND p.deadline <= :deadline")
    int countUpcomingDeadlines(@Param("userId") Long userId, @Param("deadline") LocalDate deadline);

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM PaymentSchedule p WHERE p.user.id = :userId AND p.isPaid = false AND p.amount IS NOT NULL")
    Long sumAmountDue(@Param("userId") Long userId);

    Optional<PaymentSchedule> findByUserAndTaxNameAndTaxPeriod(
        User user, String taxName, String taxPeriod
    );

    List<PaymentSchedule> findByUser_IdAndIsPaidFalseAndTaxNameContainingOrderByDeadlineAsc(Long userId, String taxNameKeyword);
}
