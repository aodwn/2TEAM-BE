package com.hometax.hometax_be.service;

import com.hometax.hometax_be.dto.address.AddressItem;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AddressServiceTest {

    private final AddressService addressService = new AddressService();

    @Test
    @DisplayName("주소 검색 성공 - 키워드 포함")
    void search_Success() {
        List<AddressItem> result = addressService.search("테헤란로");

        assertFalse(result.isEmpty());
        assertTrue(result.get(0).getRoadAddress().contains("테헤란로"));
    }

    @Test
    @DisplayName("주소 검색 결과 없음")
    void search_NoResult() {
        List<AddressItem> result = addressService.search("없는주소");

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("주소 검색 실패 - 빈 검색어")
    void search_EmptyQuery() {
        List<AddressItem> result = addressService.search("");

        assertTrue(result.isEmpty());
    }
}
