# 공제 항목 목록 — GET /api/v1/adjustment/deductions

## 개요

연말정산 주요 공제 항목 목록을 반환합니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `adjustment_progresses` | 현재 사용자의 현재 귀속연도 progress_id 조회 |
| `adjustment_deductions` | 공제 항목 목록 (progress_id 기준) |

---

## 필요한 DTO 클래스

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeductionItem {

    private String category;        // "기본공제", "특별소득공제", "특별세액공제", "기타공제"
    private String name;            // 공제 항목명
    private Long amount;            // 공제 금액 (원)
    private Long deductionLimit;    // 공제 한도 (원) // nullable — 한도 없는 항목
}
```

> **필드명 주의**: DB 컬럼명은 `deduction_limit`이지만 Java 필드명은 `deductionLimit`을 사용합니다. JSON 직렬화 시 프론트엔드 계약의 `limit` 키로 반환해야 한다면 `@JsonProperty("limit")`을 추가하세요.

---

## 컨트롤러 메서드 시그니처

```java
@GetMapping("/deductions")
public ResponseEntity<ApiResponse<List<DeductionItem>>> getDeductions(
        @AuthenticationPrincipal UserDetails userDetails) {

    Long userId = resolveUserId(userDetails);
    List<DeductionItem> response = adjustmentService.getDeductions(userId);
    return ResponseEntity.ok(ApiResponse.success(response));
}
```

---

## 서비스 레이어 책임

```java
public List<DeductionItem> getDeductions(Long userId);
```

1. `adjustmentProgressRepository.findByUserIdAndTaxYear(userId, currentYear)` 조회
   - 없으면 빈 리스트 반환
2. `adjustmentDeductionRepository.findAllByProgressId(progress.getId())`
3. Entity 리스트 → `DeductionItem` 리스트 변환 후 반환

---

## 리포지토리

```java
// AdjustmentDeductionRepository.java
public interface AdjustmentDeductionRepository extends JpaRepository<AdjustmentDeduction, Long> {
    List<AdjustmentDeduction> findAllByProgressId(Long progressId);
}
```

Entity 매핑:
```java
@Entity
@Table(name = "adjustment_deductions")
public class AdjustmentDeduction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "progress_id")
    private Long progressId;

    private String category;
    private String name;
    private Long amount;            // NOT NULL

    @Column(name = "deduction_limit")
    private Long deductionLimit;    // nullable
}
```

---

## 핵심 주의사항

1. **`deductionLimit` 필드명**: DB 컬럼 `deduction_limit`을 Java 필드 `deductionLimit`으로 매핑합니다. JPQL에서 `LIMIT` 키워드와 충돌을 방지하기 위해 필드명을 `limit`으로 사용하지 마세요. `@Column(name = "deduction_limit")`을 반드시 명시하세요.

2. **응답 JSON의 필드명**: `api.md`에서 응답 필드명이 `"limit"`으로 명세되어 있습니다. Java 필드명 `deductionLimit`을 `limit`으로 직렬화하려면 `@JsonProperty("limit")`을 DTO에 추가하세요.

3. **`deductionLimit` nullable**: 한도 없는 공제 항목의 `deduction_limit`은 NULL입니다. `Long` (박싱 타입)으로 선언하고, `non_null` 설정으로 null 시 JSON에서 자동 생략됩니다.

4. **`amount`는 not null**: `adjustment_deductions.amount` 컬럼은 `NOT NULL`입니다.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
