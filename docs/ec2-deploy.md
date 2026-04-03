# EC2 배포 가이드

## 아키텍처

```
[Proxy EC2 - public subnet] port 80
└── HAProxy → App EC2:80 (private subnet)

[App EC2 - private subnet] port 80
├── hometax-fe  (nginx + React SPA)  ← HAProxy에서 전달받음 (port 80)
│   └── /api/* → proxy to hometax-be:8080
└── hometax-be  (Spring Boot)        ← 내부 전용 (port 8080)
    └── DB 연결 → DB_HOST:5432 (private subnet)
    [Docker bridge network: hometax-net]

[DB EC2 - private subnet] port 5432
└── PostgreSQL 15
    └── hometax_db (ENUM + 테이블)
```

- 외부 노출: **Proxy EC2의 80번 포트만** (HAProxy)
- App EC2는 private subnet에 위치, Proxy EC2에서 private IP로 연결
- 백엔드 포트(8080)는 Docker 내부 네트워크에서만 접근 가능
- DB EC2는 private subnet에 위치, App EC2에서 private IP로 연결

---

## 1. DB EC2 준비

### PostgreSQL 설치 (Ubuntu)

```bash
# PostgreSQL 공식 APT 저장소 추가 (Ubuntu 22.04 기본 저장소에는 14까지만 포함)
sudo apt update
sudo apt install -y gnupg
sudo sh -c 'echo "deb http://apt.postgresql.org/pub/repos/apt $(lsb_release -cs)-pgdg main" > /etc/apt/sources.list.d/pgdg.list'
curl -fsSL https://www.postgresql.org/media/keys/ACCC4CF8.asc | sudo gpg --dearmor -o /etc/apt/trusted.gpg.d/postgresql.gpg
sudo apt update
sudo apt install -y postgresql-15
```

### 외부 접속 허용

```bash
# /etc/postgresql/15/main/postgresql.conf
listen_addresses = '*'

# /etc/postgresql/15/main/pg_hba.conf (App EC2 private IP 허용)
host  all  all  <App EC2 private IP>/32  md5

sudo systemctl restart postgresql
```

### 사용자 및 데이터베이스 생성

```bash
sudo -u postgres psql -c "CREATE ROLE hometax WITH LOGIN PASSWORD 'hometax';"
sudo -u postgres psql -c "CREATE DATABASE hometax_db OWNER hometax;"
sudo -u postgres psql -c "GRANT ALL PRIVILEGES ON DATABASE hometax_db TO hometax;"
```

### ENUM 초기화

```bash
sudo -u postgres psql -d hometax_db <<'SQL'
CREATE TYPE badge_variant     AS ENUM ('new', 'import', 'default');
CREATE TYPE payment_type      AS ENUM ('납부', '신고');
CREATE TYPE invoice_type      AS ENUM ('일반', '영세율', '수정');
CREATE TYPE invoice_direction AS ENUM ('issued', 'received');
CREATE TYPE step_status       AS ENUM ('completed', 'active', 'pending');
CREATE TYPE incentive_type    AS ENUM ('근로', '자녀');
SQL
```

---

## 2. App EC2 준비

### Git 설치 및 GitHub 연결

```bash
sudo apt update
sudo apt install -y git

git config --global user.name "your-username"
git config --global user.email "your-email@example.com"
```

Private 레포를 clone하려면 GitHub Personal Access Token(PAT)이 필요:

1. GitHub → Settings → Developer settings → Personal access tokens → Tokens (classic)
2. `repo` 권한 체크 후 토큰 생성
3. clone 시 비밀번호 대신 토큰 입력:

```bash
git clone https://github.com/2Team-Sessac/2TEAM-BE-.git
# Username: your-username
# Password: <생성한 토큰 붙여넣기>
```

매번 입력하지 않으려면 credential 캐시 설정:

```bash
git config --global credential.helper store
```

### Docker 설치

```bash
curl -fsSL https://get.docker.com | sh
sudo usermod -aG docker ubuntu
# 재로그인 후 docker 명령 사용 가능
```

### 소스 코드 클론

