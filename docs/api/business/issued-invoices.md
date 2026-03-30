# 발급 세금계산서 목록 — GET /api/v1/business/invoices/issued

## 개요

사용자가 발급한 세금계산서 목록을 페이지네이션으로 반환합니다. 유형과 날짜 범위로 필터링 가능합니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `tax_invoices` | `direction = 'issued'` 목록, `invoice_date DESC` 정렬 |

---

## 필요한 DTO 클래스

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IssuedInvoiceItem {

    private Long id;
    private String issuedAt;        // "YYYY-MM-DD" (invoice_date)
    private String badge;           // "default"(일반) | "new"(영세율) | "import"(수정)
    private String badgeLabel;      // "일반", "영세율", "수정"
    private String receiverName;    // counterpart_name
    private Long supplyAmount;      // 공급가액 (원)
    private Long taxAmount;         // 세액 (원)
    private String status;          // "전송완료"
}
```

페이지네이션 래퍼: `PagedResponse<IssuedInvoiceItem>`

---

## 컨트롤러 메서드 시그니처

```java
@GetMapping("/invoices/issued")
public ResponseEntity<ApiResponse<PagedResponse<IssuedInvoiceItem>>> getIssuedInvoices(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "10") int size,
        @RequestParam(required = false) String type,
        @RequestParam(required = false) String from,
        @RequestParam(required = false) String to,
        @AuthenticationPrincipal UserDetails userDetails) {

    Long userId = resolveUserId(userDetails);
    PagedResponse<IssuedInvoiceItem> response = businessService.getIssuedInvoices(userId, page, size, type, from, to);
    return ResponseEntity.ok(ApiResponse.success(response));
}
```

---

## 서비스 레이어 책임

```java
public PagedResponse<IssuedInvoiceItem> getIssuedInvoices(Long userId, int page, int size, String type, String fromStr, String toStr);
```

1. `Pageable pageable = PageRequest.of(page, size, Sort.by("invoiceDate").descending())`
2. 날짜 파싱:
   - `fromStr != null` → `LocalDate.parse(fromStr)`
   - `toStr != null` → `LocalDate.parse(toStr)`
3. 동적 쿼리 (JPA Specification 또는 JPQL):
   - `WHERE user_id = :userId AND direction = 'issued'`
   - `AND invoice_type = :type` (type != null인 경우)
   - `AND invoice_date >= :from` (from != null인 경우)
   - `AND invoice_date <= :to` (to != null인 경우)
4. Entity → DTO 변환:
   - `badge` 매핑: `'일반'` → `"default"`, `'영세율'` → `"new"`, `'수정'` → `"import"`
   - `badgeLabel = entity.getInvoiceType()` (DB 값 그대로)
   - `receiverName = entity.getCounterpartName()`
   - `issuedAt = entity.getInvoiceDate().toString()`
   - `status = entity.getTransmitted() ? "전송완료" : "미전송"` (현재 스펙 기준 "전송완료"만 존재)
5. `PagedResponse<IssuedInvoiceItem>` 반환

---

## 리포지토리

동적 쿼리를 위해 JPA `Specification` 사용을 권장합니다:

```java
// TaxInvoiceRepository.java
public interface TaxInvoiceRepository extends JpaRepository<TaxInvoice, Long>,
        JpaSpecificationExecutor<TaxInvoice> {
}

// TaxInvoiceSpecification.java
public class TaxInvoiceSpecification {

    public static Specification<TaxInvoice> forIssuedList(
            Long userId, String type, LocalDate from, LocalDate to) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("userId"), userId));
            predicates.add(cb.equal(root.get("direction"), "issued"));
            if (type != null) predicates.add(cb.equal(root.get("invoiceType"), type));
            if (from != null) predicates.add(cb.greaterThanOrEqualTo(root.get("invoiceDate"), from));
            if (to != null) predicates.add(cb.lessThanOrEqualTo(root.get("invoiceDate"), to));
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
```

---

## 핵심 주의사항

1. **badge 매핑은 서비스에서 처리**: DB의 `invoice_type` 값과 응답의 `badge` 값이 다릅니다.
   - `'일반'` → `badge: "default"`
   - `'영세율'` → `badge: "new"`
   - `'수정'` → `badge: "import"`

2. **동적 쿼리**: `type`, `from`, `to` 파라미터가 모두 optional입니다. JPA `Specification`이 가장 깔끔한 방법입니다.

3. **날짜 파라미터는 `String`으로 받아 파싱**: `@RequestParam` 에 `LocalDate`를 직접 사용할 수도 있지만, 형식 오류 시 Spring의 기본 오류 메시지가 한국어가 아닙니다. `String`으로 받아 서비스/컨트롤러에서 파싱하면 한국어 오류 처리가 용이합니다.

4. **Spring Data `Page<T>` 직접 반환 금지**.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| 날짜 형식 오류 | 400 | false | `"날짜 형식이 올바르지 않습니다. (YYYY-MM-DD)"` |
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
