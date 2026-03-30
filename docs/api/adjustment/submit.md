# 연말정산 신고서 제출 — POST /api/v1/adjustment/submit

## 개요

연말정산 신고서를 제출합니다. 새 제출 리소스를 생성하므로 **HTTP 201**을 반환합니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 201 Created

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `adjustment_progresses` | `submission_no`, `submitted_at`, `current_step` 업데이트 |

---

## 필요한 DTO 클래스

### Request DTO

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SubmitAdjustmentRequest {

    @NotNull(message = "귀속연도를 입력해주세요.")
    private Integer taxYear;

    @NotNull(message = "공제내역 확인 여부를 입력해주세요.")
    private Boolean confirmedDeductions;
}
```

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitAdjustmentResponse {

    private String submissionId;  // "ADJ-YYYY-NNNNN" 형식
    private String submittedAt;   // ISO 8601: "YYYY-MM-DDTHH:mm:ss"
}
```

---

## 컨트롤러 메서드 시그니처

```java
@PostMapping("/submit")
public ResponseEntity<ApiResponse<SubmitAdjustmentResponse>> submit(
        @Valid @RequestBody SubmitAdjustmentRequest request,
        @AuthenticationPrincipal UserDetails userDetails) {

    Long userId = resolveUserId(userDetails);
    SubmitAdjustmentResponse response = adjustmentService.submit(userId, request);
    return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
}
```

---

## 서비스 레이어 책임

```java
@Transactional
public SubmitAdjustmentResponse submit(Long userId, SubmitAdjustmentRequest request);
```

1. `request.getConfirmedDeductions() == true` 확인
   - false이면 → `"공제내역 확인이 필요합니다."` 메시지로 400 예외 발생
2. `adjustmentProgressRepository.findByUserIdAndTaxYear(userId, request.getTaxYear())` 조회
   - 없으면 → `"해당 귀속연도의 연말정산 데이터가 없습니다."` 메시지로 404 예외 발생
3. 이미 제출된 경우 확인: `progress.getSubmissionNo() != null`이면 → `"이미 제출된 신고서입니다."` 메시지로 400 예외 발생
4. `submissionId` 생성: `"ADJ-" + request.getTaxYear() + "-" + String.format("%05d", nextSequence)`
5. `progress.setSubmissionNo(submissionId)`, `progress.setSubmittedAt(LocalDateTime.now())`, `progress.setCurrentStep(4)` 후 저장
6. `SubmitAdjustmentResponse` 반환:
   - `submittedAt = progress.getSubmittedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)`

---

## 리포지토리

```java
// AdjustmentProgressRepository.java
Optional<AdjustmentProgress> findByUserIdAndTaxYear(Long userId, int taxYear);
// save(entity): JpaRepository 기본 제공
```

Entity 매핑:
- `submissionNo` → `@Column(name = "submission_no", unique = true)`
- `submittedAt` → `@Column(name = "submitted_at")`, `LocalDateTime` 타입
- `currentStep` → `@Column(name = "current_step")`

---

## 핵심 주의사항

1. **HTTP 201 반환**: `ResponseEntity.status(HttpStatus.CREATED).body(...)` 사용.

2. **`confirmedDeductions` 검증**: Bean Validation은 `@NotNull`로 null만 막습니다. `false` 값 자체는 서비스 레이어에서 명시적으로 거부해야 합니다.

3. **중복 제출 방지**: `submission_no` 컬럼이 UNIQUE이지만, DB 오류가 나기 전에 서비스에서 먼저 체크하여 명확한 한국어 메시지를 반환하세요.

4. **`submittedAt` 형식**: `LocalDateTime` → ISO 8601 String으로 포맷팅. `DateTimeFormatter.ISO_LOCAL_DATE_TIME` 사용 시 `"2026-03-29T14:00:00"` 형식으로 반환됩니다.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| `taxYear` 누락 | 400 | false | `"귀속연도를 입력해주세요."` |
| `confirmedDeductions` 누락 | 400 | false | `"공제내역 확인 여부를 입력해주세요."` |
| `confirmedDeductions = false` | 400 | false | `"공제내역 확인이 필요합니다."` |
| 이미 제출된 신고서 | 400 | false | `"이미 제출된 신고서입니다."` |
| 연말정산 데이터 없음 | 404 | false | `"해당 귀속연도의 연말정산 데이터가 없습니다."` |
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
