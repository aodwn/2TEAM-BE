# 즉시 납부 처리 — POST /api/v1/payment/pay

## 개요

납부 예정 항목을 즉시 납부 처리합니다. 새 납부 이력 리소스를 생성하므로 **HTTP 201**을 반환합니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 201 Created

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `payment_schedules` | 소유권 확인, `is_paid = true` 업데이트 |
| `payment_histories` | 납부 이력 신규 행 생성 |

---

## 필요한 DTO 클래스

### Request DTO

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PayRequest {

    @NotNull(message = "납부 예정 ID를 입력해주세요.")
    private Long scheduleId;

    @NotBlank(message = "납부 수단을 선택해주세요.")
    private String paymentMethod; // "계좌이체" | "신용카드" | "간편결제"
}
```

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PayResponse {

    private String paymentId;  // "PAY-YYYY-NNNNN" 형식
    private String paidAt;     // ISO 8601: "YYYY-MM-DDTHH:mm:ss"
    private Long amount;       // 납부 금액 (원)
}
```

---

## 컨트롤러 메서드 시그니처

```java
@PostMapping("/pay")
public ResponseEntity<ApiResponse<PayResponse>> pay(
        @Valid @RequestBody PayRequest request,
        @AuthenticationPrincipal UserDetails userDetails) {

    Long userId = resolveUserId(userDetails);
    PayResponse response = paymentService.pay(userId, request);
    return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
}
```

---

## 서비스 레이어 책임

```java
@Transactional
public PayResponse pay(Long userId, PayRequest request);
```

1. `paymentScheduleRepository.findById(request.getScheduleId())`로 예정 항목 조회
   - 없으면 → `"납부 예정 항목을 찾을 수 없습니다."` 메시지로 404 예외 발생
2. **소유권 검사**: `schedule.getUserId().equals(userId)` 확인
   - 불일치 → `"접근 권한이 없습니다."` 메시지로 403 예외 발생
3. **중복 납부 방지**: `schedule.getIsPaid() == true`이면 → `"이미 납부된 항목입니다."` 메시지로 400 예외 발생
4. `schedule.setIsPaid(true)` 후 `paymentScheduleRepository.save(schedule)`
5. `paymentNo` 생성: `"PAY-" + Year.now() + "-" + String.format("%05d", nextSequence)`
6. `PaymentHistory` Entity 생성 및 저장:
   - `userId`, `scheduleId = schedule.getId()`, `paymentNo`, `paymentType = "납부"`, `badgeLabel = "납부"`, `taxName = schedule.getTaxName()`, `amount = schedule.getAmount()`, `status = "납부완료"`, `paymentMethod = request.getPaymentMethod()`, `paidAt = LocalDateTime.now()`, `actedAt = LocalDate.now()`
7. `PayResponse` 반환:
   - `paidAt = history.getPaidAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)`
   - `amount = schedule.getAmount()`

---

## 리포지토리

```java
// PaymentScheduleRepository.java
// findById(Long id): JpaRepository 기본 제공

// PaymentHistoryRepository.java
// save(entity): JpaRepository 기본 제공
// count(): paymentNo 시퀀스 생성용
```

---

## 핵심 주의사항

1. **HTTP 201 반환**: `ResponseEntity.ok()` 대신 `ResponseEntity.status(HttpStatus.CREATED).body(...)` 사용.

2. **소유권 검사 필수**: 다른 사용자의 `scheduleId`를 전달하더라도 처리되지 않아야 합니다. `schedule.getUserId().equals(userId)` 검증을 반드시 수행하세요.

3. **`@Transactional` 필수**: `payment_schedules` 업데이트와 `payment_histories` 삽입이 하나의 트랜잭션이어야 합니다.

4. **`amount` 복사 주의**: 납부 금액은 Request body에서 받지 않고, `payment_schedules.amount`에서 복사합니다. 클라이언트가 임의 금액을 설정하는 것을 방지합니다.

5. **`paymentNo` 중복 방지**: `payment_histories.payment_no`는 UNIQUE 제약이 있습니다. `@Transactional`로 보호하거나 DB 시퀀스를 활용하세요.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| `scheduleId` 누락 | 400 | false | `"납부 예정 ID를 입력해주세요."` |
| `paymentMethod` 빈 값 | 400 | false | `"납부 수단을 선택해주세요."` |
| 이미 납부된 항목 | 400 | false | `"이미 납부된 항목입니다."` |
| 존재하지 않는 scheduleId | 404 | false | `"납부 예정 항목을 찾을 수 없습니다."` |
| 다른 사용자의 항목 | 403 | false | `"접근 권한이 없습니다."` |
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
