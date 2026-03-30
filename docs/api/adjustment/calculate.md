# 예상세액 계산 — POST /api/v1/adjustment/calculate

## 개요

귀속연도를 기준으로 예상세액을 계산합니다. 계산 결과는 `adjustment_progresses`에 저장됩니다.
리소스 생성이 아닌 계산 요청이므로 **HTTP 200**을 반환합니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `adjustment_progresses` | `estimated_refund` 업데이트, `current_step` 갱신 |
| `adjustment_deductions` | 공제 항목 합산 |

---

## 필요한 DTO 클래스

### Request DTO

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CalculateRequest {

    @NotNull(message = "귀속연도를 입력해주세요.")
    private Integer taxYear;
}
```

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CalculateResponse {

    private Integer taxYear;
    private Long totalIncome;       // 총 소득 (원)
    private Long totalDeduction;    // 총 공제액 (원)
    private Long taxBase;           // 과세표준 (원)
    private Long calculatedTax;     // 산출세액 (원)
    private Long alreadyPaidTax;    // 기납부세액 (원)
    private Long estimatedRefund;   // 예상 환급세액 (원)
}
```

---

## 컨트롤러 메서드 시그니처

```java
@PostMapping("/calculate")
public ResponseEntity<ApiResponse<CalculateResponse>> calculate(
        @Valid @RequestBody CalculateRequest request,
        @AuthenticationPrincipal UserDetails userDetails) {

    Long userId = resolveUserId(userDetails);
    CalculateResponse response = adjustmentService.calculate(userId, request);
    return ResponseEntity.ok(ApiResponse.success(response));
}
```

---

## 서비스 레이어 책임

```java
@Transactional
public CalculateResponse calculate(Long userId, CalculateRequest request);
```

1. `adjustmentProgressRepository.findByUserIdAndTaxYear(userId, request.getTaxYear())` 조회
   - 없으면 → `"해당 귀속연도의 연말정산 데이터가 없습니다."` 메시지로 404 예외 발생
2. `adjustmentDeductionRepository.findAllByProgressId(progress.getId())`로 공제 항목 조회
3. 계산 (초기 구현은 단순 공식 적용):
   - `totalDeduction` = SUM of `deduction.amount`
   - `taxBase` = `totalIncome - totalDeduction` (음수면 0)
   - `calculatedTax` = `taxBase * 세율` (단순 세율 적용)
   - `estimatedRefund` = `alreadyPaidTax - calculatedTax` (환급 또는 추가납부)
   - `totalIncome`, `alreadyPaidTax`는 별도 데이터 소스에서 가져오거나 목 값 사용
4. `progress.setEstimatedRefund(estimatedRefund)` 후 저장
5. `progress.setCurrentStep(3)` (계산 단계 완료 표시) 후 저장
6. `CalculateResponse` 반환

---

## 리포지토리

```java
// AdjustmentProgressRepository.java
Optional<AdjustmentProgress> findByUserIdAndTaxYear(Long userId, int taxYear);

// AdjustmentDeductionRepository.java
List<AdjustmentDeduction> findAllByProgressId(Long progressId);

@Query("SELECT COALESCE(SUM(d.amount), 0) FROM AdjustmentDeduction d WHERE d.progressId = :progressId")
Long sumAmountByProgressId(@Param("progressId") Long progressId);
```

---

## 핵심 주의사항

1. **HTTP 200 반환**: 이 엔드포인트는 계산 결과를 반환하는 것으로, 새 리소스 생성이 아닙니다. `ResponseEntity.ok()` 사용.

2. **모든 금액 필드는 `Long`**: `totalIncome`, `totalDeduction`, `taxBase`, `calculatedTax`, `alreadyPaidTax`, `estimatedRefund` 모두 `Long` 타입입니다. `Double`이나 `BigDecimal` 사용 금지.

3. **`@Transactional` 필수**: `adjustment_progresses` 테이블 업데이트가 포함되므로 트랜잭션 내에서 처리하세요.

4. **`totalIncome`, `alreadyPaidTax` 출처**: 초기 구현에서는 목 값 또는 별도 테이블에서 가져올 수 있습니다. 실제 계산 로직은 팀 내 논의 후 결정하세요.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| `taxYear` 누락 | 400 | false | `"귀속연도를 입력해주세요."` |
| 연말정산 데이터 없음 | 404 | false | `"해당 귀속연도의 연말정산 데이터가 없습니다."` |
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
