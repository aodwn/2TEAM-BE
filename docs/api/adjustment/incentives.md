# 장려금 신청 내역 — GET /api/v1/adjustment/incentives

## 개요

사용자의 장려금 신청 이력을 페이지네이션으로 반환합니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `incentive_applications` | 장려금 신청 목록, `applied_at DESC` 정렬 |

---

## 필요한 DTO 클래스

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncentiveHistoryItem {

    private Long id;
    private String year;            // 귀속연도 문자열 ("2025")
    private String badge;           // "import" (근로) | "new" (자녀)
    private String badgeLabel;      // "근로" | "자녀"
    private String appliedAt;       // "YYYY-MM-DD"
    private Long amount;            // nullable — status="심사중"인 경우 null
    private String status;          // "심사중" | "지급완료"
}
```

페이지네이션 래퍼: `PagedResponse<IncentiveHistoryItem>`

---

## 컨트롤러 메서드 시그니처

```java
@GetMapping("/incentives")
public ResponseEntity<ApiResponse<PagedResponse<IncentiveHistoryItem>>> getIncentives(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "10") int size,
        @AuthenticationPrincipal UserDetails userDetails) {

    Long userId = resolveUserId(userDetails);
    PagedResponse<IncentiveHistoryItem> response = adjustmentService.getIncentives(userId, page, size);
    return ResponseEntity.ok(ApiResponse.success(response));
}
```

---

## 서비스 레이어 책임

```java
public PagedResponse<IncentiveHistoryItem> getIncentives(Long userId, int page, int size);
```

1. `Pageable pageable = PageRequest.of(page, size, Sort.by("appliedAt").descending())`
2. `incentiveApplicationRepository.findAllByUserId(userId, pageable)`
3. Entity → DTO 변환 (badge 매핑 포함):
   - `incentiveType = "근로"` → `badge = "import"`, `badgeLabel = "근로"`
   - `incentiveType = "자녀"` → `badge = "new"`, `badgeLabel = "자녀"`
   - `year = String.valueOf(entity.getTaxYear())`
   - `appliedAt = entity.getAppliedAt().toString()`
   - `amount`: `status = "심사중"`이면 null, 그 외 entity의 amount 값
4. `PagedResponse<IncentiveHistoryItem>` 빌드 후 반환

---

## 리포지토리

```java
// IncentiveApplicationRepository.java
public interface IncentiveApplicationRepository extends JpaRepository<IncentiveApplication, Long> {

    Page<IncentiveApplication> findAllByUserId(Long userId, Pageable pageable);
}
```

Entity 매핑:
- `incentiveType` → `@Column(name = "incentive_type")`
- `taxYear` → `@Column(name = "tax_year")`
- `appliedAt` → `@Column(name = "applied_at")`, `LocalDate` 타입
- `amount` → `Long` 타입 (박싱, nullable)

---

## 핵심 주의사항

1. **`badge` 값은 DB에 저장되지 않음**: `incentive_applications` 테이블에는 `badge` 컬럼이 없습니다. `incentive_type` 값으로 서비스에서 직접 매핑해야 합니다: `"근로"` → `"import"`, `"자녀"` → `"new"`.

2. **`amount` 필드 nullable**: DB의 `amount` 컬럼이 NULL인 경우와 `status = "심사중"`인 경우를 일치시켜야 합니다. `null` 체크보다는 `status` 기반으로 매핑하는 것이 안전합니다.

3. **`year` 필드는 `String`**: DB의 `tax_year`는 `SMALLINT`이지만 응답에서는 `"2025"` 형태의 String으로 반환합니다. `String.valueOf(entity.getTaxYear())`로 변환하세요.

4. **Spring Data `Page<T>` 직접 반환 금지**.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
