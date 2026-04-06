package com.hometax.hometax_be.repository;

import com.hometax.hometax_be.domain.entity.TaxFiling;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface TaxFilingRepository extends JpaRepository<TaxFiling, Long> {
    Optional<TaxFiling> findByFilingNo(String filingNo);
    long count();
}
