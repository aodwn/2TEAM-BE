# API 및 UI 연결 현황 정리

> 각 페이지별 API 정의 현황, 버튼/링크 연결 상태를 정리한 문서입니다.

---

## 1. 대시보드 (DashboardView)

**경로:** `/` | **파일:** `src/views/DashboardView.tsx`

### API (`src/api/dashboard.ts`)

| 함수 | 메서드 | 엔드포인트 | 상태 |
|------|--------|-----------|------|
| `getDashboardSummary()` | GET | `/dashboard/summary` | 사용 중 |
| `getDashboardNotices()` | GET | `/dashboard/notices` | 사용 중 |

### 버튼/링크

**작동:**
- "즉시 납부하기" → `/payment` 라우트 연결
- "회원 정보 수정" → `/profile` 라우트 연결
- "로그아웃" → `logout()` API 호출
- "세션 연장" → `extendSession()` API 호출
- 사이드바 네비게이션 5개 → 각 라우트 정상 연결

**플레이스홀더 (`href="#"`):**
- 퀵링크 6개: 소득금액증명, 사업자등록상태, 연말정산 간소화, 전자세금계산서 발급, 현금영수증 조회, 세금납부 내역조회
- "공지사항 전체보기" 링크
- 공지사항 개별 항목 3개
- 고객지원 카드 4개: 국세상담센터, 챗봇 상담, 자주 묻는 질문, 원격지원 (클릭 핸들러 없음)

---

## 2. 조회/발급 (InquiryView)

**경로:** `/inquiry` | **파일:** `src/views/InquiryView.tsx`

### API (`src/api/inquiry.ts`)

| 함수 | 메서드 | 엔드포인트 | 상태 |
|------|--------|-----------|------|
| `getInquirySummary()` | GET | `/inquiry/summary` | 사용 중 |
| `getInquiryHistory()` | GET | `/inquiry/history` | 사용 중 |
| `issueCertificate()` | POST | `/inquiry/certificate` | 정의만 됨, 연결 안 됨 |

### 버튼/링크 (전부 플레이스홀더)

- 퀵링크 6개: 현금영수증 조회, 세금계산서 발급, 사업자등록증명, 납세증명서, 소득금액증명, 부가가치세 과세표준
- "전체보기" 링크

---

## 3. 신고/납부 (PaymentView)

**경로:** `/payment` | **파일:** `src/views/PaymentView.tsx`

### API (`src/api/payment.ts`)

| 함수 | 메서드 | 엔드포인트 | 상태 |
|------|--------|-----------|------|
| `getPaymentSummary()` | GET | `/payment/summary` | 사용 중 |
| `getPaymentSchedule()` | GET | `/payment/schedule` | 사용 중 |
| `getPaymentHistory()` | GET | `/payment/history` | 사용 중 |
| `pay()` | POST | `/payment/pay` | 정의만 됨, 연결 안 됨 |

### 버튼/링크 (전부 플레이스홀더)

- 퀵링크 6개: 부가가치세 신고, 종합소득세 신고, 법인세 신고, 원천세 신고, 양도소득세 신고, 증여세 신고
- "즉시 납부하기" 버튼 (SummaryCard)
- "전체보기" 링크 2개 (납부 일정 / 납부 내역)

---

## 4. 장려금/연말정산 (AdjustmentView)

**경로:** `/incentives` | **파일:** `src/views/AdjustmentView.tsx`

### API (`src/api/adjustment.ts`)

| 함수 | 메서드 | 엔드포인트 | 상태 |
|------|--------|-----------|------|
| `getAdjustmentSummary()` | GET | `/adjustment/summary` | 사용 중 |
| `getAdjustmentSteps()` | GET | `/adjustment/steps` | 사용 중 |
| `getDeductions()` | GET | `/adjustment/deductions` | 사용 중 |
| `getIncentives()` | GET | `/adjustment/incentives` | 사용 중 |
| `calculateTax()` | POST | `/adjustment/calculate` | 정의만 됨, 연결 안 됨 |
| `submitAdjustment()` | POST | `/adjustment/submit` | 정의만 됨, 연결 안 됨 |
| `applyIncentive()` | POST | `/adjustment/incentives/apply` | 정의만 됨, 연결 안 됨 |

