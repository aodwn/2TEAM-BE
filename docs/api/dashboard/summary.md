# 대시보드 요약 — GET /api/v1/dashboard/summary

## 개요

대시보드 상단의 요약 카드 3개 데이터를 반환합니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `payment_schedules` | 신고 기한 임박 건수, 납부 예정 세액 집계 |
| `tax_invoices` | 미확인 전자세금계산서 건수 집계 |

---

## 필요한 DTO 클래스

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardSummaryResponse {

    private int upcomingDeadlineCount;  // 신고 기한 임박 건수
    private Long amountDue;             // 납부 예정 세액 합계 (원)
    private int unconfirmedNoticeCount; // 미확인 전자고지 건수
}
```

---

## 컨트롤러 메서드 시그니처

```java
@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<DashboardSummaryResponse>> getSummary(
            @AuthenticationPrincipal UserDetails userDetails) {

        Long userId = resolveUserId(userDetails);
        DashboardSummaryResponse response = dashboardService.getSummary(userId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
```

---

## 서비스 레이어 책임

```java
public DashboardSummaryResponse getSummary(Long userId);
```

1. `paymentScheduleRepository.countUpcomingDeadlines(userId, LocalDate.now().plusDays(7))`
   → `is_paid = false` AND `deadline <= 7일 후` 인 건수
2. `paymentScheduleRepository.sumAmountDue(userId)`
   → `is_paid = false`인 `amount` 합계. 결과가 null이면 `0L` 사용
3. `taxInvoiceRepository.countUnconfirmedReceived(userId)`
   → `direction = 'received'` AND `confirmed = false` 인 건수
4. `DashboardSummaryResponse` 빌드 후 반환

---

## 리포지토리

```java
// PaymentScheduleRepository.java
@Query("SELECT COUNT(p) FROM PaymentSchedule p WHERE p.userId = :userId AND p.isPaid = false AND p.deadline <= :deadline")
int countUpcomingDeadlines(@Param("userId") Long userId, @Param("deadline") LocalDate deadline);

@Query("SELECT COALESCE(SUM(p.amount), 0) FROM PaymentSchedule p WHERE p.userId = :userId AND p.isPaid = false AND p.amount IS NOT NULL")
Long sumAmountDue(@Param("userId") Long userId);

// TaxInvoiceRepository.java
@Query("SELECT COUNT(t) FROM TaxInvoice t WHERE t.userId = :userId AND t.direction = 'received' AND t.confirmed = false")
int countUnconfirmedReceived(@Param("userId") Long userId);
```

---

## 핵심 주의사항

1. **`amountDue`는 `Long`, null 반환 금지**: SUM 집계 결과가 없을 때 `null`이 반환될 수 있습니다. `COALESCE(SUM(...), 0)` 또는 서비스에서 `null` 체크 후 `0L`로 대체하세요.

2. **`upcomingDeadlineCount`와 `unconfirmedNoticeCount`는 `int`**: 카운트 값은 `Long`이 아닌 `int`로 반환합니다.

3. **"기한 임박" 기준**: 7일 이내를 기준으로 합니다. 이 기준은 `payment_schedules.badge = 'import'`와 별개로, 실시간 계산으로 처리합니다.

4. **세 번의 DB 쿼리**: 이 엔드포인트는 서로 다른 테이블에서 집계하므로 쿼리가 3개 실행됩니다. 호출 빈도가 높다면 캐싱을 고려하세요.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
