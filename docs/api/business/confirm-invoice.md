# 수신 세금계산서 확인 — PUT /api/v1/business/invoices/received/{id}/confirm

## 개요

수신한 세금계산서를 확인 처리합니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `tax_invoices` | `confirmed = true`, `confirmed_at` 업데이트 |

---

## 필요한 DTO 클래스

### Request DTO

없음. Request body 없이 Path variable만 사용합니다.

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConfirmInvoiceResponse {

    private Long id;
    private Boolean confirmed;      // 항상 true
    private String confirmedAt;     // ISO 8601: "YYYY-MM-DDTHH:mm:ss"
}
```

---

## 컨트롤러 메서드 시그니처

```java
@PutMapping("/invoices/received/{id}/confirm")
public ResponseEntity<ApiResponse<ConfirmInvoiceResponse>> confirmInvoice(
        @PathVariable Long id,
        @AuthenticationPrincipal UserDetails userDetails) {

    Long userId = resolveUserId(userDetails);
    ConfirmInvoiceResponse response = businessService.confirmInvoice(userId, id);
    return ResponseEntity.ok(ApiResponse.success(response));
}
```

---

## 서비스 레이어 책임

```java
@Transactional
public ConfirmInvoiceResponse confirmInvoice(Long userId, Long invoiceId);
```

1. `taxInvoiceRepository.findById(invoiceId)` 조회
   - 없으면 → `"세금계산서를 찾을 수 없습니다."` 메시지로 404 예외 발생
2. **방향 검증**: `invoice.getDirection().equals("received")` 확인
   - 발급 세금계산서이면 → `"수신 세금계산서만 확인 처리할 수 있습니다."` 메시지로 400 예외 발생
3. **소유권 검사**: `invoice.getUserId().equals(userId)` 확인
   - 불일치 → `"접근 권한이 없습니다."` 메시지로 403 예외 발생
4. 이미 확인된 경우 처리 (멱등성):
   - `invoice.getConfirmed() == true`이면 현재 상태 그대로 응답 반환 (오류 반환 또는 현재 데이터 그대로 반환 중 팀 정책에 따라 결정)
5. `invoice.setConfirmed(true)`, `invoice.setConfirmedAt(LocalDateTime.now())` 후 저장
6. `ConfirmInvoiceResponse` 반환:
   - `confirmedAt = invoice.getConfirmedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)`

---

## 리포지토리

```java
// TaxInvoiceRepository.java
// findById(Long id): JpaRepository 기본 제공

// Entity 매핑
// confirmedAt → @Column(name = "confirmed_at"), LocalDateTime 타입 (nullable)
```

---

## 핵심 주의사항

1. **소유권 검사 필수**: 다른 사용자의 `id`를 전달해도 처리되지 않아야 합니다. `invoice.getUserId().equals(userId)` 검증을 반드시 수행하세요. 이것은 보안상 중요합니다.

2. **`direction = 'received'` 검증**: 발급 세금계산서에 대해 이 API가 호출되면 400을 반환합니다. `/received/` 경로에서만 호출되지만, 서비스 레이어에서도 검증하는 것이 안전합니다.

3. **멱등성 처리**: 이미 확인된 세금계산서에 다시 확인 요청이 오는 경우의 처리를 명확히 하세요. 오류를 반환하거나, 현재 상태를 그대로 반환하는 방법 중 선택합니다.

4. **`confirmedAt` 타입**: `tax_invoices.confirmed_at` 컬럼은 `TIMESTAMPTZ` (nullable)입니다. JPA Entity에서 `LocalDateTime` (박싱 불필요)으로 매핑하고, `@Column(nullable = true)`로 설정합니다.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| 존재하지 않는 ID | 404 | false | `"세금계산서를 찾을 수 없습니다."` |
| 발급 세금계산서에 확인 요청 | 400 | false | `"수신 세금계산서만 확인 처리할 수 있습니다."` |
| 다른 사용자의 세금계산서 | 403 | false | `"접근 권한이 없습니다."` |
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
