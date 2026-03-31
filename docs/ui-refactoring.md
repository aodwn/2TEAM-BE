# UI 리팩토링 작업 목록

> 백엔드 컨트롤러 구현 현황과 `docs/refactoring-api.md`를 대조하여
> 프론트엔드에서 추가로 연결하거나 만들어야 할 작업을 정리한 문서입니다.

---

## 현황 요약

`refactoring-api.md` 작성 시점과 달리, **백엔드의 모든 POST/PUT 액션 API가 실제로 구현 완료**되어 있습니다.
`정의만 됨, 연결 안 됨`으로 표시된 7개 엔드포인트도 컨트롤러까지 전부 구현된 상태입니다.
`확인 필요`로 표시된 프로필/공지사항 API도 전부 구현되어 있습니다.

즉, **모든 미연결 사유는 프론트엔드 UI 작업 부재**입니다.

---

## 1. 새로 만들어야 할 페이지 (라우트)

현재 프론트엔드에 존재하지 않지만 백엔드 API가 구현된 페이지입니다.

| 페이지 | 라우트 | 사용 API |
|--------|--------|---------|
| 공지사항 목록 | `/notices` | `GET /notices?page&size&badge` |
| 공지사항 상세 | `/notices/:id` | `GET /notices/{id}` |
| 세금계산서 발급 | `/business/invoice/new` | `POST /business/invoices` |

### 공지사항 목록 페이지 (`/notices`) 구현 사항

- `page`, `size` 파라미터로 페이지네이션 처리 (`totalPages`, `currentPage` 활용)
- `badge` 파라미터로 필터 탭 구현 가능: `new`(신규) / `import`(중요) / `default`(일반) / 전체
- 각 항목 클릭 시 `/notices/:id`로 이동

### 공지사항 상세 페이지 (`/notices/:id`) 구현 사항

- URL의 `:id`로 `GET /notices/{id}` 호출
- 존재하지 않는 ID: 404 처리

### 세금계산서 발급 페이지 (`/business/invoice/new`) 구현 사항

- 입력 필드: `receiverName`(공급받는자), `supplyAmount`(공급가액), `taxAmount`(세액), `invoiceDate`(발급일), `invoiceType`(유형: 일반/영세율/수정)
- 발급 완료 후 `/business`로 이동하여 발급 목록 갱신
- `/business` 페이지의 "세금계산서 발급" 퀵링크 또는 버튼에서 진입

> **증명서 발급 (`POST /inquiry/certificate`)은 별도 페이지 불필요** — 필드가 3개(`type`, `purpose?`, `submitTo?`)로 단순하므로 `InquiryView` 내 모달로 처리.

---

## 2. 연결해야 할 액션 API (버튼 → API)

모두 구현된 API지만 UI 버튼에 연결되지 않은 상태입니다.

### 2-1. 조회/발급 (`InquiryView`)

| UI 요소 | 연결할 API | 비고 |
|---------|-----------|------|
| 증명서 발급 버튼 (퀵링크 또는 별도 버튼) | `POST /inquiry/certificate` | Request: `type`, `purpose?`, `submitTo?` / Response: `issuanceId`, `issuedAt` |

발급 후 `inquiry/history` 재조회하여 목록 업데이트 필요.

### 2-2. 신고/납부 (`PaymentView`)

| UI 요소 | 연결할 API | 비고 |
|---------|-----------|------|
| "즉시 납부하기" 버튼 | `POST /payment/pay` | Request: `scheduleId` (납부 예정 항목 ID) / Response: `paymentId`, `paidAt`, `amount` |

납부 후 `payment/summary`, `payment/history` 재조회 필요.
납부 예정이 없을 때 버튼 비활성화 처리 고려.

### 2-3. 장려금/연말정산 (`AdjustmentView`)

