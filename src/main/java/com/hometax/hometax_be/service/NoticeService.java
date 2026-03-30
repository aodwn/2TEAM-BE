package com.hometax.hometax_be.service;

import com.hometax.hometax_be.domain.entity.Notice;
import com.hometax.hometax_be.dto.PagedResponse;
import com.hometax.hometax_be.dto.notice.NoticeDetailResponse;
import com.hometax.hometax_be.dto.notice.NoticeListItem;
import com.hometax.hometax_be.repository.NoticeRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NoticeService {

    private final NoticeRepository noticeRepository;
    private static final Set<String> VALID_BADGES = Set.of("new", "import", "default");

    public PagedResponse<NoticeListItem> getNotices(int page, int size, String badge) {
        if (badge != null && !VALID_BADGES.contains(badge)) {
            throw new IllegalArgumentException("유효하지 않은 badge 값입니다.");
        }

        Pageable pageable = PageRequest.of(page, size, Sort.by("publishedAt").descending());
        
        Page<Notice> noticePage;
        if (badge == null) {
            noticePage = noticeRepository.findAll(pageable);
        } else {
            noticePage = noticeRepository.findAllByBadge(badge, pageable);
        }

        List<NoticeListItem> content = noticePage.getContent().stream()
                .map(this::mapToListItem)
                .collect(Collectors.toList());

        return PagedResponse.<NoticeListItem>builder()
                .content(content)
                .page(noticePage.getNumber())
                .size(noticePage.getSize())
                .totalElements(noticePage.getTotalElements())
                .totalPages(noticePage.getTotalPages())
                .last(noticePage.isLast())
                .build();
    }

    public NoticeDetailResponse getNotice(Long id) {
        Notice notice = noticeRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("공지사항을 찾을 수 없습니다."));

        return mapToDetailResponse(notice);
    }

    private NoticeListItem mapToListItem(Notice notice) {
        return NoticeListItem.builder()
                .id(notice.getId())
                .badge(notice.getBadge())
                .badgeLabel(notice.getBadgeLabel())
                .title(notice.getTitle())
                .date(notice.getPublishedAt().toString())
                .build();
    }

    private NoticeDetailResponse mapToDetailResponse(Notice notice) {
        return NoticeDetailResponse.builder()
                .id(notice.getId())
                .badge(notice.getBadge())
                .badgeLabel(notice.getBadgeLabel())
                .title(notice.getTitle())
                .content(notice.getContent())
                .date(notice.getPublishedAt().toString())
                .build();
    }
}
