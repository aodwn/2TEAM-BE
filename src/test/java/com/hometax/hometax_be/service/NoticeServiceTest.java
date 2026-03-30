package com.hometax.hometax_be.service;

import com.hometax.hometax_be.domain.entity.Notice;
import com.hometax.hometax_be.dto.PagedResponse;
import com.hometax.hometax_be.dto.notice.NoticeDetailResponse;
import com.hometax.hometax_be.dto.notice.NoticeListItem;
import com.hometax.hometax_be.repository.NoticeRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class NoticeServiceTest {

    @Mock
    private NoticeRepository noticeRepository;

    @InjectMocks
    private NoticeService noticeService;

    @Test
    @DisplayName("공지사항 목록 조회 - 필터 없음")
    void getNotices_NoFilter() {
        // given
        Notice notice = Notice.builder()
                .id(1L)
                .badge("new")
                .badgeLabel("신규")
                .title("제목")
                .publishedAt(LocalDate.now())
                .build();
        Page<Notice> page = new PageImpl<>(List.of(notice));
        given(noticeRepository.findAll(any(Pageable.class))).willReturn(page);

        // when
        PagedResponse<NoticeListItem> result = noticeService.getNotices(0, 10, null);

        // then
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getTitle()).isEqualTo("제목");
    }

    @Test
    @DisplayName("공지사항 목록 조회 - 배지 필터")
    void getNotices_WithBadgeFilter() {
        // given
        Notice notice = Notice.builder()
                .id(1L)
                .badge("import")
                .badgeLabel("중요")
                .title("중요 공지")
                .publishedAt(LocalDate.now())
                .build();
        Page<Notice> page = new PageImpl<>(List.of(notice));
        given(noticeRepository.findAllByBadge(eq("import"), any(Pageable.class))).willReturn(page);

        // when
        PagedResponse<NoticeListItem> result = noticeService.getNotices(0, 10, "import");

        // then
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getBadge()).isEqualTo("import");
    }

    @Test
    @DisplayName("공지사항 목록 조회 - 유효하지 않은 배지")
    void getNotices_InvalidBadge() {
        // when & then
        assertThatThrownBy(() -> noticeService.getNotices(0, 10, "invalid"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("유효하지 않은 badge 값입니다.");
    }

    @Test
    @DisplayName("공지사항 상세 조회 - 성공")
    void getNotice_Success() {
        // given
        Notice notice = Notice.builder()
                .id(1L)
                .badge("new")
                .badgeLabel("신규")
                .title("제목")
                .content("내용")
                .publishedAt(LocalDate.now())
                .build();
        given(noticeRepository.findById(1L)).willReturn(Optional.of(notice));

        // when
        NoticeDetailResponse result = noticeService.getNotice(1L);

        // then
        assertThat(result.getTitle()).isEqualTo("제목");
        assertThat(result.getContent()).isEqualTo("내용");
    }

    @Test
    @DisplayName("공지사항 상세 조회 - 실패 (존재하지 않음)")
    void getNotice_NotFound() {
        // given
        given(noticeRepository.findById(1L)).willReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> noticeService.getNotice(1L))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessage("공지사항을 찾을 수 없습니다.");
    }
}
