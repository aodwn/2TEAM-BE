# CORS 설정 가이드

> React 프론트엔드와 Docker Hub에서 실행 중인 Java Spring Boot API 간의 CORS 설정 및 통신 구조를 정리한 문서입니다.

---

## 목차

1. [개요](#개요)
2. [Spring Boot CORS 설정](#spring-boot-cors-설정)
3. [React 클라이언트 설정](#react-클라이언트-설정)
4. [환경별 설정](#환경별-설정)
5. [Nginx 프록시 설정](#nginx-프록시-설정)
6. [개발 vs 프로덕션 비교](#개발-vs-프로덕션-비교)
7. [트러블슈팅](#트러블슈팅)

---

## 개요

### 아키텍처

```
┌─────────────────────────────────────────┐
│      React 프론트엔드 (Nginx)            │
│  https://hometax.example.com            │
│  ├─ src/api/client.ts                   │
│  └─ src/api/*.ts (도메인별 서비스)      │
└──────────────────┬──────────────────────┘
                   │
                   │ HTTP 요청
                   │ (CORS 체크)
                   ▼
┌─────────────────────────────────────────┐
│   Java Spring Boot API (Docker)         │
│  https://api.example.com/api/v1         │
│  └─ CORS 설정 필수                      │
└─────────────────────────────────────────┘
```

### 요청 흐름

1. 브라우저가 프론트엔드 로드
2. React 컴포넌트에서 `apiFetch()` 호출
3. `fetch()` 전송 → `OPTIONS` preflight 요청 (CORS 체크)
4. Spring Boot가 CORS 헤더 응답
5. 실제 요청 전송 (`GET`, `POST` 등)
6. 응답 반환

---

## Spring Boot CORS 설정

### 방법 1: WebMvcConfigurer 구현 (권장)

```java
// src/main/java/com/example/config/CorsConfig.java

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class CorsConfig {

    @Bean
    public WebMvcConfigurer corsConfigurer() {
        return new WebMvcConfigurer() {
            @Override
            public void addCorsMappings(CorsRegistry registry) {
                registry.addMapping("/api/**")
                    // 프론트엔드 도메인 (환경별로 다름)
                    .allowedOrigins(
                        "http://localhost:5173",              // 개발
                        "https://hometax.example.com"        // 프로덕션
                    )
                    .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH")
                    .allowedHeaders("*")
                    .allowCredentials(true)
                    .maxAge(3600);  // preflight 캐시 시간 (초)
            }
        };
    }
}
```

### 방법 2: 어노테이션 기반

각 컨트롤러나 메서드에 `@CrossOrigin`:

```java
@RestController
@RequestMapping("/api/v1/dashboard")
@CrossOrigin(
    origins = {"http://localhost:5173", "https://hometax.example.com"},
    allowedHeaders = "*",
    methods = {RequestMethod.GET, RequestMethod.POST},
    allowCredentials = "true",
    maxAge = 3600
)
public class DashboardController {
    // ...
}
```

### 필수 헤더 이해

| 헤더 | 설명 | 값 |
|------|------|-----|
| `Access-Control-Allow-Origin` | 요청을 허가할 출처 | `https://hometax.example.com` |
| `Access-Control-Allow-Credentials` | 쿠키/인증 정보 포함 여부 | `true` (세션 인증 시) |
| `Access-Control-Allow-Methods` | 허가할 HTTP 메서드 | `GET, POST, PUT, DELETE` |
| `Access-Control-Allow-Headers` | 허가할 요청 헤더 | `Content-Type, Authorization` |
| `Access-Control-Max-Age` | preflight 캐시 시간 | `3600` (초) |

---

## React 클라이언트 설정

### 현재 구현 (이미 설정됨)

#### `src/api/client.ts`

```typescript
const BASE_URL = import.meta.env.VITE_API_BASE_URL || '/api/v1'

export interface ApiResponse<T> {
  success: boolean
  data: T
  message: string | null
}

export async function apiFetch<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch(`${BASE_URL}${path}`, {
    ...init,
    credentials: 'include',  // 쿠키/세션 포함
    headers: {
      'Content-Type': 'application/json',
      ...init?.headers,
    },
  })

  const body: ApiResponse<T> = await response.json()

  if (!body.success) {
    throw new ApiError(body.message ?? '알 수 없는 오류가 발생했습니다.', response.status)
  }

  return body.data
}
```

### 핵심 설정

- `credentials: 'include'` → 요청에 쿠키/세션 자동 포함
- `Content-Type: application/json` → Spring Boot 응답 형식 명시
- `BASE_URL` → 환경 변수로 관리

---

## 환경별 설정

### 개발 환경 (로컬)

#### `.env.development`

```ini
# Spring Boot 로컬 서버
VITE_API_BASE_URL=http://localhost:8080/api/v1
```

#### Vite 프록시 설정 (선택사항)

`vite.config.ts`:

```typescript
import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      '/api/': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        secure: false,
      }
    }
  }
})
```

**장점**: 브라우저 CORS 정책 우회, 프록시 방식으로 동작
**주의**: 프로덕션에는 적용 안 됨

#### 개발 실행

```bash
# Spring Boot 실행 (별도 터미널)
java -jar target/app.jar

# React 개발 서버 실행
cd hometax-frontend
npm run dev
```

### 프로덕션 환경 (Docker Hub)

#### `.env.production`

```ini
# Docker Hub에서 실행 중인 API
VITE_API_BASE_URL=https://api.example.com/api/v1
```

**예시 도메인들:**
- `https://api.example.com` - 실제 도메인
- `https://hometax-api.herokuapp.com` - Heroku 배포
- `https://35.123.45.67` - IP 주소 (권장 안 함)

#### 빌드 및 배포

```bash
# 프로덕션 빌드 (.env.production 자동 적용)
npm run build

# 결과물: dist/ 디렉토리
# 이를 Nginx로 서빙

# Docker 빌드
docker build -t hometax-fe .
docker run -p 8080:80 hometax-fe
```

---

## Nginx 프록시 설정

### 같은 Docker Compose 네트워크에서 실행하는 경우

#### `nginx.conf`

```nginx
upstream backend {
    server backend:8080;  # backend 서비스명
}

server {
    listen 80;
    server_name _;

    # 프론트엔드 정적 파일
    location / {
        root /usr/share/nginx/html;
        try_files $uri /index.html;
    }

    # 백엔드 API 프록시
    location /api/ {
        proxy_pass http://backend/api/;
        proxy_http_version 1.1;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;

        # WebSocket 지원 (필요시)
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection "upgrade";
    }
}
```

#### `docker-compose.yml`

```yaml
version: '3.8'

services:
  frontend:
    image: hometax-fe:latest
    ports:
      - "8080:80"
    environment:
      - VITE_API_BASE_URL=/api/v1  # Nginx 프록시 사용
    depends_on:
      - backend

  backend:
    image: hometax-backend:latest
    expose:
      - "8080"
    environment:
      - SPRING_PROFILES_ACTIVE=docker

networks:
  default:
    name: hometax-network
```

**이 경우:**
- `.env.production`에서 `VITE_API_BASE_URL=/api/v1` (상대 경로)
- Nginx가 `/api/` → `http://backend:8080/api/` 프록시
- CORS 설정 불필요 (같은 도메인처럼 동작)

---

## 개발 vs 프로덕션 비교

| 항목 | 개발 | 프로덕션 |
|------|------|---------|
| **프론트엔드** | `http://localhost:5173` | `https://hometax.example.com` |
| **백엔드** | `http://localhost:8080` | Docker Hub `https://api.example.com` |
| **CORS 필요** | 선택 (Vite 프록시 대체 가능) | **필수** |
| **API URL** | `.env.development` 설정 | `.env.production` 설정 |
| **Nginx 필요** | 불필요 | 필수 |
| **세션/쿠키** | 자동 포함 (`credentials: 'include'`) | Spring Boot CORS에서 `allowCredentials: true` |

---

## 트러블슈팅

### 1. CORS 에러: "No 'Access-Control-Allow-Origin' header"

**원인:** Spring Boot에서 CORS 설정 누락 또는 잘못된 도메인

**해결:**
```java
// CorsConfig.java 다시 확인
registry.addMapping("/api/**")
    .allowedOrigins("https://hometax.example.com")  // 정확한 도메인
    .allowedMethods("GET", "POST", "PUT", "DELETE")
    .allowCredentials(true);
```

### 2. Preflight 요청 실패 (OPTIONS 405)

**원인:** `OPTIONS` 메서드를 허가하지 않음

**해결:**
```java
.allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
```

### 3. 쿠키/세션이 전달되지 않음

**원인:**
- React에서 `credentials: 'include'` 누락
- Spring Boot에서 `allowCredentials: true` 누락

**해결:**
```typescript
// React
credentials: 'include'

// Spring Boot
.allowCredentials(true)
```

### 4. 포트 변경 후 작동 안 함

**원인:** `.env` 파일의 API URL이 고정되어 있음

**해결:** 환경 변수 다시 확인
```bash
# 개발
npm run dev  # .env.development 사용

# 프로덕션 빌드
npm run build  # .env.production 사용
```

### 5. localhost에서 preflight 캐시 문제

**원인:** 브라우저 preflight 캐시 (기본 600초)

**해결:**
```bash
# 개발자 도구 (F12)
# Network → Disable cache 체크
# 또는 브라우저 캐시 초기화 (Cmd+Shift+Delete)
```

---

## 환경 변수 체크리스트

### React 프로젝트

```bash
# 개발 실행 전
echo "개발 환경: VITE_API_BASE_URL=http://localhost:8080/api/v1"

# 프로덕션 빌드 전
cat .env.production
# VITE_API_BASE_URL=https://api.example.com/api/v1
```

### Spring Boot 설정

```java
// 환경 변수 또는 application.properties에서 도메인 관리 권장
@Configuration
public class CorsConfig {
    @Value("${cors.allowed-origins}")  // application.yml에서 관리
    private String[] allowedOrigins;

    // CorsConfig 구현...
}
```

**`application.yml` 예시:**
```yaml
cors:
  allowed-origins:
    - http://localhost:5173
    - https://hometax.example.com
```

---

## 참고 자료

- [MDN - CORS](https://developer.mozilla.org/en-US/docs/Web/HTTP/CORS)
- [Spring Boot - CORS](https://spring.io/guides/gs/rest-service-cors/)
- [React - fetch API credentials](https://developer.mozilla.org/en-US/docs/Web/API/fetch#credentials)
