# 비밀번호 변경 — POST /api/v1/profile/password

## 개요

현재 비밀번호를 확인한 후 새 비밀번호로 변경합니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `users` | `password_hash` 검증 및 업데이트 |

---

## 필요한 DTO 클래스

### Request DTO

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChangePasswordRequest {

    @NotBlank(message = "현재 비밀번호를 입력해주세요.")
    private String currentPassword;

    @NotBlank(message = "새 비밀번호를 입력해주세요.")
    @Pattern(
        regexp = "^(?=.*[A-Za-z])(?=.*\\d)(?=.*[@$!%*#?&])[A-Za-z\\d@$!%*#?&]{8,}$",
        message = "비밀번호는 8자 이상, 영문·숫자·특수문자를 포함해야 합니다."
    )
    private String newPassword;

    @NotBlank(message = "비밀번호 확인을 입력해주세요.")
    private String confirmPassword;
}
```

### Response DTO

없음. `ApiResponse.success(null)` 반환.

---

## 컨트롤러 메서드 시그니처

```java
@PostMapping("/password")
public ResponseEntity<ApiResponse<Void>> changePassword(
        @Valid @RequestBody ChangePasswordRequest request,
        @AuthenticationPrincipal UserDetails userDetails) {

    Long userId = resolveUserId(userDetails);
    profileService.changePassword(userId, request);
    return ResponseEntity.ok(ApiResponse.success(null));
}
```

---

## 서비스 레이어 책임

```java
public void changePassword(Long userId, ChangePasswordRequest request);
```

1. `userRepository.findById(userId)`로 사용자 조회
2. `passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())` 검증
   - 불일치 → `"현재 비밀번호가 올바르지 않습니다."` 메시지로 400 예외 발생
3. `request.getNewPassword().equals(request.getConfirmPassword())` 확인
   - 불일치 → `"새 비밀번호와 비밀번호 확인이 일치하지 않습니다."` 메시지로 400 예외 발생
4. `user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()))`
5. `userRepository.save(user)`

---

## 리포지토리

```java
// JpaRepository의 findById(Long id), save(entity) 사용
```

---

## 핵심 주의사항

1. **크로스 필드 검증은 서비스 레이어에서 처리**: `newPassword`와 `confirmPassword`가 일치하는지는 Bean Validation으로 처리할 수 없습니다 (두 필드를 비교하는 `@AssertTrue` 방식은 구현이 복잡함). 서비스에서 직접 비교하고 예외를 던지는 것이 간단하고 명확합니다.

2. **`@Pattern` regexp 주의**: 특수문자 목록(`@$!%*#?&`)은 프로젝트 정책에 따라 조정하세요. 현재 패턴은 해당 특수문자만 허용합니다.

3. **새 비밀번호 검증 순서**: `@Pattern` Bean Validation이 먼저 실행됩니다. 형식 검증 후 크로스 필드 검증을 수행합니다.

4. **현재 비밀번호 오류는 400**: 현재 비밀번호 불일치는 인증 실패가 아닌 입력값 오류로 취급해 400을 반환합니다 (이미 로그인된 상태이므로 401이 아닙니다).

5. **BCryptPasswordEncoder**: `SecurityConfig`에 등록된 `PasswordEncoder` Bean을 주입받아 사용합니다. `passwordEncoder.encode()`로 새 해시를 생성합니다.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| 필수 필드 빈 값 | 400 | false | `"현재 비밀번호를 입력해주세요."` 등 |
| 새 비밀번호 형식 오류 | 400 | false | `"비밀번호는 8자 이상, 영문·숫자·특수문자를 포함해야 합니다."` |
| 현재 비밀번호 불일치 | 400 | false | `"현재 비밀번호가 올바르지 않습니다."` |
| 새 비밀번호 / 확인 불일치 | 400 | false | `"새 비밀번호와 비밀번호 확인이 일치하지 않습니다."` |
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
