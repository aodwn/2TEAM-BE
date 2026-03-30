# 주소 검색 — GET /api/v1/address/search

## 개요

검색어로 주소를 검색합니다. 프로필 수정 화면의 "주소 검색" 버튼에서 호출됩니다.
초기 구현은 목 데이터 또는 카카오 주소 API 연동으로 구현합니다.

- **인증 필요**: 있음 (세션 쿠키)
- **성공 HTTP 상태**: 200 OK

---

## 연관 DB 테이블

없음. 외부 API 또는 목 데이터 반환.

---

## 필요한 DTO 클래스

### Response DTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddressItem {

    private String roadAddress;    // 도로명 주소
    private String jibunAddress;   // 지번 주소
    private String zipCode;        // 우편번호
}
```

---

## 컨트롤러 메서드 시그니처

> **경로 주의**: 이 엔드포인트의 prefix는 `/api/v1/address`로 `/api/v1/profile`과 다릅니다.
> 별도 `AddressController`를 생성하거나, `ProfileController`에 `@GetMapping("/api/v1/address/search")`로 추가합니다.

```java
@RestController
@RequestMapping("/api/v1/address")
@RequiredArgsConstructor
public class AddressController {

    private final AddressService addressService;

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<List<AddressItem>>> searchAddress(
            @RequestParam @NotBlank(message = "검색어를 입력해주세요.") String q) {

        List<AddressItem> result = addressService.search(q);
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}
```

---

## 서비스 레이어 책임

```java
public List<AddressItem> search(String q);
```

**초기 구현 (목 데이터):**
1. `q`가 포함된 목 주소 리스트를 반환

**카카오 주소 API 연동 시:**
1. `https://dapi.kakao.com/v2/local/search/address.json?query={q}` 호출
2. 응답 파싱 후 `List<AddressItem>` 반환
3. `application.properties`에 카카오 API 키 설정 필요: `kakao.api.key=`

---

## 리포지토리

없음.

---

## 핵심 주의사항

1. **경로 prefix 불일치**: 이 엔드포인트는 `/api/v1/address/search`로, Profile 모듈(`/api/v1/profile/...`)과 다른 prefix를 사용합니다. `SecurityFilterChain`에서 인증 경로 설정 시 `/api/v1/address/**`도 포함해야 합니다.

2. **`@RequestParam` 검증**: `@NotBlank`를 파라미터에 직접 사용하려면 컨트롤러 클래스에 `@Validated`를 추가해야 합니다 (`@Valid`는 Bean/DTO용).

   ```java
   @Validated  // 클래스 레벨에 추가
   @RestController
   public class AddressController { ... }
   ```

3. **외부 API 연동 시 타임아웃 설정**: 카카오 API 같은 외부 서비스 호출 시 `RestTemplate` 또는 `WebClient`에 타임아웃을 반드시 설정하세요.

4. **빈 결과 처리**: 검색 결과가 없으면 빈 리스트 `[]`를 반환합니다 (null 반환 금지).

---

## 오류 케이스 및 메시지

| 조건 | HTTP 상태 | success | message |
|------|-----------|---------|---------|
| `q` 파라미터 누락 또는 빈 값 | 400 | false | `"검색어를 입력해주세요."` |
| 세션 없음 / 만료 | 401 | false | `"세션이 만료되었습니다."` |
| 외부 API 오류 | 500 | false | `"주소 검색 서비스에 일시적인 오류가 발생했습니다."` |
