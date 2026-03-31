package com.hometax.hometax_be.service;

import com.hometax.hometax_be.dto.address.AddressItem;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class AddressService {

    // Mock data for initial implementation
    private static final List<AddressItem> MOCK_ADDRESSES = Arrays.asList(
            AddressItem.builder()
                    .roadAddress("서울특별시 강남구 테헤란로 123")
                    .jibunAddress("서울특별시 강남구 역삼동 601-1")
                    .zipCode("06234")
                    .build(),
            AddressItem.builder()
                    .roadAddress("서울특별시 서초구 반포대로 456")
                    .jibunAddress("서울특별시 서초구 서초동 702-2")
                    .zipCode("06543")
                    .build(),
            AddressItem.builder()
                    .roadAddress("경기도 성남시 분당구 판교역로 789")
                    .jibunAddress("경기도 성남시 분당구 삼평동 803-3")
                    .zipCode("13487")
                    .build()
    );

    public List<AddressItem> search(String q) {
        if (q == null || q.isBlank()) {
            return List.of();
        }

        return MOCK_ADDRESSES.stream()
                .filter(addr -> addr.getRoadAddress().contains(q) || addr.getJibunAddress().contains(q))
                .collect(Collectors.toList());
    }
}
