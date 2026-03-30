package com.hometax.hometax_be.domain.entity;

import com.hometax.hometax_be.domain.enums.IncentiveType;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "incentive_applications")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
public class IncentiveApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "application_no", length = 30, nullable = false, unique = true)
    private String applicationNo;

    @Enumerated(EnumType.STRING)
    @Column(name = "incentive_type", nullable = false)
    private IncentiveType incentiveType;

    @Column(name = "tax_year", nullable = false)
    private Integer taxYear;

    @Column(name = "bank_code", length = 10)
    private String bankCode;

    @Column(name = "account_number", length = 30)
    private String accountNumber;

    @Column
    private Long amount;

    @Builder.Default
    @Column(length = 20, nullable = false)
    private String status = "심사중";

    @Column(name = "applied_at", nullable = false)
    private LocalDate appliedAt;

    @Column(name = "paid_at")
    private LocalDate paidAt;

    @CreatedDate
    @Column(name = "created_at", updatable = false, nullable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
