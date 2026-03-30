# 공지사항 상세 — GET /api/v1/notices/{id}

## 개요

특정 공지사항의 상세 내용을 반환합니다. `content` 필드가 목록과 달리 포함됩니다.
공개 엔드포인트이므로 `SecurityFilterChain`에서 `permitAll()` 처리가 필요합니다.

- **인증 필요**: 없음 (공개 엔드포인트)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `notices` | `id`로 단건 조회, `content` 포함 전체 컬럼 읽기 |

---

## 필요한 DTO 클래스

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NoticeDetailResponse {

    private Long id;
    private String badge;       // "new" | "import" | "default"
    private String badgeLabel;
    private String title;
    private String content;     // nullable (TEXT 컬럼)
    private String date;        // "YYYY-MM-DD"
}
```

---

## 컨트롤러 메서드 시그니처

```java
@GetMapping("/{id}")
public ResponseEntity<ApiResponse<NoticeDetailResponse>> getNotice(
        @PathVariable Long id) {

    NoticeDetailResponse response = noticeService.getNotice(id);
    return ResponseEntity.ok(ApiResponse.success(response));
}
```

---

## 서비스 레이어 책임

```java
public NoticeDetailResponse getNotice(Long id);
```

1. `noticeRepository.findById(id)`로 조회
2. 없으면 → `"공지사항을 찾을 수 없습니다."` 메시지로 404 예외 발생
3. Entity → `NoticeDetailResponse` 변환 후 반환

---

## 리포지토리

```java
// JpaRepository의 findById(Long id) 사용으로 충분
```

---

## 핵심 주의사항

1. **공개 엔드포인트**: `list.md`와 동일하게 `permitAll()` 설정 필요. `/api/v1/notices/**` 패턴으로 목록과 상세 모두 커버됩니다.

2. **`content` 필드 nullable**: `notices.content`는 TEXT 타입이고 NULL 허용입니다. `non_null` 설정으로 null이면 JSON에서 자동 생략됩니다.

3. **404 처리**: `noticeRepository.findById(id).orElseThrow(() -> new EntityNotFoundException("공지사항을 찾을 수 없습니다."))` 패턴을 사용하고, `GlobalExceptionHandler`에서 404로 처리합니다.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| 존재하지 않는 ID | 404 | false | `"공지사항을 찾을 수 없습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
