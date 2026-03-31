package com.hometax.hometax_be.controller;

import com.hometax.hometax_be.dto.address.AddressItem;
import com.hometax.hometax_be.service.AddressService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser
class AddressControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AddressService addressService;

    @Test
    @DisplayName("주소 검색 성공")
    void searchAddress_Success() throws Exception {
        List<AddressItem> mockList = List.of(
                AddressItem.builder().roadAddress("테헤란로").build()
        );

        when(addressService.search("테헤란로")).thenReturn(mockList);

        mockMvc.perform(get("/api/v1/address/search")
                        .param("q", "테헤란로"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].roadAddress").value("테헤란로"));
    }

    @Test
    @DisplayName("주소 검색 실패 - 검색어 빈값")
    void searchAddress_EmptyQuery() throws Exception {
        mockMvc.perform(get("/api/v1/address/search")
                        .param("q", ""))
                .andExpect(status().isBadRequest());
    }
}
