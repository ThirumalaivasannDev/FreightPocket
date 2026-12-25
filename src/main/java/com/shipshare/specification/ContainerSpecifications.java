package com.shipshare.specification;

import com.shipshare.entity.Container;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;

/**
 * Reusable JPA Criteria predicates for optional container search filters.
 * Specifications fit optional filters well because each predicate can be composed dynamically
 * without writing a giant JPQL query or concatenating SQL strings.
 */
public final class ContainerSpecifications {

    private ContainerSpecifications() {
    }

    public static Specification<Container> isActive() {
        return (root, query, cb) -> cb.isTrue(root.get("active"));
    }

    public static Specification<Container> departsOnOrAfter(LocalDate date) {
        if (date == null) {
            return null;
        }
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("departureDate"), date);
    }

    public static Specification<Container> hasAvailableCapacity() {
        return (root, query, cb) -> cb.greaterThan(root.get("availableCapacityCbm"), BigDecimal.ZERO);
    }

    public static Specification<Container> originContains(String origin) {
        if (origin == null || origin.isBlank()) {
            return null;
        }
        String pattern = "%" + origin.trim().toLowerCase(Locale.ROOT) + "%";
        return (root, query, cb) -> cb.like(cb.lower(root.get("origin")), pattern);
    }

    public static Specification<Container> destinationContains(String destination) {
        if (destination == null || destination.isBlank()) {
            return null;
        }
        String pattern = "%" + destination.trim().toLowerCase(Locale.ROOT) + "%";
        return (root, query, cb) -> cb.like(cb.lower(root.get("destination")), pattern);
    }

    public static Specification<Container> hasAtLeastCbm(BigDecimal requiredCbm) {
        if (requiredCbm == null) {
            return null;
        }
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("availableCapacityCbm"), requiredCbm);
    }
}
