# 세금계산서 발급 → 신고/납부 세액 자동 반영 리팩토링 계획

> 세금계산서(Business 모듈) 발급 시 매출 세액을 자동 집계하여 신고/납부(Payment 모듈) 탭에 즉시 반영하는 구조로 변경한다.

---

## 1. 현재 문제

```
[Business 모듈]                    [Payment 모듈]
세금계산서 발급                     납부 예정 목록
  → tax_invoices INSERT             → payment_schedules SELECT
  → 끝 (연동 없음)                   → 세액 데이터가 없음
```

- `BusinessService.createInvoice()`는 `tax_invoices` 테이블에 저장만 하고 종료
- `PaymentService`는 `payment_schedules`에서 독립적으로 읽기만 수행
- **두 모듈 간 연동 로직이 없어서** 세금계산서를 발급해도 신고/납부 탭에 세액이 표시되지 않음

---

## 2. 목표 흐름

```
세금계산서 발급 (POST /api/v1/business/invoices)
  │
  ├─ 1) tax_invoices 저장
  │
  ├─ 2) 해당 과세기간 매출 세액 집계
  │     SELECT SUM(tax_amount) FROM tax_invoices
  │     WHERE user_id = ? AND direction = 'issued'
  │     AND invoice_date BETWEEN 기간시작 AND 기간종료
  │
  └─ 3) payment_schedules UPSERT
        - 해당 기간 부가가치세 항목이 있으면 → amount UPDATE
        - 없으면 → 새 항목 INSERT
```

**결과:** 프론트엔드에서 신고/납부 탭 진입 시 세금계산서 기반 세액이 즉시 표시됨

---

## 3. 과세기간 기준

부가가치세 과세기간을 기준으로 집계한다.

| 기간 | 시작일 | 종료일 | 신고 기한 |
|------|--------|--------|----------|
| 1기 (상반기) | 01-01 | 06-30 | 07-25 |
| 2기 (하반기) | 07-01 | 12-31 | 다음해 01-25 |

세금계산서의 `invoice_date`를 기준으로 해당 과세기간에 자동 매핑한다.

```java
// 예시: invoice_date가 2026-03-29이면
// → 과세기간: 2026년 1기 (01-01 ~ 06-30)
// → 신고기한: 2026-07-25
// → tax_name: "부가가치세", tax_period: "2026년 1기"
```

---

## 4. 변경 대상 파일

### 4-1. `BusinessService.java` — createInvoice() 수정

세금계산서 저장 후 세액 집계 + payment_schedules 갱신 로직 추가

```java
@Transactional
public CreateInvoiceResponse createInvoice(String userLoginId, CreateInvoiceRequest request) {
    User user = getUserByLoginId(userLoginId);
    
    // 1) 기존: tax_invoices 저장
    TaxInvoice taxInvoice = buildTaxInvoice(user, request);
    taxInvoiceRepository.save(taxInvoice);

    // 2) 추가: 해당 과세기간 매출 세액 집계 → payment_schedule 갱신
    updatePaymentScheduleForVat(user, taxInvoice.getInvoiceDate());

    return buildResponse(taxInvoice);
}
```

### 4-2. 과세기간 유틸 메서드 (BusinessService 내부 또는 별도 유틸)

```java
/**
 * invoice_date로부터 과세기간 시작/종료일, 신고기한을 계산
 */
private TaxPeriodInfo resolveTaxPeriod(LocalDate invoiceDate) {
    int year = invoiceDate.getYear();
    if (invoiceDate.getMonthValue() <= 6) {
        // 1기: 1/1 ~ 6/30, 신고기한 7/25
        return new TaxPeriodInfo(
            year + "년 1기",
            LocalDate.of(year, 1, 1),
            LocalDate.of(year, 6, 30),
            LocalDate.of(year, 7, 25)
        );
    } else {
        // 2기: 7/1 ~ 12/31, 신고기한 다음해 1/25
        return new TaxPeriodInfo(
            year + "년 2기",
            LocalDate.of(year, 7, 1),
            LocalDate.of(year, 12, 31),
            LocalDate.of(year + 1, 1, 25)
        );
    }
}
```

