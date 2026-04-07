package com.hometax.hometax_be.domain.entity;

import com.hometax.hometax_be.domain.type.PgEnumType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Parameter;
import org.hibernate.annotations.Type;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "tax_invoices")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
public class TaxInvoice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "invoice_no", unique = true, nullable = false)
    private String invoiceNo;

    @Type(value = PgEnumType.class, parameters = @Parameter(name = "typeName", value = "invoice_direction"))
    @Column(name = "direction", nullable = false, columnDefinition = "invoice_direction")
    private String direction; // "issued" | "received"

    @Type(value = PgEnumType.class, parameters = @Parameter(name = "typeName", value = "invoice_type"))
    @Column(name = "invoice_type", nullable = false, columnDefinition = "invoice_type")
    private String invoiceType; // "일반" | "영세율" | "수정"

    @Column(name = "counterpart_business_no")
    private String counterpartBusinessNo;

    @Column(name = "counterpart_name", nullable = false)
    private String counterpartName;

    @Column(name = "supply_amount", nullable = false)
    private Long supplyAmount;

    @Column(name = "tax_amount", nullable = false)
    private Long taxAmount;

    @Column(name = "item_name")
    private String itemName;

    @Column(name = "transmitted", nullable = false)
    private boolean transmitted;

    @Column(name = "confirmed", nullable = false)
    private boolean confirmed;

    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    @Column(name = "invoice_date", nullable = false)
    private LocalDate invoiceDate;

    @Builder.Default
    @OneToMany(mappedBy = "taxInvoice", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<InvoiceAttachment> attachments = new ArrayList<>();

    @CreatedDate
    @Column(name = "created_at", updatable = false, nullable = false)
    private LocalDateTime createdAt;
}
