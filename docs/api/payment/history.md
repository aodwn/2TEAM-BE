# 납부/신고 이력 목록 — GET /api/v1/payment/history

## 개요

사용자의 납부/신고 완료 이력을 페이지네이션으로 반환합니다. `type` 파라미터로 납부/신고 구분 가능합니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `payment_histories` | 납부/신고 이력, `acted_at DESC` 정렬 |

---

## 필요한 DTO 클래스

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentHistoryItem {

    private Long id;
    private String date;        // "YYYY-MM-DD" (acted_at)
    private String badge;       // "new" | "import" | "default"
    private String badgeLabel;  // "납부", "신고"
    private String name;        // 세금 종류명 (tax_name)
    private Long amount;        // nullable — status="신고완료"인 경우 null
    private String status;      // "납부완료" | "신고완료"
}
```

페이지네이션 래퍼: `PagedResponse<PaymentHistoryItem>`

---

## 컨트롤러 메서드 시그니처

```java
@GetMapping("/history")
public ResponseEntity<ApiResponse<PagedResponse<PaymentHistoryItem>>> getHistory(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "10") int size,
        @RequestParam(required = false) String type,
        @AuthenticationPrincipal UserDetails userDetails) {

    Long userId = resolveUserId(userDetails);
    PagedResponse<PaymentHistoryItem> response = paymentService.getHistory(userId, page, size, type);
    return ResponseEntity.ok(ApiResponse.success(response));
}
```

---

## 서비스 레이어 책임

```java
public PagedResponse<PaymentHistoryItem> getHistory(Long userId, int page, int size, String type);
```

1. `Pageable pageable = PageRequest.of(page, size, Sort.by("actedAt").descending())`
2. `type` 분기:
   - null: `paymentHistoryRepository.findAllByUserId(userId, pageable)`
   - 값 있음: `paymentHistoryRepository.findAllByUserIdAndPaymentType(userId, type, pageable)`
3. `Page<PaymentHistory>` → `PagedResponse<PaymentHistoryItem>` 변환
4. 반환

---

## 리포지토리

```java
// PaymentHistoryRepository.java
public interface PaymentHistoryRepository extends JpaRepository<PaymentHistory, Long> {

    Page<PaymentHistory> findAllByUserId(Long userId, Pageable pageable);

    Page<PaymentHistory> findAllByUserIdAndPaymentType(Long userId, String paymentType, Pageable pageable);
}
```

Entity 매핑:
- `paymentType` → `@Column(name = "payment_type")`
- `taxName` → `@Column(name = "tax_name")`
- `actedAt` → `@Column(name = "acted_at")`, `LocalDate` 타입
- `amount` → `Long` 타입 (박싱, nullable)

---

## 핵심 주의사항

1. **`amount` 필드는 박싱 `Long` 타입**: `payment_histories.amount` 컬럼은 NULL 허용입니다. `status = "신고완료"`인 경우 null입니다. Entity와 DTO 모두 `Long` (박싱 타입)으로 선언하세요.

2. **`type` 파라미터 값**: `"납부"` 또는 `"신고"`. DB의 `payment_type` ENUM 값(`'납부'`, `'신고'`)과 일치하므로 직접 사용 가능합니다.

3. **Spring Data `Page<T>` 직접 반환 금지**: `PagedResponse<T>`로 변환하여 반환하세요.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
