package com.hometax.hometax_be.repository;

import com.hometax.hometax_be.domain.entity.IncentiveApplication;
import com.hometax.hometax_be.domain.entity.User;
import com.hometax.hometax_be.domain.enums.IncentiveType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IncentiveApplicationRepository extends JpaRepository<IncentiveApplication, Long> {
    int countByUserAndStatus(User user, String status);

    Page<IncentiveApplication> findAllByUser(User user, Pageable pageable);

    boolean existsByUserAndTaxYearAndIncentiveTypeAndStatusNot(
            User user, int taxYear, IncentiveType incentiveType, String status);
}
