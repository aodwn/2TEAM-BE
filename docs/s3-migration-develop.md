# S3 Presigned URL 마이그레이션 개발 가이드

## 배경

현재 `FileStorageService`가 로컬 파일시스템(`./uploads/invoices/`)에 파일을 저장하고, 다운로드 시 서버가 직접 스트리밍한다. 멀티 인스턴스 환경(EC2 + 온프레미스)에서 파일 동기화 문제가 생기기 때문에 AWS S3 Private 버킷 + Presigned URL 방식으로 전환한다.

**목표:**
- 업로드: 서버 → S3 직접 저장
- 다운로드: 서버가 Presigned URL(10분 만료) 발급 → 클라이언트 302 Redirect → S3 직접 스트리밍

---

## DB 스키마 변동사항

### 결론: 컬럼 타입/이름 변경 없음

저장되는 **값의 prefix만 변경**됨. DDL 마이그레이션 불필요.

| 테이블 | 컬럼 | 변경 전 값 | 변경 후 값 |
|--------|------|-----------|-----------|
| `invoice_attachments` | `file_path` | `2024/01/15/UUID` | `invoices/2024/01/15/UUID` |
| `tax_filing_attachments` | `file_path` | `2024/01/15/UUID` | `filings/2024/01/15/UUID` |
| `deduction_submissions` | `document_url` | `2024/01/15/UUID` (로컬경로) | `deductions/2024/01/15/UUID` (S3 키) |

> **기존 데이터 처리**: 운영 DB에 기존 로컬 경로 데이터가 있다면 S3 업로드 + 값 UPDATE 배치 필요. 현재는 개발 단계이므로 무시 가능.

---

## 필요한 설정 변경

### 1. `build.gradle`

```gradle
dependencies {
    // AWS SDK BOM (버전 관리)
    implementation platform('software.amazon.awssdk:bom:2.25.0')
    implementation 'software.amazon.awssdk:s3'

    // 기존 의존성 유지
    ...
}
```

### 2. `src/main/resources/application.yml`

```yaml
aws:
  s3:
    access-key: ${AWS_ACCESS_KEY_ID:}      # 환경변수 우선, 로컬 개발 시 .env
    secret-key: ${AWS_SECRET_ACCESS_KEY:}  # EC2에서는 Instance Profile 사용 (빈 값)
    region: ap-northeast-2
    bucket: hometax-uploads

file:
  upload-dir: ./uploads/invoices           # 로컬 개발 fallback용으로 유지
  allowed-extensions: pdf,png,jpg,jpeg,gif,xlsx,xls,docx,doc  # 위험 확장자 제거
```

> **보안 수정**: 기존 허용 확장자에 `jsp, war, sh, php, html, exe, bat, cmd` 등 위험한 확장자가 포함되어 있음. 이번에 제거.

---

## 신규 생성 파일

### `src/main/java/com/hometax/hometax_be/config/S3Config.java`

- `@Value`로 `aws.s3.*` 설정 주입
- `S3Client` Bean 등록 (파일 업로드용)
- `S3Presigner` Bean 등록 (Presigned URL 생성용)
- EC2 환경: access-key가 비어있으면 `DefaultCredentialsProvider` (Instance Profile) 사용

---

## 수정 파일

### `src/main/java/com/hometax/hometax_be/service/FileStorageService.java`

현재 메서드를 S3 기반으로 교체:

| 현재 메서드 | 변경 내용 |
|-----------|---------|
| `store(MultipartFile, String type)` | `s3Client.putObject()`로 S3 업로드, S3 key 반환 |
| `loadAsResource(String filePath)` | **제거** (스트리밍 방식 폐기) |
| `delete(String filePath)` | `s3Client.deleteObject()`로 교체 |
| `generatePresignedUrl(String key)` ← **신규** | `S3Presigner`로 10분 만료 URL 생성 |

**S3 키 생성 규칙:**
```
type="invoices"    → invoices/YYYY/MM/DD/{UUID}
type="filings"     → filings/YYYY/MM/DD/{UUID}
type="deductions"  → deductions/YYYY/MM/DD/{UUID}
```

`StoredFileInfo.filePath`에 S3 key를 저장 (Entity 컬럼 값 변경).

### `src/main/java/com/hometax/hometax_be/controller/BusinessController.java`

`downloadAttachment()` 메서드 변경:

```java
// Before: 파일 스트리밍
Resource resource = fileStorageService.loadAsResource(attachment.getFilePath());
return ResponseEntity.ok()
    .header(HttpHeaders.CONTENT_DISPOSITION, ...)
    .body(resource);

// After: Presigned URL Redirect
String presignedUrl = fileStorageService.generatePresignedUrl(attachment.getFilePath());
return ResponseEntity.status(HttpStatus.FOUND)
    .header(HttpHeaders.LOCATION, presignedUrl)
    .build();
```

### `src/main/java/com/hometax/hometax_be/controller/PaymentController.java`

동일하게 다운로드 메서드를 302 redirect로 변경.

### `src/main/java/com/hometax/hometax_be/controller/AdjustmentController.java`

공제 서류 업로드 시 `type="deductions"` 전달 확인 및 다운로드 엔드포인트 확인.

---

## 구현 순서

1. `build.gradle` - AWS SDK 의존성 추가
2. `application.yml` - aws.s3 설정 + 위험 확장자 제거
3. `S3Config.java` 생성 - S3Client, S3Presigner Bean
4. `FileStorageService.java` 수정 - S3 로직으로 교체
5. `BusinessController.java` - 다운로드 302 redirect
6. `PaymentController.java` - 다운로드 302 redirect
7. 로컬 테스트: AWS 자격증명 환경변수 설정 후 통합 테스트

---

## 검증 방법

1. **업로드 테스트**: `POST /api/v1/business/invoices` (multipart) → S3 콘솔에서 `invoices/YYYY/MM/DD/UUID` 키 존재 확인
2. **다운로드 테스트**: `GET /api/v1/business/invoices/{id}/attachments/{attachmentId}/download` → 302 응답 + `Location` 헤더에 Presigned URL 포함 확인
3. **Presigned URL 만료**: URL 발급 후 10분 경과 시 S3에서 403 응답 확인
4. **확장자 검증**: `.sh` 등 위험 확장자 업로드 시 400 오류 확인

---

## 환경변수 설정 (로컬 개발)

```bash
export AWS_ACCESS_KEY_ID=your-access-key
export AWS_SECRET_ACCESS_KEY=your-secret-key
```

EC2 운영 환경에서는 환경변수 없이 Instance Profile 자동 적용.
