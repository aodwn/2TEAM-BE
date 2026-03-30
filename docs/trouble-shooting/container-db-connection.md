# 트러블슈팅: Docker 컨테이너의 로컬 DB 연결 및 재시작 오류

Docker 컨테이너로 Spring Boot 애플리케이션을 실행할 때 발생하는 무한 재시작 현상과 데이터베이스 연결 오류를 해결한 과정을 정리합니다.

---

## 1. 현상 (Issue)

`docker-compose up` 실행 시 `hometax-be` 컨테이너가 정상적으로 실행되지 않고 무한히 재시작되는 현상 발생.

### 로그 확인 결과 (`docker logs hometax-be`)
```text
Caused by: org.postgresql.util.PSQLException: FATAL: role "postgres" does not exist
...
Caused by: java.lang.IllegalStateException: Failed to determine DatabaseDriver
```
- **주요 원인**: 컨테이너 내부에서 호스트(macOS)의 로컬 PostgreSQL에 접속을 시도했으나, 데이터베이스 사용자(`role`)가 존재하지 않아 연결에 실패함.

---

## 2. 원인 분석 (Root Cause)

### 2.1 데이터베이스 사용자 권한 문제
- Spring Boot 설정(`application.properties` 또는 `docker-compose.yml`)에는 사용자명이 `postgres`로 되어 있으나, 로컬 PostgreSQL 서버에 해당 이름의 Role이 생성되어 있지 않음.

### 2.2 Docker 이미지 빌드 문제 (`Dockerfile`)
- `COPY --from=build /app/build/libs/*.jar app.jar` 설정으로 인해 빌드 시 생성된 두 개의 JAR 파일(`plain.jar`와 실행 가능한 `jar`)이 충돌하거나 잘못된 파일이 실행될 가능성이 있었음.

### 2.3 네트워크 설정
- macOS의 Docker Desktop 환경에서 로컬 호스트에 접근하기 위한 `host.docker.internal` 설정이 명시적이지 않거나 연결이 불안정할 수 있음.

---

## 3. 해결 방법 (Solution)

### 3.1 Dockerfile 수정 (JAR 파일 선택 정교화)
실행 가능한(bootable) JAR 파일만 정확히 복사하도록 필터링을 추가했습니다.

```dockerfile
# Run Stage
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
# plain.jar를 제외한 실행 가능한 jar만 복사
COPY --from=build /app/build/libs/*[!plain].jar app.jar
...
```

### 3.2 docker-compose.yml 최적화
로컬 DB 연결을 위한 환경 변수와 네트워크 호스트 설정을 업데이트했습니다.

```yaml
services:
  hometax-be:
    environment:
      - SPRING_DATASOURCE_URL=jdbc:postgresql://host.docker.internal:5432/hometax_db
      - SPRING_DATASOURCE_USERNAME=hometax
      - SPRING_DATASOURCE_PASSWORD=hometax
      - SPRING_JPA_HIBERNATE_DDL_AUTO=update
    # macOS 호스트 접근을 위한 명시적 설정 추가
    extra_hosts:
      - "host.docker.internal:host-gateway"
    restart: always
```

### 3.3 로컬 PostgreSQL 사용자 생성 (수동 작업)
로컬 DB 서버에 필요한 사용자를 직접 생성하여 권한 문제를 해결했습니다.

```bash
# 터미널에서 실행
psql postgres

# postgres 사용자 생성 및 비밀번호 설정
CREATE ROLE postgres WITH LOGIN PASSWORD 'postgres' SUPERUSER;
```

### 3.4 컨테이너 재빌드
수정된 설정을 적용하기 위해 기존 이미지를 삭제하고 다시 빌드했습니다.
```bash
docker-compose down
docker-compose up --build
```

---

## 4. 결과 및 검증
- DB 연결 성공 후 Spring Boot 애플리케이션이 정상적으로 구동됨.
- `JdbcSessionDataSourceScriptDatabaseInitializer` 등 DB 메타데이터 추출 관련 오류 사라짐.
- 컨테이너가 `Up` 상태를 유지하며 API 요청 대기 상태로 진입.

---

## 5. 추가 트러블슈팅: DB 사용자 불일치 문제 (application.properties vs docs/db.md)

