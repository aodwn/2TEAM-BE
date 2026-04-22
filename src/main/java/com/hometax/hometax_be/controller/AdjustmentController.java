package com.hometax.hometax_be.controller;

import com.hometax.hometax_be.dto.ApiResponse;
import com.hometax.hometax_be.dto.PagedResponse;
import com.hometax.hometax_be.dto.adjustment.*;
import com.hometax.hometax_be.service.AdjustmentService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/adjustment")
@RequiredArgsConstructor
public class AdjustmentController {

    private final AdjustmentService adjustmentService;

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<AdjustmentSummaryResponse>> getSummary(HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        AdjustmentSummaryResponse response = adjustmentService.getSummaryByLoginId(userLoginId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/steps")
    public ResponseEntity<ApiResponse<List<AdjustmentStepItem>>> getSteps(HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        List<AdjustmentStepItem> response = adjustmentService.getStepsByLoginId(userLoginId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/calculate")
    public ResponseEntity<ApiResponse<CalculateResponse>> calculate(
            @Valid @RequestBody CalculateRequest request,
            HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        try {
            CalculateResponse response = adjustmentService.calculateByLoginId(userLoginId, request);
            return ResponseEntity.ok(ApiResponse.success(response));
        } catch (RuntimeException e) {
            return ResponseEntity.status(500).body(ApiResponse.error("서버 오류가 발생했습니다."));
        }
    }

    @GetMapping("/deductions")
    public ResponseEntity<ApiResponse<List<DeductionItem>>> getDeductions(HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        List<DeductionItem> response = adjustmentService.getDeductionsByLoginId(userLoginId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/incentives")
    public ResponseEntity<ApiResponse<PagedResponse<IncentiveHistoryItem>>> getIncentives(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        PagedResponse<IncentiveHistoryItem> response = adjustmentService.getIncentivesByLoginId(userLoginId, page, size);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/incentives/apply")
    public ResponseEntity<ApiResponse<ApplyIncentiveResponse>> applyIncentive(
            @Valid @RequestBody ApplyIncentiveRequest request,
            HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        try {
            ApplyIncentiveResponse response = adjustmentService.applyIncentiveByLoginId(userLoginId, request);
            return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
        } catch (RuntimeException e) {
            return ResponseEntity.status(400).body(ApiResponse.error(e.getMessage()));
        }
    }

    @PostMapping("/submit")
    public ResponseEntity<ApiResponse<SubmitAdjustmentResponse>> submit(
            @Valid @RequestBody SubmitAdjustmentRequest request,
            HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        try {
            SubmitAdjustmentResponse response = adjustmentService.submitByLoginId(userLoginId, request);
            return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
        } catch (RuntimeException e) {
            HttpStatus status = e.getMessage().contains("데이터가 없습니다") ? HttpStatus.NOT_FOUND : HttpStatus.BAD_REQUEST;
            return ResponseEntity.status(status).body(ApiResponse.error(e.getMessage()));
        }
    }

    @GetMapping("/deduction-data")
    public ResponseEntity<ApiResponse<DeductionDataListResponse>> getDeductionData(
            @RequestParam Integer taxYear,
            HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        DeductionDataListResponse response = adjustmentService.getDeductionDataByLoginId(userLoginId, taxYear);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping(value = "/deduction-data", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<DeductionDataItem>> addDeductionData(
            @Valid @ModelAttribute AddDeductionDataRequest request,
            HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        try {
            DeductionDataItem response = adjustmentService.addDeductionDataByLoginId(userLoginId, request);
            return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
        } catch (RuntimeException e) {
            return ResponseEntity.status(400).body(ApiResponse.error(e.getMessage()));
        }
    }

    @PutMapping("/deduction-data/{id}")
    public ResponseEntity<ApiResponse<DeductionDataItem>> updateDeductionData(
            @PathVariable Long id,
            @RequestBody UpdateDeductionDataRequest request,
            HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        try {
            DeductionDataItem response = adjustmentService.updateDeductionDataByLoginId(userLoginId, id, request);
            return ResponseEntity.ok(ApiResponse.success(response));
        } catch (RuntimeException e) {
            HttpStatus status = e.getMessage().contains("항목을 찾을 수 없습니다") ? HttpStatus.NOT_FOUND :
                               e.getMessage().contains("접근 권한") ? HttpStatus.FORBIDDEN : HttpStatus.BAD_REQUEST;
            return ResponseEntity.status(status).body(ApiResponse.error(e.getMessage()));
        }
    }

    @DeleteMapping("/deduction-data/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteDeductionData(
            @PathVariable Long id,
            HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        try {
            adjustmentService.deleteDeductionDataByLoginId(userLoginId, id);
            return ResponseEntity.noContent().build();
        } catch (RuntimeException e) {
            HttpStatus status = e.getMessage().contains("항목을 찾을 수 없습니다") ? HttpStatus.NOT_FOUND :
                               e.getMessage().contains("접근 권한") ? HttpStatus.FORBIDDEN : HttpStatus.BAD_REQUEST;
            return ResponseEntity.status(status).body(ApiResponse.error(e.getMessage()));
        }
    }

    @PostMapping("/deduction-data/confirm")
    public ResponseEntity<ApiResponse<ConfirmDeductionDataResponse>> confirmDeductionData(
            @Valid @RequestBody ConfirmDeductionDataRequest request,
            HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        try {
            ConfirmDeductionDataResponse response = adjustmentService.confirmDeductionDataByLoginId(userLoginId, request);
            return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
        } catch (RuntimeException e) {
            return ResponseEntity.status(400).body(ApiResponse.error(e.getMessage()));
        }
    }
}
