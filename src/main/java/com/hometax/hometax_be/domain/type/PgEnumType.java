package com.hometax.hometax_be.domain.type;

import org.hibernate.engine.spi.SharedSessionContractImplementor;
import org.hibernate.usertype.ParameterizedType;
import org.hibernate.usertype.UserType;
import org.postgresql.util.PGobject;

import java.io.Serializable;
import java.sql.*;
import java.util.Objects;
import java.util.Properties;

/**
 * PostgreSQL 커스텀 ENUM 타입을 String으로 바인딩하는 Hibernate UserType.
 * Hibernate는 기본적으로 String 필드를 varchar로 바인딩하지만,
 * PostgreSQL은 varchar → 커스텀 ENUM의 암묵적 캐스팅을 허용하지 않아 타입 오류가 발생한다.
 * PGobject를 사용해 명시적으로 ENUM 타입을 지정함으로써 이 문제를 해결한다.
 *
 * 사용법:
 * {@code @Type(value = PgEnumType.class, parameters = @Parameter(name = "typeName", value = "invoice_direction"))}
 */
public class PgEnumType implements UserType<String>, ParameterizedType {

    private String typeName;

    @Override
    public void setParameterValues(Properties parameters) {
        this.typeName = parameters.getProperty("typeName");
        if (this.typeName == null || this.typeName.isBlank()) {
            throw new IllegalArgumentException("PgEnumType requires 'typeName' parameter (PostgreSQL ENUM type name)");
        }
    }

    @Override
    public int getSqlType() {
        return Types.OTHER;
    }

    @Override
    public Class<String> returnedClass() {
        return String.class;
    }

    @Override
    public boolean equals(String x, String y) {
        return Objects.equals(x, y);
    }

    @Override
    public int hashCode(String x) {
        return Objects.hashCode(x);
    }

    @Override
    public String nullSafeGet(ResultSet rs, int position, SharedSessionContractImplementor session, Object owner) throws SQLException {
        String value = rs.getString(position);
        return rs.wasNull() ? null : value;
    }

    @Override
    public void nullSafeSet(PreparedStatement st, String value, int index, SharedSessionContractImplementor session) throws SQLException {
        if (value == null) {
            st.setNull(index, Types.OTHER);
        } else {
            PGobject pgObject = new PGobject();
            pgObject.setType(typeName);
            pgObject.setValue(value);
            st.setObject(index, pgObject);
        }
    }

    @Override
    public String deepCopy(String value) {
        return value;
    }

    @Override
    public boolean isMutable() {
        return false;
    }

    @Override
    public Serializable disassemble(String value) {
        return value;
    }

    @Override
    public String assemble(Serializable cached, Object owner) {
        return (String) cached;
    }
}
