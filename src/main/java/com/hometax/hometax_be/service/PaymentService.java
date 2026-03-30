package com.hometax.hometax_be.service;

import com.hometax.hometax_be.domain.entity.PaymentHistory;
import com.hometax.hometax_be.domain.entity.PaymentSchedule;
import com.hometax.hometax_be.domain.entity.User;
import com.hometax.hometax_be.dto.PagedResponse;
import com.hometax.hometax_be.dto.payment.*;
import com.hometax.hometax_be.repository.PaymentHistoryRepository;
import com.hometax.hometax_be.repository.PaymentScheduleRepository;
import com.hometax.hometax_be.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Year;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentScheduleRepository paymentScheduleRepository;
    private final PaymentHistoryRepository paymentHistoryRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public PagedResponse<PaymentHistoryItem> getHistoryByLoginId(String userLoginId, int page, int size, String type) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));
        return getHistory(user.getId(), page, size, type);
    }

    @Transactional(readOnly = true)
    public List<PaymentScheduleItem> getScheduleByLoginId(String userLoginId) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));
        return getSchedule(user.getId());
    }

    @Transactional(readOnly = true)
    public PaymentSummaryResponse getSummaryByLoginId(String userLoginId) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));
        return getSummary(user.getId());
    }

    @Transactional
    public PayResponse payByLoginId(String userLoginId, PayRequest request) {
        User user = userRepository.findByUserLoginId(userLoginId)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다."));
        return pay(user.getId(), request);
    }

    @Transactional(readOnly = true)
    public PagedResponse<PaymentHistoryItem> getHistory(Long userId, int page, int size, String type) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("actedAt").descending());
        Page<PaymentHistory> historyPage;

        if (type == null || type.isEmpty()) {
            historyPage = paymentHistoryRepository.findAllByUser_Id(userId, pageable);
        } else {
            historyPage = paymentHistoryRepository.findAllByUser_IdAndPaymentType(userId, type, pageable);
        }

        List<PaymentHistoryItem> items = historyPage.getContent().stream()
                .map(this::convertToHistoryItem)
                .collect(Collectors.toList());

        return PagedResponse.<PaymentHistoryItem>builder()
                .content(items)
                .page(historyPage.getNumber())
                .size(historyPage.getSize())
                .totalElements(historyPage.getTotalElements())
                .totalPages(historyPage.getTotalPages())
                .last(historyPage.isLast())
                .build();
    }

    @Transactional(readOnly = true)
    public List<PaymentScheduleItem> getSchedule(Long userId) {
        List<PaymentSchedule> schedules = paymentScheduleRepository.findByUser_IdAndIsPaidFalseOrderByDeadlineAsc(userId);
        return schedules.stream()
                .map(this::convertToScheduleItem)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public PaymentSummaryResponse getSummary(Long userId) {
        LocalDate now = LocalDate.now();
        int upcomingDeadlineCount = paymentScheduleRepository.countUpcomingDeadlines(userId, now.plusDays(7));
        Long amountDue = paymentScheduleRepository.sumAmountDue(userId);
        
        LocalDate monthStart = now.with(TemporalAdjusters.firstDayOfMonth());
        LocalDate monthEnd = now.with(TemporalAdjusters.lastDayOfMonth());
        int completedThisMonth = paymentHistoryRepository.countCompletedThisMonth(userId, monthStart, monthEnd);

        return PaymentSummaryResponse.builder()
                .upcomingDeadlineCount(upcomingDeadlineCount)
                .amountDue(amountDue != null ? amountDue : 0L)
                .completedThisMonth(completedThisMonth)
                .build();
    }

    @Transactional
    public PayResponse pay(Long userId, PayRequest request) {
        PaymentSchedule schedule = paymentScheduleRepository.findById(request.getScheduleId())
                .orElseThrow(() -> new RuntimeException("납부 예정 항목을 찾을 수 없습니다."));

        if (!schedule.getUser().getId().equals(userId)) {
            throw new RuntimeException("접근 권한이 없습니다.");
        }

        if (schedule.isPaid()) {
            throw new RuntimeException("이미 납부된 항목입니다.");
        }

        schedule.setPaid(true);
        paymentScheduleRepository.save(schedule);

        long nextSequence = paymentHistoryRepository.count() + 1;
        String paymentNo = "PAY-" + Year.now().getValue() + "-" + String.format("%05d", nextSequence);

        PaymentHistory history = PaymentHistory.builder()
                .user(schedule.getUser())
                .paymentNo(paymentNo)
                .paymentType("납부")
                .badgeLabel("납부")
                .taxName(schedule.getTaxName())
                .amount(schedule.getAmount())
                .status("납부완료")
                .paymentMethod(request.getPaymentMethod())
                .paidAt(LocalDateTime.now())
                .actedAt(LocalDate.now())
                .build();

        paymentHistoryRepository.save(history);

        return PayResponse.builder()
                .paymentId(paymentNo)
                .paidAt(history.getPaidAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                .amount(schedule.getAmount())
                .build();
    }

    private PaymentHistoryItem convertToHistoryItem(PaymentHistory history) {
        return PaymentHistoryItem.builder()
                .id(history.getId())
                .date(history.getActedAt().toString())
                .badge(history.getPaymentType().equals("납부") ? "default" : "import") // Example mapping
                .badgeLabel(history.getBadgeLabel())
                .name(history.getTaxName())
                .amount(history.getAmount())
                .status(history.getStatus())
                .build();
    }

    private PaymentScheduleItem convertToScheduleItem(PaymentSchedule schedule) {
        return PaymentScheduleItem.builder()
                .id(schedule.getId())
                .badge(schedule.getBadge())
                .badgeLabel(schedule.getBadgeLabel())
                .name(schedule.getTaxName())
                .period(schedule.getTaxPeriod())
                .deadline(schedule.getDeadline().toString())
                .amount(schedule.getAmount())
                .build();
    }
}
