# 로그아웃 — POST /api/v1/auth/logout

## 개요

서버 세션을 무효화합니다. 클라이언트의 세션 쿠키도 만료됩니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| Spring Session JDBC 테이블 | `session.invalidate()` 호출 시 자동으로 세션 행 삭제 |

---

## 필요한 DTO 클래스

Request/Response DTO 없음.

---

## 컨트롤러 메서드 시그니처

```java
@PostMapping("/logout")
public ResponseEntity<ApiResponse<Void>> logout(HttpSession session) {
    authService.logout(session);
    return ResponseEntity.ok(ApiResponse.success(null));
}
```

---

## 서비스 레이어 책임

```java
public void logout(HttpSession session);
```

1. `SecurityContextHolder.clearContext()` 호출 — Spring Security 컨텍스트 초기화
2. `session.invalidate()` 호출 — Spring Session JDBC에서 세션 행 삭제

순서 주의: `session.invalidate()` 전에 `SecurityContextHolder.clearContext()`를 먼저 호출해야 합니다.

---

## 리포지토리

없음. Spring Session JDBC가 `session.invalidate()` 시 자동으로 DB 행을 삭제합니다.

---

## 핵심 주의사항

1. **두 가지 무효화 모두 필요**: `session.invalidate()`만 호출하면 DB 세션은 삭제되지만 현재 요청의 Security 컨텍스트가 남을 수 있습니다. `SecurityContextHolder.clearContext()`도 반드시 호출하세요.

2. **`data: null` 응답**: `ApiResponse.success(null)` 반환 시, `non_null` Jackson 설정으로 인해 응답 JSON에서 `data` 키 자체가 생략됩니다. `{ "success": true }` 형태로 반환됩니다. 이것이 프론트엔드 계약에 부합하는 올바른 동작입니다.

3. **세션이 이미 없는 경우**: 이미 만료된 세션으로 로그아웃 요청이 오면 Spring Security의 `AuthenticationEntryPoint`가 401을 반환합니다. 컨트롤러에서 별도 처리 불필요.

4. **CSRF 설정 확인**: REST API이므로 CSRF를 비활성화한 경우 POST 요청이 바로 통과됩니다. `SecurityConfig`에서 `.csrf(csrf -> csrf.disable())` 설정이 있는지 확인하세요.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
