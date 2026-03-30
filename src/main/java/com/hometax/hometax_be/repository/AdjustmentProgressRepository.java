package com.hometax.hometax_be.repository;

import com.hometax.hometax_be.domain.entity.AdjustmentProgress;
import com.hometax.hometax_be.domain.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AdjustmentProgressRepository extends JpaRepository<AdjustmentProgress, Long> {
    Optional<AdjustmentProgress> findByUserAndTaxYear(User user, int taxYear);
}
