package com.hometax.hometax_be.repository;

import com.hometax.hometax_be.domain.entity.CertificateIssuance;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CertificateIssuanceRepository extends JpaRepository<CertificateIssuance, Long> {
    int countByUserId(Long userId);
}