| UI 요소 | 연결할 API | 비고 |
|---------|-----------|------|
| "예상세액 계산" 버튼 | `POST /adjustment/calculate` | Request: `year` / Response: `totalIncome`, `totalDeduction`, `estimatedTax`, `refundOrAdditional` |
| "환급 신청하기" 버튼 | `POST /adjustment/submit` | Request: `year`, `bankCode`, `accountNumber` / Response: `submissionId`, `submittedAt` |
| 장려금 신청 버튼 | `POST /adjustment/incentives/apply` | Request: `incentiveType`(`근로장려금`\|`자녀장려금`) / Response: `applicationId`, `appliedAt` |

### 2-4. 사업장/전자세금계산서 (`BusinessView`)

| UI 요소 | 연결할 API | 비고 |
|---------|-----------|------|
| 세금계산서 발급 버튼 | `POST /business/invoices` | **별도 페이지** `/business/invoice/new`로 이동하여 처리 |
| 수신 세금계산서 "확인" 버튼 | `PUT /business/invoices/received/{id}/confirm` | 각 수신 항목의 confirm 버튼; Response: `id`, `confirmedAt` |

---

## 3. 기존 링크/버튼 라우트 연결

현재 `href="#"`이거나 핸들러 없이 방치된 항목들입니다.

### 3-1. 대시보드 공지사항 영역

| UI 요소 | 연결 대상 |
|---------|---------|
| "공지사항 전체보기" 링크 | `/notices` |
| 공지사항 개별 항목 3개 | `/notices/:id` (각 항목의 `id` 사용) |

현재 `getDashboardNotices()` 응답에 `id` 필드가 포함되어 있어야 연결 가능.
백엔드 `DashboardNoticeItem` DTO에 `id` 필드가 있는지 확인 필요.

### 3-2. 퀵링크 내부 라우트 연결 가능 항목

외부 URL이 아닌 **내부 라우트로 연결 가능한** 퀵링크들:

| 퀵링크 텍스트 | 위치 | 이동 라우트 |
|-------------|------|-----------|
| 세금납부 내역조회 | 대시보드 | `/payment` |
| 연말정산 간소화 | 대시보드, 장려금 | `/incentives` |
| 전자세금계산서 발급 | 대시보드 | `/business` |
| 현금영수증 조회 | 대시보드, 조회/발급 | `/inquiry` |
| 세금계산서 발급 | 조회/발급, 사업장 | `/business` |
| 매출/매입 세금계산서 조회 | 사업장 | `/business` |
| 근로장려금 신청 | 장려금 | `/incentives` |
| 자녀장려금 신청 | 장려금 | `/incentives` |
| 부가가치세 신고 | 신고/납부 | `/payment` |

> 외부 서비스(국세청 실제 사이트 등)로 연결해야 하는 항목은 별도 결정 필요.

---

## 4. 필터 UI 구현 (API 파라미터 활용)

백엔드에서 지원하지만 프론트엔드에서 활용하지 않는 파라미터들입니다.

### 4-1. 발급 세금계산서 목록 (`GET /business/invoices/issued`)

| 파라미터 | 타입 | 설명 |
|---------|------|------|
| `type` | `String` | `"일반"` \| `"영세율"` \| `"수정"` 필터 |
| `from` | `String` | 발급일 시작 (`YYYY-MM-DD`) |
| `to` | `String` | 발급일 종료 (`YYYY-MM-DD`) |

### 4-2. 수신 세금계산서 목록 (`GET /business/invoices/received`)

| 파라미터 | 타입 | 설명 |
|---------|------|------|
| `confirmed` | `Boolean` | `true`(확인완료) \| `false`(미확인) 필터 |
| `from` | `String` | 수신일 시작 (`YYYY-MM-DD`) |
| `to` | `String` | 수신일 종료 (`YYYY-MM-DD`) |

### 4-3. 조회 이력 (`GET /inquiry/history`)

| 파라미터 | 타입 | 설명 |
|---------|------|------|
| `type` | `String` | 이력 유형 필터 |

### 4-4. 납부 이력 (`GET /payment/history`)

| 파라미터 | 타입 | 설명 |
|---------|------|------|
| `type` | `String` | 납부 유형 필터 |

