# 공제자료 제출 API 기획

> 연말정산 4단계 중 Step 1 "간소화 자료 수집" 단계에서 사용자가 공제자료를 직접 입력·수정·삭제·제출 확정할 수 있도록 `/adjustment/deduction-data` 하위 API 5개를 신설한다.

---

## 1. 현재 문제

현재 Adjustment 모듈의 공제 관련 API:

```
GET /api/v1/adjustment/deductions
  → adjustment_deductions 테이블 조회 (공제 항목 목록만 반환)
  → 사용자가 본인의 공제 증빙자료를 직접 추가/수정/삭제할 수 없음
  → 제출 확정(Step 1 완료) 처리 불가
```

연말정산 4단계 중 Step 1 "간소화 자료 수집"은 현재 상태 표시만 가능하고,  
사용자가 실제로 공제자료를 제출하는 액션이 없음.

---

## 2. 목표 흐름

```
[Step 1: 간소화 자료 수집]

사용자가 공제자료 항목 추가
  POST /api/v1/adjustment/deduction-data
  │
  ├─ 1) deduction_submissions INSERT
  └─ 2) 항목 반환

사용자가 공제자료 제출 확정
  POST /api/v1/adjustment/deduction-data/confirm
  │
  ├─ 1) deduction_submissions.confirmed = true
  ├─ 2) adjustment_progresses.current_step = 2 로 업데이트
  └─ 3) 확정 요약 반환

  ↓

[Step 2: 공제내역 확인으로 진입 가능]
```

---

