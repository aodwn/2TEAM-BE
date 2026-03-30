# 프로필 수정 — PUT /api/v1/profile

## 개요

사용자의 기본 정보(이름, 이메일, 연락처, 주소)를 수정합니다. 비밀번호와 알림 설정은 전용 엔드포인트를 사용하세요.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `users` | `name`, `email`, `phone`, `address`, `address_detail` 컬럼 업데이트 |

---

## 필요한 DTO 클래스

### Request DTO

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateProfileRequest {

    @NotBlank(message = "이름을 입력해주세요.")
    private String name;

    @Email(message = "이메일 형식이 올바르지 않습니다.")
    private String email;           // nullable — 삭제 허용 시 null 가능

    @Pattern(regexp = "^\\d{3}-\\d{3,4}-\\d{4}$", message = "연락처 형식이 올바르지 않습니다.")
    private String phone;           // nullable

    private String address;         // nullable
    private String addressDetail;   // nullable
}
```

### Response DTO

없음. `ApiResponse.success(null)` 반환.

---

## 컨트롤러 메서드 시그니처

```java
@PutMapping
public ResponseEntity<ApiResponse<Void>> updateProfile(
        @Valid @RequestBody UpdateProfileRequest request,
        @AuthenticationPrincipal UserDetails userDetails) {

    Long userId = resolveUserId(userDetails);
    profileService.updateProfile(userId, request);
    return ResponseEntity.ok(ApiResponse.success(null));
}
```

---

## 서비스 레이어 책임

```java
public void updateProfile(Long userId, UpdateProfileRequest request);
```

1. `userRepository.findById(userId)`로 기존 사용자 Entity 조회
2. 변경 필드만 setter로 업데이트:
   - `user.setName(request.getName())`
   - `user.setEmail(request.getEmail())`
   - `user.setPhone(request.getPhone())`
   - `user.setAddress(request.getAddress())`
   - `user.setAddressDetail(request.getAddressDetail())`
3. `userRepository.save(user)` 호출

---

## 리포지토리

```java
// JpaRepository의 save(entity) 사용으로 충분
// 조회 후 변경 → save 패턴 (dirty checking으로도 가능)
```

---

## 핵심 주의사항

1. **절대 수정하면 안 되는 필드**: `passwordHash`, `residentIdMasked`, `notifyEmail`, `notifySms`, `userLoginId`. 이 엔드포인트의 Request DTO에 해당 필드가 포함되어서는 안 됩니다.

2. **Entity 부분 업데이트 패턴**: `new User()` 객체를 만들어 save하면 null 필드가 덮어씌워집니다. 반드시 DB에서 먼저 조회한 후 변경 필드만 setter로 설정하세요.

3. **`data: null` 응답**: `ApiResponse.success(null)` 반환 시 `non_null` 설정으로 `data` 키 자체가 JSON에서 생략됩니다. 이것이 올바른 동작입니다.

4. **`updated_at` 자동 갱신**: `users` 테이블에 `updated_at` 자동 갱신 트리거가 적용되어 있으면 DB에서 자동 처리됩니다. JPA에서 `@PreUpdate`로도 처리 가능합니다.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| `name` 빈 값 | 400 | false | `"이름을 입력해주세요."` |
| 이메일 형식 오류 | 400 | false | `"이메일 형식이 올바르지 않습니다."` |
| 연락처 형식 오류 | 400 | false | `"연락처 형식이 올바르지 않습니다."` |
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
