# 납부/신고 예정 목록 — GET /api/v1/payment/schedule

## 개요

미납 상태인 납부/신고 예정 항목 전체를 반환합니다. 페이지네이션 없이 전체 리스트를 반환합니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `payment_schedules` | `is_paid = false` 항목, `deadline ASC` 정렬 |

---

## 필요한 DTO 클래스

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentScheduleItem {

    private Long id;
    private String badge;       // "new" | "import" | "default"
    private String badgeLabel;  // "환급예정", "기한임박", "예정"
    private String name;        // 세금 종류명 (tax_name)
    private String period;      // 과세 기간 (tax_period)
    private String deadline;    // "YYYY-MM-DD"
    private Long amount;        // nullable — badge="new"(환급예정)인 경우 null
}
```

---

## 컨트롤러 메서드 시그니처

```java
@GetMapping("/schedule")
public ResponseEntity<ApiResponse<List<PaymentScheduleItem>>> getSchedule(
        @AuthenticationPrincipal UserDetails userDetails) {

    Long userId = resolveUserId(userDetails);
    List<PaymentScheduleItem> response = paymentService.getSchedule(userId);
    return ResponseEntity.ok(ApiResponse.success(response));
}
```

---

## 서비스 레이어 책임

```java
public List<PaymentScheduleItem> getSchedule(Long userId);
```

1. `paymentScheduleRepository.findByUserIdAndIsPaidFalseOrderByDeadlineAsc(userId)`
2. Entity 리스트 → `PaymentScheduleItem` 리스트 변환:
   - `deadline = schedule.getDeadline().toString()` (LocalDate → "YYYY-MM-DD")
   - `amount`: `schedule.getAmount()` 그대로 사용 (null이면 응답에서 자동 생략)
3. 반환

---

## 리포지토리

```java
// PaymentScheduleRepository.java
List<PaymentSchedule> findByUserIdAndIsPaidFalseOrderByDeadlineAsc(Long userId);
```

Entity 매핑:
- `isPaid` → `@Column(name = "is_paid")`
- `taxName` → `@Column(name = "tax_name")`
- `taxPeriod` → `@Column(name = "tax_period")`
- `amount` → `Long` 타입 (박싱, nullable)

---

## 핵심 주의사항

1. **`amount` 필드는 박싱 `Long` 타입**: `payment_schedules.amount` 컬럼은 NULL 허용입니다. Java Entity와 DTO 모두 `Long` (박싱 타입)으로 선언해야 합니다. `long` (원시 타입)을 사용하면 null을 표현할 수 없습니다.

2. **`non_null` 설정과 null amount**: `amount`가 null이면 `non_null` 설정에 의해 응답 JSON에서 `amount` 키 자체가 생략됩니다. 이것이 프론트엔드 계약에서 환급예정(`badge="new"`)인 경우의 올바른 동작입니다.

3. **페이지네이션 없음**: 이 엔드포인트는 페이지 파라미터 없이 전체 미납 목록을 반환합니다. `List<T>`를 반환하며, `PagedResponse`를 사용하지 않습니다.

4. **`badge`와 `badgeLabel` DB 저장값 그대로 사용**: DB에 `badge`, `badge_label` 컬럼이 있으므로 추가 매핑 없이 그대로 반환합니다.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
