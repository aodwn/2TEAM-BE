package com.hometax.hometax_be.repository;

import com.hometax.hometax_be.domain.entity.InquiryHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;

public interface InquiryHistoryRepository extends JpaRepository<InquiryHistory, Long> {

    Page<InquiryHistory> findAllByUserId(Long userId, Pageable pageable);

    Page<InquiryHistory> findAllByUserIdAndBadgeLabel(Long userId, String badgeLabel, Pageable pageable);

    @Query("SELECT COUNT(h) FROM InquiryHistory h WHERE h.userId = :userId AND h.badgeLabel = :badgeLabel AND h.actedAt BETWEEN :from AND :to")
    int countByUserIdAndBadgeLabelAndActedAtBetween(
            @Param("userId") Long userId,
            @Param("badgeLabel") String badgeLabel,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);
}