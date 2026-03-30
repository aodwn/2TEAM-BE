package com.hometax.hometax_be.controller;

import com.hometax.hometax_be.dto.ApiResponse;
import com.hometax.hometax_be.dto.PagedResponse;
import com.hometax.hometax_be.dto.notice.NoticeDetailResponse;
import com.hometax.hometax_be.dto.notice.NoticeListItem;
import com.hometax.hometax_be.service.NoticeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/notices")
@RequiredArgsConstructor
public class NoticeController {

    private final NoticeService noticeService;

    @GetMapping
    public ResponseEntity<ApiResponse<PagedResponse<NoticeListItem>>> getNotices(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String badge) {

        PagedResponse<NoticeListItem> response = noticeService.getNotices(page, size, badge);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<NoticeDetailResponse>> getNotice(
            @PathVariable Long id) {

        NoticeDetailResponse response = noticeService.getNotice(id);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