### 4-3. 세액 집계 + payment_schedule UPSERT 메서드

```java
private void updatePaymentScheduleForVat(User user, LocalDate invoiceDate) {
    TaxPeriodInfo period = resolveTaxPeriod(invoiceDate);

    // 해당 기간 매출 세액 합산
    Long totalTaxAmount = taxInvoiceRepository.sumTaxAmountByUserAndDirectionAndPeriod(
        user, "issued", period.getStartDate(), period.getEndDate()
    );

    // payment_schedules에서 해당 기간 부가가치세 항목 조회
    Optional<PaymentSchedule> existing = paymentScheduleRepository
        .findByUserAndTaxNameAndTaxPeriod(user, "부가가치세", period.getPeriodName());

    if (existing.isPresent()) {
        // UPDATE: 세액 갱신
        PaymentSchedule schedule = existing.get();
        schedule.setAmount(totalTaxAmount);
    } else {
        // INSERT: 신규 생성
        PaymentSchedule schedule = PaymentSchedule.builder()
            .user(user)
            .badge("default")
            .badgeLabel("예정")
            .taxName("부가가치세")
            .taxPeriod(period.getPeriodName())
            .deadline(period.getDeadline())
            .amount(totalTaxAmount)
            .isPaid(false)
            .build();
        paymentScheduleRepository.save(schedule);
    }
}
```

### 4-4. `TaxInvoiceRepository.java` — 쿼리 추가

```java
@Query("SELECT COALESCE(SUM(t.taxAmount), 0) FROM TaxInvoice t " +
       "WHERE t.user = :user AND t.direction = :direction " +
       "AND t.invoiceDate BETWEEN :startDate AND :endDate")
Long sumTaxAmountByUserAndDirectionAndPeriod(
    @Param("user") User user,
    @Param("direction") String direction,
    @Param("startDate") LocalDate startDate,
    @Param("endDate") LocalDate endDate
);
```

### 4-5. `PaymentScheduleRepository.java` — 쿼리 추가

```java
Optional<PaymentSchedule> findByUserAndTaxNameAndTaxPeriod(
    User user, String taxName, String taxPeriod
);
```

---

## 5. 데이터 흐름 예시

### 시나리오: 2026년 3월에 세금계산서 3건 발급

```
1건째 발급: 공급가액 5,000,000 / 세액 500,000
  → payment_schedules INSERT
    (부가가치세, 2026년 1기, amount=500,000, deadline=2026-07-25)

2건째 발급: 공급가액 3,000,000 / 세액 300,000
  → payment_schedules UPDATE
    (부가가치세, 2026년 1기, amount=800,000)

3건째 발급: 공급가액 2,000,000 / 세액 200,000
  → payment_schedules UPDATE
    (부가가치세, 2026년 1기, amount=1,000,000)
```

**프론트 신고/납부 탭:**
```
부가가치세 | 2026년 1기 | 기한: 2026-07-25 | 1,000,000원
```

---

## 6. 새로 추가할 클래스

| 파일 | 위치 | 설명 |
|------|------|------|
| `TaxPeriodInfo.java` | `dto/business/` | 과세기간 정보 DTO (periodName, startDate, endDate, deadline) |

> 기존 엔티티/테이블 스키마 변경은 없음. `payment_schedules` 테이블을 그대로 활용한다.

---

## 7. 체크리스트

- [ ] `TaxPeriodInfo` DTO 생성
- [ ] `TaxInvoiceRepository`에 기간별 세액 합산 쿼리 추가
- [ ] `PaymentScheduleRepository`에 세금명+기간 조회 쿼리 추가
- [ ] `BusinessService.createInvoice()`에 세액 집계 + UPSERT 로직 추가
- [ ] 테스트: 세금계산서 발급 → 신고/납부 탭에 세액 표시 확인
- [ ] 데모 시연 시나리오 확인: 대량 발급 → 세액 실시간 갱신 → 오토스케일링 트리거
