# 장려금 신청 — POST /api/v1/adjustment/incentives/apply

## 개요

근로 또는 자녀 장려금을 신청합니다. 새 신청 리소스를 생성하므로 **HTTP 201**을 반환합니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 201 Created

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `incentive_applications` | 장려금 신청 신규 행 생성 |

---

## 필요한 DTO 클래스

### Request DTO

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApplyIncentiveRequest {

    @NotBlank(message = "장려금 종류를 선택해주세요.")
    private String type;            // "근로" | "자녀"

    @NotNull(message = "귀속연도를 입력해주세요.")
    private Integer taxYear;

    private String bankCode;        // nullable
    private String accountNumber;   // nullable
}
```

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplyIncentiveResponse {

    private String applicationId;   // "INC-YYYY-NNNNN" 형식
    private String appliedAt;       // "YYYY-MM-DD"
    private String status;          // 항상 "심사중"
}
```

---

## 컨트롤러 메서드 시그니처

```java
@PostMapping("/incentives/apply")
public ResponseEntity<ApiResponse<ApplyIncentiveResponse>> applyIncentive(
        @Valid @RequestBody ApplyIncentiveRequest request,
        @AuthenticationPrincipal UserDetails userDetails) {

    Long userId = resolveUserId(userDetails);
    ApplyIncentiveResponse response = adjustmentService.applyIncentive(userId, request);
    return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
}
```

---

## 서비스 레이어 책임

```java
@Transactional
public ApplyIncentiveResponse applyIncentive(Long userId, ApplyIncentiveRequest request);
```

1. `type` 값 검증: `"근로"` 또는 `"자녀"` 외 값이면 → `"유효하지 않은 장려금 종류입니다."` 메시지로 400 예외 발생
2. **중복 신청 방지**: `incentiveApplicationRepository.existsByUserIdAndTaxYearAndIncentiveTypeAndStatusNot(userId, taxYear, type, "반려")` 확인
   - 이미 존재하면 → `"이미 신청된 장려금입니다."` 메시지로 400 예외 발생
3. `applicationId` 생성: `"INC-" + request.getTaxYear() + "-" + String.format("%05d", nextSequence)`
4. `IncentiveApplication` Entity 생성 및 저장:
   - `userId`, `applicationNo = applicationId`, `incentiveType = request.getType()`, `taxYear`, `bankCode`, `accountNumber`, `status = "심사중"`, `appliedAt = LocalDate.now()`
   - `amount = null` (심사 전 미확정)
5. `ApplyIncentiveResponse` 반환:
   - `appliedAt = application.getAppliedAt().toString()` (LocalDate → "YYYY-MM-DD")

---

## 리포지토리

```java
// IncentiveApplicationRepository.java
public interface IncentiveApplicationRepository extends JpaRepository<IncentiveApplication, Long> {

    boolean existsByUserIdAndTaxYearAndIncentiveTypeAndStatusNot(
        Long userId, int taxYear, String incentiveType, String status);
}
```

Entity 매핑:
- `applicationNo` → `@Column(name = "application_no", unique = true)`
- `incentiveType` → `@Column(name = "incentive_type")`
- `taxYear` → `@Column(name = "tax_year")`
- `bankCode` → `@Column(name = "bank_code")`
- `accountNumber` → `@Column(name = "account_number")`
- `appliedAt` → `@Column(name = "applied_at")`, `LocalDate` 타입
- `amount` → `Long` 타입 (박싱, nullable)

---

## 핵심 주의사항

1. **HTTP 201 반환**: `ResponseEntity.status(HttpStatus.CREATED).body(...)` 사용.

2. **중복 신청 방지 로직**: `status = "반려"` 인 경우는 재신청 가능합니다. `status != "반려"` 인 행이 이미 존재하면 중복으로 판단합니다.

3. **`type` 값 검증**: `@NotBlank`로 null/빈값만 막고, 서비스에서 `"근로"`, `"자녀"` 외 값을 명시적으로 거부하세요.

4. **`appliedAt`은 `String "YYYY-MM-DD"`**: `LocalDate.now().toString()`이 `"YYYY-MM-DD"` 형식을 반환합니다.

5. **`applicationId` 중복 방지**: `application_no` 컬럼은 UNIQUE. `@Transactional`로 보호하거나 DB 시퀀스 활용.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| `type` 빈 값 | 400 | false | `"장려금 종류를 선택해주세요."` |
| 유효하지 않은 `type` 값 | 400 | false | `"유효하지 않은 장려금 종류입니다."` |
| `taxYear` 누락 | 400 | false | `"귀속연도를 입력해주세요."` |
| 중복 신청 | 400 | false | `"이미 신청된 장려금입니다."` |
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
