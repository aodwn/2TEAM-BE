# 현재 사용자 조회 — GET /api/v1/auth/me

## 개요

현재 로그인된 사용자의 기본 정보를 반환합니다. 헤더/사이드바의 사용자 표시에 사용되며, 세션 만료 여부 확인에도 활용됩니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `users` | 필요 시 `name` 등 추가 정보 조회 (세션 속성만으로도 응답 가능) |

---

## 필요한 DTO 클래스

### Response DTO

`LoginResponse`와 동일한 구조입니다. `LoginResponse`를 재사용하거나 공통 DTO로 추출할 수 있습니다.

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthUserResponse {

    private String userId;           // users.user_login_id
    private String name;             // users.name
    private String sessionExpiresAt; // ISO 8601: "YYYY-MM-DDTHH:mm:ss"
}
```

---

## 컨트롤러 메서드 시그니처

```java
@GetMapping("/me")
public ResponseEntity<ApiResponse<AuthUserResponse>> me(
        HttpSession session,
        @AuthenticationPrincipal UserDetails userDetails) {

    AuthUserResponse response = authService.getCurrentUser(session, userDetails);
    return ResponseEntity.ok(ApiResponse.success(response));
}
```

또는 `HttpSession`에서 직접 속성 조회:

```java
@GetMapping("/me")
public ResponseEntity<ApiResponse<AuthUserResponse>> me(HttpSession session) {
    AuthUserResponse response = authService.getCurrentUser(session);
    return ResponseEntity.ok(ApiResponse.success(response));
}
```

---

## 서비스 레이어 책임

```java
public AuthUserResponse getCurrentUser(HttpSession session);
```

**방법 1 — 세션 속성 활용 (DB 조회 불필요, 권장):**

1. 로그인 시 `session.setAttribute("USER_ID", user.getId())` 등으로 저장해 두었다면, 해당 속성을 읽어서 응답 생성
2. `sessionExpiresAt` 계산: `LocalDateTime.now().plusSeconds(session.getMaxInactiveInterval())`
3. `AuthUserResponse` 반환

**방법 2 — SecurityContextHolder 활용:**

1. `SecurityContextHolder.getContext().getAuthentication().getName()`으로 로그인 ID 조회
2. `userRepository.findByUserLoginId(loginId)`로 사용자 조회
3. `sessionExpiresAt` 계산 후 반환

> 이 엔드포인트는 헤더/사이드바에서 매 페이지마다 호출될 수 있으므로, 가능하면 DB 조회 없이 세션 속성을 활용하는 방법 1을 권장합니다.

---

## 리포지토리

방법 2 사용 시:

```java
// UserRepository.java
Optional<User> findByUserLoginId(String userLoginId);
```

---

## 핵심 주의사항

1. **로그인 시 세션 속성 저장 전략 결정 필요**: `login.md`의 서비스 구현에서 `session.setAttribute()`로 필요한 값을 저장해 두어야 이 엔드포인트에서 재사용 가능합니다. 저장할 속성: `userId`(String), `name`(String).

2. **`sessionExpiresAt` 계산**: 세션 만료 시간은 `session.getMaxInactiveInterval()`(초 단위)과 현재 시간으로 계산합니다. 세션이 접근될 때마다 만료 시간이 리셋되므로 항상 현재 시간 기준으로 계산합니다.

3. **세션 만료 시 401**: 만료된 세션으로 요청 시 Spring Security `AuthenticationEntryPoint`에서 `{"success": false, "message": "세션이 만료되었습니다."}` 응답을 반환합니다. 컨트롤러 도달 전에 처리됩니다.

4. **`LoginResponse` 재사용 검토**: 응답 구조가 동일하다면 `LoginResponse`를 그대로 사용하거나 공통 DTO(`AuthUserResponse`)로 추출하여 두 엔드포인트에서 공유하는 것이 좋습니다.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
