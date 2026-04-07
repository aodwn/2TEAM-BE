package com.hometax.hometax_be.repository;

import com.hometax.hometax_be.domain.entity.TaxFilingAttachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TaxFilingAttachmentRepository extends JpaRepository<TaxFilingAttachment, Long> {
    List<TaxFilingAttachment> findAllByTaxFiling_Id(Long taxFilingId);
    List<TaxFilingAttachment> findAllByTaxFiling_FilingNo(String filingNo);
}
