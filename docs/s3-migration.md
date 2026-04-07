# 파일 스토리지 S3 마이그레이션

## 배경

현재 백엔드(`FileStorageService`)는 세금계산서 첨부파일 및 공제 증빙서류를 **로컬 파일시스템**에 저장하고 있다.

```
현재: ./uploads/invoices/YYYY/MM/DD/{UUID}  (EC2 로컬 디스크)
```

하이브리드-클라우드 아키텍처(온프레미스 도쿄 리전 + 클라우드)에서 NFS 공유 스토리지는:
- 서버 다운 시 복구 절차 복잡
- 컨테이너 재배포 시 볼륨 마운트 관리 필요
- 다중 인스턴스 환경에서 파일 동기화 문제

→ **Amazon S3**로 대체하면 위 문제가 모두 해결된다.

---

## 파일 카테고리별 전략

### 1. 사용자 업로드 파일 → Private S3 버킷

세금계산서 첨부파일(PDF, 이미지, 엑셀 등), 공제 증빙서류.

**버킷 구조:**
```
hometax-uploads/                ← Private 버킷 (퍼블릭 접근 차단)
  invoices/YYYY/MM/DD/{UUID}    ← 세금계산서 첨부
  deductions/YYYY/MM/DD/{UUID}  ← 공제 증빙서류
```

**접근 방식: Presigned URL**
- 파일 다운로드 시 서버가 파일을 직접 스트리밍하지 않음
- 서버가 만료시간 10분짜리 임시 URL을 발급 → 클라이언트가 S3에서 직접 수신
- 서버 부하 감소, 대용량 파일도 문제없음

```
클라이언트 → GET /api/v1/business/invoices/{id}/attachments/{aId}/download
          ← 302 Redirect → https://s3.ap-northeast-2.amazonaws.com/hometax-uploads/invoices/...?X-Amz-Expires=600...
클라이언트 → S3 (파일 직접 수신)
```

### 2. 프론트엔드 정적 파일 → S3 Static Hosting + CloudFront

React SPA 빌드 결과물 (`index.html`, `assets/`). 현재는 EC2 Nginx가 직접 서빙 중.

```
hometax-frontend/     ← 별도 퍼블릭 버킷 (Static Website Hosting 활성화)
  index.html
  assets/
    main.js
    main.css
    ...
```

**CloudFront 배포를 앞에 두는 이유:**
- HTTPS 자동 처리
- CDN 캐싱으로 응답속도 향상
- S3 Origin 직접 노출 방지

### 3. 컨테이너 이미지 → Amazon ECR

Docker 이미지는 S3가 아닌 **Amazon ECR**에 저장. Docker Hub 대신 사용.

```bash
# 이미지 빌드 & ECR 푸시
aws ecr get-login-password --region ap-northeast-2 | docker login --username AWS --password-stdin {account}.dkr.ecr.ap-northeast-2.amazonaws.com
docker build -t hometax-be .
docker tag hometax-be:latest {account}.dkr.ecr.ap-northeast-2.amazonaws.com/hometax-be:latest
docker push {account}.dkr.ecr.ap-northeast-2.amazonaws.com/hometax-be:latest
```

---

## 코드 변경 사항

### build.gradle — AWS SDK 의존성 추가

```gradle
implementation platform('software.amazon.awssdk:bom:2.25.0')
implementation 'software.amazon.awssdk:s3'
```

### application.yml — S3 설정 추가

```yaml
aws:
  s3:
    bucket-name: ${S3_BUCKET_NAME:hometax-uploads}
    region: ${AWS_REGION:ap-northeast-2}
    presigned-url-expiry: 10    # 분 단위

# 기존 file.allowed-extensions 유지 (보안 검증 로직 재사용)
file:
  allowed-extensions: pdf,png,jpg,jpeg,gif,xlsx,xls,docx,doc
```

### FileStorageService — S3 클라이언트로 전면 교체

| 현재 메서드 | 변경 후 |
|-------------|---------|
| `store(MultipartFile)` | `s3Client.putObject(PutObjectRequest, RequestBody.fromInputStream(...))` |
| `loadAsResource(filePath)` | `s3Presigner.presignGetObject(...)` → Presigned URL 반환 |
| `delete(filePath)` | `s3Client.deleteObject(DeleteObjectRequest)` |

