# 알림 설정 변경 — PUT /api/v1/profile/notifications

## 개요

이메일 및 SMS 알림 수신 여부를 변경합니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

| 테이블 | 용도 |
|--------|------|
| `users` | `notify_email`, `notify_sms` 컬럼 업데이트 |

---

## 필요한 DTO 클래스

### Request DTO

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NotificationRequest {

    @NotNull(message = "이메일 알림 설정값을 입력해주세요.")
    private Boolean notifyEmail;

    @NotNull(message = "SMS 알림 설정값을 입력해주세요.")
    private Boolean notifySms;
}
```

### Response DTO

없음. `ApiResponse.success(null)` 반환.

---

## 컨트롤러 메서드 시그니처

```java
@PutMapping("/notifications")
public ResponseEntity<ApiResponse<Void>> updateNotifications(
        @Valid @RequestBody NotificationRequest request,
        @AuthenticationPrincipal UserDetails userDetails) {

    Long userId = resolveUserId(userDetails);
    profileService.updateNotifications(userId, request);
    return ResponseEntity.ok(ApiResponse.success(null));
}
```

---

## 서비스 레이어 책임

```java
public void updateNotifications(Long userId, NotificationRequest request);
```

1. `userRepository.findById(userId)`로 사용자 조회
2. `user.setNotifyEmail(request.getNotifyEmail())`
3. `user.setNotifySms(request.getNotifySms())`
4. `userRepository.save(user)`

---

## 리포지토리

```java
// JpaRepository의 findById, save 사용으로 충분
```

---

## 핵심 주의사항

1. **`@NotNull` 사용 (Boolean 타입)**: Boolean 필드에는 `@NotBlank`가 아닌 `@NotNull`을 사용합니다. `@NotBlank`는 String 전용입니다.

2. **`Boolean` (박싱 타입) 사용**: `boolean` (원시 타입)을 사용하면 null 입력 시 기본값 `false`로 처리됩니다. `@NotNull` 검증이 동작하려면 `Boolean` (박싱 타입)으로 선언해야 합니다.

3. **`data: null` 응답**: `ApiResponse.success(null)` 반환, `non_null` 설정으로 `data` 키 JSON에서 생략됩니다.

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| `notifyEmail` 또는 `notifySms` 누락 | 400 | false | `"이메일 알림 설정값을 입력해주세요."` 등 |
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 서버 오류 | 500 | false | `"서버 오류가 발생했습니다."` |
