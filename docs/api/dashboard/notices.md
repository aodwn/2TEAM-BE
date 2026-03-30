# 대시보드 공지사항 목록 — GET /api/v1/dashboard/notices

## 개요

대시보드에 표시할 최신 공지사항 목록을 반환합니다. `limit` 파라미터로 건수를 조절하며 기본값은 5입니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `notices` | 최신 공지사항 조회 (`published_at DESC` 정렬) |

---

## 필요한 DTO 클래스

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardNoticeItem {

    private Long id;
    private String badge;       // "new" | "import" | "default"
    private String badgeLabel;  // "신규", "중요", "일반"
    private String title;
    private String date;        // "YYYY-MM-DD"
}
```

---

## 컨트롤러 메서드 시그니처

```java
@GetMapping("/notices")
public ResponseEntity<ApiResponse<List<DashboardNoticeItem>>> getNotices(
        @RequestParam(defaultValue = "5") int limit) {

    List<DashboardNoticeItem> response = dashboardService.getRecentNotices(limit);
    return ResponseEntity.ok(ApiResponse.success(response));
}
```

---

## 서비스 레이어 책임

```java
public List<DashboardNoticeItem> getRecentNotices(int limit);
```

1. `noticeRepository.findTopByOrderByPublishedAtDesc(PageRequest.of(0, limit))`로 최신 공지 조회
2. `Notice` Entity → `DashboardNoticeItem` 변환:
   - `date` = `notice.getPublishedAt().toString()` (LocalDate → "YYYY-MM-DD")
3. 리스트 반환

---

## 리포지토리

```java
// NoticeRepository.java
public interface NoticeRepository extends JpaRepository<Notice, Long> {
    List<Notice> findAllByOrderByPublishedAtDesc(Pageable pageable);
}
```

---

## 핵심 주의사항

1. **`badge` 값 제약**: `badge` 필드는 반드시 `"new"`, `"import"`, `"default"` 중 하나여야 합니다. DB의 `badge_variant` ENUM 타입이 이를 보장합니다. JPA Entity에서 `badge` 필드를 `String`으로 선언하여 DB 값을 그대로 사용하면 됩니다.

2. **`date` 필드 타입**: `notices.published_at`은 `DATE` 타입입니다. JPA Entity에서 `LocalDate`로 매핑하면 `LocalDate.toString()`이 자동으로 `"YYYY-MM-DD"` 형식을 반환합니다.

3. **`limit` 기본값**: `@RequestParam(defaultValue = "5")`로 설정합니다. 음수나 0이 들어오면 빈 리스트를 반환하거나, 최솟값 1로 보정하세요.

4. **`non_null` 설정**: `notices` 테이블의 `content` 컬럼(TEXT, nullable)은 이 응답 DTO에 포함되지 않으므로 문제없습니다.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