> 확장자 whitelist, MIME type 재검증 등 보안 로직은 그대로 유지.

### 엔티티 필드 — S3 Object Key 저장

`InvoiceAttachment.filePath` 컬럼에 로컬 경로 대신 **S3 오브젝트 키**를 저장. DB 스키마 변경 없음, 값만 바뀜.

```
변경 전: 2024/01/15/550e8400-e29b-41d4-a716-446655440000
변경 후: invoices/2024/01/15/550e8400-e29b-41d4-a716-446655440000
```

`DeductionSubmission.documentUrl`도 동일하게 S3 키 저장 (Presigned URL은 만료되므로 키를 저장 후 필요 시 URL 생성).

### 다운로드 엔드포인트 — Presigned URL Redirect

```java
// BusinessController.java
@GetMapping("/invoices/{id}/attachments/{attachmentId}/download")
public ResponseEntity<Void> downloadAttachment(...) {
    // 소유권 검증 (기존 로직 유지)
    String presignedUrl = fileStorageService.generatePresignedUrl(attachment.getFilePath());
    return ResponseEntity.status(HttpStatus.FOUND)
        .location(URI.create(presignedUrl))
        .build();
}
```

---

## IAM 인증

**EC2 운영 환경 — Instance Profile (권장)**

EC2에 IAM Role을 부착. 코드에 Access Key 하드코딩 금지.

```json
{
  "Version": "2012-10-17",
  "Statement": [{
    "Effect": "Allow",
    "Action": [
      "s3:PutObject",
      "s3:GetObject",
      "s3:DeleteObject"
    ],
    "Resource": "arn:aws:s3:::hometax-uploads/*"
  }]
}
```

**로컬 개발 — 환경변수 또는 AWS CLI 프로파일**

```bash
export AWS_ACCESS_KEY_ID=...
export AWS_SECRET_ACCESS_KEY=...
export AWS_REGION=ap-northeast-2
```

또는 `~/.aws/credentials` 프로파일 사용.

---

## 하이브리드 아키텍처에서의 S3 접근

```
온프레미스 시뮬(도쿄 EC2)         클라우드(서울 EC2)
           |                              |
           └──────── S3 HTTPS API ────────┘
                            ↓
                   Amazon S3 (서울 리전)
                   hometax-uploads/
```

- 도쿄(온프레미스 시뮬) EC2와 서울 클라우드 EC2 모두 동일한 S3 버킷에 API로 직접 접근
- NFS 마운트, 파일 동기화, 서버 다운 시 백업 복구 절차 불필요
- S3 내구성: 99.999999999% (11 nines) → 별도 파일 백업 불필요

**VPC Endpoint 권장 (선택사항):** 트래픽이 공인 인터넷을 경유하지 않고 AWS 내부 망으로 S3 접근. 보안 강화 + 데이터 전송 비용 절감.

---

## 변경 파일 요약

| 파일 | 변경 내용 |
|------|-----------|
| `build.gradle` | AWS SDK BOM + s3 의존성 추가 |
| `src/main/resources/application.yml` | `aws.s3.*` 설정 추가 |
| `src/main/java/.../service/FileStorageService.java` | S3 클라이언트로 전면 교체 |
| `src/main/java/.../controller/BusinessController.java` | 다운로드 → Presigned URL 302 redirect |
| `src/main/java/.../controller/AdjustmentController.java` | 다운로드 → Presigned URL 302 redirect |

**변경 불필요:**
- `InvoiceAttachment.java`, `DeductionSubmission.java` (컬럼 구조 동일)
- 보안 검증 로직 (확장자 whitelist, MIME 검증)

---

## 검증 방법

1. `POST /api/v1/business/invoices` multipart 요청 → S3 콘솔에서 오브젝트 생성 확인
2. `GET /api/v1/business/invoices/{id}/attachments/{id}/download` → 302 redirect → Presigned URL로 파일 다운로드 확인
3. 컨테이너 재시작 후 → 파일 여전히 접근 가능 (로컬 파일시스템 의존 없음 확인)
4. 로컬 테스트: [LocalStack](https://github.com/localstack/localstack)으로 S3 에뮬레이션 가능
