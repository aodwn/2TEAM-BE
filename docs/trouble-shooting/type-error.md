# 트러블슈팅: PostgreSQL 커스텀 ENUM 타입 불일치로 400 에러 발생

`tax_invoices` 테이블에 데이터를 삽입하거나 조회할 때 400 에러가 발생하는 문제와 해결 과정을 정리합니다.

---

## 증상

세금계산서(Business) 관련 API 호출 시 400 에러 발생.

서버 로그에서 아래와 같은 오류 확인:

```
ERROR: operator does not exist: character varying = invoice_direction
Hint: No operator matches the given name and argument types.
      You might need to add explicit type casts.
```

또는:

```
PSQLException: ERROR: column "direction" is of type invoice_direction
  but expression is of type character varying
```

---

## 원인

`tax_invoices` 테이블의 `direction`, `invoice_type` 컬럼은 PostgreSQL **커스텀 ENUM 타입**(`invoice_direction`, `invoice_type`)으로 정의되어 있습니다.

그런데 `TaxInvoice` 엔티티에서 해당 필드를 `String`으로 선언하면, Hibernate는 JDBC 파라미터 바인딩 시 `setString()`(= `varchar`)을 사용합니다.

PostgreSQL은 `varchar → 커스텀 ENUM`의 **암묵적 캐스팅을 허용하지 않기 때문에** 타입 불일치 오류가 발생합니다.

```
Hibernate 바인딩: setString(index, "issued")   ← varchar
PostgreSQL 컬럼: invoice_direction              ← 커스텀 ENUM
→ operator does not exist: character varying = invoice_direction
```

`@Column(columnDefinition = "invoice_direction")`을 추가하면 DDL 경고는 사라지지만, **파라미터 바인딩 타입은 그대로 varchar**이므로 런타임 에러는 계속 발생합니다.

---

## 해결

Hibernate 6의 `UserType`을 구현해 `PGobject`로 바인딩하도록 수정했습니다.  
`PGobject`에 PostgreSQL ENUM 타입명을 명시하면 JDBC 드라이버가 올바른 타입으로 전달합니다.

### 1. `build.gradle` — PostgreSQL 드라이버를 컴파일 클래스패스에 포함

`PGobject` 클래스를 소스 코드에서 직접 사용하려면 `runtimeOnly` → `implementation`으로 변경해야 합니다.

```groovy
// 변경 전
runtimeOnly 'org.postgresql:postgresql'

// 변경 후
implementation 'org.postgresql:postgresql'
```

### 2. `PgEnumType.java` 신규 생성

PostgreSQL 커스텀 ENUM 컬럼에 String 값을 바인딩하는 재사용 가능한 Hibernate `UserType`입니다.  
`typeName` 파라미터로 PostgreSQL ENUM 타입명을 주입받아 여러 ENUM 컬럼에 공통으로 사용할 수 있습니다.

```java
// src/main/java/com/hometax/hometax_be/domain/type/PgEnumType.java

public class PgEnumType implements UserType<String>, ParameterizedType {

    private String typeName;

    @Override
    public void setParameterValues(Properties parameters) {
        this.typeName = parameters.getProperty("typeName");
    }

    @Override
    public void nullSafeSet(PreparedStatement st, String value, int index,
                            SharedSessionContractImplementor session) throws SQLException {
        if (value == null) {
            st.setNull(index, Types.OTHER);
        } else {
            PGobject pgObject = new PGobject();
            pgObject.setType(typeName);   // "invoice_direction" 등 PostgreSQL ENUM 타입명
            pgObject.setValue(value);
            st.setObject(index, pgObject);
        }
    }

    // ... (getSqlType, returnedClass, equals, hashCode, deepCopy, isMutable 등)
}
```

> `getSqlType()`은 `Types.OTHER`를 반환합니다. `Types.OTHER`는 JDBC 드라이버가 타입을 직접 결정하도록 위임하는 코드입니다.

### 3. `TaxInvoice.java` — `@Type` 어노테이션 추가

```java
// src/main/java/com/hometax/hometax_be/domain/entity/TaxInvoice.java

// 변경 전
@Column(name = "direction", nullable = false, columnDefinition = "invoice_direction")
private String direction;

@Column(name = "invoice_type", nullable = false, columnDefinition = "invoice_type")
private String invoiceType;

// 변경 후
@Type(value = PgEnumType.class, parameters = @Parameter(name = "typeName", value = "invoice_direction"))
@Column(name = "direction", nullable = false, columnDefinition = "invoice_direction")
private String direction;

@Type(value = PgEnumType.class, parameters = @Parameter(name = "typeName", value = "invoice_type"))
@Column(name = "invoice_type", nullable = false, columnDefinition = "invoice_type")
private String invoiceType;
```

- `@Type`: 커스텀 `UserType` 클래스를 지정합니다.
- `@Parameter`: `typeName`에 PostgreSQL ENUM 타입명을 전달합니다.
- `@Column(columnDefinition = ...)`: Hibernate의 DDL 자동 변경을 방지합니다. 두 어노테이션 모두 필요합니다.

---

## JPA Criteria 쿼리에도 동일하게 적용

`TaxInvoiceSpecification`에서 `cb.equal(root.get("direction"), "issued")`처럼 String 리터럴로 비교하는 경우에도, Hibernate가 해당 필드에 등록된 `UserType`을 자동으로 사용해 바인딩합니다.  
Specification 코드를 별도로 수정할 필요가 없습니다.

---

## 다른 엔티티에서 같은 문제가 생기면

커스텀 ENUM 컬럼이 있는 다른 엔티티에도 동일하게 적용합니다.

```java
// 예시: payment_type ENUM 컬럼
@Type(value = PgEnumType.class, parameters = @Parameter(name = "typeName", value = "payment_type"))
@Column(name = "payment_type", nullable = false, columnDefinition = "payment_type")
private String paymentType;
```

현재 프로젝트에서 커스텀 ENUM으로 정의된 타입 목록 (`docs/db.md` 참고):

| PostgreSQL ENUM 타입 | 사용 테이블 |
|---|---|
| `invoice_direction` | `tax_invoices.direction` |
| `invoice_type` | `tax_invoices.invoice_type` |
| `badge_variant` | `payment_schedules.badge` (미적용) |
| `payment_type` | `payment_histories` (미적용) |
| `step_status` | `adjustment_progresses` (미적용) |
| `incentive_type` | `incentive_applications.incentive_type` (미적용) |
