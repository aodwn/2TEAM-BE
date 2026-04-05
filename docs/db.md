# Hometax DB 설계 문서 (PostgreSQL)

> API 명세서(`api.md`) 기반 PostgreSQL 테이블 설계.
> 모든 테이블은 `id BIGSERIAL PRIMARY KEY` + `created_at` / `updated_at` 기본 컬럼을 갖습니다.

---

## 로컬 DB 초기 설정 (팀원 필수)

DB는 컨테이너화하지 않으므로, 팀원 각자 로컬 PostgreSQL을 설치하고 아래 순서대로 초기 설정합니다.

### 1. 데이터베이스 생성

```sql
CREATE DATABASE hometax_db;
```

접속 정보 (application.properties 기본값):
- **host:** `localhost:5432`
- **username:** `hometax`
- **password:** `hometax`

### 2. 커스텀 ENUM 타입 생성

Hibernate는 PostgreSQL 커스텀 ENUM을 자동 생성할 수 없으므로, **앱 실행 전 반드시 수동으로 실행**해야 합니다.

```sql
CREATE TYPE badge_variant    AS ENUM ('new', 'import', 'default');
CREATE TYPE payment_type     AS ENUM ('납부', '신고');
CREATE TYPE invoice_type     AS ENUM ('일반', '영세율', '수정');
CREATE TYPE invoice_direction AS ENUM ('issued', 'received');
CREATE TYPE step_status      AS ENUM ('completed', 'active', 'pending');
CREATE TYPE incentive_type   AS ENUM ('근로', '자녀');
CREATE TYPE tax_type         AS ENUM ('VAT', 'GLOBAL_INCOME', 'CORPORATE', 'WITHHOLDING', 'CAPITAL_GAINS', 'GIFT');
```

### 3. 테이블 생성

앱을 처음 실행하면 Hibernate(`ddl-auto=update`)가 테이블을 자동으로 생성합니다.
Spring Session 테이블도 자동으로 생성됩니다.

---

## 목차

