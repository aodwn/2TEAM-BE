# 세금계산서 발급 — POST /api/v1/business/invoices

## 개요

전자세금계산서를 발급합니다. 새 리소스를 생성하므로 **HTTP 201**을 반환합니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 201 Created

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `tax_invoices` | `direction = 'issued'` 신규 행 생성 |

---

## 필요한 DTO 클래스

### Request DTO

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateInvoiceRequest {

    @NotBlank(message = "세금계산서 유형을 선택해주세요.")
    private String type;                // "일반" | "영세율" | "수정"

    private String receiverBusinessNo;  // nullable — 사업자등록번호

    @NotBlank(message = "수신자 상호를 입력해주세요.")
    private String receiverName;

    @NotNull(message = "공급가액을 입력해주세요.")
    @Min(value = 0, message = "공급가액은 0 이상이어야 합니다.")
    private Long supplyAmount;

    @NotNull(message = "세액을 입력해주세요.")
    @Min(value = 0, message = "세액은 0 이상이어야 합니다.")
    private Long taxAmount;

    private String itemName;            // nullable — 품목명

    @NotBlank(message = "발급일을 입력해주세요.")
    private String issuedAt;            // "YYYY-MM-DD"
}
```

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateInvoiceResponse {

    private String invoiceId;   // "INV-YYYY-NNNNNN" 형식
    private String issuedAt;    // ISO 8601: "YYYY-MM-DDTHH:mm:ss" (생성 시각)
    private String status;      // "전송완료"
}
```

---

## 컨트롤러 메서드 시그니처

```java
@PostMapping("/invoices")
public ResponseEntity<ApiResponse<CreateInvoiceResponse>> createInvoice(
        @Valid @RequestBody CreateInvoiceRequest request,
        @AuthenticationPrincipal UserDetails userDetails) {

    Long userId = resolveUserId(userDetails);
    CreateInvoiceResponse response = businessService.createInvoice(userId, request);
    return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
}
```

---

## 서비스 레이어 책임

```java
@Transactional
public CreateInvoiceResponse createInvoice(Long userId, CreateInvoiceRequest request);
```

1. `type` 값 검증: `"일반"`, `"영세율"`, `"수정"` 외 값 → `"유효하지 않은 세금계산서 유형입니다."` 메시지로 400 예외 발생
2. `invoiceDate` 파싱: `LocalDate.parse(request.getIssuedAt())`
3. `invoiceId` 생성: `"INV-" + Year.now() + "-" + String.format("%06d", nextSequence)`
4. `TaxInvoice` Entity 생성 및 저장:
   - `userId`, `invoiceNo = invoiceId`, `direction = "issued"`, `invoiceType = request.getType()`
   - `counterpartBusinessNo = request.getReceiverBusinessNo()`, `counterpartName = request.getReceiverName()`
   - `supplyAmount = request.getSupplyAmount()`, `taxAmount = request.getTaxAmount()`
   - `itemName = request.getItemName()`
   - `transmitted = true` (발급 즉시 전송 완료로 처리)
   - `confirmed = false`
   - `invoiceDate = invoiceDate`
5. `CreateInvoiceResponse` 반환:
   - `issuedAt = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)`

---

## 리포지토리

```java
// TaxInvoiceRepository.java
// save(entity): JpaRepository 기본 제공
// invoice_no는 @Column(unique = true) 설정
```

Entity 매핑:
- `invoiceNo` → `@Column(name = "invoice_no", unique = true)`
- `invoiceType` → `@Column(name = "invoice_type")`
- `counterpartBusinessNo` → `@Column(name = "counterpart_business_no")`
- `counterpartName` → `@Column(name = "counterpart_name")`
- `supplyAmount` → `@Column(name = "supply_amount")`
- `taxAmount` → `@Column(name = "tax_amount")`
- `itemName` → `@Column(name = "item_name")`
- `invoiceDate` → `@Column(name = "invoice_date")`, `LocalDate` 타입

---

## 핵심 주의사항

1. **HTTP 201 반환**: `ResponseEntity.status(HttpStatus.CREATED).body(...)` 사용.

2. **`supplyAmount`와 `taxAmount`는 `Long`**: `@Min(0)` 검증 시 `@Min`은 `Long`에도 적용됩니다.

3. **`issuedAt` 필드명 중의성**: Request의 `issuedAt`은 날짜(`"YYYY-MM-DD"`)이고, Response의 `issuedAt`은 생성 시각(ISO 8601 datetime)입니다. 같은 필드명이지만 타입이 다릅니다. `api.md` 명세를 확인하여 일치시키세요.

4. **`transmitted = true` 초기값**: 발급 즉시 국세청 전송 완료로 처리합니다. 실제 전송 API 연동 시 false로 시작하여 전송 후 true로 변경하는 방식으로 수정할 수 있습니다.

5. **`invoiceId` 중복 방지**: `invoice_no` 컬럼은 UNIQUE. `@Transactional`로 보호하거나 DB 시퀀스 활용.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| 필수 필드 누락 | 400 | false | 각 필드별 메시지 |
| 유효하지 않은 `type` 값 | 400 | false | `"유효하지 않은 세금계산서 유형입니다."` |
| 날짜 형식 오류 | 400 | false | `"발급일 형식이 올바르지 않습니다. (YYYY-MM-DD)"` |
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
