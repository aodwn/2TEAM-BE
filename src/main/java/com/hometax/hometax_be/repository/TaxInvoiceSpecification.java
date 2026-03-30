package com.hometax.hometax_be.repository;

import com.hometax.hometax_be.domain.entity.TaxInvoice;
import com.hometax.hometax_be.domain.entity.User;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class TaxInvoiceSpecification {

    public static Specification<TaxInvoice> forIssuedList(
            User user, String type, LocalDate from, LocalDate to) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("user"), user));
            predicates.add(cb.equal(root.get("direction"), "issued"));
            if (type != null) predicates.add(cb.equal(root.get("invoiceType"), type));
            if (from != null) predicates.add(cb.greaterThanOrEqualTo(root.get("invoiceDate"), from));
            if (to != null) predicates.add(cb.lessThanOrEqualTo(root.get("invoiceDate"), to));
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    public static Specification<TaxInvoice> forReceivedList(
            User user, Boolean confirmed, LocalDate from, LocalDate to) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("user"), user));
            predicates.add(cb.equal(root.get("direction"), "received"));
            if (confirmed != null) predicates.add(cb.equal(root.get("confirmed"), confirmed));
            if (from != null) predicates.add(cb.greaterThanOrEqualTo(root.get("invoiceDate"), from));
            if (to != null) predicates.add(cb.lessThanOrEqualTo(root.get("invoiceDate"), to));
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
