package com.hometax.hometax_be.service;

import com.hometax.hometax_be.domain.entity.PaymentSchedule;
import com.hometax.hometax_be.domain.entity.TaxInvoice;
import com.hometax.hometax_be.domain.entity.User;
import com.hometax.hometax_be.dto.PagedResponse;
import com.hometax.hometax_be.dto.business.*;
import com.hometax.hometax_be.repository.PaymentScheduleRepository;
import com.hometax.hometax_be.repository.TaxInvoiceRepository;
import com.hometax.hometax_be.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class BusinessServiceTest {

    @Mock
    private TaxInvoiceRepository taxInvoiceRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PaymentScheduleRepository paymentScheduleRepository;

    @InjectMocks
    private BusinessService businessService;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .id(1L)
                .userLoginId("testUser")
                .name("테스트")
                .build();
    }

    @Test
    @DisplayName("사업장 요약 정보 조회 성공")
    void getSummarySuccess() {
        // given
        given(userRepository.findByUserLoginId("testUser")).willReturn(Optional.of(testUser));
        given(taxInvoiceRepository.countIssuedThisMonth(eq(testUser), any(), any())).willReturn(5);
        given(taxInvoiceRepository.countUntransmitted(testUser)).willReturn(1);
        given(taxInvoiceRepository.sumSalesThisMonth(eq(testUser), any(), any())).willReturn(1000000L);

        // when
        BusinessSummaryResponse summary = businessService.getSummary("testUser");

        // then
        assertThat(summary.getIssuedThisMonth()).isEqualTo(5);
        assertThat(summary.getUntransmittedCount()).isEqualTo(1);
        assertThat(summary.getSalesThisMonth()).isEqualTo(1000000L);
    }

    @Test
    @DisplayName("사업장 요약 정보 조회 - 데이터 없을 때 0 반환")
    void getSummaryNoData() {
        // given
        given(userRepository.findByUserLoginId("testUser")).willReturn(Optional.of(testUser));
        given(taxInvoiceRepository.countIssuedThisMonth(eq(testUser), any(), any())).willReturn(0);
        given(taxInvoiceRepository.countUntransmitted(testUser)).willReturn(0);
        given(taxInvoiceRepository.sumSalesThisMonth(eq(testUser), any(), any())).willReturn(0L);

        // when
        BusinessSummaryResponse summary = businessService.getSummary("testUser");

        // then
        assertThat(summary.getIssuedThisMonth()).isEqualTo(0);
        assertThat(summary.getUntransmittedCount()).isEqualTo(0);
        assertThat(summary.getSalesThisMonth()).isEqualTo(0L);
    }

    @Test
    @DisplayName("발급 세금계산서 목록 조회 성공")
    void getIssuedInvoicesSuccess() {
        // given
        given(userRepository.findByUserLoginId("testUser")).willReturn(Optional.of(testUser));
        TaxInvoice invoice = TaxInvoice.builder()
                .id(1L)
                .user(testUser)
                .invoiceDate(LocalDate.now())
                .invoiceType("일반")
                .counterpartName("상사")
                .supplyAmount(100L)
                .taxAmount(10L)
                .transmitted(true)
                .build();
        Page<TaxInvoice> page = new PageImpl<>(List.of(invoice));
        given(taxInvoiceRepository.findAll(any(Specification.class), any(Pageable.class))).willReturn(page);

        // when
        PagedResponse<IssuedInvoiceItem> result = businessService.getIssuedInvoices("testUser", 0, 10, null, null, null);

        // then
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getBadge()).isEqualTo("default");
        assertThat(result.getContent().get(0).getStatus()).isEqualTo("전송완료");
    }

    @Test
    @DisplayName("수신 세금계산서 목록 조회 성공")
    void getReceivedInvoicesSuccess() {
        // given
        given(userRepository.findByUserLoginId("testUser")).willReturn(Optional.of(testUser));
        TaxInvoice invoice = TaxInvoice.builder()
                .id(1L)
                .user(testUser)
                .invoiceDate(LocalDate.now())
                .invoiceType("영세율")
                .counterpartName("공급자")
                .supplyAmount(200L)
                .taxAmount(0L)
                .confirmed(false)
                .build();
        Page<TaxInvoice> page = new PageImpl<>(List.of(invoice));
        given(taxInvoiceRepository.findAll(any(Specification.class), any(Pageable.class))).willReturn(page);

        // when
        PagedResponse<ReceivedInvoiceItem> result = businessService.getReceivedInvoices("testUser", 0, 10, null, null, null);

        // then
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getBadge()).isEqualTo("new");
        assertThat(result.getContent().get(0).getConfirmed()).isFalse();
    }

    @Test
    @DisplayName("세금계산서 발급 성공 및 납부 일정 업데이트")
    void createInvoiceSuccess() {
        // given
        given(userRepository.findByUserLoginId("testUser")).willReturn(Optional.of(testUser));
        CreateInvoiceRequest request = new CreateInvoiceRequest("일반", "123-45-67890", "테스트상사", 500000L, 50000L, "품목", "2026-03-30");
        
        given(taxInvoiceRepository.sumTaxAmountByUserAndDirectionAndPeriod(eq(testUser), eq("issued"), any(), any()))
                .willReturn(50000L);
        given(paymentScheduleRepository.findByUserAndTaxNameAndTaxPeriod(eq(testUser), eq("부가가치세"), anyString()))
                .willReturn(Optional.empty());

        // when
        CreateInvoiceResponse response = businessService.createInvoice("testUser", request, null);

        // then
        assertThat(response.getInvoiceId()).startsWith("INV-");
        assertThat(response.getStatus()).isEqualTo("전송완료");
        verify(taxInvoiceRepository).save(any(TaxInvoice.class));
        verify(paymentScheduleRepository).save(any(PaymentSchedule.class));
    }

    @Test
    @DisplayName("세금계산서 발급 시 기존 납부 일정 업데이트")
    void createInvoiceUpdatesExistingSchedule() {
        // given
        given(userRepository.findByUserLoginId("testUser")).willReturn(Optional.of(testUser));
        CreateInvoiceRequest request = new CreateInvoiceRequest("일반", "123-45-67890", "테스트상사", 500000L, 50000L, "품목", "2026-03-30");
        
        PaymentSchedule existingSchedule = PaymentSchedule.builder()
                .user(testUser)
                .taxName("부가가치세")
                .taxPeriod("2026년 1기")
                .amount(100000L)
                .build();
                
        given(taxInvoiceRepository.sumTaxAmountByUserAndDirectionAndPeriod(eq(testUser), eq("issued"), any(), any()))
                .willReturn(150000L);
        given(paymentScheduleRepository.findByUserAndTaxNameAndTaxPeriod(eq(testUser), eq("부가가치세"), eq("2026년 1기")))
                .willReturn(Optional.of(existingSchedule));

        // when
        businessService.createInvoice("testUser", request, null);

        // then
        assertThat(existingSchedule.getAmount()).isEqualTo(150000L);
    }

    @Test
    @DisplayName("세금계산서 발급 실패 - 유효하지 않은 유형")
    void createInvoiceFailInvalidType() {
        // given
        given(userRepository.findByUserLoginId("testUser")).willReturn(Optional.of(testUser));
        CreateInvoiceRequest request = new CreateInvoiceRequest("잘못된유형", "123-45-67890", "테스트상사", 500000L, 50000L, "품목", "2026-03-30");

        // when & then
        assertThatThrownBy(() -> businessService.createInvoice("testUser", request, null))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("유효하지 않은 세금계산서 유형입니다.");
    }

    @Test
    @DisplayName("세금계산서 발급 실패 - 날짜 형식 오류")
    void createInvoiceFailInvalidDate() {
        // given
        given(userRepository.findByUserLoginId("testUser")).willReturn(Optional.of(testUser));
        CreateInvoiceRequest request = new CreateInvoiceRequest("일반", "123-45-67890", "테스트상사", 500000L, 50000L, "품목", "2026-03");

        // when & then
        assertThatThrownBy(() -> businessService.createInvoice("testUser", request, null))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("발급일 형식이 올바르지 않습니다. (YYYY-MM-DD)");
    }

    @Test
    @DisplayName("수신 세금계산서 확인 성공")
    void confirmInvoiceSuccess() {
        // given
        given(userRepository.findByUserLoginId("testUser")).willReturn(Optional.of(testUser));
        TaxInvoice invoice = TaxInvoice.builder()
                .id(1L)
                .user(testUser)
                .direction("received")
                .confirmed(false)
                .build();
        given(taxInvoiceRepository.findById(1L)).willReturn(Optional.of(invoice));

        // when
        ConfirmInvoiceResponse response = businessService.confirmInvoice("testUser", 1L);

        // then
        assertThat(response.getConfirmed()).isTrue();
        assertThat(invoice.isConfirmed()).isTrue();
        assertThat(invoice.getConfirmedAt()).isNotNull();
    }

    @Test
    @DisplayName("수신 세금계산서 확인 실패 - 존재하지 않음")
    void confirmInvoiceFailNotFound() {
        // given
        given(userRepository.findByUserLoginId("testUser")).willReturn(Optional.of(testUser));
        given(taxInvoiceRepository.findById(999L)).willReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> businessService.confirmInvoice("testUser", 999L))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("세금계산서를 찾을 수 없습니다.");
    }

    @Test
    @DisplayName("수신 세금계산서 확인 실패 - 권한 없음")
    void confirmInvoiceFailUnauthorized() {
        // given
        User otherUser = User.builder().id(2L).userLoginId("other").build();
        given(userRepository.findByUserLoginId("testUser")).willReturn(Optional.of(testUser));
        TaxInvoice invoice = TaxInvoice.builder()
                .id(1L)
                .user(otherUser)
                .direction("received")
                .build();
        given(taxInvoiceRepository.findById(1L)).willReturn(Optional.of(invoice));

        // when & then
        assertThatThrownBy(() -> businessService.confirmInvoice("testUser", 1L))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("접근 권한이 없습니다.");
    }

    @Test
    @DisplayName("수신 세금계산서 확인 실패 - 발급 세금계산서인 경우")
    void confirmInvoiceFailWrongDirection() {
        // given
        given(userRepository.findByUserLoginId("testUser")).willReturn(Optional.of(testUser));
        TaxInvoice invoice = TaxInvoice.builder()
                .id(1L)
                .user(testUser)
                .direction("issued")
                .build();
        given(taxInvoiceRepository.findById(1L)).willReturn(Optional.of(invoice));

        // when & then
        assertThatThrownBy(() -> businessService.confirmInvoice("testUser", 1L))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("수신 세금계산서만 확인 처리할 수 있습니다.");
    }

    @Test
    @DisplayName("세금계산서 유형별 통계 조회 성공")
    void getInvoiceTypeStatsSuccess() {
        // given
        given(userRepository.findByUserLoginId("testUser")).willReturn(Optional.of(testUser));
        
        TaxInvoiceRepository.InvoiceTypeCount count1 = new TaxInvoiceRepository.InvoiceTypeCount() {
            @Override public String getInvoiceType() { return "일반"; }
            @Override public int getCount() { return 10; }
        };
        TaxInvoiceRepository.InvoiceTypeCount count2 = new TaxInvoiceRepository.InvoiceTypeCount() {
            @Override public String getInvoiceType() { return "영세율"; }
            @Override public int getCount() { return 2; }
        };
        
        given(taxInvoiceRepository.countByUserAndDirectionGroupByInvoiceType(testUser, "issued"))
                .willReturn(List.of(count1, count2));
        given(taxInvoiceRepository.countUntransmitted(testUser)).willReturn(1);

        // when
        List<InvoiceTypeStat> stats = businessService.getInvoiceTypeStats("testUser");

        // then
        assertThat(stats).hasSize(4);
        assertThat(stats.get(0).getType()).isEqualTo("일반과세");
        assertThat(stats.get(0).getCount()).isEqualTo(10);
        assertThat(stats.get(1).getType()).isEqualTo("영세율");
        assertThat(stats.get(1).getCount()).isEqualTo(2);
        assertThat(stats.get(2).getType()).isEqualTo("수정발급");
        assertThat(stats.get(2).getCount()).isEqualTo(0);
        assertThat(stats.get(3).getType()).isEqualTo("미전송");
        assertThat(stats.get(3).getCount()).isEqualTo(1);
    }
}

