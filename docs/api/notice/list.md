# 공지사항 목록 — GET /api/v1/notices

## 개요

공지사항 전체 목록을 페이지네이션으로 반환합니다. `badge` 파라미터로 필터링 가능합니다.
공개 엔드포인트이므로 `SecurityFilterChain`에서 `permitAll()` 처리가 필요합니다.

- **인증 필요**: 없음 (공개 엔드포인트)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `notices` | 전체 공지사항 목록, `published_at DESC` 정렬 |

---

## 필요한 DTO 클래스

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NoticeListItem {

    private Long id;
    private String badge;       // "new" | "import" | "default"
    private String badgeLabel;  // "신규", "중요", "일반"
    private String title;
    private String date;        // "YYYY-MM-DD"
}
```

페이지네이션 래퍼: `PagedResponse<NoticeListItem>` (공통 DTO 사용)

```java
// 공통 DTO: com.hometax.hometax_be.dto.PagedResponse<T>
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PagedResponse<T> {
    private List<T> content;
    private long totalElements;
    private int totalPages;
    private int currentPage;
}
```

---

## 컨트롤러 메서드 시그니처

```java
@RestController
@RequestMapping("/api/v1/notices")
@RequiredArgsConstructor
public class NoticeController {

    private final NoticeService noticeService;

    @GetMapping
    public ResponseEntity<ApiResponse<PagedResponse<NoticeListItem>>> getNotices(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String badge) {

        PagedResponse<NoticeListItem> response = noticeService.getNotices(page, size, badge);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
```

---

## 서비스 레이어 책임

```java
public PagedResponse<NoticeListItem> getNotices(int page, int size, String badge);
```

1. `badge` 파라미터 유효성 검증: null이 아니면서 `"new"`, `"import"`, `"default"` 외 값이면 → `"유효하지 않은 badge 값입니다."` 메시지로 400 예외 발생
2. `Pageable pageable = PageRequest.of(page, size, Sort.by("publishedAt").descending())`
3. badge null 여부에 따라 분기:
   - null이면: `noticeRepository.findAll(pageable)`
   - 값이 있으면: `noticeRepository.findAllByBadge(badge, pageable)`
4. `Page<Notice>` → `PagedResponse<NoticeListItem>` 변환:
   - `content`: Entity 리스트 → DTO 리스트 변환
   - `totalElements`: `page.getTotalElements()`
   - `totalPages`: `page.getTotalPages()`
   - `currentPage`: `page.getNumber()`
5. 반환

---

## 리포지토리

```java
// NoticeRepository.java
public interface NoticeRepository extends JpaRepository<Notice, Long> {
    Page<Notice> findAllByBadge(String badge, Pageable pageable);
}
// findAll(Pageable)은 JpaRepository 기본 제공
```

---

## 핵심 주의사항

1. **공개 엔드포인트**: `SecurityFilterChain`에서 `/api/v1/notices/**`를 `permitAll()`로 허용해야 합니다. 설정하지 않으면 비로그인 사용자가 401을 받습니다.

2. **Spring Data `Page<T>` 직접 반환 금지**: `Page<Notice>`를 그대로 반환하면 `pageable`, `first`, `last`, `empty`, `sort` 등의 불필요한 필드가 JSON에 포함됩니다. 반드시 `PagedResponse<T>` DTO로 변환하여 반환하세요.

3. **`badge` 필터 유효성 검증**: `"new"`, `"import"`, `"default"` 외 값은 400 오류를 반환합니다. 잘못된 badge 값으로 DB 쿼리가 실행되면 결과가 빈 리스트이지만, 프론트엔드 계약상 유효하지 않은 값은 거부해야 합니다.

4. **`date` 필드**: `notices.published_at` (DATE 타입) → `LocalDate.toString()` → `"YYYY-MM-DD"` String으로 자동 변환됩니다.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| 유효하지 않은 `badge` 값 | 400 | false | `"유효하지 않은 badge 값입니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
