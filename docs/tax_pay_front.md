# 빠른 신고 프론트엔드 구현 가이드

> 백엔드 API 명세는 `docs/tax_pay.md` 참조.
> 기본 세션 인증·Axios 설정은 `docs/frontend-reference.md` 참조.

---

## 목차

1. [화면 흐름](#1-화면-흐름)
2. [컴포넌트 구조](#2-컴포넌트-구조)
3. [API 연동 함수](#3-api-연동-함수)
4. [세목 버튼 목록 렌더링](#4-세목-버튼-목록-렌더링)
5. [세목별 신고 폼 렌더링](#5-세목별-신고-폼-렌더링)
6. [파일 업로드 처리](#6-파일-업로드-처리)
7. [신고 제출](#7-신고-제출)
8. [첨부파일 목록 및 다운로드](#8-첨부파일-목록-및-다운로드)
9. [에러 처리](#9-에러-처리)
10. [구현 체크리스트](#10-구현-체크리스트)

---

## 1. 화면 흐름

```
신고/납부 메인 페이지
  └── 빠른 신고 섹션
        ├── [부가가치세 신고] [종합소득세 신고] [법인세 신고]
        │   [원천세 신고]   [양도소득세 신고] [증여세 신고]
        │
        │  버튼 클릭
        ▼
      신고 모달 / 신고 페이지
        ├── 세목명 + 신고기한 표시
        ├── prefilled 값으로 폼 초기화
        ├── 세목별 입력 필드 렌더링
        ├── 파일 첨부 영역 (선택)
        └── [신고하기] 버튼
              │
              │  제출 성공
              ▼
            신고 완료 화면
              ├── 신고번호 (FIL-2026-XXXXX)
              ├── 첨부파일 목록 (있는 경우)
              └── [다운로드] 버튼
```

---

## 2. 컴포넌트 구조

```
PaymentPage
  └── QuickFilingSection          ← 빠른 신고 섹션 전체
        ├── QuickFilingButtons    ← 세목 버튼 6개
        └── FilingModal           ← 신고 모달 (버튼 클릭 시 열림)
              ├── FilingFormHeader  ← 세목명 + 신고기한 + prefilled 안내
              ├── FilingForm        ← 세목별 동적 폼
              │     ├── VatForm
              │     ├── GlobalIncomeForm
              │     ├── CorporateForm
              │     ├── WithholdingForm
              │     ├── CapitalGainsForm
              │     └── GiftForm
              ├── AttachmentUploader  ← 파일 업로드 영역
              └── FilingSubmitButton
```

---

## 3. API 연동 함수

`frontend-reference.md`의 `apiClient` (axios, `withCredentials: true`)를 그대로 사용합니다.

```javascript
// api/filing.js

import apiClient from './client';

/** 빠른 신고 세목 목록 조회 */
export const getFilingTypes = () =>
  apiClient.get('/payment/filing/types');

/** 세목별 신고 양식 정보 조회 (prefilled 포함) */
export const getFilingForm = (taxType) =>
  apiClient.get(`/payment/filing/${taxType}/form`);

/** 빠른 신고 제출 (multipart/form-data) */
export const submitFiling = (taxType, formData, attachments) => {
  const body = new FormData();
  body.append('request', new Blob(
    [JSON.stringify({ taxType, formData })],
    { type: 'application/json' }
  ));
  if (attachments?.length) {
    attachments.forEach((file) => body.append('attachments', file));
  }
  // Content-Type은 브라우저가 자동 설정 (boundary 포함) — 직접 지정하지 않음
  return apiClient.post('/payment/filing', body, {
    headers: { 'Content-Type': undefined },
  });
};

/** 신고 첨부파일 목록 조회 */
export const getFilingAttachments = (filingId) =>
  apiClient.get(`/payment/filing/${filingId}/attachments`);

/** 첨부파일 다운로드 */
export const downloadAttachment = (filingId, attachmentId) =>
  apiClient.get(
    `/payment/filing/${filingId}/attachments/${attachmentId}/download`,
    { responseType: 'blob' }
  );
```

> **주의:** `submitFiling`에서 `Content-Type: undefined`로 설정해야 합니다.
> axios가 기본값으로 `application/json`을 설정하는 것을 막아야
> 브라우저가 `multipart/form-data; boundary=...`를 자동으로 설정할 수 있습니다.

---

## 4. 세목 버튼 목록 렌더링

```javascript
// components/QuickFilingSection.jsx

import { useEffect, useState } from 'react';
import { getFilingTypes } from '../api/filing';

export default function QuickFilingSection() {
  const [types, setTypes] = useState([]);
  const [selectedType, setSelectedType] = useState(null); // 모달 열기용

  useEffect(() => {
    getFilingTypes()
      .then((res) => setTypes(res.data.data))
      .catch(() => {/* 에러 처리 */});
  }, []);

  return (
    <section>
      <h2>빠른 신고</h2>
      <div className="filing-type-buttons">
        {types.map(({ taxType, label }) => (
          <button key={taxType} onClick={() => setSelectedType(taxType)}>
            {label}
          </button>
        ))}
      </div>

      {selectedType && (
        <FilingModal
          taxType={selectedType}
          onClose={() => setSelectedType(null)}
        />
      )}
    </section>
  );
}
```

---

## 5. 세목별 신고 폼 렌더링

### 5-1. 모달 진입 시 양식 정보 조회

```javascript
// components/FilingModal.jsx

import { useEffect, useState } from 'react';
import { getFilingForm } from '../api/filing';

export default function FilingModal({ taxType, onClose }) {
  const [formMeta, setFormMeta] = useState(null); // API 응답 (deadline, prefilled 등)
  const [formData, setFormData] = useState({});   // 사용자 입력값
  const [attachments, setAttachments] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    setLoading(true);
    getFilingForm(taxType)
      .then((res) => {
        const meta = res.data.data;
        setFormMeta(meta);
        // prefilled 값으로 초기값 설정
        setFormData(meta.prefilled ?? {});
      })
      .finally(() => setLoading(false));
  }, [taxType]);

  if (loading) return <div>불러오는 중...</div>;

  return (
    <div className="filing-modal">
      <FilingFormHeader meta={formMeta} />
      <FilingFormByType
        taxType={taxType}
        formData={formData}
        onChange={setFormData}
      />
      <AttachmentUploader
        files={attachments}
        onChange={setAttachments}
        taxType={taxType}
      />
      <FilingSubmitButton
        taxType={taxType}
        formData={formData}
        attachments={attachments}
        onClose={onClose}
      />
    </div>
  );
}
```

### 5-2. 세목별 폼 분기

```javascript
// components/FilingFormByType.jsx

import VatForm          from './forms/VatForm';
import GlobalIncomeForm from './forms/GlobalIncomeForm';
import CorporateForm    from './forms/CorporateForm';
import WithholdingForm  from './forms/WithholdingForm';
import CapitalGainsForm from './forms/CapitalGainsForm';
import GiftForm         from './forms/GiftForm';

const FORM_MAP = {
  VAT:           VatForm,
  GLOBAL_INCOME: GlobalIncomeForm,
  CORPORATE:     CorporateForm,
  WITHHOLDING:   WithholdingForm,
  CAPITAL_GAINS: CapitalGainsForm,
  GIFT:          GiftForm,
};

export default function FilingFormByType({ taxType, formData, onChange }) {
  const Form = FORM_MAP[taxType];
  if (!Form) return null;
  return <Form formData={formData} onChange={onChange} />;
}
```

### 5-3. 폼 컴포넌트 예시 — VAT (부가가치세)

```javascript
// components/forms/VatForm.jsx

export default function VatForm({ formData, onChange }) {
  const handleChange = (field, value) =>
    onChange((prev) => ({ ...prev, [field]: value }));

  return (
    <div>
      <label>과세기간</label>
      <input
        type="text"
        value={formData.taxPeriod ?? ''}
        onChange={(e) => handleChange('taxPeriod', e.target.value)}
        placeholder="예: 2026년 1기"
      />

      <label>납세자 유형</label>
      <select
        value={formData.taxpayerType ?? '일반과세자'}
        onChange={(e) => handleChange('taxpayerType', e.target.value)}
      >
        <option value="일반과세자">일반과세자</option>
        <option value="간이과세자">간이과세자</option>
        <option value="면세사업자">면세사업자</option>
      </select>

      <label>과세표준액 (원)</label>
      <input
        type="number"
        value={formData.taxableAmount ?? ''}
        onChange={(e) => handleChange('taxableAmount', Number(e.target.value))}
      />

      <label>납부세액 (원)</label>
      <input
        type="number"
        value={formData.taxAmount ?? ''}
        onChange={(e) => handleChange('taxAmount', Number(e.target.value))}
      />
    </div>
  );
}
```

### 5-4. 세목별 formData 필드 정리

| taxType | 필드 | 타입 | 비고 |
|---------|------|------|------|
| `VAT` | `taxPeriod`, `taxpayerType`, `taxableAmount`, `taxAmount` | String, String, Number, Number | |
| `GLOBAL_INCOME` | `taxYear`, `incomeTypes`, `totalIncome`, `necessaryExpenses` | Number, String[], Number, Number | `incomeTypes`는 다중 선택 |
| `CORPORATE` | `fiscalYear`, `corporationType`, `taxableIncome`, `calculatedTax` | String, String, Number, Number | |
| `WITHHOLDING` | `taxYearMonth`, `paymentYearMonth`, `withholdingTax`, `localIncomeTax` | String, String, Number, Number | `YYYY-MM` 형식 |
| `CAPITAL_GAINS` | `taxYear`, `assetType`, `transferAmount`, `acquisitionAmount`, `necessaryExpenses`, `transferDate`, `acquisitionDate` | Number, String, Number, Number, Number, String, String | 날짜 `YYYY-MM-DD` |
| `GIFT` | `taxYear`, `giftDate`, `donorName`, `donorRelation`, `giftAssetType`, `giftAmount` | Number, String, String, String, String, Number | 날짜 `YYYY-MM-DD` |

---

## 6. 파일 업로드 처리

```javascript
// components/AttachmentUploader.jsx

// 세목별 안내 문구
const ATTACHMENT_GUIDE = {
  VAT:           { needed: false, desc: '세금계산서 합계표, 영수증 (선택)' },
  GLOBAL_INCOME: { needed: false, desc: '소득 증빙, 경비 영수증 (선택)' },
  CORPORATE:     { needed: true,  desc: '재무제표, 세무조정계산서 (강력 권장)' },
  WITHHOLDING:   { needed: false, desc: '지급명세서 (선택)' },
  CAPITAL_GAINS: { needed: true,  desc: '매매계약서, 취득·양도 증빙 (강력 권장)' },
  GIFT:          { needed: true,  desc: '증여계약서, 재산평가 서류 (강력 권장)' },
};

const ALLOWED_EXTENSIONS = ['pdf','png','jpg','jpeg','gif','xlsx','xls','docx','doc'];
const MAX_FILE_SIZE_MB = 10;

export default function AttachmentUploader({ files, onChange, taxType }) {
  const guide = ATTACHMENT_GUIDE[taxType];

  const handleFileChange = (e) => {
    const selected = Array.from(e.target.files);
    const errors = [];

    const valid = selected.filter((file) => {
      const ext = file.name.split('.').pop().toLowerCase();
      if (!ALLOWED_EXTENSIONS.includes(ext)) {
        errors.push(`${file.name}: 허용되지 않는 형식 (${ext})`);
        return false;
      }
      if (file.size > MAX_FILE_SIZE_MB * 1024 * 1024) {
        errors.push(`${file.name}: 파일 크기 ${MAX_FILE_SIZE_MB}MB 초과`);
        return false;
      }
      return true;
    });

    if (errors.length) alert(errors.join('\n'));
    onChange((prev) => [...prev, ...valid]);
  };

  const handleRemove = (index) =>
    onChange((prev) => prev.filter((_, i) => i !== index));

  return (
    <div className="attachment-uploader">
      <p className={guide.needed ? 'text-warning' : 'text-muted'}>
        첨부서류: {guide.desc}
      </p>

      <input
        type="file"
        multiple
        accept=".pdf,.png,.jpg,.jpeg,.gif,.xlsx,.xls,.docx,.doc"
        onChange={handleFileChange}
      />

      {files.length > 0 && (
        <ul>
          {files.map((file, i) => (
            <li key={i}>
              {file.name} ({(file.size / 1024).toFixed(1)} KB)
              <button type="button" onClick={() => handleRemove(i)}>삭제</button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
```

> **클라이언트 검증은 UX용입니다.** 서버에서 확장자·MIME·크기를 재검증하므로
> 클라이언트 검증을 우회해도 서버에서 차단됩니다.

---

## 7. 신고 제출

```javascript
// components/FilingSubmitButton.jsx

import { useState } from 'react';
import { submitFiling } from '../api/filing';

export default function FilingSubmitButton({ taxType, formData, attachments, onClose }) {
  const [submitting, setSubmitting] = useState(false);
  const [result, setResult] = useState(null); // 제출 성공 결과

  const handleSubmit = async () => {
    setSubmitting(true);
    try {
      const res = await submitFiling(taxType, formData, attachments);
      setResult(res.data.data);
      // 신고 완료: 이력 목록 갱신이 필요한 경우 상위 컴포넌트에 이벤트 전달
    } catch (err) {
      const message = err.response?.data?.message ?? '신고 처리 중 오류가 발생했습니다.';
      alert(message);
    } finally {
      setSubmitting(false);
    }
  };

  // 제출 성공 후 완료 화면
  if (result) {
    return (
      <FilingComplete
        result={result}
        onClose={onClose}
      />
    );
  }

  return (
    <button onClick={handleSubmit} disabled={submitting}>
      {submitting ? '신고 처리 중...' : '신고하기'}
    </button>
  );
}

function FilingComplete({ result, onClose }) {
  return (
    <div>
      <h3>신고 완료</h3>
      <p>신고번호: {result.filingId}</p>
      <p>신고일시: {result.filedAt}</p>
      <p>상태: {result.status}</p>
      {result.attachmentCount > 0 && (
        <AttachmentList filingId={result.filingId} />
      )}
      <button onClick={onClose}>닫기</button>
    </div>
  );
}
```

---

## 8. 첨부파일 목록 및 다운로드

```javascript
// components/AttachmentList.jsx

import { useEffect, useState } from 'react';
import { getFilingAttachments, downloadAttachment } from '../api/filing';

export default function AttachmentList({ filingId }) {
  const [attachments, setAttachments] = useState([]);

  useEffect(() => {
    getFilingAttachments(filingId)
      .then((res) => setAttachments(res.data.data));
  }, [filingId]);

  const handleDownload = async (attachmentId, originalFileName) => {
    try {
      const res = await downloadAttachment(filingId, attachmentId);
      // Blob을 <a> 태그로 다운로드
      const url = URL.createObjectURL(res.data);
      const a = document.createElement('a');
      a.href = url;
      a.download = originalFileName;
      a.click();
      URL.revokeObjectURL(url);
    } catch {
      alert('파일 다운로드에 실패했습니다.');
    }
  };

  if (!attachments.length) return null;

  return (
    <ul>
      {attachments.map(({ id, originalFileName, fileSize, contentType }) => (
        <li key={id}>
          <span>{originalFileName}</span>
          <span>({(fileSize / 1024).toFixed(1)} KB)</span>
          <button onClick={() => handleDownload(id, originalFileName)}>
            다운로드
          </button>
        </li>
      ))}
    </ul>
  );
}
```

> 서버가 `Content-Disposition: attachment` 헤더를 응답하므로
> 브라우저에서 직접 실행되지 않고 반드시 파일로 저장됩니다.

---

## 9. 에러 처리

| 상황 | HTTP | 처리 방법 |
|------|------|-----------|
| 세션 만료 | 401 | axios interceptor가 `/login`으로 리다이렉트 (frontend-reference.md 참조) |
| 타인의 신고 첨부파일 접근 | 403 | "접근 권한이 없습니다." 알림 |
| 존재하지 않는 신고번호 | 404 | "해당 신고 건을 찾을 수 없습니다." 알림 |
| 허용되지 않는 파일 형식 | 400 | `err.response.data.message` 그대로 표시 |
| 파일 크기 초과 | 400/413 | "파일이 10MB를 초과합니다." 알림 |
| 서버 오류 | 500 | "서버 오류가 발생했습니다. 잠시 후 다시 시도해주세요." |

```javascript
// 공통 에러 메시지 추출 헬퍼
export const getErrorMessage = (err) => {
  if (err.response?.status === 401) return null; // interceptor가 처리
  if (err.response?.status === 403) return '접근 권한이 없습니다.';
  if (err.response?.status === 404) return '해당 정보를 찾을 수 없습니다.';
  if (err.response?.status === 413) return `파일이 10MB를 초과합니다.`;
  return err.response?.data?.message ?? '오류가 발생했습니다. 잠시 후 다시 시도해주세요.';
};
```

---

## 10. 구현 체크리스트

### API 연동
- [ ] `api/filing.js` 파일 생성 (getFilingTypes, getFilingForm, submitFiling, getFilingAttachments, downloadAttachment)
- [ ] `submitFiling`에서 `Content-Type: undefined` 설정으로 multipart boundary 자동 처리 확인

### 세목 버튼
- [ ] `GET /payment/filing/types` 호출로 버튼 동적 렌더링
- [ ] 버튼 클릭 시 `taxType` 상태 저장 후 모달 오픈

### 신고 폼
- [ ] `GET /payment/filing/{taxType}/form` 호출 후 `prefilled` 값으로 폼 초기값 설정
- [ ] 6개 세목별 폼 컴포넌트 구현 (VatForm, GlobalIncomeForm, CorporateForm, WithholdingForm, CapitalGainsForm, GiftForm)
- [ ] `deadline: null`인 경우 기한 표시 생략

### 파일 업로드
- [ ] 허용 확장자 필터: pdf, png, jpg, jpeg, gif, xlsx, xls, docx, doc
- [ ] 클라이언트 파일 크기 사전 검증 (10MB)
- [ ] 세목별 첨부서류 안내 문구 표시 (CORPORATE, CAPITAL_GAINS, GIFT는 강력 권장 표시)
- [ ] 선택한 파일 목록 표시 + 개별 삭제 기능

### 신고 제출
- [ ] 제출 중 버튼 비활성화 및 로딩 표시
- [ ] 성공 시 `filingId`, `filedAt`, `status` 표시
- [ ] 첨부파일이 있는 경우 완료 화면에 첨부파일 목록 표시

### 첨부파일 다운로드
- [ ] `responseType: 'blob'` 설정 확인
- [ ] `URL.createObjectURL` + `<a>` 태그로 다운로드 트리거
- [ ] `URL.revokeObjectURL`로 메모리 해제

### 연동 테스트 순서
1. 버튼 6개 렌더링 확인 (GET /filing/types)
2. 각 세목 버튼 클릭 → prefilled 값 폼 자동 입력 확인
3. 파일 없이 신고 제출 → 신고번호 반환 확인
4. 파일 첨부 후 신고 제출 → 첨부파일 목록 표시 확인
5. 다운로드 버튼 클릭 → 파일 저장 확인
6. 10MB 초과 파일 → 에러 메시지 확인
7. 허용되지 않는 확장자 파일 → 클라이언트 차단 확인
8. `GET /payment/history` 목록에 신고 이력 반영 여부 확인
