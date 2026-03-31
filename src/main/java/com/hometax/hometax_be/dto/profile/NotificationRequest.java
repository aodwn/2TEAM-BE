package com.hometax.hometax_be.dto.profile;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class NotificationRequest {

    @NotNull(message = "이메일 알림 설정값을 입력해주세요.")
    private Boolean notifyEmail;

    @NotNull(message = "SMS 알림 설정값을 입력해주세요.")
    private Boolean notifySms;
}
