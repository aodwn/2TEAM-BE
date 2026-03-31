# Frontend 연동 가이드 (React + Nginx ↔ Spring Boot)

## 아키텍처 개요

```
[Browser]
    │
    │  HTTP (port 80 / 443)
    ▼
[Nginx]
    ├── /          → React 정적 파일 서빙
    └── /api/      → proxy_pass → Spring Boot (port 8080)
                              │
                              └── PostgreSQL (localhost:5432)
```

Nginx가 리버스 프록시 역할을 하여 `/api/` 경로의 요청을 백엔드로 전달합니다.
React 앱과 백엔드가 **같은 오리진(도메인:포트)** 으로 노출되므로, 브라우저 입장에서는 Same-Origin 요청이 됩니다.

---

## 1. 백엔드 CORS 설정

> **Nginx 프록시를 사용하는 경우** React와 API가 같은 오리진으로 묶이므로 CORS 문제가 발생하지 않습니다.
> 단, **개발 환경에서 React dev server(예: `localhost:3000`)와 Spring Boot(`localhost:8080`)를 직접 연결하는 경우** CORS 설정이 필요합니다.

### SecurityConfig에 CORS 추가

`src/main/java/com/hometax/hometax_be/config/SecurityConfig.java` 를 아래와 같이 수정합니다.

```java
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of(
            "http://localhost:3000",   // React dev server
            "http://localhost:80",     // Nginx (개발)
            "https://yourdomain.com"   // 운영 도메인 (배포 시 추가)
        ));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);  // 세션 쿠키 전달 필수
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/v1/auth/login").permitAll()
                        .requestMatchers("/api/v1/notices/**").permitAll()
                        .anyRequest().authenticated()
                );
        return http.build();
    }
}
```

추가 import:
```java
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.util.List;
```

---

## 2. Nginx 설정

### nginx.conf (핵심 설정)

```nginx
server {
    listen 80;
    server_name localhost;

    # React 정적 파일 서빙
    location / {
        root   /usr/share/nginx/html;
        index  index.html;
        try_files $uri $uri/ /index.html;  # React Router 지원
    }

    # Spring Boot API 프록시
    location /api/ {
        proxy_pass         http://localhost:8080;   # 또는 docker-compose 환경이면 http://hometax-be:8080
        proxy_http_version 1.1;

        # 실제 클라이언트 IP 전달
        proxy_set_header   Host              $host;
        proxy_set_header   X-Real-IP         $remote_addr;
        proxy_set_header   X-Forwarded-For   $proxy_add_x_forwarded_for;
        proxy_set_header   X-Forwarded-Proto $scheme;

        # 세션 쿠키 전달 (필수)
        proxy_set_header   Cookie            $http_cookie;
        proxy_pass_header  Set-Cookie;
    }
}
```

> **주의:** `proxy_pass http://localhost:8080;` 에서 `/api/` 경로를 제거하지 않아야 합니다.
> 백엔드 컨트롤러가 `/api/v1/...` 전체 경로를 기준으로 매핑되어 있습니다.

### Docker Compose 환경에서의 Nginx 설정

Nginx와 백엔드가 같은 Docker 네트워크에 있을 경우 서비스 이름으로 연결합니다.

```nginx
location /api/ {
    proxy_pass http://hometax-be:8080;
    ...
}
```

---

## 3. 세션 인증 처리 (프론트엔드)

이 프로젝트는 **세션 쿠키 기반 인증**을 사용합니다. JWT 토큰 방식이 아닙니다.

### 핵심 원칙

- 로그인 후 서버가 `Set-Cookie: SESSION=...` 헤더를 응답에 포함합니다.
- 이후 모든 요청에 쿠키가 자동으로 포함되어야 합니다.
- **모든 API 요청에 `credentials: 'include'`(fetch) 또는 `withCredentials: true`(axios) 설정 필수**

### Axios 설정 예시

```javascript
// api/client.js
import axios from 'axios';

const apiClient = axios.create({
  baseURL: '/api/v1',          // Nginx 프록시를 통해 상대경로 사용
  withCredentials: true,       // 세션 쿠키 자동 포함 (필수)
  headers: {
    'Content-Type': 'application/json',
  },
});

// 401 응답 시 로그인 페이지로 이동
apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401) {
      window.location.href = '/login';
    }
    return Promise.reject(error);
  }
);

export default apiClient;
```

### Fetch API 사용 시