## 3. 새 API 엔드포인트 (5개)

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/v1/adjustment/deduction-data` | 제출된 공제자료 목록 조회 |
| POST | `/api/v1/adjustment/deduction-data` | 공제자료 항목 추가 |
| PUT | `/api/v1/adjustment/deduction-data/{id}` | 공제자료 항목 수정 |
| DELETE | `/api/v1/adjustment/deduction-data/{id}` | 공제자료 항목 삭제 |
| POST | `/api/v1/adjustment/deduction-data/confirm` | 공제자료 제출 확정 (Step 1 → 2) |

---

## 4. DB 스키마

### 신규 테이블: `deduction_submissions`

```sql
CREATE TABLE deduction_submissions (
    id             BIGSERIAL PRIMARY KEY,
    user_id        BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    progress_id    BIGINT NOT NULL REFERENCES adjustment_progresses(id) ON DELETE CASCADE,
    tax_year       SMALLINT NOT NULL,
    category       VARCHAR(50) NOT NULL,   -- 아래 카테고리 참고
    name           VARCHAR(100) NOT NULL,
    amount         BIGINT NOT NULL,
    document_url   VARCHAR(500),           -- nullable (파일 첨부 선택)
    document_name  VARCHAR(200),           -- nullable
    note           TEXT,                   -- nullable (메모)
    confirmed      BOOLEAN NOT NULL DEFAULT false,
    confirmed_at   TIMESTAMPTZ,            -- nullable
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);
```

**공제자료 카테고리 (`category`):**
- `의료비` — 병원비, 약값
- `교육비` — 학원비, 등록금
- `보험료` — 생명/의료 보험료
- `주택자금` — 월세액, 주택청약
- `기부금` — 법정·지정기부금
- `신용카드` — 신용/체크카드 사용액
- `기타` — 그 외 공제자료

---

## 5. Request / Response 명세

### 5-1. GET `/api/v1/adjustment/deduction-data`

**Query params:** `taxYear` (required)

**Response 200:**
```json
{
  "success": true,
  "data": {
    "taxYear": 2025,
    "isConfirmed": false,
    "confirmedAt": null,
    "totalAmount": 1250000,
    "items": [
      {
        "id": 1,
        "category": "의료비",
        "name": "서울대병원 진료비",
        "amount": 450000,
        "documentName": "영수증.pdf",
        "documentUrl": "/files/...",
        "note": "1월 진료",
        "createdAt": "2026-01-15T10:30:00"
      }
    ]
  },
  "message": null
}
```

---

### 5-2. POST `/api/v1/adjustment/deduction-data`

**Request (multipart/form-data):**

| 필드 | 타입 | 필수 | 설명 |
|------|------|------|------|
| category | String | O | 카테고리 (위 목록 중 하나) |
| name | String | O | 항목명 |
| amount | Long | O | 금액 (원) |
| taxYear | Integer | O | 귀속연도 |
| note | String | X | 메모 |
| file | MultipartFile | X | 증빙 파일 |

**Response 201:**
```json
{
  "success": true,
  "data": {
    "id": 1,
    "category": "의료비",
    "name": "서울대병원 진료비",
    "amount": 450000,
    "documentName": "영수증.pdf",
    "documentUrl": "/files/...",
    "note": "1월 진료",
    "createdAt": "2026-01-15T10:30:00"
  },
  "message": null
}
```

**에러:**
- `400` — 이미 제출 확정된 연도에 항목 추가 시도
- `400` — 유효하지 않은 category 값

---

### 5-3. PUT `/api/v1/adjustment/deduction-data/{id}`

**Request (JSON):**
```json
{
  "name": "서울대병원 진료비 수정",
  "amount": 500000,
  "note": "2월 진료 합산"
}
```

**Response 200:** 수정된 항목 반환 (5-2 응답과 동일한 shape)

**에러:**
- `404` — 항목 없음
- `403` — 본인 항목이 아님
- `400` — 이미 제출 확정된 연도

---

### 5-4. DELETE `/api/v1/adjustment/deduction-data/{id}`

**Response 204 No Content**

**에러:**
- `404` — 항목 없음
- `403` — 본인 항목이 아님
- `400` — 이미 제출 확정된 연도

---

### 5-5. POST `/api/v1/adjustment/deduction-data/confirm`

**Request (JSON):**
```json
{
  "taxYear": 2025
}
```

**Response 201:**
```json
{
  "success": true,
  "data": {
    "taxYear": 2025,
    "totalSubmitted": 3,
    "totalAmount": 1250000,
    "confirmedAt": "2026-01-15T10:30:00"
  },
  "message": null
}
```

부수 효과: `adjustment_progresses.current_step` → `2` 업데이트

**에러:**
- `400` — 이미 확정된 연도
- `400` — 제출할 항목이 없음 (항목 0개)

---

## 6. 구현 파일 목록

### 신규 파일

| 파일 | 설명 |
|------|------|
| `entity/DeductionSubmission.java` | JPA 엔티티 |
| `repository/DeductionSubmissionRepository.java` | Spring Data JPA 레포지토리 |
| `dto/adjustment/DeductionDataListResponse.java` | GET 응답 래퍼 |
| `dto/adjustment/DeductionDataItem.java` | 개별 항목 DTO |
| `dto/adjustment/AddDeductionDataRequest.java` | POST 요청 DTO |
| `dto/adjustment/UpdateDeductionDataRequest.java` | PUT 요청 DTO |
| `dto/adjustment/ConfirmDeductionDataRequest.java` | confirm 요청 DTO |
| `dto/adjustment/ConfirmDeductionDataResponse.java` | confirm 응답 DTO |

### 수정 파일

| 파일 | 변경 내용 |
|------|----------|
| `controller/AdjustmentController.java` | 5개 엔드포인트 추가 |
| `service/AdjustmentService.java` | 공제자료 CRUD + confirm 비즈니스 로직 추가 |

---

## 7. 기존 패턴 재사용

- **인증:** `HttpSession.getAttribute("userId")` — 모든 엔드포인트 공통
- **응답 래퍼:** `ResponseEntity<ApiResponse<T>>` — `ApiResponse.success()` / `ApiResponse.error()`
- **트랜잭션:** 서비스 클래스에 `@Transactional(readOnly = true)`, 쓰기 메서드에 `@Transactional` override
- **파일 업로드:** `business` 모듈의 `MultipartFile` 처리 패턴 동일 적용
- **엔티티 감사:** `@EntityListeners(AuditingEntityListener.class)` + `@CreatedDate` / `@LastModifiedDate`

---

## 8. 검증 방법

1. 항목 추가 후 `GET /deduction-data?taxYear=2025` 로 목록 확인
2. confirm 후 `GET /steps` 에서 `currentStep = 2` 확인
3. 확정된 연도에 추가/수정/삭제 시도 → `400` 응답 확인
4. 타인 항목 수정/삭제 시도 → `403` 응답 확인
5. 항목 0개 상태에서 confirm → `400` 응답 확인

---

## 9. 프론트엔드 연동 포인트

### 9-1. 현재 상태 (연동 전)

| 파일 | 현재 상태 |
|------|----------|
| `src/views/AdjustmentView.tsx` | "공제자료 제출" 퀵링크가 `/incentives`(자기 자신)로 라우팅 — 사실상 미구현 |
| `src/features/adjustment/AdjustmentDeductionTable.tsx` | 조회 전용 테이블, 액션 버튼·상태 표시 없음 |
| `src/api/adjustment.ts` | 공제자료 관련 쓰기 함수 없음 (읽기 전용 `getDeductions()` 만 존재) |
| `src/api/types.ts` | 공제자료 제출용 Request/Response 타입 없음 |

---

### 9-2. 추가해야 할 TypeScript 타입 (`src/api/types.ts`)

```typescript
// GET /deduction-data 응답
export interface DeductionDataItem {
  id: number
  category: string
  name: string
  amount: number
  documentName: string | null
  documentUrl: string | null
  note: string | null
  createdAt: DateTimeString
}

