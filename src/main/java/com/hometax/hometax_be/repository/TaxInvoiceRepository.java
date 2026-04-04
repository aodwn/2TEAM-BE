package com.hometax.hometax_be.repository;

import com.hometax.hometax_be.domain.entity.TaxInvoice;
import com.hometax.hometax_be.domain.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface TaxInvoiceRepository extends JpaRepository<TaxInvoice, Long>, JpaSpecificationExecutor<TaxInvoice> {

    @Query("SELECT COUNT(t) FROM TaxInvoice t WHERE t.user = :user AND t.direction = 'issued' AND t.invoiceDate BETWEEN :from AND :to")
    int countIssuedThisMonth(@Param("user") User user, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("SELECT COUNT(t) FROM TaxInvoice t WHERE t.user = :user AND t.direction = 'issued' AND t.transmitted = false")
    int countUntransmitted(@Param("user") User user);

    @Query("SELECT COALESCE(SUM(t.supplyAmount), 0) FROM TaxInvoice t WHERE t.user = :user AND t.direction = 'issued' AND t.invoiceDate BETWEEN :from AND :to")
    Long sumSalesThisMonth(@Param("user") User user, @Param("from") LocalDate from, @Param("to") LocalDate to);

    public interface InvoiceTypeCount {
        String getInvoiceType();
        int getCount();
    }

    @Query("SELECT t.invoiceType AS invoiceType, COUNT(t) AS count FROM TaxInvoice t WHERE t.user = :user AND t.direction = :direction GROUP BY t.invoiceType")
    List<InvoiceTypeCount> countByUserAndDirectionGroupByInvoiceType(
            @Param("user") User user,
            @Param("direction") String direction);

    @Query("SELECT COUNT(t) FROM TaxInvoice t WHERE t.user.id = :userId AND t.direction = 'received' AND t.confirmed = false")
    int countUnconfirmedReceived(@Param("userId") Long userId);

    @Query("SELECT COALESCE(SUM(t.taxAmount), 0) FROM TaxInvoice t " +
           "WHERE t.user = :user AND t.direction = :direction " +
           "AND t.invoiceDate BETWEEN :startDate AND :endDate")
    Long sumTaxAmountByUserAndDirectionAndPeriod(
        @Param("user") User user,
        @Param("direction") String direction,
        @Param("startDate") LocalDate startDate,
        @Param("endDate") LocalDate endDate
    );
}
