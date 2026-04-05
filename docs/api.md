# Hometax API 명세서

> 본 문서는 React 프론트엔드 프로토타입을 기반으로 백엔드 Java 애플리케이션 개발을 위해 작성된 REST API 명세서입니다.
> Base URL: `/api/v1`

---

## 목차

1. [공통 규칙](#1-공통-규칙)
2. [인증 (Auth)](#2-인증-auth) — 4개 API (구현 완료)
3. [사용자 프로필 (Profile)](#3-사용자-프로필-profile) — 4개 API (구현 완료)
4. [주소 검색 (Address)](#4-주소-검색-address) — 1개 API (구현 완료)
5. [대시보드 (Dashboard)](#5-대시보드-dashboard) — 2개 API (구현 완료)
6. [조회/발급 (Inquiry)](#6-조회발급-inquiry) — 3개 API (구현 완료)
7. [신고/납부 (Payment)](#7-신고납부-payment) — 9개 API (구현 완료: 9 / 미구현: 0)
8. [장려금/연말정산 (Adjustment)](#8-장려금연말정산-adjustment) — 7개 API (구현 완료)
9. [사업장/전자세금계산서 (Business)](#9-사업장전자세금계산서-business) — 6개 API (구현 완료)
10. [공지사항 (Notice)](#10-공지사항-notice) — 2개 API (구현 완료)

> 총 38개 엔드포인트 — 38개 구현 완료, 0개 미구현

---

## 1. 공통 규칙

### 응답 포맷

모든 응답은 다음 래퍼 구조를 사용합니다.

```json
{
  "success": true,
  "data": { ... },
  "message": null
}
```

오류 응답:

```json
{
  "success": false,
  "data": null,
  "message": "오류 메시지"
}
```

### HTTP 상태 코드

| 코드 | 의미 |
|------|------|
| 200 | 성공 |
| 201 | 생성 성공 |
| 400 | 잘못된 요청 (유효성 실패) |
| 401 | 인증 필요 |
| 403 | 권한 없음 |
| 404 | 리소스 없음 |
| 500 | 서버 내부 오류 |

### 공통 타입

```
금액: Long (원 단위, 정수)
날짜: String "YYYY-MM-DD"
날짜+시간: String ISO 8601 "YYYY-MM-DDTHH:mm:ss"
```

---

## 2. 인증 (Auth)

세션 기반 인증. 로그인 후 서버에서 세션을 발급하고, 이후 요청은 세션 쿠키로 인증합니다.

| # | Method | Endpoint | 설명 | 상태 |
|---|--------|----------|------|------|
| 1 | POST | `/api/v1/auth/login` | 로그인 | 구현 완료 |
| 2 | POST | `/api/v1/auth/logout` | 로그아웃 | 구현 완료 |
| 3 | POST | `/api/v1/auth/session/extend` | 세션 연장 | 구현 완료 |
| 4 | GET | `/api/v1/auth/me` | 현재 로그인 사용자 조회 | 구현 완료 |

---

### 2-1. `POST /api/v1/auth/login`

로그인

**Request Body**

```json
{
  "userId": "string",
  "password": "string"
}
```

**Response**

```json
{
  "success": true,
  "data": {
    "userId": "kimgooksae",
    "name": "김국세",
    "sessionExpiresAt": "2026-03-29T15:30:00"
  },
  "message": null
}
```

---

### 2-2. `POST /api/v1/auth/logout`

로그아웃. 서버 세션 무효화.

**Response**

```json
{ "success": true, "data": null, "message": null }
```

---

### 2-3. `POST /api/v1/auth/session/extend`

세션 연장 (헤더의 세션타이머 "연장" 버튼)

**Response**

```json
{
  "success": true,
  "data": {
    "sessionExpiresAt": "2026-03-29T16:00:00"
  },
  "message": null
}
```

---

### 2-4. `GET /api/v1/auth/me`

현재 로그인 사용자 기본 정보 조회 (헤더/사이드바 표시용)

**Response**

```json
{
  "success": true,
  "data": {
    "userId": "kimgooksae",
    "name": "김국세",
    "sessionExpiresAt": "2026-03-29T15:30:00"
  },
  "message": null
}
```

---

## 3. 사용자 프로필 (Profile)

| # | Method | Endpoint | 설명 | 상태 |
|---|--------|----------|------|------|
| 1 | GET | `/api/v1/profile` | 프로필 조회 | 구현 완료 |
| 2 | PUT | `/api/v1/profile` | 기본 정보 수정 | 구현 완료 |
| 3 | POST | `/api/v1/profile/password` | 비밀번호 변경 | 구현 완료 |
| 4 | PUT | `/api/v1/profile/notifications` | 알림 설정 변경 | 구현 완료 |

---

### 3-1. `GET /api/v1/profile`

내 프로필 정보 조회

**Response**

```json
{
  "success": true,
  "data": {
    "name": "김국세",
    "residentId": "******-*******",
    "email": "kimgooksae@example.com",
    "phone": "010-1234-5678",
    "address": "서울특별시 강남구 테헤란로 123",
    "addressDetail": "456호",
    "notifyEmail": true,
    "notifySms": false
  },
  "message": null
}
```

---

### 3-2. `PUT /api/v1/profile`

기본 정보 수정 (이름, 이메일, 연락처, 주소)

**Request Body**

```json
{
  "name": "string",
  "email": "string",
  "phone": "string",
  "address": "string",
  "addressDetail": "string"
}
```

**Response**

```json
{ "success": true, "data": null, "message": null }
```

---

### 3-3. `POST /api/v1/profile/password`

비밀번호 변경

**Request Body**

```json
{
  "currentPassword": "string",
  "newPassword": "string",
  "confirmPassword": "string"
}
```

**Validation**
- `newPassword`: 8자 이상, 영문·숫자·특수문자 포함
- `newPassword == confirmPassword` 일치 확인

**Response**

```json
{ "success": true, "data": null, "message": null }
```

---

### 3-4. `PUT /api/v1/profile/notifications`

알림 설정 변경

**Request Body**

```json
{
  "notifyEmail": true,
  "notifySms": false
}
```

**Response**

```json
{ "success": true, "data": null, "message": null }
```

---

## 4. 주소 검색 (Address)

| # | Method | Endpoint | 설명 | 상태 |
|---|--------|----------|------|------|
| 1 | GET | `/api/v1/address/search` | 주소 검색 | 구현 완료 |

---

### 4-1. `GET /api/v1/address/search`

주소 검색 (주소 검색 버튼용 — 카카오 주소 API 연동 또는 자체 구현)

**Query Params**

| 파라미터 | 타입 | 설명 |
|---------|------|------|
| `q` | String | 검색어 |

**Response**

```json
{
  "success": true,
  "data": [
    {
      "roadAddress": "서울특별시 강남구 테헤란로 123",
      "jibunAddress": "서울특별시 강남구 역삼동 123-4",
      "zipCode": "06234"
    }
  ],
  "message": null
}
```

---

## 5. 대시보드 (Dashboard)

| # | Method | Endpoint | 설명 | 상태 |
|---|--------|----------|------|------|
| 1 | GET | `/api/v1/dashboard/summary` | 요약 카드 | 구현 완료 |
| 2 | GET | `/api/v1/dashboard/notices` | 최근 공지사항 | 구현 완료 |

---

### 5-1. `GET /api/v1/dashboard/summary`

요약 카드 3개 데이터 (신고 기한 임박 건수, 납부 예정 세액, 미확인 전자고지 건수)

**Response**

```json
{
  "success": true,
  "data": {
    "upcomingDeadlineCount": 2,
    "amountDue": 1250000,
    "unconfirmedNoticeCount": 0
  },
  "message": null
}
```

---

### 5-2. `GET /api/v1/dashboard/notices`

대시보드 공지사항 목록 (최신 3~5건)

**Query Params**

| 파라미터 | 타입 | 기본값 | 설명 |
|---------|------|--------|------|
| `limit` | int | 5 | 조회 건수 |

**Response**

```json
{
  "success": true,
  "data": [
    {
      "id": 1,
      "badge": "new",
      "badgeLabel": "신규",
      "title": "2026년 1기 부가가치세 신고 안내",
      "date": "2026-03-27"
    }
  ],
  "message": null
}
```

> `badge` 값: `"new"` | `"import"` | `"default"`

---

## 6. 조회/발급 (Inquiry)

| # | Method | Endpoint | 설명 | 상태 |
|---|--------|----------|------|------|
| 1 | GET | `/api/v1/inquiry/summary` | 요약 카드 | 구현 완료 |
| 2 | GET | `/api/v1/inquiry/history` | 이력 목록 | 구현 완료 |
| 3 | POST | `/api/v1/inquiry/certificate` | 증명서 발급 | 구현 완료 |

---

### 6-1. `GET /api/v1/inquiry/summary`

요약 카드 3개 (현금영수증 건수, 전자세금계산서 미처리, 세금 증명 발급 건수)

**Response**

```json
{
  "success": true,
  "data": {
    "cashReceiptMonthlyCount": 12,
    "taxInvoiceUnprocessedCount": 5,
    "taxCertificateIssuedCount": 3
  },
  "message": null
}
```

---

### 6-2. `GET /api/v1/inquiry/history`

조회/발급 이력 목록

**Query Params**

| 파라미터 | 타입 | 기본값 | 설명 |
|---------|------|--------|------|
| `page` | int | 0 | 페이지 번호 (0-based) |
| `size` | int | 10 | 페이지 크기 |
| `type` | String | null | 필터: `"발급"` \| `"조회"` \| `"처리"` |

**Response**

```json
{
  "success": true,
  "data": {
    "content": [
      {
        "id": 1,
        "date": "2026-03-27",
        "badge": "new",
        "badgeLabel": "발급",
        "title": "사업자등록증명",
        "status": "발급완료"
      }
    ],
    "totalElements": 23,
    "totalPages": 3,
    "currentPage": 0
  },
  "message": null
}
```

> `badge` 값: `"new"` | `"import"` | `"default"`
> `status` 값: `"발급완료"` | `"조회완료"` | `"승인완료"` | `"처리중"`

---

### 6-3. `POST /api/v1/inquiry/certificate`

세금 증명서 발급 신청

**Request Body**

```json
{
  "type": "string",
  "purpose": "string",
  "submitTo": "string"
}
```

> `type` 예시: `"사업자등록증명"`, `"납세증명"`, `"소득금액증명"`

**Response**

```json
{
  "success": true,
  "data": {
    "issuanceId": "ISS-2026-00123",
    "issuedAt": "2026-03-29T10:30:00"
  },
  "message": null
}
```

---

## 7. 신고/납부 (Payment)

| # | Method | Endpoint | 설명 | 상태 |
|---|--------|----------|------|------|
| 1 | GET | `/api/v1/payment/summary` | 요약 카드 | 구현 완료 |
| 2 | GET | `/api/v1/payment/schedule` | 납부 예정 목록 | 구현 완료 |
| 3 | GET | `/api/v1/payment/history` | 납부 이력 | 구현 완료 |
| 4 | POST | `/api/v1/payment/pay` | 즉시 납부 | 구현 완료 |
| 5 | GET | `/api/v1/payment/filing/types` | 빠른 신고 세목 목록 조회 | 구현 완료 |
| 6 | GET | `/api/v1/payment/filing/{taxType}/form` | 세목별 신고 양식 정보 조회 | 구현 완료 |
| 7 | POST | `/api/v1/payment/filing` | 빠른 신고 제출 (multipart) | 구현 완료 |
| 8 | GET | `/api/v1/payment/filing/{filingId}/attachments` | 신고 첨부파일 목록 조회 | 구현 완료 |
| 9 | GET | `/api/v1/payment/filing/{filingId}/attachments/{attachmentId}/download` | 첨부파일 다운로드 | 구현 완료 |

---

### 7-1. `GET /api/v1/payment/summary`

요약 카드 3개 (신고 기한 임박 건수, 납부 예정 세액, 이번 달 납부 완료 건수)

**Response**

```json
{
  "success": true,
  "data": {
    "upcomingDeadlineCount": 2,
    "amountDue": 1250000,
    "completedThisMonth": 3
  },
  "message": null
}
```

---

### 7-2. `GET /api/v1/payment/schedule`

납부/신고 예정 목록

**Response**

```json
{
  "success": true,
  "data": [
    {
      "id": 1,
      "badge": "import",
      "badgeLabel": "기한임박",
      "name": "부가가치세",
      "period": "2026년 1기",
      "deadline": "2026-04-01",
      "amount": 870000
    },
    {
      "id": 2,
      "badge": "default",
      "badgeLabel": "예정",
      "name": "종합소득세",
      "period": "2025년 귀속",
      "deadline": "2026-05-31",
      "amount": 380000
    },
    {
      "id": 3,
      "badge": "new",
      "badgeLabel": "환급예정",
      "name": "원천세",
      "period": "2026년 2월",
      "deadline": "2026-03-10",
      "amount": null
    }
  ],
  "message": null
}
```

> `badge` 값: `"import"` (기한임박) | `"default"` (예정) | `"new"` (환급예정)
> `amount`: 환급예정인 경우 `null`

---

### 7-3. `GET /api/v1/payment/history`

납부/신고 이력 목록

**Query Params**

| 파라미터 | 타입 | 기본값 | 설명 |
|---------|------|--------|------|
| `page` | int | 0 | 페이지 번호 |
| `size` | int | 10 | 페이지 크기 |
| `type` | String | null | `"납부"` \| `"신고"` |

**Response**

```json
{
  "success": true,
  "data": {
    "content": [
      {
        "id": 1,
        "date": "2026-03-25",
        "badge": "new",
        "badgeLabel": "납부",
        "name": "부가가치세",
        "amount": 620000,
        "status": "납부완료"
      },
      {
        "id": 2,
        "date": "2026-03-10",
        "badge": "default",
        "badgeLabel": "신고",
        "name": "원천세",
        "amount": null,
        "status": "신고완료"
      }
    ],
    "totalElements": 18,
    "totalPages": 2,
    "currentPage": 0
  },
  "message": null
}
```

> `amount`: 신고만 한 경우 `null`

---

### 7-4. `POST /api/v1/payment/pay`

즉시 납부 처리

**Request Body**

```json
{
  "scheduleId": 1,
  "paymentMethod": "string"
}
```

> `paymentMethod` 예시: `"계좌이체"`, `"신용카드"`, `"간편결제"`

**Response**

```json
{
  "success": true,
  "data": {
    "paymentId": "PAY-2026-00456",
    "paidAt": "2026-03-29T11:00:00",
    "amount": 870000
  },
  "message": null
}
```

---

### 7-5. `GET /api/v1/payment/filing/types`

빠른 신고 세목 목록 조회 (신고/납부 화면의 "빠른 신고" 버튼 렌더링용)

**Response**

```json
{
  "success": true,
  "data": [
    { "taxType": "VAT",           "label": "부가가치세 신고" },
    { "taxType": "GLOBAL_INCOME", "label": "종합소득세 신고" },
    { "taxType": "CORPORATE",     "label": "법인세 신고" },
    { "taxType": "WITHHOLDING",   "label": "원천세 신고" },
    { "taxType": "CAPITAL_GAINS", "label": "양도소득세 신고" },
    { "taxType": "GIFT",          "label": "증여세 신고" }
  ],
  "message": null
}
```

> `taxType` 값은 7-6, 7-7 API의 `taxType` 파라미터와 동일하게 사용합니다.

---

### 7-6. `GET /api/v1/payment/filing/{taxType}/form`

세목별 신고 양식 기본 정보 조회. 사용자가 신고 버튼을 클릭했을 때 신고서 작성 화면에 미리 채워줄 정보를 반환합니다.
`prefilled` 값은 `payment_schedules` 테이블에서 해당 사용자·세목과 일치하는 미납 예정 건을 조회해 채웁니다. 일치하는 건이 없으면 `prefilled: null`을 반환합니다.

**Path Params**

| 파라미터 | 타입 | 설명 |
|---------|------|------|
| `taxType` | String | `VAT` \| `GLOBAL_INCOME` \| `CORPORATE` \| `WITHHOLDING` \| `CAPITAL_GAINS` \| `GIFT` |

**Response — VAT (부가가치세)**

```json
{
  "success": true,
  "data": {
    "taxType": "VAT",
    "label": "부가가치세 신고",
    "deadline": "2026-07-25",
    "taxPeriod": "2026년 1기",
    "taxpayerType": "일반과세자",
    "prefilled": {
      "taxableAmount": 25052415,
      "taxAmount": 2505241
    }
  },
  "message": null
}
```

**Response — GLOBAL_INCOME (종합소득세)**

```json
{
  "success": true,
  "data": {
    "taxType": "GLOBAL_INCOME",
    "label": "종합소득세 신고",
    "deadline": "2026-05-31",
    "taxYear": 2025,
    "prefilled": {
      "totalIncome": 42000000,
      "businessIncome": 38000000,
      "otherIncome": 4000000
    }
  },
  "message": null
}
```

**Response — CORPORATE (법인세)**

```json
{
  "success": true,
  "data": {
    "taxType": "CORPORATE",
    "label": "법인세 신고",
    "deadline": "2026-03-31",
    "fiscalYear": "2025-01-01~2025-12-31",
    "prefilled": {
      "taxableIncome": 150000000,
      "calculatedTax": 19500000
    }
  },
  "message": null
}
```

**Response — WITHHOLDING (원천세)**

```json
{
  "success": true,
  "data": {
    "taxType": "WITHHOLDING",
    "label": "원천세 신고",
    "deadline": "2026-04-10",
    "taxYearMonth": "2026-03",
    "prefilled": {
      "paymentYearMonth": "2026-03",
      "withholdingTax": 320000
    }
  },
  "message": null
}
```

**Response — CAPITAL_GAINS (양도소득세)**

```json
{
  "success": true,
  "data": {
    "taxType": "CAPITAL_GAINS",
    "label": "양도소득세 신고",
    "deadline": "2026-05-31",
    "taxYear": 2025,
    "prefilled": null
  },
  "message": null
}
```

**Response — GIFT (증여세)**

```json
{
  "success": true,
  "data": {
    "taxType": "GIFT",
    "label": "증여세 신고",
    "deadline": null,
    "taxYear": 2025,
    "prefilled": null
  },
  "message": null
}
```

> `deadline`: 신고 기한이 정해진 세목만 값이 있으며, 수시신고 세목(양도소득세 일부, 증여세)은 `null`
> `prefilled`: 시스템에서 미리 채울 수 있는 값이 없으면 `null`

---

### 7-7. `POST /api/v1/payment/filing`

빠른 신고 제출. `multipart/form-data` 형식으로 전송합니다.
세목별 필수 필드가 다르므로 `taxType`에 따라 `formData` 구조가 달라집니다.

**Request (multipart/form-data)**

| Part | 타입 | 필수 | 설명 |
|------|------|------|------|
| `request` | JSON | Y | 신고서 데이터 (`taxType` + `formData`) |
| `attachments` | 파일 배열 | N | 증빙서류 (pdf, png, jpg, jpeg, gif, xlsx, xls, docx, doc / 최대 10MB) |

**`request` Part 구조**

```json
{
  "taxType": "string",
  "formData": { }
}
```

**`formData` 구조 — VAT (부가가치세)**

```json
{
  "taxPeriod": "2026년 1기",
  "taxpayerType": "일반과세자",
  "taxableAmount": 25052415,
  "taxAmount": 2505241
}
```

**`formData` 구조 — GLOBAL_INCOME (종합소득세)**

```json
{
  "taxYear": 2025,
  "incomeTypes": ["사업소득", "기타소득"],
  "totalIncome": 42000000,
  "necessaryExpenses": 8000000
}
```

> `incomeTypes` 허용값: `"사업소득"` | `"근로소득"` | `"이자소득"` | `"배당소득"` | `"연금소득"` | `"기타소득"`

**`formData` 구조 — CORPORATE (법인세)**

```json
{
  "fiscalYear": "2025-01-01~2025-12-31",
  "corporationType": "중소기업",
  "taxableIncome": 150000000,
  "calculatedTax": 19500000
}
```

> `corporationType` 허용값: `"중소기업"` | `"일반법인"` | `"공익법인"`

**`formData` 구조 — WITHHOLDING (원천세)**

```json
{
  "taxYearMonth": "2026-03",
  "paymentYearMonth": "2026-03",
  "withholdingTax": 320000,
  "localIncomeTax": 32000
}
```

**`formData` 구조 — CAPITAL_GAINS (양도소득세)**

```json
{
  "taxYear": 2025,
  "assetType": "부동산",
  "transferAmount": 550000000,
  "acquisitionAmount": 420000000,
  "necessaryExpenses": 5000000,
  "transferDate": "2025-11-15",
  "acquisitionDate": "2018-03-20"
}
```

> `assetType` 허용값: `"부동산"` | `"주식"` | `"기타"`

**`formData` 구조 — GIFT (증여세)**

```json
{
  "taxYear": 2025,
  "giftDate": "2025-08-10",
  "donorName": "string",
  "donorRelation": "부모",
  "giftAssetType": "현금",
  "giftAmount": 50000000
}
```

> `donorRelation` 허용값: `"부모"` | `"조부모"` | `"배우자"` | `"기타친족"` | `"타인"`
> `giftAssetType` 허용값: `"현금"` | `"부동산"` | `"주식"` | `"기타"`

**Response (공통)**

```json
{
  "success": true,
  "data": {
    "filingId": "FIL-2026-00512",
    "taxType": "VAT",
    "label": "부가가치세 신고",
    "filedAt": "2026-04-05T10:30:00",
    "status": "신고완료"
  },
  "message": null
}
```

> `status` 값: `"신고완료"` | `"처리중"` (비동기 검증이 필요한 경우)

**저장 동작**

신고 제출 시 서버는 두 테이블에 동시 기록합니다.

| 테이블 | 저장 내용 |
|--------|-----------|
| `tax_filings` | `filing_no`, `tax_type`, `tax_period`, `tax_amount`, `form_data`(전체 신고서) |
| `payment_histories` | `payment_type = '신고'`, `tax_name`, `amount`, `status` (이력 통합 조회용 요약) |

`GET /payment/history` (7-3)에서 신고 이력이 함께 표시되는 것은 `payment_histories`의 요약 레코드를 읽기 때문입니다.

---

### 7-8. `GET /api/v1/payment/filing/{filingId}/attachments`

신고 첨부파일 목록 조회

**Path Params**

| 파라미터 | 타입 | 설명 |
|---------|------|------|
| `filingId` | String | 신고 번호 (`"FIL-2026-00512"`) |

**Response**

```json
{
  "success": true,
  "data": [
    {
      "id": 1,
      "originalFileName": "매매계약서.pdf",
      "fileSize": 524288,
      "contentType": "application/pdf",
      "createdAt": "2026-04-05T10:30:00"
    }
  ],
  "message": null
}
```

---

### 7-9. `GET /api/v1/payment/filing/{filingId}/attachments/{attachmentId}/download`

신고 첨부파일 다운로드

**Path Params**

| 파라미터 | 타입 | 설명 |
|---------|------|------|
| `filingId` | String | 신고 번호 |
| `attachmentId` | Long | 첨부파일 ID |

**Response**

파일 바이너리 스트림 반환.

```
Content-Type: [저장된 MIME 타입]
Content-Disposition: attachment; filename="[원본 파일명]"
X-Content-Type-Options: nosniff
```

> 본인 신고 건의 첨부파일만 다운로드 가능. 타인의 신고 건 접근 시 403 반환.

---

## 8. 장려금/연말정산 (Adjustment)

| # | Method | Endpoint | 설명 | 상태 |
|---|--------|----------|------|------|
| 1 | GET | `/api/v1/adjustment/summary` | 요약 카드 | 구현 완료 |
| 2 | GET | `/api/v1/adjustment/steps` | 연말정산 단계 | 구현 완료 |
| 3 | GET | `/api/v1/adjustment/deductions` | 공제 항목 | 구현 완료 |
| 4 | GET | `/api/v1/adjustment/incentives` | 장려금 내역 | 구현 완료 |
| 5 | POST | `/api/v1/adjustment/calculate` | 예상세액 계산 | 구현 완료 |
| 6 | POST | `/api/v1/adjustment/submit` | 신고서 제출 | 구현 완료 |
| 7 | POST | `/api/v1/adjustment/incentives/apply` | 장려금 신청 | 구현 완료 |

---

### 8-1. `GET /api/v1/adjustment/summary`

요약 카드 3개 (연말정산 진행 단계, 환급 예상세액, 장려금 신청 심사 중 건수)

**Response**

```json
{
  "success": true,
  "data": {
    "currentStep": 3,
    "totalSteps": 4,
    "estimatedRefund": 185000,
    "incentivePendingCount": 1
  },
  "message": null
}
```

---

### 8-2. `GET /api/v1/adjustment/steps`

연말정산 단계 진행현황

**Response**

```json
{
  "success": true,
  "data": [
    {
      "step": 1,
      "label": "간소화 자료 수집",
      "subLabel": "완료",
      "status": "completed"
    },
    {
      "step": 2,
      "label": "공제내역 확인",
      "subLabel": "완료",
      "status": "completed"
    },
    {
      "step": 3,
      "label": "예상세액 계산",
      "subLabel": "진행 중",
      "status": "active"
    },
    {
      "step": 4,
      "label": "신고서 제출",
      "subLabel": "대기",
      "status": "pending"
    }
  ],
  "message": null
}
```

> `status` 값: `"completed"` | `"active"` | `"pending"`

---

### 8-3. `GET /api/v1/adjustment/deductions`

주요 공제 항목 목록

**Response**

```json
{
  "success": true,
  "data": [
    {
      "category": "기본공제",
      "name": "본인 공제",
      "amount": 1500000,
      "limit": null
    },
    {
      "category": "특별소득공제",
      "name": "국민연금 보험료",
      "amount": 2160000,
      "limit": null
    },
    {
      "category": "특별세액공제",
      "name": "의료비",
      "amount": 850000,
      "limit": 7000000
    },
    {
      "category": "특별세액공제",
      "name": "교육비",
      "amount": 1200000,
      "limit": null
    },
    {
      "category": "기타공제",
      "name": "신용카드 등 사용금액",
      "amount": 430000,
      "limit": 3000000
    }
  ],
  "message": null
}
```

> `limit`: 한도 없음인 경우 `null`

---

### 8-4. `GET /api/v1/adjustment/incentives`

장려금 신청 내역

**Query Params**

| 파라미터 | 타입 | 기본값 | 설명 |
|---------|------|--------|------|
| `page` | int | 0 | 페이지 번호 |
| `size` | int | 10 | 페이지 크기 |

**Response**

```json
{
  "success": true,
  "data": {
    "content": [
      {
        "id": 1,
        "year": "2025",
        "badge": "import",
        "badgeLabel": "근로",
        "appliedAt": "2025-09-01",
        "amount": null,
        "status": "심사중"
      },
      {
        "id": 2,
        "year": "2024",
        "badge": "new",
        "badgeLabel": "자녀",
        "appliedAt": "2024-09-02",
        "amount": 410000,
        "status": "지급완료"
      }
    ],
    "totalElements": 3,
    "totalPages": 1,
    "currentPage": 0
  },
  "message": null
}
```

> `badge` 값: `"import"` (근로) | `"new"` (자녀)
> `amount`: 심사중인 경우 `null`

---

### 8-5. `POST /api/v1/adjustment/calculate`

예상세액 계산 요청

**Request Body**

```json
{
  "taxYear": 2025
}
```

**Response**

```json
{
  "success": true,
  "data": {
    "taxYear": 2025,
    "totalIncome": 42000000,
    "totalDeduction": 12340000,
    "taxBase": 29660000,
    "calculatedTax": 2966000,
    "alreadyPaidTax": 3151000,
    "estimatedRefund": 185000
  },
  "message": null
}
```

---

### 8-6. `POST /api/v1/adjustment/submit`

연말정산 신고서 제출

**Request Body**

```json
{
  "taxYear": 2025,
  "confirmedDeductions": true
}
```

**Response**

```json
{
  "success": true,
  "data": {
    "submissionId": "ADJ-2026-00789",
    "submittedAt": "2026-03-29T14:00:00"
  },
  "message": null
}
```

---

### 8-7. `POST /api/v1/adjustment/incentives/apply`

장려금 신청

**Request Body**

```json
{
  "type": "근로",
  "taxYear": 2025,
  "bankCode": "string",
  "accountNumber": "string"
}
```

> `type` 값: `"근로"` | `"자녀"`

**Response**

```json
{
  "success": true,
  "data": {
    "applicationId": "INC-2026-00321",
    "appliedAt": "2026-03-29T14:30:00",
    "status": "심사중"
  },
  "message": null
}
```

---

## 9. 사업장/전자세금계산서 (Business)

| # | Method | Endpoint | 설명 | 상태 |
|---|--------|----------|------|------|
| 1 | GET | `/api/v1/business/summary` | 요약 카드 | 구현 완료 |
| 2 | GET | `/api/v1/business/invoice-type-stats` | 유형별 통계 | 구현 완료 |
| 3 | GET | `/api/v1/business/invoices/issued` | 매출(발급) 세금계산서 목록 | 구현 완료 |
| 4 | GET | `/api/v1/business/invoices/received` | 매입(수신) 세금계산서 목록 | 구현 완료 |
| 5 | POST | `/api/v1/business/invoices` | 세금계산서 발급 | 구현 완료 |
| 6 | PUT | `/api/v1/business/invoices/received/{id}/confirm` | 수신 세금계산서 확인 처리 | 구현 완료 |

---

### 9-1. `GET /api/v1/business/summary`

요약 카드 3개 (이번 달 발급 건수, 미전송 건수, 이번 달 매출 합계)

**Response**

```json
{
  "success": true,
  "data": {
    "issuedThisMonth": 15,
    "untransmittedCount": 0,
    "salesThisMonth": 17750000
  },
  "message": null
}
```

---

### 9-2. `GET /api/v1/business/invoice-type-stats`

세금계산서 유형별 통계

**Response**

```json
{
  "success": true,
  "data": [
    { "type": "일반과세", "count": 12 },
    { "type": "영세율", "count": 2 },
    { "type": "수정발급", "count": 1 },
    { "type": "미전송", "count": 0 }
  ],
  "message": null
}
```

---

### 9-3. `GET /api/v1/business/invoices/issued`

매출(발급) 세금계산서 목록

**Query Params**

| 파라미터 | 타입 | 기본값 | 설명 |
|---------|------|--------|------|
| `page` | int | 0 | 페이지 번호 |
| `size` | int | 10 | 페이지 크기 |
| `type` | String | null | `"일반"` \| `"영세율"` \| `"수정"` |
| `from` | String | null | 조회 시작일 `YYYY-MM-DD` |
| `to` | String | null | 조회 종료일 `YYYY-MM-DD` |

**Response**

```json
{
  "success": true,
  "data": {
    "content": [
      {
        "id": 1,
        "issuedAt": "2026-03-20",
        "badge": "default",
        "badgeLabel": "일반",
        "receiverName": "(주)테크솔루션",
        "supplyAmount": 5000000,
        "taxAmount": 500000,
        "status": "전송완료"
      }
    ],
    "totalElements": 15,
    "totalPages": 2,
    "currentPage": 0
  },
  "message": null
}
```

> `badge` 값: `"default"` (일반) | `"new"` (영세율) | `"import"` (수정)

---

### 9-4. `GET /api/v1/business/invoices/received`

매입(수신) 세금계산서 목록

**Query Params**

| 파라미터 | 타입 | 기본값 | 설명 |
|---------|------|--------|------|
| `page` | int | 0 | 페이지 번호 |
| `size` | int | 10 | 페이지 크기 |
| `confirmed` | Boolean | null | `true`: 확인완료만 / `false`: 미확인만 |
| `from` | String | null | 조회 시작일 `YYYY-MM-DD` |
| `to` | String | null | 조회 종료일 `YYYY-MM-DD` |

**Response**

```json
{
  "success": true,
  "data": {
    "content": [
      {
        "id": 1,
        "receivedAt": "2026-03-22",
        "badge": "default",
        "badgeLabel": "일반",
        "supplierName": "대한물산(주)",
        "supplyAmount": 3200000,
        "taxAmount": 320000,
        "confirmed": true
      },
      {
        "id": 2,
        "receivedAt": "2026-03-24",
        "badge": "default",
        "badgeLabel": "일반",
        "supplierName": "(주)그린에너지",
        "supplyAmount": 1500000,
        "taxAmount": 150000,
        "confirmed": false
      }
    ],
    "totalElements": 3,
    "totalPages": 1,
    "currentPage": 0
  },
  "message": null
}
```

---

### 9-5. `POST /api/v1/business/invoices`

세금계산서 발급

**Request Body**

```json
{
  "type": "일반",
  "receiverBusinessNo": "string",
  "receiverName": "string",
  "supplyAmount": 5000000,
  "taxAmount": 500000,
  "itemName": "string",
  "issuedAt": "2026-03-29"
}
```

**Response**

```json
{
  "success": true,
  "data": {
    "invoiceId": "INV-2026-001234",
    "issuedAt": "2026-03-29T09:00:00",
    "status": "전송완료"
  },
  "message": null
}
```

---

### 9-6. `PUT /api/v1/business/invoices/received/{id}/confirm`

수신 세금계산서 확인 처리

**Path Params**

| 파라미터 | 타입 | 설명 |
|---------|------|------|
| `id` | Long | 수신 세금계산서 ID |

**Response**

```json
{
  "success": true,
  "data": {
    "id": 2,
    "confirmed": true,
    "confirmedAt": "2026-03-29T10:00:00"
  },
  "message": null
}
```

---

## 10. 공지사항 (Notice)

| # | Method | Endpoint | 설명 | 상태 |
|---|--------|----------|------|------|
| 1 | GET | `/api/v1/notices` | 목록 조회 | 구현 완료 |
| 2 | GET | `/api/v1/notices/{id}` | 상세 조회 | 구현 완료 |

---

### 10-1. `GET /api/v1/notices`

공지사항 목록 (전체)

**Query Params**

| 파라미터 | 타입 | 기본값 | 설명 |
|---------|------|--------|------|
| `page` | int | 0 | 페이지 번호 |
| `size` | int | 10 | 페이지 크기 |
| `badge` | String | null | `"new"` \| `"import"` \| `"default"` |

**Response**

```json
{
  "success": true,
  "data": {
    "content": [
      {
        "id": 1,
        "badge": "new",
        "badgeLabel": "신규",
        "title": "2026년 1기 부가가치세 신고 안내",
        "date": "2026-03-27"
      }
    ],
    "totalElements": 42,
    "totalPages": 5,
    "currentPage": 0
  },
  "message": null
}
```

---

### 10-2. `GET /api/v1/notices/{id}`

공지사항 상세 조회

**Response**

```json
{
  "success": true,
  "data": {
    "id": 1,
    "badge": "new",
    "badgeLabel": "신규",
    "title": "2026년 1기 부가가치세 신고 안내",
    "content": "string (HTML or plain text)",
    "date": "2026-03-27"
  },
  "message": null
}
```
