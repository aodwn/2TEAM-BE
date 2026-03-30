# 세금 증명서 발급 신청 — POST /api/v1/inquiry/certificate

## 개요

세금 증명서 발급을 신청합니다. 새 리소스를 생성하므로 **HTTP 201**을 반환합니다.
발급 신청과 함께 `inquiry_histories`에 이력이 기록됩니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 201 Created

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `certificate_issuances` | 발급 신청 정보 저장 |
| `inquiry_histories` | 발급 이력 기록 |

---

## 필요한 DTO 클래스

### Request DTO

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class IssueCertificateRequest {

    @NotBlank(message = "증명서 종류를 선택해주세요.")
    private String type;        // "사업자등록증명" | "납세증명" | "소득금액증명"

    private String purpose;     // nullable — 사용 목적
    private String submitTo;    // nullable — 제출처
}
```

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CertificateResponse {

    private String issuanceId;  // "ISS-YYYY-NNNNN" 형식
    private String issuedAt;    // ISO 8601: "YYYY-MM-DDTHH:mm:ss"
}
```

---

## 컨트롤러 메서드 시그니처

```java
@PostMapping("/certificate")
public ResponseEntity<ApiResponse<CertificateResponse>> issueCertificate(
        @Valid @RequestBody IssueCertificateRequest request,
        @AuthenticationPrincipal UserDetails userDetails) {

    Long userId = resolveUserId(userDetails);
    CertificateResponse response = inquiryService.issueCertificate(userId, request);
    return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
}
```

---

## 서비스 레이어 책임

```java
public CertificateResponse issueCertificate(Long userId, IssueCertificateRequest request);
```

1. `issuanceNo` 생성: `"ISS-" + Year.now() + "-" + String.format("%05d", nextSequence)`
   - 다음 시퀀스 조회: `certificateIssuanceRepository.count() + 1` 또는 DB 시퀀스 사용
2. `CertificateIssuance` Entity 생성 및 저장:
   - `userId`, `issuanceNo`, `certType = request.getType()`, `purpose`, `submitTo`, `issuedAt = LocalDateTime.now()`
3. `InquiryHistory` Entity 생성 및 저장:
   - `userId`, `badge = "new"`, `badgeLabel = "발급"`, `title = request.getType()`, `status = "발급완료"`, `actedAt = LocalDate.now()`
4. `CertificateResponse` 빌드 후 반환:
   - `issuedAt = issuance.getIssuedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)`

---

## 리포지토리

```java
// CertificateIssuanceRepository.java
public interface CertificateIssuanceRepository extends JpaRepository<CertificateIssuance, Long> {
    // count()는 JpaRepository 기본 제공
}

// InquiryHistoryRepository.java
// save(entity)는 JpaRepository 기본 제공
```

---

## 핵심 주의사항

1. **HTTP 201 반환**: `ResponseEntity.ok()` 대신 `ResponseEntity.status(HttpStatus.CREATED).body(...)` 를 사용해야 합니다.

2. **`issuanceNo` 중복 방지**: `certificate_issuances.issuance_no`는 UNIQUE 제약이 있습니다. `count() + 1` 방식은 동시성 문제가 있으므로, DB 시퀀스를 사용하거나 `@Transactional`로 보호하세요.

3. **두 테이블에 동시 저장**: `certificate_issuances`와 `inquiry_histories` 양쪽에 저장하므로 서비스 메서드에 `@Transactional`을 적용하세요. 하나가 실패하면 롤백이 필요합니다.

4. **`issuedAt` 형식**: 요청 시간(`LocalDateTime.now()`)을 ISO 8601 String으로 포맷하여 반환합니다.

5. **`type` 값 검증**: `"사업자등록증명"`, `"납세증명"`, `"소득금액증명"` 외 값이 오면 어떻게 처리할지 결정하세요. 확장 가능한 String 타입이므로, 초기에는 `@NotBlank`만 검증하고 알 수 없는 값도 허용하는 방식이 유연합니다.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| `type` 빈 값 | 400 | false | `"증명서 종류를 선택해주세요."` |
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
