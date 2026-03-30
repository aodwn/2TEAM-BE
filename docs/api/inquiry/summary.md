# 조회/발급 요약 — GET /api/v1/inquiry/summary

## 개요

조회/발급 화면의 요약 카드 3개 데이터를 반환합니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `inquiry_histories` | 현금영수증 조회 건수 집계 |
| `tax_invoices` | 미처리 전자세금계산서 건수 집계 |
| `certificate_issuances` | 세금 증명 발급 건수 집계 |

---

## 필요한 DTO 클래스

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InquirySummaryResponse {

    private int cashReceiptMonthlyCount;    // 이번 달 현금영수증 조회 건수
    private int taxInvoiceUnprocessedCount; // 미처리 전자세금계산서 건수
    private int taxCertificateIssuedCount;  // 세금 증명 발급 건수 (이번 달 또는 전체)
}
```

---

## 컨트롤러 메서드 시그니처

```java
@RestController
@RequestMapping("/api/v1/inquiry")
@RequiredArgsConstructor
public class InquiryController {

    private final InquiryService inquiryService;

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<InquirySummaryResponse>> getSummary(
            @AuthenticationPrincipal UserDetails userDetails) {

        Long userId = resolveUserId(userDetails);
        InquirySummaryResponse response = inquiryService.getSummary(userId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
```

---

## 서비스 레이어 책임

```java
public InquirySummaryResponse getSummary(Long userId);
```

1. `inquiryHistoryRepository.countByUserIdAndBadgeLabelAndActedAtBetween(userId, "조회", monthStart, monthEnd)`
   → 이번 달 현금영수증 조회 건수
2. `taxInvoiceRepository.countByUserIdAndDirectionAndConfirmed(userId, "received", false)`
   → 미처리(미확인) 전자세금계산서 건수
3. `certificateIssuanceRepository.countByUserId(userId)`
   → 세금 증명 발급 건수 (전체 또는 이번 달 기준으로 결정)
4. `InquirySummaryResponse` 빌드 후 반환

---

## 리포지토리

```java
// InquiryHistoryRepository.java
@Query("SELECT COUNT(h) FROM InquiryHistory h WHERE h.userId = :userId AND h.badgeLabel = :badgeLabel AND h.actedAt BETWEEN :from AND :to")
int countByUserIdAndBadgeLabelAndActedAtBetween(
    @Param("userId") Long userId,
    @Param("badgeLabel") String badgeLabel,
    @Param("from") LocalDate from,
    @Param("to") LocalDate to);

// TaxInvoiceRepository.java
int countByUserIdAndDirectionAndConfirmed(Long userId, String direction, boolean confirmed);

// CertificateIssuanceRepository.java
int countByUserId(Long userId);
```

---

## 핵심 주의사항

1. **현금영수증 필터 기준**: `inquiry_histories.badge_label = '조회'`로 현금영수증 조회 이력을 필터링합니다. 정확한 필터 기준은 팀 내 논의 후 확정하세요.

2. **이번 달 시작/끝 계산**:
   ```java
   LocalDate now = LocalDate.now();
   LocalDate monthStart = now.withDayOfMonth(1);
   LocalDate monthEnd = now.withDayOfMonth(now.lengthOfMonth());
   ```

3. **모든 카운트는 `int`**: `Long`이 아닌 `int`로 반환합니다.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
