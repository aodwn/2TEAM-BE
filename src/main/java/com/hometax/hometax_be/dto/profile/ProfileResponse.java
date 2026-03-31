package com.hometax.hometax_be.dto.profile;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileResponse {
    private String name;            // users.name
    private String residentId;      // users.resident_id_masked ("******-*******")
    private String email;           // users.email           // nullable
    private String phone;           // users.phone           // nullable
    private String address;         // users.address         // nullable
    private String addressDetail;   // users.address_detail  // nullable
    private Boolean notifyEmail;    // users.notify_email
    private Boolean notifySms;      // users.notify_sms
}