두 레포를 **같은 디렉토리**에 클론해야 함 (docker-compose에서 상대 경로 참조):

```bash
mkdir -p ~/app && cd ~/app
git clone <BE repo URL> 2TEAM-BE-
git clone <FE repo URL> 2TEAM-FE
```

디렉토리 구조:
```
~/app/
├── 2TEAM-BE-/
│   ├── docker-compose.yml
│   ├── Dockerfile
│   └── .env.example
└── 2TEAM-FE/
    └── hometax-frontend/
        ├── Dockerfile
        └── nginx.conf
```

---

## 3. 환경변수 설정

```bash
cd ~/app/2TEAM-BE-
cp .env.example .env
vi .env
```

`.env` 내용:
```
# DB EC2 private IP (같은 VPC 내 private subnet)
DB_HOST=10.0.x.x
DB_USERNAME=hometax
DB_PASSWORD=hometax

# 외부 접속 포인트 IP 또는 도메인 (CORS용)
# HA Proxy, LB 등 사용자가 브라우저로 접속하는 주소를 입력
EC2_PUBLIC_IP=3.x.x.x
```

---

## 4. 배포

```bash
cd ~/app/2TEAM-BE-
docker compose up --build -d
```

### 기동 순서 (자동)

1. **hometax-be** 시작 → DB EC2 연결 → Hibernate `ddl-auto=update`로 테이블 자동 생성 → healthcheck 통과
2. **hometax-fe** 시작 (`depends_on: hometax-be`) → nginx 서빙 시작

### 시드 데이터 삽입 (선택)

앱 최초 기동 후 Hibernate가 테이블을 자동 생성한 뒤 실행합니다.

> **주의:** `docs/init.sql`의 앞부분(DROP/CREATE ROLE, CREATE DATABASE, ENUM 생성)은 이미 1단계에서 실행했으므로, **INSERT 부분만** 추출해서 실행해야 합니다.

**DB EC2에서 실행:**

```bash
# DB EC2에 직접 접속하여 실행
sudo -u postgres psql -d hometax_db
```

```sql
-- init.sql의 INSERT 부분만 실행 (DB/ROLE/ENUM 생성 부분 제외)
-- 더미 유저: kimgooksae / 비밀번호: password123
INSERT INTO users (...) VALUES (...);
-- 이하 나머지 INSERT문 실행
```

**또는 App EC2에서 원격 실행:**

```bash
psql -h <DB_HOST> -U hometax -d hometax_db
# 비밀번호: hometax
```

---

## 5. 검증

```bash
# 컨테이너 상태 확인
docker compose ps

# 백엔드 헬스체크 (App EC2 내부에서)
curl http://localhost:8080/actuator/health

# 브라우저에서 확인
# http://<접속 포인트 IP> → React SPA 로딩
# http://<접속 포인트 IP>/api/v1/auth/... → API 응답
```

---

## 6. 운영 명령어

```bash
# 로그 확인
docker compose logs -f              # 전체
docker compose logs -f hometax-be   # 백엔드만
docker compose logs -f hometax-fe   # 프론트엔드만

# 재시작
docker compose restart

# 코드 변경 후 재배포
git pull
docker compose up --build -d

# 중지
docker compose down
```

---

## 7. 보안 그룹

| EC2 | 인바운드 포트 | 소스 |
|-----|-------------|------|
| Proxy EC2 | 80 (HTTP) | 0.0.0.0/0 |
| Proxy EC2 | 22 (SSH) | 관리자 IP |
| App EC2 | 80 (HTTP) | Proxy EC2 private IP |
| App EC2 | 22 (SSH) | 관리자 IP |
| DB EC2 | 5432 (PostgreSQL) | App EC2 private IP |
| DB EC2 | 22 (SSH) | 관리자 IP |

---

## 8. Proxy EC2 준비 (HAProxy)

### HAProxy 설치

```bash
sudo apt update
sudo apt install -y haproxy
```

### 설정

```bash
sudo vi /etc/haproxy/haproxy.cfg
```

기본 설정 아래에 `frontend`와 `backend` 블록을 추가:

```
frontend http_front
    bind *:80
    default_backend app_servers

backend app_servers
    balance roundrobin
    option httpchk GET /actuator/health/liveness
    http-check expect status 200
    server app1 <App EC2 private IP>:80 check
```

- `bind *:80` — 외부에서 80번 포트로 들어오는 요청을 받음
- `balance roundrobin` — App EC2가 여러 대일 경우 라운드로빈 분배 (1대면 무관)
- `option httpchk` — 백엔드 헬스체크 (nginx가 `/actuator`를 Spring Boot로 프록시)
- `server app1` — App EC2의 private IP와 포트

### 설정 검증 및 시작

```bash
# 설정 파일 문법 검증
sudo haproxy -c -f /etc/haproxy/haproxy.cfg

# HAProxy 재시작
sudo systemctl restart haproxy
sudo systemctl enable haproxy

# 상태 확인
sudo systemctl status haproxy
```

### HAProxy 상태 모니터링 (선택)

`haproxy.cfg`에 stats 블록을 추가하면 웹 UI로 상태를 확인할 수 있습니다:

```
frontend stats
    bind *:8404
    stats enable
    stats uri /stats
    stats refresh 10s
```

> `http://<Proxy EC2 public IP>:8404/stats`로 접속. 사용 시 보안 그룹에 8404 포트를 관리자 IP에만 허용할 것.

---

## 9. 헬스체크 엔드포인트

Spring Boot Actuator가 자동 제공 (별도 구현 불필요):

| 엔드포인트 | 용도 |
|-----------|------|
| `/actuator/health` | 전체 헬스 상태 |
| `/actuator/health/liveness` | Docker healthcheck에서 사용 |
| `/actuator/health/readiness` | DB 연결 등 준비 상태 확인 |
| `/actuator/prometheus` | 메트릭 수집 |

---

## 10. 트러블슈팅

### psql 접속 시 peer authentication 에러

```
FATAL: Peer authentication failed for user "hometax"
```

`sudo -u postgres psql -U hometax -d hometax_db`처럼 `-U hometax`를 지정하면, OS 유저(`postgres`)와 DB 유저(`hometax`)가 달라서 peer auth 에러가 발생합니다.

**해결:**
```bash
# 방법 1: postgres 유저로 접속 (-U 옵션 없이)
sudo -u postgres psql -d hometax_db

# 방법 2: TCP 접속으로 md5 인증 사용
psql -h localhost -U hometax -d hometax_db
# 비밀번호: hometax
```

---

### 시드 데이터 INSERT 시 `created_at` NOT NULL 에러

```
ERROR: null value in column "created_at" of relation "users" violates not-null constraint
```

JPA `@CreatedDate`는 **앱(Hibernate)을 통해 저장할 때만** 자동 채워집니다. `psql`에서 직접 INSERT할 때는 Hibernate가 개입하지 않으므로, `created_at`/`updated_at` 컬럼에 `NOW()` 값을 **명시적으로** 넣어야 합니다.

```sql
-- BAD: created_at 누락
INSERT INTO users (user_login_id, name, ...) VALUES ('kimgooksae', '김국세', ...);

-- GOOD: created_at, updated_at 명시
INSERT INTO users (user_login_id, name, ..., created_at, updated_at)
VALUES ('kimgooksae', '김국세', ..., NOW(), NOW());
```

> `docs/init.sql`은 이미 수정 완료되어 있습니다.

---

### FK 제약조건 위반 (`user_id=1 is not present`)

```
ERROR: insert or update on table "payment_schedules" violates foreign key constraint
Key (user_id)=(1) is not present in table "users".
```

PostgreSQL `BIGSERIAL`(auto-increment) 시퀀스는 **INSERT가 실패해도 증가**합니다. 예를 들어 `users` INSERT가 3번 실패 후 성공하면 id가 4가 되지만, 나머지 테이블은 `user_id = 1`을 하드코딩하고 있어서 FK 에러가 발생합니다.

**해결 — 전체 데이터 삭제 후 시퀀스 리셋:**