```javascript
const response = await fetch('/api/v1/profile', {
  credentials: 'include',   // 쿠키 포함 필수
});
```

---

## 4. 인증 플로우

```
1. POST /api/v1/auth/login  { userId, password }
   → 성공 시 응답 헤더에 Set-Cookie: SESSION=xxx 포함
   → 브라우저가 쿠키 자동 저장

2. 이후 모든 요청에 Cookie: SESSION=xxx 자동 첨부

3. GET /api/v1/auth/me  → 현재 로그인 유저 확인
   → 401 응답 시 세션 만료, 재로그인 필요

4. POST /api/v1/auth/session/extend  → 세션 연장

5. POST /api/v1/auth/logout  → 세션 삭제, 쿠키 무효화
```

---

## 5. API 응답 형식

모든 응답은 `ApiResponse<T>` 래퍼를 사용합니다.

```json
// 성공
{
  "success": true,
  "data": { ... },
  "message": null
}

// 실패
{
  "success": false,
  "data": null,
  "message": "오류 메시지"
}
```

페이지네이션 응답:
```json
{
  "success": true,
  "data": {
    "content": [ ... ],
    "totalElements": 100,
    "totalPages": 10,
    "currentPage": 0
  }
}
```

---

## 6. 공개 엔드포인트 (인증 불필요)

| 엔드포인트 | 설명 |
|-----------|------|
| `POST /api/v1/auth/login` | 로그인 |
| `GET /api/v1/notices` | 공지사항 목록 |
| `GET /api/v1/notices/{id}` | 공지사항 상세 |

나머지 모든 엔드포인트는 인증(세션 쿠키) 필요. 미인증 시 `401 Unauthorized` 반환.

---

## 7. 연동 테스트 순서

### Step 1. 백엔드 단독 확인 (curl)

```bash
# 로그인 + 쿠키 저장
curl -c cookies.txt -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"userId": "kimgooksae", "password": "password123"}'

# 쿠키를 이용한 인증 요청
curl -b cookies.txt http://localhost:8080/api/v1/auth/me

# 프로필 조회
curl -b cookies.txt http://localhost:8080/api/v1/profile
```

### Step 2. Nginx 프록시 경유 확인

```bash
# Nginx 포트(80)를 통해 동일 테스트 반복
curl -c cookies.txt -X POST http://localhost:80/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"userId": "kimgooksae", "password": "password123"}'

curl -b cookies.txt http://localhost:80/api/v1/auth/me
```

### Step 3. 브라우저 개발자도구 확인

1. Network 탭에서 `/api/v1/auth/login` 응답 헤더에 `Set-Cookie` 존재 여부 확인
2. Application → Cookies에서 `SESSION` 쿠키가 저장되었는지 확인
3. 이후 요청의 Request Headers에 `Cookie: SESSION=...` 포함 여부 확인

### Step 4. React 앱에서 확인

```javascript
// 로그인 후 /auth/me 호출 결과로 인증 상태 확인
const response = await apiClient.get('/auth/me');
console.log(response.data);
// { success: true, data: { userId: "kimgooksae", name: "김국세", sessionExpiresAt: "..." } }
```

---

## 8. 자주 발생하는 문제

### 401 Unauthorized 계속 반환

- `withCredentials: true` 또는 `credentials: 'include'` 누락 여부 확인
- Nginx의 `proxy_pass_header Set-Cookie;` 설정 누락 여부 확인
- 개발 환경에서 직접 연결 시 백엔드 CORS `allowCredentials(true)` 설정 확인

### CORS 오류 (개발 환경 직접 연결 시)

- SecurityConfig의 `corsConfigurationSource`에 React dev server 오리진(`http://localhost:3000`) 추가 여부 확인
- `allowCredentials(true)` 와 `allowedOrigins("*")` 는 함께 사용 불가 — 반드시 명시적 오리진 지정

### React Router 새로고침 시 404

- Nginx `try_files $uri $uri/ /index.html;` 설정 확인
- React의 모든 클라이언트 사이드 라우팅이 `index.html`로 폴백되어야 함

### 세션 만료 후 API 오류

- 401 응답 시 로그인 페이지로 리다이렉트하는 axios interceptor 적용 권장 (3번 항목 참고)

---

## 9. 테스트 계정

앱 시작 시 `DataInitializer`가 자동으로 시드 데이터를 생성합니다.

| 항목 | 값 |
|------|-----|
| userId | `kimgooksae` |
| password | `password123` |
| name | 김국세 |