### 4-5. 공지사항 목록 (`GET /notices`)

| 파라미터 | 값 | 설명 |
|---------|---|------|
| `badge` | `"new"` \| `"import"` \| `"default"` | 뱃지 유형 필터 탭 |

---

## 5. 프로필 API 연결 확인

`refactoring-api.md`에서 "확인 필요"로 표시된 항목들. 백엔드는 모두 구현됨.

| API 함수 | 엔드포인트 | 백엔드 구현 | 확인 사항 |
|---------|-----------|------------|---------|
| `getProfile()` | `GET /profile` | ✅ | 프로필 페이지 진입 시 호출되는지 |
| `updateProfile()` | `PUT /profile` | ✅ | 저장 버튼 연결 여부 |
| `changePassword()` | `POST /profile/password` | ✅ | 비밀번호 변경 폼 연결 여부 |
| `updateNotifications()` | `PUT /profile/notifications` | ✅ | 알림 토글 저장 연결 여부 |
| `searchAddress()` | `GET /address/search?q=` | ✅ (별도 AddressController) | 주소 검색 UI 구현 여부 |

---

## 6. "전체보기" 링크 처리

각 페이지의 "전체보기" 링크가 `href="#"`으로 미연결 상태입니다.
별도 전용 페이지를 만들지 않고 동일 페이지에서 **페이지네이션으로 처리**하거나 **모달로 확장**하는 방법이 있습니다.

| "전체보기" 위치 | 현재 상태 | 권장 처리 |
|--------------|---------|---------|
| 대시보드 → 공지사항 전체보기 | `href="#"` | `/notices` 라우트로 이동 |
| 신고/납부 → 납부 일정 전체보기 | `href="#"` | 현재 페이지 내 pagination 확장 or `/payment` 섹션 스크롤 |
| 신고/납부 → 납부 내역 전체보기 | `href="#"` | 현재 페이지 내 pagination 확장 |
| 조회/발급 → 전체보기 | `href="#"` | 현재 페이지 내 pagination 확장 |
| 장려금 → 공제 항목 전체보기 | `href="#"` | 현재 페이지 내 확장 |
| 장려금 → 장려금 신청 내역 전체보기 | `href="#"` | pagination 처리 |
| 사업장 → 발급 내역 전체보기 | `href="#"` | pagination 처리 |
| 사업장 → 수신 내역 전체보기 | `href="#"` | pagination 처리 |

---

## 전체 작업 우선순위 요약

| 우선순위 | 작업 | 이유 |
|---------|------|------|
| **P1** | 공지사항 목록/상세 페이지 신규 생성 | 라우트 자체가 없음 |
| **P1** | 세금계산서 발급 페이지 `/business/invoice/new` 신규 생성 | 입력 필드 많아 별도 페이지 필요 |
| **P1** | 대시보드 공지사항 항목 → `/notices/:id` 연결 | 공지사항 상세 API 구현 완료 |
| **P1** | 프로필 4개 API 연결 확인 및 수정 | "확인 필요" 상태 |
| **P2** | 즉시 납부하기 버튼 → `POST /payment/pay` 연결 | 핵심 액션 |
| **P2** | 세금계산서 발급 버튼 → `POST /business/invoices` 연결 | 핵심 액션 |
| **P2** | 수신 세금계산서 확인 버튼 → `PUT /business/invoices/received/{id}/confirm` | 핵심 액션 |
| **P2** | 증명서 발급 버튼 → `POST /inquiry/certificate` 연결 | 핵심 액션 |
| **P3** | 장려금/연말정산 액션 3개 연결 (calculate, submit, apply) | 비교적 복잡한 플로우 |
| **P3** | 세금계산서 필터 UI (type, from, to, confirmed) | UX 개선 |
| **P3** | 퀵링크 내부 라우트 연결 | href="#" 해소 |
| **P4** | "전체보기" 링크 처리 (pagination 또는 라우트) | 낮은 빈도 |
