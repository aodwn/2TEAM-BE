# Backend Reference — Hometax Frontend Contract

> 이 문서는 백엔드 팀이 프론트엔드와 계약된 값(열거형 문자열, 타입 규약, 페이지네이션 구조, 세션 관리 등)을 참조하기 위한 단일 출처(single source of truth)입니다.
> 상세 API 명세는 [`docs/api.md`](./api.md)를 참고하세요.
> 프론트엔드 타입 정의는 `hometax-frontend/src/api/types.ts`를 참고하세요.

---

## 목차

1. [응답 래퍼 구조](#1-응답-래퍼-구조)
2. [데이터 타입 규약](#2-데이터-타입-규약)
3. [페이지네이션 규약](#3-페이지네이션-규약)
4. [열거형 문자열 상수](#4-열거형-문자열-상수)
5. [필드 명명 규약](#5-필드-명명-규약)
6. [세션 관리](#6-세션-관리)
7. [HTTP 상태 코드 규약](#7-http-상태-코드-규약)
8. [null 허용 조건](#8-null-허용-조건)

---

## 1. 응답 래퍼 구조

모든 엔드포인트는 아래 구조를 **반드시** 반환해야 합니다.

**성공:**
```json
{
  "success": true,
  "data": { ... },
  "message": null
}
```

**오류:**
```json
{
  "success": false,
  "data": null,
  "message": "에러 메시지 (한국어)"
}
```

> **주의**: 프론트엔드는 HTTP 상태 코드와 무관하게 `body.success` 필드를 1차 판단 기준으로 사용합니다.
> 2xx 응답이어도 `success: false`이면 오류로 처리하며, `message` 값을 사용자에게 표시합니다.

---

## 2. 데이터 타입 규약

| 구분 | 백엔드 타입 | JSON 직렬화 형식 | 예시 |
|------|-----------|----------------|------|
| 금액 | `Long` | 정수 (원 단위, 소수점 없음) | `1250000` |
| 날짜 | `String` | `"YYYY-MM-DD"` | `"2026-03-29"` |
| 날짜+시간 | `String` | ISO 8601 `"YYYY-MM-DDTHH:mm:ss"` | `"2026-03-29T14:30:00"` |
| 불리언 | `Boolean` | `true` / `false` | `true` |
| null 가능 금액 | `Long` | 정수 또는 `null` | `null` |

> **중요**: 금액은 `Double`이나 `BigDecimal`이 아닌 **`Long` (원 단위 정수)**으로 직렬화해야 합니다.
> 프론트엔드는 JavaScript `number`로 처리하며, 소수점 값이 전달되면 표시 오류가 발생합니다.

---

## 3. 페이지네이션 규약

페이지가 있는 모든 목록 엔드포인트는 아래 구조를 반환해야 합니다.

```json
{
  "content": [ ... ],
  "totalElements": 42,
  "totalPages": 5,
  "currentPage": 0
}
```

| 필드 | 타입 | 설명 |
|------|------|------|
| `content` | Array | 현재 페이지 아이템 목록 |
| `totalElements` | int | 전체 아이템 수 |
| `totalPages` | int | 전체 페이지 수 |
| `currentPage` | int | 현재 페이지 번호 (0-based) |

**쿼리 파라미터:**

| 파라미터 | 타입 | 기본값 | 설명 |
|---------|------|--------|------|
| `page` | int | 0 | 페이지 번호 (0-based) |
| `size` | int | 10 | 페이지 크기 |

> **주의**: Spring Data의 기본 `Page<T>` 직렬화 구조(`pageable`, `first`, `last`, `empty` 등)가 아닌,
> 위 4개 필드만 포함한 **단순 구조**를 사용해야 합니다. 프론트엔드 타입은 이 4개 필드만 참조합니다.

---

## 4. 열거형 문자열 상수

### `badge` — 모든 도메인 공통

| 값 | 의미 | 사용 컨텍스트 |
|----|------|-------------|
| `"new"` | 신규 / 환급예정 / 영세율 / 자녀 | 공지, 납부일정, 장려금, 세금계산서 |
| `"import"` | 중요 / 기한임박 / 수정 / 근로 | 공지, 납부일정, 장려금, 세금계산서 |
| `"default"` | 일반 / 예정 | 공지, 납부일정, 조회이력, 세금계산서 |

> **주의**: `badge` 필드에는 반드시 위 세 값 중 하나만 사용해야 합니다.
> 프론트엔드 Badge 컴포넌트의 스타일 매핑이 이 세 값에만 정의되어 있습니다.

---

### 연말정산 단계 상태 — `AdjustmentStep.status`

| 값 | 의미 |
|----|------|
| `"completed"` | 완료된 단계 |
| `"active"` | 현재 진행 중인 단계 (1개만 존재) |
| `"pending"` | 아직 시작하지 않은 단계 |

---

### 조회/발급 이력 상태 — `InquiryHistory.status`

| 값 | 의미 |
|----|------|
| `"발급완료"` | 증명서 발급 완료 |
| `"조회완료"` | 조회 완료 |
| `"승인완료"` | 승인 처리 완료 |
| `"처리중"` | 처리 진행 중 |

---

### 신고/납부 이력 상태 — `PaymentHistory.status`

| 값 | 의미 |
|----|------|
| `"납부완료"` | 세금 납부 완료 |
| `"신고완료"` | 신고만 완료 (납부 없음, `amount: null`) |

---

### 전자세금계산서 상태 — `Invoice.status`

| 값 | 의미 |
|----|------|
| `"전송완료"` | 국세청 전송 완료 |

---

### 장려금 상태 — `Incentive.status`

| 값 | 의미 |
|----|------|
| `"심사중"` | 심사 진행 중 (`amount: null`) |
| `"지급완료"` | 지급 완료 |

---

### 장려금 종류 — `Incentive.type` / `ApplyIncentiveRequest.type`

| 값 | 의미 |
|----|------|
| `"근로"` | 근로장려금 |
| `"자녀"` | 자녀장려금 |

---

### 납부 수단 — `PayRequest.paymentMethod`

| 값 | 의미 |
|----|------|
| `"계좌이체"` | 계좌이체 |
| `"신용카드"` | 신용카드 |
| `"간편결제"` | 간편결제 (카카오페이 등) |

이 필드는 `String` 타입이므로 추가 수단 확장 가능합니다.

---

### 세금 증명서 종류 — `IssueCertificate.type`

| 값 |
|----|
| `"사업자등록증명"` |
| `"납세증명"` |
| `"소득금액증명"` |

이 필드도 `String` 타입이므로 추가 종류 확장 가능합니다.

---

## 5. 필드 명명 규약

- 모든 필드명은 **camelCase** (Java 기본 Jackson 직렬화 규약과 동일)
- **금액 필드** (모두 `Long`): `amount`, `supplyAmount`, `taxAmount`, `amountDue`, `estimatedRefund`, `salesThisMonth`, `totalIncome`, `totalDeduction`, `taxBase`, `calculatedTax`, `alreadyPaidTax`
- **ID 필드**: `id` (Long), `userId` (String), 발급 ID들 (String, 형식: `PREFIX-YYYY-NNNNNN`)
    - `issuanceId`: `ISS-2026-00123`
    - `paymentId`: `PAY-2026-00456`
    - `invoiceId`: `INV-2026-001234`
    - `submissionId`: `ADJ-2026-00789`
    - `applicationId`: `INC-2026-00321`
- **날짜 필드** (`"YYYY-MM-DD"`): `date`, `deadline`, `issuedAt`, `receivedAt`, `appliedAt`
- **날짜+시간 필드** (ISO 8601): `paidAt`, `confirmedAt`, `submittedAt`, `sessionExpiresAt`, `issuedAt` (응답 시)

---

## 6. 세션 관리

- 인증 방식: **세션 쿠키** (서버가 `Set-Cookie` 헤더로 세션 발급)
- 프론트엔드는 `credentials: 'include'`로 모든 요청 전송 → CORS 설정 시 `allowCredentials: true` 필요
- 세션 만료 시: `401 Unauthorized` + `{ "success": false, "message": "세션이 만료되었습니다." }` 반환
- 세션 연장: `POST /api/v1/auth/session/extend` (request body 없음, 세션 쿠키로 인증)
- 헤더의 세션 타이머는 `sessionExpiresAt` 필드값을 기준으로 카운트다운 표시

---

## 7. HTTP 상태 코드 규약

| 코드 | 사용 시점 |
|------|---------|
| 200 | 성공 (GET, PUT) |
| 201 | 생성 성공 (POST — 리소스 생성: 증명서 발급, 납부 처리, 세금계산서 발급 등) |
| 400 | 유효성 검사 실패 (`success: false`, `message`에 상세 오류) |
| 401 | 세션 없음 / 만료 |
| 403 | 권한 없음 |
| 404 | 리소스 없음 |
| 500 | 서버 오류 |

---

## 8. null 허용 조건

| 필드 | null 허용 조건 |
|------|--------------|
| `PaymentScheduleItem.amount` | `badge: "new"` (환급예정)인 경우 |
| `PaymentHistoryItem.amount` | `status: "신고완료"`인 경우 |
| `IncentiveHistoryItem.amount` | `status: "심사중"`인 경우 |
| `DeductionItem.limit` | 한도 없는 공제 항목인 경우 |
| `ApiResponse.data` | `logout`, 정보 수정 `PUT` 계열 응답 |
| `ApiResponse.message` | 성공 응답 시 (`success: true`) |
| `type` 쿼리 파라미터 | 전체 조회 시 파라미터 생략 (필터 없음) |
| `confirmed` 쿼리 파라미터 | 전체 조회 시 파라미터 생략 (필터 없음) |
| `badge` 쿼리 파라미터 | 전체 조회 시 파라미터 생략 (필터 없음) |
