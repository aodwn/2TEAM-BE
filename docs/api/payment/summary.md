# 신고/납부 요약 — GET /api/v1/payment/summary

## 개요

신고/납부 화면의 요약 카드 3개 데이터를 반환합니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `payment_schedules` | 기한 임박 건수, 납부 예정 세액 집계 |
| `payment_histories` | 이번 달 납부 완료 건수 집계 |

---

## 필요한 DTO 클래스

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentSummaryResponse {

    private int upcomingDeadlineCount;  // 신고 기한 임박 건수
    private Long amountDue;             // 납부 예정 세액 합계 (원)
    private int completedThisMonth;     // 이번 달 납부 완료 건수
}
```

---

## 컨트롤러 메서드 시그니처

```java
@RestController
@RequestMapping("/api/v1/payment")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<PaymentSummaryResponse>> getSummary(
            @AuthenticationPrincipal UserDetails userDetails) {

        Long userId = resolveUserId(userDetails);
        PaymentSummaryResponse response = paymentService.getSummary(userId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
```

---

## 서비스 레이어 책임

```java
public PaymentSummaryResponse getSummary(Long userId);
```

1. `paymentScheduleRepository.countUpcomingDeadlines(userId, LocalDate.now().plusDays(7))`
   → `is_paid = false` AND `deadline <= 7일 후` 건수
2. `paymentScheduleRepository.sumAmountDue(userId)`
   → `is_paid = false`인 전체 `amount` 합계, null이면 `0L` 사용
3. `paymentHistoryRepository.countCompletedThisMonth(userId, monthStart, monthEnd)`
   → 이번 달 `acted_at` 기준 납부 완료 건수
4. `PaymentSummaryResponse` 빌드 후 반환

---

## 리포지토리

```java
// PaymentScheduleRepository.java
@Query("SELECT COUNT(p) FROM PaymentSchedule p WHERE p.userId = :userId AND p.isPaid = false AND p.deadline <= :deadline")
int countUpcomingDeadlines(@Param("userId") Long userId, @Param("deadline") LocalDate deadline);

@Query("SELECT COALESCE(SUM(p.amount), 0) FROM PaymentSchedule p WHERE p.userId = :userId AND p.isPaid = false AND p.amount IS NOT NULL")
Long sumAmountDue(@Param("userId") Long userId);

// PaymentHistoryRepository.java
@Query("SELECT COUNT(h) FROM PaymentHistory h WHERE h.userId = :userId AND h.actedAt BETWEEN :from AND :to")
int countCompletedThisMonth(@Param("userId") Long userId, @Param("from") LocalDate from, @Param("to") LocalDate to);
```

---

## 핵심 주의사항

1. **`amountDue`는 `Long`, null 반환 금지**: SUM 결과가 없으면 `COALESCE` 또는 서비스에서 `null` → `0L` 처리를 해야 합니다.

2. **`completedThisMonth`는 `int`**: `Long`이 아닌 `int`로 반환합니다.

3. **대시보드 summary와 중복 로직**: `upcomingDeadlineCount`, `amountDue` 계산 로직은 `dashboard/summary`와 유사합니다. 동일한 Repository 메서드를 재사용할 수 있습니다.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
