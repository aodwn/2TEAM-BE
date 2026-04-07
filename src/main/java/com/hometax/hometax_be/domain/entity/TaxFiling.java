package com.hometax.hometax_be.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(name = "tax_filings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
public class TaxFiling {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "filing_no", unique = true, nullable = false)
    private String filingNo;

    @Column(name = "tax_type", nullable = false)
    private String taxType;

    @Column(name = "tax_period")
    private String taxPeriod;

    @Column(name = "tax_amount")
    private Long taxAmount;

    @Column(name = "form_data", columnDefinition = "TEXT")
    private String formData;

    @Column(name = "status", nullable = false)
    private String status; // "신고완료" | "처리중"

    @Column(name = "filed_at", nullable = false)
    private LocalDateTime filedAt;

    @CreatedDate
    @Column(name = "created_at", updatable = false, nullable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
