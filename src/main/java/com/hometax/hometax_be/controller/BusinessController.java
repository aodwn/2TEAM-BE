package com.hometax.hometax_be.controller;

import com.hometax.hometax_be.dto.ApiResponse;
import com.hometax.hometax_be.dto.PagedResponse;
import com.hometax.hometax_be.dto.business.*;
import com.hometax.hometax_be.service.BusinessService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/business")
@RequiredArgsConstructor
public class BusinessController {

    private final BusinessService businessService;

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<BusinessSummaryResponse>> getSummary(HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        BusinessSummaryResponse response = businessService.getSummary(userLoginId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/invoices/issued")
    public ResponseEntity<ApiResponse<PagedResponse<IssuedInvoiceItem>>> getIssuedInvoices(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        try {
            PagedResponse<IssuedInvoiceItem> response = businessService.getIssuedInvoices(userLoginId, page, size, type, from, to);
            return ResponseEntity.ok(ApiResponse.success(response));
        } catch (RuntimeException e) {
            return ResponseEntity.status(400).body(ApiResponse.error(e.getMessage()));
        }
    }

    @GetMapping("/invoices/received")
    public ResponseEntity<ApiResponse<PagedResponse<ReceivedInvoiceItem>>> getReceivedInvoices(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) Boolean confirmed,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        try {
            PagedResponse<ReceivedInvoiceItem> response = businessService.getReceivedInvoices(userLoginId, page, size, confirmed, from, to);
            return ResponseEntity.ok(ApiResponse.success(response));
        } catch (RuntimeException e) {
            return ResponseEntity.status(400).body(ApiResponse.error(e.getMessage()));
        }
    }

    @PostMapping("/invoices")
    public ResponseEntity<ApiResponse<CreateInvoiceResponse>> createInvoice(
            @Valid @RequestBody CreateInvoiceRequest request,
            HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        try {
            CreateInvoiceResponse response = businessService.createInvoice(userLoginId, request);
            return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
        } catch (RuntimeException e) {
            return ResponseEntity.status(400).body(ApiResponse.error(e.getMessage()));
        }
    }

    @PutMapping("/invoices/received/{id}/confirm")
    public ResponseEntity<ApiResponse<ConfirmInvoiceResponse>> confirmInvoice(
            @PathVariable Long id,
            HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        try {
            ConfirmInvoiceResponse response = businessService.confirmInvoice(userLoginId, id);
            return ResponseEntity.ok(ApiResponse.success(response));
        } catch (RuntimeException e) {
            HttpStatus status = HttpStatus.BAD_REQUEST;
            if (e.getMessage().contains("찾을 수 없습니다")) {
                status = HttpStatus.NOT_FOUND;
            } else if (e.getMessage().contains("권한이 없습니다")) {
                status = HttpStatus.FORBIDDEN;
            }
            return ResponseEntity.status(status).body(ApiResponse.error(e.getMessage()));
        }
    }

    @GetMapping("/invoice-type-stats")
    public ResponseEntity<ApiResponse<List<InvoiceTypeStat>>> getInvoiceTypeStats(HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        List<InvoiceTypeStat> response = businessService.getInvoiceTypeStats(userLoginId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
