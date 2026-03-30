# 로그인 — POST /api/v1/auth/login

## 개요

사용자 ID와 비밀번호로 인증합니다. 성공 시 서버가 세션을 생성하고 `Set-Cookie` 헤더로 세션 쿠키를 발급합니다.
인증이 필요 없는 엔드포인트이므로 `SecurityFilterChain`에서 이 경로를 `permitAll()`로 허용해야 합니다.

- **인증 필요**: 없음
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `users` | `user_login_id`로 사용자 조회, `password_hash` bcrypt 검증 |

---

## 필요한 DTO 클래스

### Request DTO

패키지: `com.hometax.hometax_be.dto.auth`

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginRequest {

    @NotBlank(message = "아이디를 입력해주세요.")
    private String userId;

    @NotBlank(message = "비밀번호를 입력해주세요.")
    private String password;
}
```

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginResponse {

    private String userId;           // users.user_login_id
    private String name;             // users.name
    private String sessionExpiresAt; // ISO 8601: "YYYY-MM-DDTHH:mm:ss"
}
```

---

## 컨트롤러 메서드 시그니처

패키지: `com.hometax.hometax_be.controller`

```java
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<LoginResponse>> login(
            @Valid @RequestBody LoginRequest request,
            HttpSession session) {

        LoginResponse response = authService.login(request, session);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
```

---

## 서비스 레이어 책임

```java
public LoginResponse login(LoginRequest request, HttpSession session);
```

1. `userRepository.findByUserLoginId(request.getUserId())`로 사용자 조회
2. 사용자가 없으면 → `"아이디 또는 비밀번호가 올바르지 않습니다."` 메시지로 401 예외 발생
3. `passwordEncoder.matches(request.getPassword(), user.getPasswordHash())`로 비밀번호 검증
4. 비밀번호 불일치 → 동일 메시지 `"아이디 또는 비밀번호가 올바르지 않습니다."` 로 401 예외 발생
5. `UsernamePasswordAuthenticationToken` 생성 후 `SecurityContextHolder.getContext().setAuthentication(auth)` 설정
6. `session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, SecurityContextHolder.getContext())`
   → Spring Session JDBC가 이 컨텍스트를 PostgreSQL에 자동 저장
7. `sessionExpiresAt` 계산: `LocalDateTime.now().plusSeconds(session.getMaxInactiveInterval()).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)`
8. `LoginResponse` 빌드 후 반환

---

## 리포지토리

```java
// UserRepository.java
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUserLoginId(String userLoginId);
}
```

Entity 매핑:
- 클래스명 `User`, `@Table(name = "users")`
- `userLoginId` → `@Column(name = "user_login_id")`
- `passwordHash` → `@Column(name = "password_hash")`

---

## 핵심 주의사항

1. **보안 메시지 통일**: 아이디 미존재와 비밀번호 불일치에 동일 메시지를 반환해야 합니다. 다른 메시지를 사용하면 계정 존재 여부를 노출하는 열거 공격(enumeration attack)에 취약해집니다.

2. **BCryptPasswordEncoder Bean 등록 필수**: `SecurityConfig`에 `@Bean PasswordEncoder passwordEncoder()` 를 등록하고 `AuthService`에 주입합니다. 평문 비교 절대 금지.

3. **`SecurityFilterChain`에서 `permitAll()` 설정 필수**: 설정하지 않으면 Spring Security가 이 요청을 가로채어 401을 반환합니다. `/api/v1/auth/login` 경로를 명시적으로 허용해야 합니다.

4. **CORS `allowCredentials(true)` 필수**: 프론트엔드가 `credentials: 'include'`로 요청합니다. `allowedOrigins("*")`와 `allowCredentials(true)`는 함께 사용 불가 → 명시적 origin 지정 필요.

5. **`sessionExpiresAt` 타입은 `String`**: `LocalDateTime` 필드를 그대로 반환하면 Jackson이 직렬화하지만 타임존 처리가 달라질 수 있습니다. `String`으로 명시적 포맷팅 후 반환하는 것이 안전합니다.

6. **`non_null` 설정**: `spring.jackson.default-property-inclusion=non_null`이 설정되어 있어, 성공 응답의 `message: null`은 JSON에서 자동 생략됩니다. `ApiResponse.success(data)` 팩터리를 그대로 사용하면 됩니다.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| `userId` 또는 `password` 빈 값 | 400 | false | `"아이디를 입력해주세요."` / `"비밀번호를 입력해주세요."` |
| 존재하지 않는 사용자 | 401 | false | `"아이디 또는 비밀번호가 올바르지 않습니다."` |
| 비밀번호 불일치 | 401 | false | `"아이디 또는 비밀번호가 올바르지 않습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
