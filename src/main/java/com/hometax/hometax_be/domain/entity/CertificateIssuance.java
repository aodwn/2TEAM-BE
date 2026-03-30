package com.hometax.hometax_be.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(name = "certificate_issuances")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
public class CertificateIssuance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "issuance_no", unique = true, nullable = false)
    private String issuanceNo;

    @Column(name = "cert_type", nullable = false)
    private String certType;

    @Column(name = "purpose")
    private String purpose;

    @Column(name = "submit_to")
    private String submitTo;

    @Column(name = "issued_at", nullable = false)
    private LocalDateTime issuedAt;

    @CreatedDate
    @Column(name = "created_at", updatable = false, nullable = false)
    private LocalDateTime createdAt;
}