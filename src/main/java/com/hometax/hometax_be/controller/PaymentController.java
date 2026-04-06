package com.hometax.hometax_be.controller;

import com.hometax.hometax_be.domain.entity.TaxFilingAttachment;
import com.hometax.hometax_be.dto.ApiResponse;
import com.hometax.hometax_be.dto.PagedResponse;
import com.hometax.hometax_be.dto.payment.*;
import com.hometax.hometax_be.dto.payment.filing.*;
import com.hometax.hometax_be.service.PaymentService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/payment")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<PaymentSummaryResponse>> getSummary(HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        PaymentSummaryResponse response = paymentService.getSummaryByLoginId(userLoginId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/schedule")
    public ResponseEntity<ApiResponse<List<PaymentScheduleItem>>> getSchedule(HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        List<PaymentScheduleItem> response = paymentService.getScheduleByLoginId(userLoginId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/history")
    public ResponseEntity<ApiResponse<PagedResponse<PaymentHistoryItem>>> getHistory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String type,
            HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        PagedResponse<PaymentHistoryItem> response = paymentService.getHistoryByLoginId(userLoginId, page, size, type);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/pay")
    public ResponseEntity<ApiResponse<PayResponse>> pay(
            @Valid @RequestBody PayRequest request,
            HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        try {
            PayResponse response = paymentService.payByLoginId(userLoginId, request);
            return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
        } catch (RuntimeException e) {
            if (e.getMessage().equals("접근 권한이 없습니다.")) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.getMessage()));
            } else if (e.getMessage().equals("납부 예정 항목을 찾을 수 없습니다.")) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(e.getMessage()));
            } else {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiResponse.error(e.getMessage()));
            }
        }
    }

    // --- Quick Filing (빠른 신고) ---

    @GetMapping("/filing/types")
    public ResponseEntity<ApiResponse<List<TaxFilingTypeItem>>> getFilingTypes() {
        return ResponseEntity.ok(ApiResponse.success(paymentService.getFilingTypes()));
    }

    @GetMapping("/filing/{taxType}/form")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getFilingForm(
            @PathVariable String taxType,
            HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        try {
            Map<String, Object> response = paymentService.getFilingForm(taxType, userLoginId);
            return ResponseEntity.ok(ApiResponse.success(response));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiResponse.error(e.getMessage()));
        }
    }

    @PostMapping(value = "/filing", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<TaxFilingSubmitResponse>> submitFiling(
            @RequestPart("request") TaxFilingSubmitRequest request,
            @RequestPart(value = "attachments", required = false) List<MultipartFile> attachments,
            HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        try {
            TaxFilingSubmitResponse response = paymentService.submitFiling(userLoginId, request, attachments);
            return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiResponse.error(e.getMessage()));
        }
    }

    @GetMapping("/filing/{filingId}/attachments")
    public ResponseEntity<ApiResponse<List<TaxFilingAttachmentItem>>> getFilingAttachments(
            @PathVariable String filingId,
            HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        try {
            List<TaxFilingAttachmentItem> response = paymentService.getFilingAttachments(filingId, userLoginId);
            return ResponseEntity.ok(ApiResponse.success(response));
        } catch (RuntimeException e) {
            if (e.getMessage().equals("접근 권한이 없습니다.")) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.getMessage()));
            }
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(e.getMessage()));
        }
    }

    @GetMapping("/filing/{filingId}/attachments/{attachmentId}/download")
    public ResponseEntity<Resource> downloadAttachment(
            @PathVariable String filingId,
            @PathVariable Long attachmentId,
            HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        try {
            Resource resource = paymentService.downloadAttachment(filingId, attachmentId, userLoginId);
            TaxFilingAttachment attachment = paymentService.getAttachment(attachmentId);

            String encodedFileName = URLEncoder.encode(attachment.getOriginalFileName(), StandardCharsets.UTF_8).replace("+", "%20");

            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(attachment.getContentType()))
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + encodedFileName + "\"")
                    .header("X-Content-Type-Options", "nosniff")
                    .body(resource);
        } catch (RuntimeException e) {
            if (e.getMessage().equals("접근 권한이 없습니다.")) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
            }
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }
}
