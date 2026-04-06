# 세금계산서 첨부파일 기능 구현 계획

## Context
세금계산서 발행 시 첨부파일(PDF, 이미지 등)을 함께 업로드할 수 있도록 백엔드를 확장한다. 현재 `POST /api/v1/business/invoices`는 JSON만 받고 있으며, 파일 업로드 인프라가 전혀 없는 상태. 로컬 디스크 저장 → 추후 NFS 전환 예정.

**NFS 전환 관련**: 로컬 디스크 → NFS 전환은 설정값(`file.upload-dir`) 하나만 NFS 마운트 경로로 변경하면 된다. Java `java.nio.file` API는 로컬/NFS 구분 없이 동일하게 동작하므로 코드 변경 불필요. 계획상 문제 없음.

---

## 보안 체크리스트 (프론트엔드 팀 전달 항목 대응)

| 취약 항목 | 대응 방안 |
|-----------|----------|
| Content-Type: multipart/form-data 수신 처리 | `consumes = MULTIPART_FORM_DATA_VALUE` 명시, `@RequestPart`로 JSON/파일 분리 수신 |
| 파일 형식 검증 없음 (MIME·확장자 모두 무검증) | **이중 검증**: 확장자 화이트리스트 + `Files.probeContentType()` 실제 MIME 재검증. 클라이언트 전송 Content-Type은 신뢰하지 않음 |
| 파일 저장 경로가 웹 루트 내부 (/uploads/) | **웹 루트 외부** 저장 (`/var/data/hometax/uploads/`). Spring 정적 리소스 매핑에서 제외하여 직접 URL 접근 불가 |
| Nginx 실행 차단 없음 (.php 등 직접 실행 가능) | 저장 파일명을 **UUID + 원본 확장자 제거** (예: `a3f1b2c4-...`확장자 없음)하여 Nginx가 스크립트로 인식 불가. 추가로 Nginx 설정에 `location /uploads/ { return 403; }` 권장 |
| 파일명 sanitize 없음 (원본 그대로 저장) | 원본 파일명은 **DB에만 저장**, 디스크 저장명은 `UUID.randomUUID()` 사용. path traversal 문자(`..`, `/`, `\`, `%00`) 검증 후 차단 |
| 응답에 직접 접근 가능한 downloadUrl 포함 | 응답에 **물리 경로/URL 미노출**. 다운로드는 반드시 `GET /api/v1/business/invoices/{id}/attachments/{attachmentId}/download` API 경유 (세션 인증 + 소유권 검증) |

---

## 구현 순서

### 1. application.yml 설정 추가
**파일**: `src/main/resources/application.yml`
```yaml
spring:
  servlet:
    multipart:
      enabled: true
      max-file-size: 10MB
      max-request-size: 50MB

file:
  upload-dir: /var/data/hometax/uploads/invoices   # 웹 루트 외부 경로
  allowed-extensions: pdf,png,jpg,jpeg,gif,xlsx,xls,docx,doc
```
- 개발 환경에서는 profile별로 `./uploads/invoices`로 오버라이드 가능
- **웹 루트 내부(`src/main/resources/static` 등)에는 절대 저장하지 않음**

### 2. InvoiceAttachment 엔티티 생성
**새 파일**: `src/main/java/com/hometax/hometax_be/domain/entity/InvoiceAttachment.java`
- 기존 엔티티 패턴 동일 (Lombok, AuditingEntityListener, GenerationType.IDENTITY)
- 필드: `id`, `taxInvoice`(ManyToOne FK), `originalFileName`, `storedFileName`(UUID, 확장자 없음), `filePath`(상대 경로), `fileSize`, `contentType`, `createdAt`

### 3. TaxInvoice 엔티티에 OneToMany 추가
**파일**: `src/main/java/com/hometax/hometax_be/domain/entity/TaxInvoice.java` (73줄)
- `@OneToMany(mappedBy = "taxInvoice", cascade = CascadeType.ALL, orphanRemoval = true)` 추가
- cascade delete 지원 목적

### 4. InvoiceAttachmentRepository 생성
**새 파일**: `src/main/java/com/hometax/hometax_be/repository/InvoiceAttachmentRepository.java`
- `findByTaxInvoiceId(Long taxInvoiceId)` 메서드

### 5. FileStorageService 생성
**새 파일**: `src/main/java/com/hometax/hometax_be/service/FileStorageService.java`

**핵심 보안 로직**:
```
store(MultipartFile file):
  1. 빈 파일 체크 (file.isEmpty())
  2. 원본 파일명에서 확장자 추출 → 화이트리스트 검증 (pdf,png,jpg,jpeg,gif,xlsx,xls,docx,doc)
  3. Files.probeContentType()로 실제 MIME 재검증 (확장자 위조 방지)
  4. 원본 파일명 sanitize 검증: path traversal 문자 (.. / \ %00) 포함 시 거부
  5. 저장 파일명 생성: UUID.randomUUID() (확장자 없음 → 스크립트 실행 원천 차단)
  6. 날짜별 서브디렉토리 생성: {upload-dir}/2026/04/05/
  7. Path.normalize() + startsWith(uploadDir) 검증 후 저장
  8. StoredFileInfo 반환
```

- `@Value("${file.upload-dir}")` 주입
- `@PostConstruct init()`: 디렉토리 생성
- `loadAsResource(String filePath)`: 다운로드용 Resource 반환. 경로 검증 필수 (normalize + startsWith)
- `delete(String filePath)`: 트랜잭션 롤백용 삭제

### 6. DTO 생성
**새 파일**: `src/main/java/com/hometax/hometax_be/dto/business/StoredFileInfo.java` (내부용)
**새 파일**: `src/main/java/com/hometax/hometax_be/dto/business/InvoiceAttachmentResponse.java` (API 응답용)

```java
// API 응답 — 물리 경로, 저장 파일명 절대 노출하지 않음
public class InvoiceAttachmentResponse {
    private Long id;
    private String originalFileName;
    private Long fileSize;
    private String contentType;
    private String createdAt;
    // storedFileName, filePath, downloadUrl 없음
}
```

### 7. BusinessService 수정
**파일**: `src/main/java/com/hometax/hometax_be/service/BusinessService.java`
- `FileStorageService`, `InvoiceAttachmentRepository` 주입
- `createInvoice` 시그니처 변경: `MultipartFile[] attachments` 파라미터 추가
- 트랜잭션 전략: 파일 먼저 저장 → DB 저장 → 실패 시 저장된 파일 cleanup

```
try {
    1) 파일 저장 (FileStorageService.store) — 검증 실패 시 즉시 예외
    2) TaxInvoice 저장 (기존 로직)
    3) InvoiceAttachment 엔티티 저장
    4) PaymentSchedule 갱신 (기존 로직)
} catch {
    저장된 파일 삭제 → re-throw
}
```

- `getAttachments(userLoginId, invoiceId)`: **소유권 검증** 후 첨부파일 목록 반환
- `downloadAttachment(userLoginId, invoiceId, attachmentId)`: **소유권 + 소속 검증** 후 Resource 반환

### 8. BusinessController 수정
**파일**: `src/main/java/com/hometax/hometax_be/controller/BusinessController.java`

**변경**: `createInvoice` 메서드
- `@RequestBody` → `@RequestPart("request")` + `@RequestPart(value = "attachments", required = false) MultipartFile[]`
- `consumes = MediaType.MULTIPART_FORM_DATA_VALUE`

**추가 엔드포인트**:
- `GET /invoices/{id}/attachments` → `ApiResponse<List<InvoiceAttachmentResponse>>`
  - 세션 인증 필수, 소유권 검증
- `GET /invoices/{id}/attachments/{attachmentId}/download` → `ResponseEntity<Resource>`
  - 세션 인증 필수, 소유권 + 소속 검증
  - `Content-Disposition: attachment; filename="원본파일명"` (다운로드 강제, 브라우저 렌더링 방지)
  - `X-Content-Type-Options: nosniff` 헤더 추가

### 9. .gitignore에 uploads 추가

### 10. (권장) Nginx 배포 설정
```nginx
# 업로드 디렉토리 직접 접근 차단
location /uploads/ {
    return 403;
}

