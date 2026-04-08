# CLAUDE.md

이 파일은 Claude Code(claude.ai/code)가 이 저장소에서 작업할 때 참고하는 가이드입니다.

## 프로젝트 개요

`hometax-be`는 한국 세금 관리 서비스(국세청 홈택스)의 Spring Boot 백엔드입니다. 세션 기반 인증, PostgreSQL, Spring Data JPA를 사용합니다. API 엔드포인트 구현이 완료되어 있습니다.

- **베이스 패키지:** `com.hometax.hometax_be`
- **API 기본 URL:** `/api/v1`
- **Java:** 17, **빌드 도구:** Gradle, **Spring Boot:** 3.4.4

## 명령어

```bash
# 로컬 개발 (로컬 PostgreSQL 필요 — docs/db.md 참고)
./gradlew bootRun             # 앱 실행

# 빌드 & 테스트
./gradlew build
./gradlew test
./gradlew test --tests "com.hometax.ClassName.methodName"  # 단일 테스트

# Docker (앱 컨테이너만 — 호스트의 로컬 PostgreSQL에 연결)
docker-compose up             # 앱 컨테이너 실행
```

> DB는 컨테이너화되어 있지 않습니다. 각 개발자가 로컬 PostgreSQL을 직접 실행합니다.
> `application.yml`은 `localhost:5432`를 바라봅니다. `docker-compose`로 실행할 경우, 앱 컨테이너는 `host.docker.internal:5432`로 호스트에 접속합니다.
> 초기 DB 설정(데이터베이스 생성, ENUM 타입)은 `docs/db.md`를 참고하세요.

## 아키텍처

### 패키지 구조

```
com.hometax.hometax_be/
├── config/
│   ├── DataInitializer.java     # 앱 시작 시 초기 데이터 로드
│   ├── JpaAuditConfig.java      # JPA Auditing 활성화 (createdAt/updatedAt)
│   └── SecurityConfig.java      # Spring Security 설정 (CORS, 세션 쿠키, 인증 규칙)
├── controller/                  # @RestController — /api/v1/* 라우트 처리
│   ├── AddressController.java
│   ├── AdjustmentController.java
│   ├── AuthController.java
│   ├── BusinessController.java
│   ├── DashboardController.java
│   ├── InquiryController.java
│   ├── NoticeController.java
│   ├── PaymentController.java
│   └── ProfileController.java
├── service/                     # 비즈니스 로직
│   ├── FileStorageService.java  # 파일 업로드/다운로드/삭제 (로컬 파일시스템)
│   └── ...
├── repository/                  # Spring Data JPA 레포지토리
├── domain/
│   ├── entity/                  # JPA @Entity 클래스
│   ├── enums/                   # Enum 타입 (IncentiveType, StepStatus 등)
│   └── type/
│       └── PgEnumType.java      # PostgreSQL 커스텀 ENUM 매핑
├── dto/                         # 요청/응답 DTO
│   ├── ApiResponse.java         # 공통 응답 래퍼 — 모든 응답에 반드시 사용
│   ├── PagedResponse.java       # 페이지네이션 응답 래퍼
│   ├── GlobalExceptionHandler.java
│   ├── adjustment/
│   ├── auth/
│   ├── business/
│   ├── dashboard/
│   ├── inquiry/
│   ├── notice/
│   ├── payment/
│   └── profile/
└── HometaxBeApplication.java
```

### 응답 규칙

**모든 엔드포인트는 반드시 `ApiResponse<T>`를 사용합니다.** 원시 객체를 직접 반환하지 마세요.

```java
// 성공
return ResponseEntity.ok(ApiResponse.success(data));

// 실패
return ResponseEntity.badRequest().body(ApiResponse.error("오류 메시지"));
```

JSON 형태:
```json
{ "success": true,  "data": { ... }, "message": null }
{ "success": false, "data": null,    "message": "오류 메시지" }
```

### 인증

Spring Session JDBC 기반 세션 인증. 세션은 PostgreSQL에 저장되며(Spring Session이 자동으로 테이블 생성), 로그인 후 모든 보호된 라우트는 세션 쿠키를 사용합니다.

