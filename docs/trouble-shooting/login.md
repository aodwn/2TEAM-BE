# 트러블슈팅: 로그인 후 즉시 로그아웃되는 문제

로그인 성공 후 1초도 안 돼 자동으로 로그아웃되고 로그인 페이지로 되돌아가는 현상을 해결한 과정을 정리합니다.

---

## 전체 원인 요약

단일 원인이 아닌 **세 가지 문제가 연쇄적으로 작용**해 발생한 현상입니다.

| # | 문제 | 영향 |
|---|------|------|
| 1 | Spring Security가 미인증 요청에 403 반환 | 프론트가 세션 만료를 감지 못함 |
| 2 | CORS 응답 헤더 누락 | 브라우저가 로그인 응답의 `Set-Cookie` 차단 → 세션 쿠키 미저장 |
| 3 | `sessionExpiresAt` 시간대(Timezone) 오류 | 브라우저가 만료 시각을 과거로 해석 → 즉시 로그아웃 |

---

## 문제 1: 미인증 요청에 403 반환 (401이어야 함)

### 현상
프론트엔드가 미인증 요청을 401(세션 만료)과 403(권한 없음)으로 구분해 처리하는데, 백엔드가 미인증 요청에도 403을 반환하고 있었습니다.

### 원인
`SecurityConfig`에 `exceptionHandling` 설정이 없으면 Spring Security 기본 동작은 인증 실패 시에도 **`Http403ForbiddenEntryPoint`** 를 사용해 403을 반환합니다.

```java
// 문제: exceptionHandling 미설정
http
    .cors(...)
    .csrf(...)
    .authorizeHttpRequests(...);
// AuthenticationEntryPoint 없음 → 미인증 요청도 403 반환
```

### 해결

`SecurityConfig`에 `exceptionHandling`을 추가해 응답 코드를 명확히 분리했습니다.

```java
// src/main/java/com/hometax/hometax_be/config/SecurityConfig.java
.exceptionHandling(ex -> ex
    .authenticationEntryPoint((request, response, authException) -> {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED); // 401: 미인증
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"success\":false,\"data\":null,\"message\":\"로그인이 필요합니다.\"}");
    })
    .accessDeniedHandler((request, response, accessDeniedException) -> {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN); // 403: 인증됐지만 권한 없음
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"success\":false,\"data\":null,\"message\":\"접근 권한이 없습니다.\"}");
    })
)
```

---

## 문제 2: CORS 헤더 누락으로 세션 쿠키 차단

### 현상
로그인 요청은 HTTP 200을 반환했지만, 브라우저 콘솔에 CORS 에러가 발생하고 세션 쿠키가 저장되지 않았습니다. 결과적으로 로그인 직후 `/api/v1/auth/me` 요청이 401을 반환했습니다.

### 원인 분석
Vite 개발 서버가 프록시 요청 시 `Origin: http://localhost:5173` 헤더를 백엔드에 전달합니다.
브라우저는 이 `Origin`이 있는 응답에 반드시 `Access-Control-Allow-Origin` 헤더가 포함되어야 `Set-Cookie`를 처리합니다.

Spring Security 6에서 `.cors(Customizer.withDefaults())`는 `CorsConfigurationSource` Bean이 없으면 `HandlerMappingIntrospector`로 폴백하는데, **보안 필터에서 인터셉트되는 요청(401 응답 등)에는 CORS 헤더가 제대로 적용되지 않는 문제**가 있습니다.

```
브라우저 → Vite(:5173) → [Origin: http://localhost:5173 추가] → 백엔드(:8080)
백엔드 응답에 Access-Control-Allow-Origin 없음
→ 브라우저가 응답 전체 차단 (Set-Cookie 포함)
→ 세션 쿠키 미저장
→ 이후 모든 API 요청이 세션 없이 전송 → 401
```

네트워크 탭에서 `Vary: Origin, Access-Control-Request-Method, Access-Control-Request-Headers`는 있으나 `Access-Control-Allow-Origin`이 없는 것으로 확인할 수 있습니다.

### 해결

`SecurityConfig`에 명시적 `CorsConfigurationSource` Bean을 추가해 Spring Security 필터 레벨에서 직접 CORS를 처리하도록 변경했습니다. 이제 401·403 응답에도 CORS 헤더가 포함됩니다.

```java
// src/main/java/com/hometax/hometax_be/config/SecurityConfig.java

@Value("${cors.allowed-origins}")
private String[] allowedOrigins;

@Bean
public CorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration config = new CorsConfiguration();
    config.setAllowedOrigins(Arrays.asList(allowedOrigins));
    config.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
    config.setAllowedHeaders(List.of("*"));
    config.setAllowCredentials(true);
    config.setMaxAge(3600L);

    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/api/**", config);
    return source;
}
```

