# 프로필 조회 — GET /api/v1/profile

## 개요

현재 로그인된 사용자의 프로필 정보를 반환합니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `users` | `id`로 사용자 조회, 프로필 전체 컬럼 읽기 |

---

## 필요한 DTO 클래스

### Response DTO

```java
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
```

---

## 컨트롤러 메서드 시그니처

```java
@RestController
@RequestMapping("/api/v1/profile")
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profileService;

    @GetMapping
    public ResponseEntity<ApiResponse<ProfileResponse>> getProfile(
            @AuthenticationPrincipal UserDetails userDetails) {

        Long userId = resolveUserId(userDetails);
        ProfileResponse response = profileService.getProfile(userId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
```

---

## 서비스 레이어 책임

```java
public ProfileResponse getProfile(Long userId);
```

1. `userRepository.findById(userId)`로 사용자 조회
2. 사용자 없으면 → 404 예외 발생 (정상 인증된 사용자이므로 실제로 발생하지 않아야 함)
3. Entity → `ProfileResponse` 변환 후 반환

---

## 리포지토리

```java
// UserRepository.java
// JpaRepository<User, Long>의 findById(Long id) 사용으로 충분
```

---

## 핵심 주의사항

1. **`residentId`는 마스킹 문자열 그대로 반환**: `users.resident_id_masked` 컬럼에 저장된 `"******-*******"` 형태의 마스킹 문자열을 그대로 반환합니다. 원본 복원 로직을 작성하면 안 됩니다.

2. **nullable 필드 처리**: `email`, `phone`, `address`, `addressDetail`은 DB에서 NULL일 수 있습니다. `non_null` Jackson 설정으로 null 필드는 응답 JSON에서 자동 생략됩니다. 별도 처리 불필요.

3. **`notifyEmail`, `notifySms`는 not null**: DB 스키마에서 `DEFAULT TRUE/FALSE`로 설정되어 있으므로 항상 값이 있습니다.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
