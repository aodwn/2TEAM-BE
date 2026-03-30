# 사업장/전자세금계산서 요약 — GET /api/v1/business/summary

## 개요

사업장/전자세금계산서 화면의 요약 카드 3개 데이터를 반환합니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `tax_invoices` | 이번 달 발급 건수, 미전송 건수, 이번 달 매출 합계 집계 (`direction = 'issued'`) |

---

## 필요한 DTO 클래스

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BusinessSummaryResponse {

    private int issuedThisMonth;        // 이번 달 발급 건수
    private int untransmittedCount;     // 미전송 건수
    private Long salesThisMonth;        // 이번 달 매출 합계 (원)
}
```

---

## 컨트롤러 메서드 시그니처

```java
@RestController
@RequestMapping("/api/v1/business")
@RequiredArgsConstructor
public class BusinessController {

    private final BusinessService businessService;

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<BusinessSummaryResponse>> getSummary(
            @AuthenticationPrincipal UserDetails userDetails) {

        Long userId = resolveUserId(userDetails);
        BusinessSummaryResponse response = businessService.getSummary(userId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
```

---

## 서비스 레이어 책임

```java
public BusinessSummaryResponse getSummary(Long userId);
```

1. `taxInvoiceRepository.countIssuedThisMonth(userId, monthStart, monthEnd)`
   → `direction = 'issued'` AND `invoice_date` 이번 달 내 건수
2. `taxInvoiceRepository.countUntransmitted(userId)`
   → `direction = 'issued'` AND `transmitted = false` 건수
3. `taxInvoiceRepository.sumSalesThisMonth(userId, monthStart, monthEnd)`
   → `direction = 'issued'`의 `supply_amount` 합계, null이면 `0L`
4. `BusinessSummaryResponse` 빌드 후 반환

---

## 리포지토리

```java
// TaxInvoiceRepository.java
@Query("SELECT COUNT(t) FROM TaxInvoice t WHERE t.userId = :userId AND t.direction = 'issued' AND t.invoiceDate BETWEEN :from AND :to")
int countIssuedThisMonth(@Param("userId") Long userId, @Param("from") LocalDate from, @Param("to") LocalDate to);

@Query("SELECT COUNT(t) FROM TaxInvoice t WHERE t.userId = :userId AND t.direction = 'issued' AND t.transmitted = false")
int countUntransmitted(@Param("userId") Long userId);

@Query("SELECT COALESCE(SUM(t.supplyAmount), 0) FROM TaxInvoice t WHERE t.userId = :userId AND t.direction = 'issued' AND t.invoiceDate BETWEEN :from AND :to")
Long sumSalesThisMonth(@Param("userId") Long userId, @Param("from") LocalDate from, @Param("to") LocalDate to);
```

---

## 핵심 주의사항

1. **`salesThisMonth`는 `Long`, null 반환 금지**: SUM 결과 없을 때 `COALESCE(SUM(...), 0)` 또는 null → `0L` 처리.

2. **`direction` 값**: `tax_invoices` 테이블은 발급(`'issued'`)과 수신(`'received'`)을 함께 저장합니다. 모든 쿼리에서 `direction = 'issued'` 조건을 반드시 포함하세요.

3. **`issuedThisMonth`와 `untransmittedCount`는 `int`**: `Long`이 아닌 `int`로 반환합니다.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
