# 세금계산서 유형별 통계 — GET /api/v1/business/invoice-type-stats

## 개요

발급한 세금계산서를 유형별로 집계하여 반환합니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `tax_invoices` | `direction = 'issued'` 유형별 건수, 미전송 건수 집계 |

---

## 필요한 DTO 클래스

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceTypeStat {

    private String type;    // "일반과세" | "영세율" | "수정발급" | "미전송"
    private int count;
}
```

---

## 컨트롤러 메서드 시그니처

```java
@GetMapping("/invoice-type-stats")
public ResponseEntity<ApiResponse<List<InvoiceTypeStat>>> getInvoiceTypeStats(
        @AuthenticationPrincipal UserDetails userDetails) {

    Long userId = resolveUserId(userDetails);
    List<InvoiceTypeStat> response = businessService.getInvoiceTypeStats(userId);
    return ResponseEntity.ok(ApiResponse.success(response));
}
```

---

## 서비스 레이어 책임

```java
public List<InvoiceTypeStat> getInvoiceTypeStats(Long userId);
```

1. `taxInvoiceRepository.countByUserIdAndDirectionGroupByInvoiceType(userId, "issued")` 로 유형별 건수 조회
   → Map 또는 Projection으로 반환: `{일반: N, 영세율: N, 수정: N}`
2. `taxInvoiceRepository.countUntransmitted(userId)` 로 미전송 건수 조회
3. DB `invoice_type` 값을 응답 `type` 레이블로 매핑:
   - `"일반"` → `"일반과세"`
   - `"영세율"` → `"영세율"` (변경 없음)
   - `"수정"` → `"수정발급"`
4. 4개 항목 고정 순서로 리스트 구성:
   - `[{일반과세, N}, {영세율, N}, {수정발급, N}, {미전송, N}]`
5. 반환

---

## 리포지토리

```java
// TaxInvoiceRepository.java

// Projection 인터페이스 정의
public interface InvoiceTypeCount {
    String getInvoiceType();
    int getCount();
}

@Query("SELECT t.invoiceType AS invoiceType, COUNT(t) AS count FROM TaxInvoice t WHERE t.userId = :userId AND t.direction = :direction GROUP BY t.invoiceType")
List<InvoiceTypeCount> countByUserIdAndDirectionGroupByInvoiceType(
    @Param("userId") Long userId,
    @Param("direction") String direction);

// countUntransmitted는 summary.md의 메서드 재사용
```

---

## 핵심 주의사항

1. **레이블 매핑 필수**: DB의 `invoice_type` ENUM 값(`'일반'`, `'영세율'`, `'수정'`)과 응답의 `type` 값(`"일반과세"`, `"영세율"`, `"수정발급"`)이 다릅니다. 서비스에서 명시적으로 매핑해야 합니다.

2. **`"미전송"`은 별도 집계**: `invoice_type` ENUM에 없는 값입니다. `transmitted = false`인 발급 건수를 별도 쿼리로 집계하여 4번째 항목으로 추가합니다.

3. **결과 없는 유형도 포함**: 특정 유형이 없어도 `count = 0`으로 4개 항목을 모두 반환합니다. GROUP BY 결과에 없는 유형은 서비스에서 `0`으로 채워야 합니다.

4. **`direction = 'issued'` 조건 필수**: 수신 세금계산서를 포함하면 집계가 잘못됩니다.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
