# 장려금/연말정산 요약 — GET /api/v1/adjustment/summary

## 개요

장려금/연말정산 화면의 요약 카드 3개 데이터를 반환합니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `adjustment_progresses` | 연말정산 진행 단계, 예상 환급세액 조회 |
| `incentive_applications` | 심사 중인 장려금 건수 집계 |

---

## 필요한 DTO 클래스

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdjustmentSummaryResponse {

    private int currentStep;             // 연말정산 현재 단계 (1~4)
    private int totalSteps;              // 총 단계 수 (항상 4)
    private Long estimatedRefund;        // 예상 환급세액 (원) // nullable — 계산 전
    private int incentivePendingCount;   // 심사 중인 장려금 건수
}
```

---

## 컨트롤러 메서드 시그니처

```java
@RestController
@RequestMapping("/api/v1/adjustment")
@RequiredArgsConstructor
public class AdjustmentController {

    private final AdjustmentService adjustmentService;

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<AdjustmentSummaryResponse>> getSummary(
            @AuthenticationPrincipal UserDetails userDetails) {

        Long userId = resolveUserId(userDetails);
        AdjustmentSummaryResponse response = adjustmentService.getSummary(userId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
```

---

## 서비스 레이어 책임

```java
public AdjustmentSummaryResponse getSummary(Long userId);
```

1. `adjustmentProgressRepository.findByUserIdAndTaxYear(userId, currentYear)` 조회
   - 없으면 기본값 사용: `currentStep = 1`, `totalSteps = 4`, `estimatedRefund = null`
   - 또는 최초 접근 시 기본 행 자동 생성 (팀 정책에 따라 결정)
2. `incentiveApplicationRepository.countByUserIdAndStatus(userId, "심사중")`
3. `AdjustmentSummaryResponse` 빌드 후 반환

---

## 리포지토리

```java
// AdjustmentProgressRepository.java
public interface AdjustmentProgressRepository extends JpaRepository<AdjustmentProgress, Long> {
    Optional<AdjustmentProgress> findByUserIdAndTaxYear(Long userId, int taxYear);
}

// IncentiveApplicationRepository.java
int countByUserIdAndStatus(Long userId, String status);
```

---

## 핵심 주의사항

1. **`estimatedRefund` nullable**: 계산 전에는 null입니다. `non_null` 설정으로 null이면 JSON에서 자동 생략됩니다. DTO에서 `Long` (박싱 타입)으로 선언하세요.

2. **`currentYear` 계산**: `Year.now().getValue()`로 현재 귀속연도를 사용합니다. DB의 `tax_year` 컬럼과 비교합니다.

3. **행 없을 때 전략**: `adjustment_progresses` 행이 없으면 기본값을 반환하거나 빈 행을 생성합니다. 어떤 전략을 쓸지 팀 내 결정 후 통일하세요.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
