package com.hometax.hometax_be.repository;

import com.hometax.hometax_be.domain.entity.InvoiceAttachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InvoiceAttachmentRepository extends JpaRepository<InvoiceAttachment, Long> {
    List<InvoiceAttachment> findByTaxInvoiceId(Long taxInvoiceId);
}
