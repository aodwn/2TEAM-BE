# 세션 연장 — POST /api/v1/auth/session/extend

## 개요

현재 세션의 만료 시간을 연장합니다. 헤더의 세션 타이머 "연장" 버튼에서 호출됩니다. Request body가 없으며 세션 쿠키로만 인증합니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| Spring Session JDBC 테이블 | `setMaxInactiveInterval()` 호출 시 만료 시간 자동 갱신 |

---

## 필요한 DTO 클래스

### Request DTO

없음. Request body를 전송하지 않습니다.

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionExtendResponse {

    private String sessionExpiresAt; // ISO 8601: "YYYY-MM-DDTHH:mm:ss"
}
```

---

## 컨트롤러 메서드 시그니처

```java
@PostMapping("/session/extend")
public ResponseEntity<ApiResponse<SessionExtendResponse>> extendSession(HttpSession session) {
    SessionExtendResponse response = authService.extendSession(session);
    return ResponseEntity.ok(ApiResponse.success(response));
}
```

---

## 서비스 레이어 책임

```java
public SessionExtendResponse extendSession(HttpSession session);
```

1. `session.getMaxInactiveInterval()`로 현재 세션 타임아웃(초) 조회
2. `session.setMaxInactiveInterval(N)` 호출 — N은 설정값 유지 (기존 interval 재적용)
   → Spring Session JDBC가 DB의 `EXPIRY_TIME` 컬럼을 자동으로 갱신
3. 새 만료 시간 계산: `LocalDateTime.now().plusSeconds(session.getMaxInactiveInterval())`
4. ISO 8601 String으로 포맷팅 후 `SessionExtendResponse` 반환

---

## 리포지토리

없음. Spring Session JDBC가 세션 갱신을 자동 처리합니다.

---

## 핵심 주의사항

1. **`setMaxInactiveInterval()` 호출이 실질적인 연장 동작**: 단순히 세션을 읽기만 해도 Spring Session은 last-accessed-time을 갱신하지만, 명시적으로 `setMaxInactiveInterval()`을 호출해야 DB의 만료 시간이 확실히 갱신됩니다.

2. **`sessionExpiresAt` 계산 기준**: `LocalDateTime.now().plusSeconds(session.getMaxInactiveInterval())`을 사용합니다. `getMaxInactiveInterval()`은 초 단위 정수를 반환합니다.

3. **`sessionExpiresAt`은 `String` 타입**: `LoginResponse`와 동일하게 ISO 8601 String으로 포맷팅하여 반환합니다.

4. **세션 만료 후 연장 불가**: 만료된 세션은 Spring Security `AuthenticationEntryPoint`에서 401 처리됩니다. 컨트롤러에 도달하지 않으므로 별도 처리 불필요.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