### 버튼/링크 (전부 플레이스홀더)

- 퀵링크 6개: 연말정산 간소화, 공제자료 제출, 예상세액 계산, 지급명세서 조회, 근로장려금 신청, 자녀장려금 신청
- "환급 신청하기" 버튼 (SummaryCard)
- "전체보기" 링크 2개 (공제 항목 / 장려금 신청 내역)

---

## 5. 사업장/전자세금계산서 (BusinessView)

**경로:** `/business` | **파일:** `src/views/BusinessView.tsx`

### API (`src/api/business.ts`)

| 함수 | 메서드 | 엔드포인트 | 상태 |
|------|--------|-----------|------|
| `getBusinessSummary()` | GET | `/business/summary` | 사용 중 |
| `getInvoiceTypeStats()` | GET | `/business/invoice-type-stats` | 사용 중 |
| `getIssuedInvoices()` | GET | `/business/invoices/issued` | 사용 중 |
| `getReceivedInvoices()` | GET | `/business/invoices/received` | 사용 중 |
| `issueInvoice()` | POST | `/business/invoices` | 정의만 됨, 연결 안 됨 |
| `confirmReceivedInvoice()` | PUT | `/business/invoices/received/{id}/confirm` | 정의만 됨, 연결 안 됨 |

### 버튼/링크 (전부 플레이스홀더)

- 퀵링크 6개: 세금계산서 발급, 매출 세금계산서 조회, 매입 세금계산서 조회, 수정 세금계산서 발급, 계산서 합계표 조회, 사업자등록 조회
- "매출 조회하기" 버튼 (SummaryCard)
- "전체보기" 링크 2개 (발급 내역 / 수신 내역)

---

## 6. 공통 API

### 인증 (`src/api/auth.ts`)

| 함수 | 메서드 | 엔드포인트 | 상태 |
|------|--------|-----------|------|
| `login()` | POST | `/auth/login` | 사용 중 |
| `logout()` | POST | `/auth/logout` | 사용 중 (헤더 로그아웃 버튼) |
| `extendSession()` | POST | `/auth/session/extend` | 사용 중 (헤더 세션 연장) |
| `getMe()` | GET | `/auth/me` | 사용 중 |

### 프로필 (`src/api/profile.ts`)

| 함수 | 메서드 | 엔드포인트 | 상태 |
|------|--------|-----------|------|
| `getProfile()` | GET | `/profile` | 확인 필요 |
| `updateProfile()` | PUT | `/profile` | 확인 필요 |
| `changePassword()` | POST | `/profile/password` | 확인 필요 |
| `updateNotifications()` | PUT | `/profile/notifications` | 확인 필요 |
| `searchAddress()` | GET | `/address/search` | 확인 필요 |

### 공지사항 (`src/api/notice.ts`)

| 함수 | 메서드 | 엔드포인트 | 상태 |
|------|--------|-----------|------|
| `getNotices()` | GET | `/notices` | 확인 필요 |
| `getNoticeDetail()` | GET | `/notices/{id}` | 확인 필요 |

---

## 전체 요약

| 페이지 | GET (사용 중) | POST/PUT (미연결) | 퀵링크 (미연결) |
|--------|-------------|-----------------|--------------|
| 대시보드 | 2개 | - | 6개 |
| 조회/발급 | 2개 | 1개 | 6개 |
| 신고/납부 | 3개 | 1개 | 6개 |
| 장려금/연말정산 | 4개 | 3개 | 6개 |
| 사업장/전자세금계산서 | 4개 | 2개 | 6개 |
| **합계** | **15개** | **7개** | **30개** |

### 공통 패턴

- 모든 페이지에서 GET API는 페이지 진입 시 `useEffect` + `Promise.all`로 호출됨
- 모든 퀵링크는 `QuickLinkItem` 컴포넌트를 사용하며 `href="#"`로 미연결 상태
- POST/PUT 액션 API는 정의(`src/api/`)는 되어있으나 UI 버튼에 연결되지 않음
- 별도 상세/액션 페이지(라우트)는 존재하지 않음
