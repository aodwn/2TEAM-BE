package com.hometax.hometax_be.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "payment_schedules")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
public class PaymentSchedule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "badge", nullable = false)
    private String badge; // "new" | "import" | "default"

    @Column(name = "badge_label", nullable = false)
    private String badgeLabel; // "기한임박", "예정", "환급예정"

    @Column(name = "tax_name", nullable = false)
    private String taxName; // "부가가치세", "종합소득세", "원천세"

    @Column(name = "tax_period", nullable = false)
    private String taxPeriod; // "2026년 1기"

    @Column(name = "deadline", nullable = false)
    private LocalDate deadline;

    @Column(name = "amount")
    private Long amount; // NULL = 환급예정 등 미확정

    @Column(name = "is_paid", nullable = false)
    private boolean isPaid;

    @CreatedDate
    @Column(name = "created_at", updatable = false, nullable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