export interface DeductionDataListResponse {
  taxYear: number
  isConfirmed: boolean
  confirmedAt: DateTimeString | null
  totalAmount: number
  items: DeductionDataItem[]
}

// POST /deduction-data 요청 (multipart)
// → FormData로 전송하므로 별도 interface 불필요, 호출부에서 FormData 직접 구성

// PUT /deduction-data/{id} 요청
export interface UpdateDeductionDataRequest {
  name?: string
  amount?: number
  note?: string | null
}

// POST /deduction-data/confirm 요청/응답
export interface ConfirmDeductionDataRequest {
  taxYear: number
}

export interface ConfirmDeductionDataResponse {
  taxYear: number
  totalSubmitted: number
  totalAmount: number
  confirmedAt: DateTimeString
}
```

---

### 9-3. 추가해야 할 API 함수 (`src/api/adjustment.ts`)

```typescript
// 공제자료 목록 조회
export const getDeductionData = (taxYear: number): Promise<DeductionDataListResponse> =>
  apiFetch(`/adjustment/deduction-data?taxYear=${taxYear}`)

// 공제자료 항목 추가 (파일 첨부 선택)
export const addDeductionData = (formData: FormData): Promise<DeductionDataItem> =>
  apiFetch('/adjustment/deduction-data', {
    method: 'POST',
    body: formData,
    // Content-Type 헤더를 명시하지 않아야 브라우저가 boundary 자동 설정
  })

// 공제자료 항목 수정
export const updateDeductionData = (id: number, body: UpdateDeductionDataRequest): Promise<DeductionDataItem> =>
  apiFetch(`/adjustment/deduction-data/${id}`, {
    method: 'PUT',
    body: JSON.stringify(body),
  })

// 공제자료 항목 삭제
export const deleteDeductionData = (id: number): Promise<void> =>
  apiFetch(`/adjustment/deduction-data/${id}`, { method: 'DELETE' })

// 공제자료 제출 확정
export const confirmDeductionData = (body: ConfirmDeductionDataRequest): Promise<ConfirmDeductionDataResponse> =>
  apiFetch('/adjustment/deduction-data/confirm', {
    method: 'POST',
    body: JSON.stringify(body),
  })
```

> **주의:** `apiFetch`는 기본으로 `Content-Type: application/json` 헤더를 추가하는 패턴이면, `addDeductionData`는 multipart이므로 헤더를 제거하거나 별도 fetch 래퍼 사용 필요. 기존 `business` 모듈의 파일 업로드 호출 방식 참고.

---

### 9-4. `AdjustmentView.tsx` 변경 포인트

**상태 추가:**
```typescript
const [deductionData, setDeductionData] = useState<DeductionDataListResponse | null>(null)
```

**초기 로딩 시 함께 호출:**
```typescript
// 기존 Promise.all에 추가
getDeductionData(2025)  // taxYear는 동적으로
```

**퀵링크 "공제자료 제출" 수정:**
```
현재: { label: '공제자료 제출', path: '/incentives', ... }
변경: onClick으로 공제자료 제출 모달/섹션 열기
```

**confirm 완료 후 steps 리프레시:**
```typescript
// confirm 성공 시 Step Tracker 갱신 필요
await getAdjustmentSteps()  // currentStep이 2로 바뀌므로
```

---

### 9-5. `AdjustmentDeductionTable.tsx` 변경 포인트

현재 테이블은 `GET /deductions`(공제 항목 목록, 읽기 전용)를 사용한다.  
공제자료 제출 UI는 **별도 컴포넌트**로 분리하는 것을 권장.

**신규 컴포넌트 제안: `DeductionSubmitSection.tsx`**
- `GET /deduction-data` 데이터를 받아 항목 목록 표시
- 항목별 수정/삭제 버튼
- 항목 추가 폼 (카테고리 선택, 항목명, 금액, 파일 첨부)
- 하단에 "제출 확정" 버튼 (`POST /confirm`) — `isConfirmed === true`이면 비활성화
- `isConfirmed` 상태에 따라 전체 입력 폼 비활성화

**상태 표시 배지:**
```
isConfirmed === false  → "미확정" (주황색)
isConfirmed === true   → "제출완료" (초록색)
```

---

### 9-6. 데이터 흐름 요약

```
AdjustmentView 마운트
  │
  ├─ getDeductionData(taxYear) → DeductionSubmitSection에 props 전달
  │
  └─ DeductionSubmitSection
       ├─ 항목 추가: addDeductionData(formData) → 목록 리프레시
       ├─ 항목 수정: updateDeductionData(id, body) → 목록 리프레시
       ├─ 항목 삭제: deleteDeductionData(id) → 목록 리프레시
       └─ 제출 확정: confirmDeductionData({ taxYear })
                       → deductionData 리프레시 (isConfirmed = true)
                       → getAdjustmentSteps() 리프레시 (currentStep → 2)
```
