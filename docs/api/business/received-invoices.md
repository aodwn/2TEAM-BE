# 수신 세금계산서 목록 — GET /api/v1/business/invoices/received

## 개요

사용자가 수신한 세금계산서 목록을 페이지네이션으로 반환합니다. 확인 여부와 날짜 범위로 필터링 가능합니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `tax_invoices` | `direction = 'received'` 목록, `invoice_date DESC` 정렬 |

---

## 필요한 DTO 클래스

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReceivedInvoiceItem {

    private Long id;
    private String receivedAt;      // "YYYY-MM-DD" (invoice_date)
    private String badge;           // "default"(일반) | "new"(영세율) | "import"(수정)
    private String badgeLabel;      // "일반", "영세율", "수정"
    private String supplierName;    // counterpart_name
    private Long supplyAmount;      // 공급가액 (원)
    private Long taxAmount;         // 세액 (원)
    private Boolean confirmed;      // 확인 여부
}
```

페이지네이션 래퍼: `PagedResponse<ReceivedInvoiceItem>`

---

## 컨트롤러 메서드 시그니처

```java
@GetMapping("/invoices/received")
public ResponseEntity<ApiResponse<PagedResponse<ReceivedInvoiceItem>>> getReceivedInvoices(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "10") int size,
        @RequestParam(required = false) Boolean confirmed,
        @RequestParam(required = false) String from,
        @RequestParam(required = false) String to,
        @AuthenticationPrincipal UserDetails userDetails) {

    Long userId = resolveUserId(userDetails);
    PagedResponse<ReceivedInvoiceItem> response = businessService.getReceivedInvoices(userId, page, size, confirmed, from, to);
    return ResponseEntity.ok(ApiResponse.success(response));
}
```

---

## 서비스 레이어 책임

```java
public PagedResponse<ReceivedInvoiceItem> getReceivedInvoices(Long userId, int page, int size, Boolean confirmed, String fromStr, String toStr);
```

1. `Pageable pageable = PageRequest.of(page, size, Sort.by("invoiceDate").descending())`
2. 날짜 파싱 (issued-invoices.md와 동일)
3. 동적 쿼리 (JPA Specification):
   - `WHERE user_id = :userId AND direction = 'received'`
   - `AND confirmed = :confirmed` (confirmed != null인 경우)
   - `AND invoice_date >= :from` (from != null인 경우)
   - `AND invoice_date <= :to` (to != null인 경우)
4. Entity → DTO 변환:
   - `badge` 매핑: `issued-invoices.md`와 동일 (`'일반'` → `"default"`, `'영세율'` → `"new"`, `'수정'` → `"import"`)
   - `supplierName = entity.getCounterpartName()`
   - `receivedAt = entity.getInvoiceDate().toString()`
   - `confirmed = entity.getConfirmed()`
5. `PagedResponse<ReceivedInvoiceItem>` 반환

---

## 리포지토리

`JpaSpecificationExecutor<TaxInvoice>`를 활용합니다 (`issued-invoices.md` 참조).

```java
// TaxInvoiceSpecification.java에 수신용 메서드 추가
public static Specification<TaxInvoice> forReceivedList(
        Long userId, Boolean confirmed, LocalDate from, LocalDate to) {
    return (root, query, cb) -> {
        List<Predicate> predicates = new ArrayList<>();
        predicates.add(cb.equal(root.get("userId"), userId));
        predicates.add(cb.equal(root.get("direction"), "received"));
        if (confirmed != null) predicates.add(cb.equal(root.get("confirmed"), confirmed));
        if (from != null) predicates.add(cb.greaterThanOrEqualTo(root.get("invoiceDate"), from));
        if (to != null) predicates.add(cb.lessThanOrEqualTo(root.get("invoiceDate"), to));
        return cb.and(predicates.toArray(new Predicate[0]));
    };
}
```

---

## 핵심 주의사항

1. **`confirmed` 파라미터는 `Boolean` (박싱 타입)**: `null`이 가능해야 전체 조회가 됩니다. `boolean` (원시 타입) 사용 시 null이 `false`로 처리됩니다. `@RequestParam(required = false) Boolean confirmed`로 선언하세요.

2. **발급 목록과 `badge` 매핑 로직 공유**: `issued-invoices.md`와 동일한 매핑 로직입니다. `TaxInvoiceMapper` 유틸리티 메서드로 추출하면 중복을 줄일 수 있습니다.

3. **`status` 필드 없음**: 수신 세금계산서 응답에는 `status` 필드가 없습니다. `confirmed` Boolean 필드로 대신합니다. `issued-invoices.md`의 DTO와 다르니 주의하세요.

4. **Spring Data `Page<T>` 직접 반환 금지**.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| 날짜 형식 오류 | 400 | false | `"날짜 형식이 올바르지 않습니다. (YYYY-MM-DD)"` |
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
