package com.hometax.hometax_be.controller;

import com.hometax.hometax_be.dto.PagedResponse;
import com.hometax.hometax_be.dto.notice.NoticeDetailResponse;
import com.hometax.hometax_be.dto.notice.NoticeListItem;
import com.hometax.hometax_be.service.NoticeService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NoticeController.class)
@AutoConfigureMockMvc(addFilters = false) // Disable security filters for simplicity in WebMvcTest
class NoticeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private NoticeService noticeService;

    @Test
    @DisplayName("GET /api/v1/notices - 성공")
    void getNotices_Success() throws Exception {
        // given
        NoticeListItem item = NoticeListItem.builder()
                .id(1L)
                .badge("new")
                .badgeLabel("신규")
                .title("제목")
                .date(LocalDate.now().toString())
                .build();
        PagedResponse<NoticeListItem> response = PagedResponse.<NoticeListItem>builder()
                .content(List.of(item))
                .page(0)
                .size(10)
                .totalElements(1)
                .totalPages(1)
                .last(true)
                .build();
        given(noticeService.getNotices(0, 10, null)).willReturn(response);

        // when & then
        mockMvc.perform(get("/api/v1/notices")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].title").value("제목"));
    }

    @Test
    @DisplayName("GET /api/v1/notices/{id} - 성공")
    void getNotice_Success() throws Exception {
        // given
        NoticeDetailResponse response = NoticeDetailResponse.builder()
                .id(1L)
                .badge("new")
                .badgeLabel("신규")
                .title("상세 제목")
                .content("상세 내용")
                .date(LocalDate.now().toString())
                .build();
        given(noticeService.getNotice(1L)).willReturn(response);

        // when & then
        mockMvc.perform(get("/api/v1/notices/1")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.title").value("상세 제목"))
                .andExpect(jsonPath("$.data.content").value("상세 내용"));
    }
}