또한 세션 쿠키 속성을 명시적으로 설정해 `Secure` 플래그가 잘못 설정되는 상황을 방지했습니다.

```java
@Bean
public CookieSerializer cookieSerializer() {
    DefaultCookieSerializer serializer = new DefaultCookieSerializer();
    serializer.setUseSecureCookie(false); // HTTP 개발 환경에서 Secure 플래그 방지
    serializer.setSameSite("Lax");
    serializer.setUseHttpOnlyCookie(true);
    return serializer;
}
```

> **참고**: Docker + Vite 프록시 환경에서 `X-Forwarded-Proto: https`가 전달되면 Spring이 `Secure=true`를 자동 설정할 수 있습니다. `DefaultCookieSerializer`로 명시적으로 `false`를 설정해 이를 방지합니다.

---

## 문제 3: `sessionExpiresAt` 시간대 오류로 즉시 로그아웃

### 현상
로그인 직후 1초도 안 돼 프론트엔드가 자동으로 `POST /api/v1/auth/logout`을 호출했습니다.

### 원인

Postman으로 확인한 로그인 응답:
```json
{
  "sessionExpiresAt": "2026-03-30T10:52:43.44371167"
}
```

`LocalDateTime`으로 반환된 값에는 시간대(Timezone) 정보가 없습니다. 브라우저는 `Z`(UTC) 접미사가 없는 ISO 8601 문자열을 **로컬 시간(KST, UTC+9)으로 해석**합니다.

```
백엔드 반환값: 2026-03-30T10:52:43 (UTC 기준, Z 없음)
브라우저 해석: 2026-03-30T10:52:43 KST = 2026-03-30T01:52:43 UTC
현재 시각(UTC): 2026-03-30T10:52:xx UTC
차이(diff): 01:52 - 10:52 = -9시간 → 이미 만료된 시각!
→ 프론트엔드 타이머가 즉시 logout() 호출
```

### 해결

`AuthService.calculateSessionExpiry()`에서 `LocalDateTime` → `Instant`로 교체해 항상 UTC `Z` 접미사가 포함된 값을 반환합니다.

```java
// src/main/java/com/hometax/hometax_be/service/AuthService.java

// 변경 전
private String calculateSessionExpiry(HttpSession session) {
    return LocalDateTime.now()
            .plusSeconds(session.getMaxInactiveInterval())
            .format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
    // 결과: "2026-03-30T10:52:43.443" (Z 없음 → KST로 오해석)
}

// 변경 후
private String calculateSessionExpiry(HttpSession session) {
    return Instant.now()
            .plusSeconds(session.getMaxInactiveInterval())
            .toString();
    // 결과: "2026-03-30T10:52:43.443Z" (UTC 명시)
}
```

---

## 부록: Hibernate DDL 경고 (세션 문제와 무관)

### 현상
앱 시작 시 아래 WARN이 출력됩니다. 앱은 정상 실행되지만 `tax_invoices` 테이블 스키마 변경이 실패합니다.

```
WARN: Error executing DDL "alter table if exists tax_invoices
  alter column direction set data type varchar(255)"
ERROR: operator does not exist: character varying = invoice_direction
```

### 원인
`TaxInvoice` 엔티티의 `direction`·`invoice_type` 필드가 `String`으로 선언되어 Hibernate가 `varchar(255)`로 매핑하려 합니다. 그러나 DB 컬럼은 PostgreSQL 커스텀 ENUM 타입(`invoice_direction`, `invoice_type`)으로 이미 생성되어 있어 타입 변경이 실패합니다.

### 해결
`@Column`에 `columnDefinition`을 추가해 Hibernate가 해당 컬럼의 DDL을 건드리지 않도록 합니다.

```java
// src/main/java/com/hometax/hometax_be/domain/entity/TaxInvoice.java

@Column(name = "direction", nullable = false, columnDefinition = "invoice_direction")
private String direction;

@Column(name = "invoice_type", nullable = false, columnDefinition = "invoice_type")
private String invoiceType;
```

---

## 재배포 시 주의사항

코드 변경 후에는 반드시 `--build` 플래그로 이미지를 재빌드해야 합니다.

```bash
# 잘못된 방법 — 이미지를 재빌드하지 않아 코드 변경이 반영되지 않음
docker-compose down && docker-compose up

# 올바른 방법
docker-compose up --build
```
