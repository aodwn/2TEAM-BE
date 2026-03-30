# 조회/발급 이력 목록 — GET /api/v1/inquiry/history

## 개요

사용자의 조회·발급·처리 이력을 페이지네이션으로 반환합니다. `type` 파라미터로 필터링 가능합니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `inquiry_histories` | 이력 목록, `acted_at DESC` 정렬 |

---

## 필요한 DTO 클래스

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InquiryHistoryItem {

    private Long id;
    private String date;        // "YYYY-MM-DD" (acted_at)
    private String badge;       // "new" | "import" | "default"
    private String badgeLabel;  // "발급", "조회", "처리"
    private String title;       // 문서명
    private String status;      // "발급완료" | "조회완료" | "승인완료" | "처리중"
}
```

페이지네이션 래퍼: `PagedResponse<InquiryHistoryItem>`

---

## 컨트롤러 메서드 시그니처

```java
@GetMapping("/history")
public ResponseEntity<ApiResponse<PagedResponse<InquiryHistoryItem>>> getHistory(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "10") int size,
        @RequestParam(required = false) String type,
        @AuthenticationPrincipal UserDetails userDetails) {

    Long userId = resolveUserId(userDetails);
    PagedResponse<InquiryHistoryItem> response = inquiryService.getHistory(userId, page, size, type);
    return ResponseEntity.ok(ApiResponse.success(response));
}
```

---

## 서비스 레이어 책임

```java
public PagedResponse<InquiryHistoryItem> getHistory(Long userId, int page, int size, String type);
```

1. `Pageable pageable = PageRequest.of(page, size, Sort.by("actedAt").descending())`
2. `type` 파라미터 분기:
   - null: `inquiryHistoryRepository.findAllByUserId(userId, pageable)`
   - 값 있음: `inquiryHistoryRepository.findAllByUserIdAndBadgeLabel(userId, type, pageable)`
3. `Page<InquiryHistory>` → `PagedResponse<InquiryHistoryItem>` 변환:
   - `content`: Entity → DTO, `date = entity.getActedAt().toString()`
   - `totalElements`, `totalPages`, `currentPage`: page 객체에서 추출
4. 반환

---

## 리포지토리

```java
// InquiryHistoryRepository.java
public interface InquiryHistoryRepository extends JpaRepository<InquiryHistory, Long> {

    Page<InquiryHistory> findAllByUserId(Long userId, Pageable pageable);

    Page<InquiryHistory> findAllByUserIdAndBadgeLabel(Long userId, String badgeLabel, Pageable pageable);
}
```

---

## 핵심 주의사항

1. **Spring Data `Page<T>` 직접 반환 금지**: `Page<InquiryHistory>`를 그대로 반환하면 불필요한 필드가 다수 포함됩니다. 반드시 `PagedResponse<T>`로 변환하세요.

2. **`type` 값과 `badge_label` 매핑**: `type` 쿼리 파라미터 값(`"발급"`, `"조회"`, `"처리"`)이 DB의 `badge_label` 컬럼 값과 동일하므로 직접 필터링에 사용 가능합니다.

3. **`status` 값 범위**: `"발급완료"`, `"조회완료"`, `"승인완료"`, `"처리중"` — DB에 문자열로 저장됩니다. 추가 변환 없이 그대로 반환합니다.

4. **`date` 필드**: `acted_at DATE` 컬럼을 `LocalDate`로 매핑하면 `.toString()`이 `"YYYY-MM-DD"`를 반환합니다.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
