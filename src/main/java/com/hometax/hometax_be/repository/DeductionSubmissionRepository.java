package com.hometax.hometax_be.repository;

import com.hometax.hometax_be.domain.entity.DeductionSubmission;
import com.hometax.hometax_be.domain.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface DeductionSubmissionRepository extends JpaRepository<DeductionSubmission, Long> {
    List<DeductionSubmission> findAllByUserAndTaxYear(User user, Integer taxYear);

    @Query("SELECT COALESCE(SUM(d.amount), 0) FROM DeductionSubmission d WHERE d.user = :user AND d.taxYear = :taxYear")
    Long sumAmountByUserAndTaxYear(@Param("user") User user, @Param("taxYear") Integer taxYear);
}