**공개 엔드포인트 (인증 불필요):**
- `/actuator/**`
- `/api/v1/auth/login`
- `/api/v1/notices/**`

### 데이터베이스

PostgreSQL, Hibernate DDL auto=`update`. `docs/db.md`에 정의된 커스텀 ENUM 타입은 Hibernate가 생성하지 못하므로 **앱 시작 전에 SQL로 수동 생성**해야 합니다.

**필수 ENUM 타입:**
```sql
badge_variant, payment_type, invoice_type, invoice_direction, step_status, incentive_type
```

모든 테이블은 `BIGSERIAL` PK와 `created_at`/`updated_at` 감사 컬럼을 가집니다. 전체 스키마는 `docs/db.md`, API 명세는 `docs/api.md` 또는 `docs/api/` 디렉토리를 참고하세요.

### 파일 업로드

로컬 파일시스템 기반. `FileStorageService`가 파일 저장/조회/삭제를 담당합니다.

**업로드 설정 (application.yml):**
```yaml
file:
  upload-dir: ./uploads/invoices
servlet:
  multipart:
    max-file-size: 10MB
    max-request-size: 50MB
```

**파일 저장 구조:** `{upload-dir}/YYYY/MM/DD/{UUID}` (확장자 없는 UUID 파일명)

**보안:**
- 확장자 화이트리스트 검증 (`file.allowed-extensions` 설정)
- MIME 타입 검증
- 경로 탐색(Path Traversal) 공격 방어

**파일 업로드 엔드포인트:**
- `POST /api/v1/business/invoices` — 세금계산서 생성 + 첨부파일 (multipart/form-data)
- `GET /api/v1/business/invoices/{id}/attachments/{attachmentId}/download` — 첨부파일 다운로드
- `POST /api/v1/payment/filing` — 간편신고 제출 + 첨부파일 (multipart/form-data)
- `GET /api/v1/payment/filing/{filingId}/attachments/{attachmentId}/download` — 신고 첨부파일 다운로드

> S3 마이그레이션 계획이 `docs/s3-migration.md`에 문서화되어 있습니다.

### Docker 및 배포

**Dockerfile:**
- 멀티스테이지 빌드: Eclipse Temurin 17 JDK(빌드) → JRE(런타임)
- 헬스체크용 curl 포함
- 포트 8080 노출
- 실행: `java -jar app.jar`

**docker-compose.yml:**
- 로컬 개발: 백엔드 서비스를 포트 8080에서 실행, 호스트의 PostgreSQL(`host.docker.internal:5432`)에 연결
- EC2 배포 설정은 주석 처리되어 있음 (데이터베이스 호스트 변수, 헬스체크, 네트워킹 포함)

**빌드 아티팩트:** `./gradlew build` 실행 시 `build/libs/app.jar` 생성

### API 모듈

| 모듈 | 경로 prefix | 설명 |
|------|------------|------|
| Auth | `/api/v1/auth` | 로그인, 로그아웃, 세션 연장, 현재 사용자 |
| Profile | `/api/v1/profile` | 사용자 정보, 비밀번호, 알림 설정 |
| Dashboard | `/api/v1/dashboard` | 요약 카드, 최근 공지사항 |
| Inquiry | `/api/v1/inquiry` | 발급 내역, 증명서 발급 |
| Payment | `/api/v1/payment` | 일정, 납부 내역, 납부, 간편신고 |
| Adjustment | `/api/v1/adjustment` | 연말정산, 공제 항목, 인센티브 신청 |
| Business | `/api/v1/business` | 세금계산서 (발행/수신), 첨부파일 |
| Notice | `/api/v1/notices` | 공지사항 목록 및 상세 |
| Address | `/api/v1/address` | 주소 검색 |

### 데이터 타입 규칙

- **금액:** `Long` (원 단위)
- **날짜:** `String "YYYY-MM-DD"`
- **일시:** `String ISO 8601 "YYYY-MM-DDTHH:mm:ss"`
- **페이지네이션 목록:** `{ content, totalElements, totalPages, currentPage }` 형태로 래핑

### 테스트

`src/test/java` 아래에 컨트롤러 테스트(9개)와 서비스 테스트(10개)가 구성되어 있습니다. 테스트 구조는 메인 코드와 동일합니다.
