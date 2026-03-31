package com.hometax.hometax_be.controller;

import com.hometax.hometax_be.dto.ApiResponse;
import com.hometax.hometax_be.dto.address.AddressItem;
import com.hometax.hometax_be.service.AddressService;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/address")
@RequiredArgsConstructor
@Validated
public class AddressController {

    private final AddressService addressService;

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<List<AddressItem>>> searchAddress(
            @RequestParam @NotBlank(message = "검색어를 입력해주세요.") String q) {

        List<AddressItem> result = addressService.search(q);
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}
