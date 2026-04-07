package com.hometax.hometax_be.controller;

import com.hometax.hometax_be.domain.entity.InvoiceAttachment;
import com.hometax.hometax_be.dto.ApiResponse;
import com.hometax.hometax_be.dto.PagedResponse;
import com.hometax.hometax_be.dto.business.*;
import com.hometax.hometax_be.service.BusinessService;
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

    @PostMapping(value = "/invoices", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<CreateInvoiceResponse>> createInvoiceMultipart(
            @ModelAttribute @Valid CreateInvoiceRequest request,
            @RequestPart(value = "attachments", required = false) MultipartFile[] attachments,
            HttpSession session) {
        return handleCreateInvoice(request, attachments, session);
    }

    @PostMapping(value = "/invoices", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<CreateInvoiceResponse>> createInvoiceJson(
            @RequestBody @Valid CreateInvoiceRequest request,
            HttpSession session) {
        return handleCreateInvoice(request, null, session);
    }

    private ResponseEntity<ApiResponse<CreateInvoiceResponse>> handleCreateInvoice(
            CreateInvoiceRequest request, MultipartFile[] attachments, HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        try {
            CreateInvoiceResponse response = businessService.createInvoice(userLoginId, request, attachments);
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

    @GetMapping("/invoices/{id}/attachments")
    public ResponseEntity<ApiResponse<List<InvoiceAttachmentResponse>>> getAttachments(
            @PathVariable Long id,
            HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        try {
            List<InvoiceAttachmentResponse> response = businessService.getAttachments(userLoginId, id);
            return ResponseEntity.ok(ApiResponse.success(response));
        } catch (RuntimeException e) {
            return ResponseEntity.status(400).body(ApiResponse.error(e.getMessage()));
        }
    }

    @GetMapping("/invoices/{id}/attachments/{attachmentId}/download")
    public ResponseEntity<Resource> downloadAttachment(
            @PathVariable Long id,
            @PathVariable Long attachmentId,
            HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).build();
        }

        try {
            Resource resource = businessService.downloadAttachment(userLoginId, id, attachmentId);
            InvoiceAttachment attachment = businessService.getAttachmentEntity(attachmentId);

            String encodedFileName = URLEncoder.encode(attachment.getOriginalFileName(), StandardCharsets.UTF_8).replace("+", "%20");

            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(attachment.getContentType() != null ? attachment.getContentType() : "application/octet-stream"))
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + encodedFileName + "\"; filename*=UTF-8''" + encodedFileName)
                    .header("X-Content-Type-Options", "nosniff")
                    .body(resource);
        } catch (RuntimeException e) {
            return ResponseEntity.status(400).build();
        }
    }
}
