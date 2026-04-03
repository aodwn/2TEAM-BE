# EC2 배포 가이드

## 아키텍처

```
[App EC2 xlarge] port 80
├── hometax-fe  (nginx + React SPA)  ← 브라우저 접속 (port 80)
│   └── /api/* → proxy to hometax-be:8080
└── hometax-be  (Spring Boot)        ← 내부 전용 (port 8080)
    └── DB 연결 → DB_HOST:5432 (private subnet)
    [Docker bridge network: hometax-net]

[DB EC2 - private subnet] port 5432
└── PostgreSQL 15
    └── hometax_db (ENUM + 테이블)
```

- 외부 노출 포트: **80번만** (nginx)
- 백엔드 포트(8080)는 Docker 내부 네트워크에서만 접근 가능
- DB EC2는 private subnet에 위치, App EC2에서 private IP로 연결

---

## 1. DB EC2 준비

### PostgreSQL 설치 (Ubuntu)

```bash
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

### DB 및 ENUM 초기화

```bash
sudo -u postgres psql -c "CREATE ROLE hometax WITH LOGIN PASSWORD 'hometax';"
sudo -u postgres psql -c "CREATE DATABASE hometax_db OWNER hometax;"

sudo -u postgres psql -U hometax -d hometax_db <<'SQL'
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

앱 최초 기동 후 테이블이 생성된 뒤 실행:

```bash
# App EC2에서 DB EC2로 직접 실행
psql -h <DB_HOST> -U hometax -d hometax_db < docs/init.sql
```

> `docs/init.sql`의 앞부분(DB/ROLE 생성, ENUM)은 이미 실행했으므로 INSERT 부분만 필요하다면 해당 부분만 추출해서 실행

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
| App EC2 | 80 (HTTP) | 0.0.0.0/0 (또는 HA Proxy IP) |
| App EC2 | 22 (SSH) | 관리자 IP |
| DB EC2 | 5432 (PostgreSQL) | App EC2 private IP |
| DB EC2 | 22 (SSH) | 관리자 IP |

---

## 8. 헬스체크 엔드포인트

Spring Boot Actuator가 자동 제공 (별도 구현 불필요):

| 엔드포인트 | 용도 |
|-----------|------|
| `/actuator/health` | 전체 헬스 상태 |
| `/actuator/health/liveness` | Docker healthcheck에서 사용 |
| `/actuator/health/readiness` | DB 연결 등 준비 상태 확인 |
| `/actuator/prometheus` | 메트릭 수집 |
