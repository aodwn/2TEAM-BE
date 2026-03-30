# 연말정산 단계 진행현황 — GET /api/v1/adjustment/steps

## 개요

연말정산 4단계의 진행 상태를 반환합니다. 단계 label은 하드코딩된 값을 사용합니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `adjustment_progresses` | `current_step` 조회 |

---

## 필요한 DTO 클래스

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdjustmentStepItem {

    private int step;           // 1, 2, 3, 4
    private String label;       // 단계 이름 (하드코딩)
    private String subLabel;    // 진행 상태 텍스트
    private String status;      // "completed" | "active" | "pending"
}
```

---

## 컨트롤러 메서드 시그니처

```java
@GetMapping("/steps")
public ResponseEntity<ApiResponse<List<AdjustmentStepItem>>> getSteps(
        @AuthenticationPrincipal UserDetails userDetails) {

    Long userId = resolveUserId(userDetails);
    List<AdjustmentStepItem> response = adjustmentService.getSteps(userId);
    return ResponseEntity.ok(ApiResponse.success(response));
}
```

---

## 서비스 레이어 책임

```java
public List<AdjustmentStepItem> getSteps(Long userId);
```

1. `adjustmentProgressRepository.findByUserIdAndTaxYear(userId, currentYear)` 조회
   - 없으면 `currentStep = 1` 사용
2. 고정 단계 정보 배열 정의:

```java
// 단계 label 하드코딩 (DB에서 읽지 않음)
String[][] stepLabels = {
    {"간소화 자료 수집"},
    {"공제내역 확인"},
    {"예상세액 계산"},
    {"신고서 제출"}
};
```

3. 각 step(1~4)에 대해 `AdjustmentStepItem` 생성:
   - `step < currentStep` → `status = "completed"`, `subLabel = "완료"`
   - `step == currentStep` → `status = "active"`, `subLabel = "진행 중"`
   - `step > currentStep` → `status = "pending"`, `subLabel = "대기"`
4. 리스트 반환

---

## 리포지토리

```java
// AdjustmentProgressRepository.java
Optional<AdjustmentProgress> findByUserIdAndTaxYear(Long userId, int taxYear);
```

---

## 핵심 주의사항

1. **`status` 값은 반드시 영문**: `"completed"`, `"active"`, `"pending"` — 한국어가 아닙니다. 프론트엔드 Badge/Step 컴포넌트가 이 영문 값으로 스타일을 결정합니다.

2. **단계 label은 DB에서 읽지 않고 하드코딩**: 단계 이름은 항상 고정이므로 DB 조회 없이 코드에서 직접 정의합니다.

3. **`active` 상태는 동시에 1개만**: `currentStep`에 해당하는 단계만 `"active"`여야 합니다. 이 로직이 서비스 코드에서 정확히 구현되어야 합니다.

4. **`subLabel`**: 완료된 단계는 `"완료"`, 진행 중은 `"진행 중"`, 대기는 `"대기"`. 상수로 관리하세요.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