```sql
-- 자식 테이블부터 역순 삭제
DELETE FROM incentive_applications;
DELETE FROM adjustment_deductions;
DELETE FROM adjustment_progresses;
DELETE FROM tax_invoices;
DELETE FROM inquiry_histories;
DELETE FROM payment_histories;
DELETE FROM payment_schedules;
DELETE FROM notices;
DELETE FROM users;

-- 시퀀스 리셋 (id가 1부터 다시 시작)
ALTER SEQUENCE users_id_seq RESTART WITH 1;
ALTER SEQUENCE notices_id_seq RESTART WITH 1;
ALTER SEQUENCE payment_schedules_id_seq RESTART WITH 1;
ALTER SEQUENCE payment_histories_id_seq RESTART WITH 1;
ALTER SEQUENCE inquiry_histories_id_seq RESTART WITH 1;
ALTER SEQUENCE tax_invoices_id_seq RESTART WITH 1;
ALTER SEQUENCE adjustment_progresses_id_seq RESTART WITH 1;
ALTER SEQUENCE adjustment_deductions_id_seq RESTART WITH 1;
ALTER SEQUENCE incentive_applications_id_seq RESTART WITH 1;
```

리셋 후 INSERT를 다시 실행하면 `users.id = 1`부터 시작합니다.

---

### init.sql과 Entity 클래스 불일치

`docs/db.md`의 스키마 설계와 실제 JPA Entity 간에 차이가 있을 수 있습니다. init.sql 작성 시 **Entity 클래스를 기준으로** INSERT문을 작성해야 합니다.

| 항목 | db.md 설계 | 실제 Entity | init.sql 대응 |
|------|-----------|------------|--------------|
| `payment_histories.schedule_id` | FK 있음 | **필드 없음** | INSERT에서 제거 |
| `incentive_applications.incentive_type` | PG ENUM (`'근로'`, `'자녀'`) | `@Enumerated(EnumType.STRING)` | `'WORK'`, `'CHILDREN'` 사용 |
| `inquiry_histories.updated_at` | 있음 | **필드 없음** | INSERT에서 제거 |
| `tax_invoices.updated_at` | 있음 | **필드 없음** | INSERT에서 제거 |
| `tax_invoices.confirmed` | 있음 | `boolean NOT NULL` | INSERT에 `FALSE` 명시 필수 |

---

### 로그인 401 에러 (BCrypt 해시 불일치)

더미 유저의 BCrypt 해시가 실제 비밀번호와 맞지 않으면, 백엔드 로그에 에러 없이 401이 반환됩니다 (정상적인 인증 실패 응답이므로).

**확인 방법:**
```bash
# App EC2에서 직접 로그인 API 호출
docker compose exec hometax-be curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"userId":"kimgooksae","password":"password123"}'
```

응답이 `"아이디 또는 비밀번호가 올바르지 않습니다"`라면 해시가 맞지 않는 것입니다.

**해결 — 올바른 해시로 UPDATE:**
```bash
# App EC2에서 Spring Boot의 BCryptPasswordEncoder로 해시 생성
docker compose exec hometax-be java -cp /app/app.jar \
  -Dloader.main=com.hometax.hometax_be.HometaxBeApplication \
  org.springframework.boot.loader.launch.JarLauncher --encode-password password123
```

위 방법이 안 되면 온라인 BCrypt 생성기에서 `password123`의 해시를 생성한 뒤:
```sql
-- DB EC2에서 실행
UPDATE users SET password_hash = '<새 BCrypt 해시>' WHERE user_login_id = 'kimgooksae';
```

---

### Docker 로그 확인

문제 발생 시 가장 먼저 확인할 것:

```bash
# App EC2에서 실행
docker compose logs -f hometax-be    # Spring Boot 로그
docker compose logs -f hometax-fe    # nginx 로그
docker compose ps                     # 컨테이너 상태 (healthy/unhealthy)
```

Spring Boot 로그에서 Hibernate SQL이 보이는데 에러가 없다면, 비즈니스 로직 상의 정상 실패 응답(401, 404 등)일 가능성이 높습니다. 브라우저 개발자 도구 Network 탭에서 **응답 body**를 확인하세요.
