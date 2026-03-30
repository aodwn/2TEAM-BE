package com.hometax.hometax_be.repository;

import com.hometax.hometax_be.domain.entity.AdjustmentDeduction;
import com.hometax.hometax_be.domain.entity.AdjustmentProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AdjustmentDeductionRepository extends JpaRepository<AdjustmentDeduction, Long> {
    List<AdjustmentDeduction> findAllByAdjustmentProgress(AdjustmentProgress adjustmentProgress);

    @Query("SELECT COALESCE(SUM(d.amount), 0) FROM AdjustmentDeduction d WHERE d.adjustmentProgress = :adjustmentProgress")
    Long sumAmountByAdjustmentProgress(@Param("adjustmentProgress") AdjustmentProgress adjustmentProgress);
}