1. [ERD 개요](#1-erd-개요)
2. [공통 ENUM 타입](#2-공통-enum-타입)
3. [사용자/인증](#3-사용자인증)
4. [공지사항](#4-공지사항)
5. [조회/발급](#5-조회발급)
6. [신고/납부](#6-신고납부)
7. [장려금/연말정산](#7-장려금연말정산)
8. [사업장/전자세금계산서](#8-사업장전자세금계산서)
9. [인덱스 요약](#9-인덱스-요약)

---

## 1. ERD 개요

```
users
 ├── sessions
 ├── notices (작성자 FK, 선택)
 ├── inquiry_histories
 ├── payment_schedules
 ├── payment_histories
 ├── tax_filings              ← 빠른 신고 제출 이력 (세목별 상세 데이터)
 │    └── tax_filing_attachments  ← 신고 첨부서류
 ├── adjustment_progresses
 │    └── adjustment_deductions
 ├── incentive_applications
 └── tax_invoices (발급 / 수신 모두)
```

모든 업무 데이터는 `user_id`로 `users` 테이블을 참조합니다.

---

## 2. 공통 ENUM 타입

```sql
-- 배지 유형 (프론트 BadgeVariant 와 1:1 대응)
CREATE TYPE badge_variant AS ENUM ('new', 'import', 'default');

-- 납부/신고 구분
CREATE TYPE payment_type AS ENUM ('납부', '신고');

-- 세금계산서 유형
CREATE TYPE invoice_type AS ENUM ('일반', '영세율', '수정');

-- 세금계산서 방향
CREATE TYPE invoice_direction AS ENUM ('issued', 'received');

-- 연말정산 단계 상태
CREATE TYPE step_status AS ENUM ('completed', 'active', 'pending');

-- 장려금 유형
CREATE TYPE incentive_type AS ENUM ('근로', '자녀');

-- 빠른 신고 세목 유형
CREATE TYPE tax_type AS ENUM ('VAT', 'GLOBAL_INCOME', 'CORPORATE', 'WITHHOLDING', 'CAPITAL_GAINS', 'GIFT');
```

---

## 3. 사용자/인증

### `users`

```sql
CREATE TABLE users (
    id                  BIGSERIAL       PRIMARY KEY,
    user_login_id       VARCHAR(50)     NOT NULL UNIQUE,       -- 로그인 ID
    password_hash       VARCHAR(255)    NOT NULL,              -- bcrypt 해시
    name                VARCHAR(50)     NOT NULL,
    resident_id_masked  VARCHAR(20)     NOT NULL,              -- "******-*******" 마스킹 저장
    email               VARCHAR(100),
    phone               VARCHAR(20),
    address             VARCHAR(255),
    address_detail      VARCHAR(100),
    notify_email        BOOLEAN         NOT NULL DEFAULT TRUE,
    notify_sms          BOOLEAN         NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);
```

> **주민등록번호 원본은 저장하지 않습니다.** 마스킹 문자열만 보관하거나,
> 본인 인증 연동이 필요한 경우 별도의 암호화 컬럼을 추가하세요.

---

### `sessions`

Spring Session JDBC를 사용할 경우 라이브러리가 자동으로 테이블을 생성합니다.
직접 관리하는 경우 아래 스키마를 사용합니다.

```sql
CREATE TABLE sessions (
    id              VARCHAR(36)     PRIMARY KEY,               -- UUID
    user_id         BIGINT          NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    expires_at      TIMESTAMPTZ     NOT NULL,
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_sessions_user_id ON sessions(user_id);
CREATE INDEX idx_sessions_expires_at ON sessions(expires_at);
```

---

## 4. 공지사항

### `notices`

```sql
CREATE TABLE notices (
    id          BIGSERIAL       PRIMARY KEY,
    badge       badge_variant   NOT NULL DEFAULT 'default',
    badge_label VARCHAR(20)     NOT NULL,                      -- "신규", "중요", "일반"
    title       VARCHAR(200)    NOT NULL,
    content     TEXT,
    published_at DATE           NOT NULL,
    created_at  TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_notices_published_at ON notices(published_at DESC);
```

---

## 5. 조회/발급

### `inquiry_histories`

사용자의 조회·발급·처리 이력을 기록합니다.

```sql
CREATE TABLE inquiry_histories (
    id          BIGSERIAL       PRIMARY KEY,
    user_id     BIGINT          NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    badge       badge_variant   NOT NULL,
    badge_label VARCHAR(20)     NOT NULL,                      -- "발급", "조회", "처리"
    title       VARCHAR(200)    NOT NULL,                      -- 문서명 (예: "사업자등록증명")
    status      VARCHAR(20)     NOT NULL,                      -- "발급완료", "조회완료", "승인완료", "처리중"
    acted_at    DATE            NOT NULL,
    created_at  TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_inquiry_histories_user_id ON inquiry_histories(user_id);
CREATE INDEX idx_inquiry_histories_acted_at ON inquiry_histories(acted_at DESC);
```

---

### `certificate_issuances`

세금 증명서 발급 신청 (`POST /inquiry/certificate`) 결과를 별도 관리합니다.

```sql
CREATE TABLE certificate_issuances (
    id              BIGSERIAL       PRIMARY KEY,
    user_id         BIGINT          NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    issuance_no     VARCHAR(30)     NOT NULL UNIQUE,           -- "ISS-2026-00123"
    cert_type       VARCHAR(50)     NOT NULL,                  -- "사업자등록증명", "납세증명" 등
    purpose         VARCHAR(100),
    submit_to       VARCHAR(100),
    issued_at       TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_certificate_issuances_user_id ON certificate_issuances(user_id);
```

---

## 6. 신고/납부

### `payment_schedules`

납부/신고 예정 항목. 기한 도래 여부는 `deadline`과 현재 날짜로 계산합니다.

```sql
CREATE TABLE payment_schedules (
    id              BIGSERIAL       PRIMARY KEY,
    user_id         BIGINT          NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    badge           badge_variant   NOT NULL,
    badge_label     VARCHAR(20)     NOT NULL,                  -- "기한임박", "예정", "환급예정"
    tax_name        VARCHAR(50)     NOT NULL,                  -- "부가가치세", "종합소득세", "원천세"
    tax_period      VARCHAR(30)     NOT NULL,                  -- "2026년 1기"
    deadline        DATE            NOT NULL,
    amount          BIGINT,                                    -- NULL = 환급예정 등 미확정
    is_paid         BOOLEAN         NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_payment_schedules_user_id ON payment_schedules(user_id);
CREATE INDEX idx_payment_schedules_deadline ON payment_schedules(deadline);
```

---

### `payment_histories`

실제 납부/신고 완료 이력.

```sql
CREATE TABLE payment_histories (
    id              BIGSERIAL       PRIMARY KEY,
    user_id         BIGINT          NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    schedule_id     BIGINT          REFERENCES payment_schedules(id) ON DELETE SET NULL,
    payment_no      VARCHAR(30)     UNIQUE,                    -- "PAY-2026-00456" (납부인 경우)
    payment_type    payment_type    NOT NULL,                  -- '납부' | '신고'
    badge_label     VARCHAR(20)     NOT NULL,
    tax_name        VARCHAR(50)     NOT NULL,
    amount          BIGINT,                                    -- 신고만 한 경우 NULL
    status          VARCHAR(20)     NOT NULL,                  -- "납부완료", "신고완료"
    payment_method  VARCHAR(20),                               -- "계좌이체", "신용카드", "간편결제"
    paid_at         TIMESTAMPTZ,
    acted_at        DATE            NOT NULL,
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_payment_histories_user_id ON payment_histories(user_id);
CREATE INDEX idx_payment_histories_acted_at ON payment_histories(acted_at DESC);
```

---

### `tax_filings`

빠른 신고(`POST /payment/filing`) 제출 이력. 세목별 신고 상세 데이터를 보관합니다.
신고 완료 시 `payment_histories`에도 요약 레코드(`payment_type = '신고'`)를 함께 삽입하여
납부/신고 통합 이력 조회(GET /payment/history)에서 노출합니다.

```sql
CREATE TABLE tax_filings (
    id              BIGSERIAL       PRIMARY KEY,
    user_id         BIGINT          NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    filing_no       VARCHAR(30)     NOT NULL UNIQUE,            -- "FIL-2026-00512"
    tax_type        tax_type        NOT NULL,                   -- 세목 ENUM
    tax_period      VARCHAR(50)     NOT NULL,                   -- "2026년 1기", "2025년 귀속" 등
    deadline        DATE,                                       -- 신고 기한 (수시신고는 NULL)
    tax_amount      BIGINT,                                     -- 신고 세액 (없으면 NULL)
    form_data       JSONB           NOT NULL,                   -- 세목별 신고서 상세 내용
    status          VARCHAR(20)     NOT NULL DEFAULT '신고완료', -- "신고완료" | "처리중"
    filed_at        TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_tax_filings_user_id  ON tax_filings(user_id);
CREATE INDEX idx_tax_filings_tax_type ON tax_filings(user_id, tax_type);
CREATE INDEX idx_tax_filings_filed_at ON tax_filings(filed_at DESC);
```

**`form_data` JSONB 구조 (세목별)**

| `tax_type` | `form_data` 주요 키 |
|------------|----------------------|
| `VAT` | `taxPeriod`, `taxpayerType`, `taxableAmount`, `taxAmount` |
| `GLOBAL_INCOME` | `taxYear`, `incomeTypes[]`, `totalIncome`, `necessaryExpenses` |
| `CORPORATE` | `fiscalYear`, `corporationType`, `taxableIncome`, `calculatedTax` |
| `WITHHOLDING` | `taxYearMonth`, `paymentYearMonth`, `withholdingTax`, `localIncomeTax` |
| `CAPITAL_GAINS` | `taxYear`, `assetType`, `transferAmount`, `acquisitionAmount`, `necessaryExpenses`, `transferDate`, `acquisitionDate` |
| `GIFT` | `taxYear`, `giftDate`, `donorName`, `donorRelation`, `giftAssetType`, `giftAmount` |

> **`prefilled` 데이터 출처:** 7-6(`GET /payment/filing/{taxType}/form`) 에서 반환하는 `prefilled` 값은
> `payment_schedules` 테이블에서 해당 사용자·세목과 일치하는 미납 예정 건의 `amount`, `tax_period`, `deadline`을 읽어옵니다.
> 일치하는 예정 건이 없으면 `prefilled: null`을 반환합니다.

---

### `tax_filing_attachments`

빠른 신고(`POST /payment/filing`) 제출 시 첨부한 증빙서류를 관리합니다.
`invoice_attachments`와 동일한 구조이며, FK 대상만 `tax_filings`입니다.
파일은 `./uploads/filings/YYYY/MM/DD/UUID` 경로에 저장됩니다.

```sql
CREATE TABLE tax_filing_attachments (
    id                 BIGSERIAL    PRIMARY KEY,
    tax_filing_id      BIGINT       NOT NULL REFERENCES tax_filings(id) ON DELETE CASCADE,
    original_file_name VARCHAR(255) NOT NULL,
    stored_file_name   VARCHAR(255) NOT NULL,           -- UUID (확장자 제거)
    file_path          VARCHAR(500) NOT NULL,           -- filings/YYYY/MM/DD/UUID
    file_size          BIGINT       NOT NULL,
    content_type       VARCHAR(100),
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_tax_filing_attachments_filing_id ON tax_filing_attachments(tax_filing_id);
```

**세목별 주요 첨부서류**

| `tax_type` | 첨부 필요성 | 주요 서류 |
|------------|-----------|-----------|
| `VAT` | 선택 | 세금계산서 합계표, 영수증 |
| `GLOBAL_INCOME` | 선택 | 소득 증빙, 경비 영수증 |
| `CORPORATE` | 높음 | 재무제표, 세무조정계산서 |
| `WITHHOLDING` | 낮음 | 지급명세서 |
| `CAPITAL_GAINS` | 높음 | 매매계약서, 취득·양도 증빙 |
| `GIFT` | 높음 | 증여계약서, 재산평가 서류 |

> 6개 세목 모두 첨부는 선택사항(`required = false`)입니다.
> 허용 확장자·최대 크기는 `invoice_attachments`와 동일 (pdf, png, jpg, jpeg, gif, xlsx, xls, docx, doc / 10MB)

---

## 7. 장려금/연말정산

### `adjustment_progresses`

사용자별 연도별 연말정산 진행 상태.

```sql
CREATE TABLE adjustment_progresses (
    id                  BIGSERIAL   PRIMARY KEY,
    user_id             BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    tax_year            SMALLINT    NOT NULL,                  -- 귀속연도 (예: 2025)
    current_step        SMALLINT    NOT NULL DEFAULT 1,        -- 1~4
    total_steps         SMALLINT    NOT NULL DEFAULT 4,
    estimated_refund    BIGINT,                                -- 예상 환급액 (원)
    submission_no       VARCHAR(30) UNIQUE,                    -- "ADJ-2026-00789" 제출 후 부여
    submitted_at        TIMESTAMPTZ,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, tax_year)
);

CREATE INDEX idx_adjustment_progresses_user_id ON adjustment_progresses(user_id);
```

---

### `adjustment_deductions`

연말정산 공제 항목. `adjustment_progress`에 종속됩니다.

```sql
CREATE TABLE adjustment_deductions (
    id              BIGSERIAL       PRIMARY KEY,
    progress_id     BIGINT          NOT NULL REFERENCES adjustment_progresses(id) ON DELETE CASCADE,
    category        VARCHAR(50)     NOT NULL,                  -- "기본공제", "특별소득공제", "특별세액공제", "기타공제"
    name            VARCHAR(100)    NOT NULL,                  -- 공제 항목명
    amount          BIGINT          NOT NULL,
    deduction_limit BIGINT,                                    -- NULL = 한도 없음
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_adjustment_deductions_progress_id ON adjustment_deductions(progress_id);
```

---

### `incentive_applications`

근로·자녀 장려금 신청 내역.

```sql
CREATE TABLE incentive_applications (
    id              BIGSERIAL       PRIMARY KEY,
    user_id         BIGINT          NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    application_no  VARCHAR(30)     NOT NULL UNIQUE,           -- "INC-2026-00321"
    incentive_type  incentive_type  NOT NULL,                  -- '근로' | '자녀'
    tax_year        SMALLINT        NOT NULL,
    bank_code       VARCHAR(10),
    account_number  VARCHAR(30),
    amount          BIGINT,                                    -- 지급완료 후 확정
    status          VARCHAR(20)     NOT NULL DEFAULT '심사중', -- "심사중", "지급완료", "반려"
    applied_at      DATE            NOT NULL,
    paid_at         DATE,
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_incentive_applications_user_id ON incentive_applications(user_id);
CREATE INDEX idx_incentive_applications_tax_year ON incentive_applications(tax_year);
```

---

## 8. 사업장/전자세금계산서

발급과 수신을 단일 테이블로 관리합니다. `direction` 컬럼으로 구분합니다.

### `tax_invoices`

```sql
CREATE TABLE tax_invoices (
    id              BIGSERIAL           PRIMARY KEY,
    user_id         BIGINT              NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    invoice_no      VARCHAR(30)         UNIQUE,                -- "INV-2026-001234"
    direction       invoice_direction   NOT NULL,              -- 'issued' | 'received'
    invoice_type    invoice_type        NOT NULL DEFAULT '일반', -- '일반' | '영세율' | '수정'

    -- 상대방 정보 (발급 시 수신자, 수신 시 공급자)
    counterpart_business_no  VARCHAR(20),                      -- 사업자등록번호
    counterpart_name         VARCHAR(100) NOT NULL,

    supply_amount   BIGINT              NOT NULL,
    tax_amount      BIGINT              NOT NULL,
    item_name       VARCHAR(200),

    -- 상태
    transmitted     BOOLEAN             NOT NULL DEFAULT FALSE, -- 국세청 전송 여부 (발급)
    confirmed       BOOLEAN             NOT NULL DEFAULT FALSE, -- 수신자 확인 여부 (수신)
    confirmed_at    TIMESTAMPTZ,

    invoice_date    DATE                NOT NULL,
    created_at      TIMESTAMPTZ         NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ         NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_tax_invoices_user_id ON tax_invoices(user_id);
CREATE INDEX idx_tax_invoices_direction ON tax_invoices(user_id, direction);
CREATE INDEX idx_tax_invoices_invoice_date ON tax_invoices(invoice_date DESC);
CREATE INDEX idx_tax_invoices_transmitted ON tax_invoices(user_id, transmitted) WHERE direction = 'issued';
```

---

## 9. 인덱스 요약

| 테이블 | 인덱스 컬럼 | 용도 |
|--------|------------|------|
| `sessions` | `user_id`, `expires_at` | 세션 조회, 만료 정리 |
| `notices` | `published_at DESC` | 최신 공지 조회 |
| `inquiry_histories` | `user_id`, `acted_at DESC` | 사용자별 이력 페이징 |
| `payment_schedules` | `user_id`, `deadline` | 기한 임박 건 정렬 |
| `payment_histories` | `user_id`, `acted_at DESC` | 사용자별 납부 이력 |
| `tax_filings` | `user_id`, `user_id + tax_type`, `filed_at DESC` | 세목별 신고 이력 조회 |
| `tax_filing_attachments` | `tax_filing_id` | 신고별 첨부파일 조회 |
| `adjustment_progresses` | `user_id` | 연도별 진행 상태 조회 |
| `adjustment_deductions` | `progress_id` | 연말정산 공제 항목 조회 |
| `incentive_applications` | `user_id`, `tax_year` | 장려금 신청 이력 |
| `tax_invoices` | `user_id + direction`, `invoice_date DESC`, `transmitted` | 방향별 조회, 미전송 필터 |

---

## 부록 — updated_at 자동 갱신 트리거

각 테이블에 대해 아래 트리거를 적용하면 `updated_at`을 자동으로 관리할 수 있습니다.

```sql
CREATE OR REPLACE FUNCTION set_updated_at()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- 예시: users 테이블에 적용
CREATE TRIGGER trg_users_updated_at
BEFORE UPDATE ON users
FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- 나머지 테이블에도 동일하게 적용
-- (notices, inquiry_histories, payment_schedules, payment_histories,
--  adjustment_progresses, adjustment_deductions, incentive_applications, tax_invoices)
```
