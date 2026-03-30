package com.hometax.hometax_be.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "payment_histories")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
public class PaymentHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "payment_no", unique = true, nullable = false)
    private String paymentNo;

    @Column(name = "payment_type", nullable = false)
    private String paymentType; // "납부" | "신고"

    @Column(name = "badge_label", nullable = false)
    private String badgeLabel; // "납부", "신고"

    @Column(name = "tax_name", nullable = false)
    private String taxName;

    @Column(name = "amount")
    private Long amount; // NULL 가능

    @Column(name = "status", nullable = false)
    private String status; // "납부완료" | "신고완료"

    @Column(name = "payment_method")
    private String paymentMethod;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "acted_at", nullable = false)
    private LocalDate actedAt;

    @CreatedDate
    @Column(name = "created_at", updatable = false, nullable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
