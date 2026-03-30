package com.hometax.hometax_be.dto.auth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionExtendResponse {

    private String sessionExpiresAt; // ISO 8601: "YYYY-MM-DDTHH:mm:ss"
}
