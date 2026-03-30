package com.hometax.hometax_be.controller;

import com.hometax.hometax_be.dto.ApiResponse;
import com.hometax.hometax_be.dto.dashboard.DashboardNoticeItem;
import com.hometax.hometax_be.dto.dashboard.DashboardSummaryResponse;
import com.hometax.hometax_be.service.DashboardService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<DashboardSummaryResponse>> getSummary(HttpSession session) {
        String userLoginId = (String) session.getAttribute("userId");
        if (userLoginId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("세션이 만료되었습니다."));
        }

        DashboardSummaryResponse response = dashboardService.getSummary(userLoginId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/notices")
    public ResponseEntity<ApiResponse<List<DashboardNoticeItem>>> getNotices(
            @RequestParam(defaultValue = "5") int limit) {

        List<DashboardNoticeItem> response = dashboardService.getRecentNotices(limit);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