### 현상
`docs/db.md`에 명시된 접속 정보(`username: hometax`, `password: hometax`)와 `application.properties`의 실제 설정(`username: postgres`, `password: postgres`)이 달라, `role "postgres" does not exist` 오류가 지속됨.

로컬 PostgreSQL에 존재하는 Role 목록:
```
donghan | 슈퍼유저, 롤 만들기, DB 만들기, 복제, RLS 통과
hometax |
```

### 원인
초기 `application.properties`가 `postgres` 계정을 바라보고 있었으나, 실제 로컬 환경에는 해당 Role이 없었고 프로젝트 표준(`docs/db.md`)은 `hometax` 계정을 사용하도록 정의되어 있었음.

### 해결 방법

#### 5.1 기존 hometax 롤/DB 초기화 후 재생성

`docs/init.sql` 스크립트를 실행하여 Role과 DB를 깨끗하게 재생성합니다.

```bash
psql -U donghan -f docs/init.sql
```

`docs/init.sql` 주요 내용:
```sql
DROP DATABASE IF EXISTS hometax_db;
DROP ROLE IF EXISTS hometax;

CREATE ROLE hometax WITH LOGIN PASSWORD 'hometax';
CREATE DATABASE hometax_db OWNER hometax;

\c hometax_db hometax

-- ENUM 타입 생성 (Hibernate 자동 생성 불가)
CREATE TYPE badge_variant     AS ENUM ('new', 'import', 'default');
CREATE TYPE payment_type      AS ENUM ('납부', '신고');
CREATE TYPE invoice_type      AS ENUM ('일반', '영세율', '수정');
CREATE TYPE invoice_direction AS ENUM ('issued', 'received');
CREATE TYPE step_status       AS ENUM ('completed', 'active', 'pending');
CREATE TYPE incentive_type    AS ENUM ('근로', '자녀');
```

#### 5.2 application.properties 수정

```properties
spring.datasource.username=hometax
spring.datasource.password=hometax
```

#### 5.3 앱 실행 → 더미데이터 INSERT

```bash
# Hibernate가 테이블을 자동 생성하도록 앱을 먼저 실행
./gradlew bootRun
# 테이블 생성 확인 후 Ctrl+C

# 이후 docs/init.sql의 INSERT 구문 실행 (더미데이터)
psql -U hometax -d hometax_db -f docs/init.sql
```

> **주의**: `init.sql`을 두 번째 실행할 때는 DROP/CREATE/ENUM 구문이 이미 적용된 상태이므로, INSERT 구문만 별도로 실행하거나 오류를 무시하면 됩니다.

---

## 6. 추가 트러블슈팅: docker-compose.yml 환경변수가 application.properties를 덮어쓰는 문제

### 현상

`application.properties`를 `hometax` 계정으로 수정했음에도 동일한 오류가 지속됨.

```
FATAL: role "postgres" does not exist
```

### 원인

`docker-compose.yml`에 하드코딩된 환경변수가 `application.properties` 설정을 **완전히 덮어씁니다**. Spring Boot는 환경변수를 properties 파일보다 높은 우선순위로 처리하기 때문에, properties를 아무리 수정해도 docker-compose 환경변수가 남아 있으면 반영되지 않습니다.

```yaml
# 문제: 기존 docker-compose.yml
environment:
  - SPRING_DATASOURCE_USERNAME=postgres   # application.properties를 덮어씀
  - SPRING_DATASOURCE_PASSWORD=postgres
```

### 해결 방법

`docker-compose.yml`의 환경변수도 `hometax`로 통일합니다.

```yaml
# 수정 후 docker-compose.yml
environment:
  - SPRING_DATASOURCE_URL=jdbc:postgresql://host.docker.internal:5432/hometax_db
  - SPRING_DATASOURCE_USERNAME=hometax
  - SPRING_DATASOURCE_PASSWORD=hometax
  - SPRING_JPA_HIBERNATE_DDL_AUTO=update
```

이후 재빌드:

```bash
docker-compose down
docker-compose up --build
```

### 핵심 교훈

Spring Boot 설정 우선순위: **환경변수 > application.properties**

`docker-compose.yml`에 환경변수가 있다면, `application.properties` 수정만으로는 반영되지 않습니다. **두 파일의 DB 접속 정보는 항상 동일하게 유지**해야 합니다.