# 또는 NFS 마운트 경로가 웹 루트 외부이면 Nginx에서 serve하지 않으므로 별도 설정 불필요
```

---

## 검증 방법
1. `./gradlew test` - 기존 테스트 통과 확인
2. `./gradlew bootRun` 후 multipart/form-data로 POST 요청 테스트
3. 첨부파일 없이 요청 → 기존과 동일하게 동작 확인 (하위 호환)
4. 10MB 초과 파일 → 400 에러 확인
5. 허용되지 않은 확장자 (예: `.php`, `.exe`, `.jsp`) → 에러 메시지 확인
6. 확장자를 위조한 파일 (예: `malware.php` → `malware.pdf`로 변경) → MIME 재검증에서 차단 확인
7. path traversal 파일명 (예: `../../etc/passwd`) → 거부 확인
8. GET attachments 응답에 물리 경로, downloadUrl이 포함되지 않음을 확인
9. GET download → `Content-Disposition: attachment` 헤더 확인 (브라우저 직접 실행 방지)
10. 다른 사용자의 세션으로 타인의 첨부파일 다운로드 시도 → 403 확인
11. DB 확인: invoice_attachments 테이블 레코드 생성, storedFileName이 UUID 형태인지 확인

## 수정/생성 파일 요약

| 구분 | 파일 |
|------|------|
| 수정 | `application.yml`, `TaxInvoice.java`, `BusinessService.java`, `BusinessController.java`, `.gitignore` |
| 생성 | `InvoiceAttachment.java`, `InvoiceAttachmentRepository.java`, `FileStorageService.java`, `StoredFileInfo.java`, `InvoiceAttachmentResponse.java` |
