package com.fw.finora.helper.specificaiton.common;

import com.fw.finora.exception.ValidationException;
import jakarta.persistence.criteria.*;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

public class SpecUtil {
    private SpecUtil() {
    }

    /**
     * Matches every row. Used as the neutral element when all filters are absent.
     */
    public static <T> Specification<T> alwaysTrue() {
        return (r, q, cb) -> cb.conjunction();
    }

    /**
     * ANDs the given specs, skipping nulls.
     * Never returns null: when every spec is null the result matches all rows,
     * so the caller can safely chain {@code .and(..)} or pass it to {@code findAll}.
     */
    @SafeVarargs
    public static <T> Specification<T> and(Specification<T>... specs) {
        return combine(true, specs);
    }

    /**
     * ORs the given specs, skipping nulls. Never returns null.
     */
    @SafeVarargs
    public static <T> Specification<T> or(Specification<T>... specs) {
        return combine(false, specs);
    }

    @SafeVarargs
    private static <T> Specification<T> combine(boolean useAnd, Specification<T>... specs) {
        Specification<T> result = null;
        if (specs != null) {
            for (Specification<T> s : specs) {
                if (s == null) continue;
                result = (result == null) ? s : (useAnd ? result.and(s) : result.or(s));
            }
        }
        return result != null ? result : alwaysTrue();
    }

    /**
     * Restricts to rows where {@code field} is NULL. Never returns null,
     * so it can be used unconditionally (e.g. soft-delete filters).
     */
    public static <T> Specification<T> isNull(String field) {
        return (r, q, cb) -> cb.isNull(path(r, field));
    }

    /**
     * Equality on {@code field}. Returns null (no restriction) when {@code value}
     * is null, or is a String that is empty/blank. Strings are trimmed.
     *
     * <p>Single method by design: separate {@code (String, Object)} and
     * {@code (String, String)} overloads make {@code eq("code", null)} an
     * ambiguous-reference compile error.</p>
     */
    public static <T> Specification<T> eq(String field, Object value) {
        Object v = normalize(value);
        if (v == null) return null;
        return (r, q, cb) -> cb.equal(path(r, field), v);
    }

    /**
     * Case-insensitive equality on a String field.
     */
    public static <T> Specification<T> eqIgnoreCase(String field, String value) {
        if (isBlank(value)) return null;
        String v = value.trim().toUpperCase();
        return (r, q, cb) -> cb.equal(cb.upper(stringPath(r, field)), v);
    }

    /**
     * Case-insensitive {@code LIKE %value%} across one or more String fields, OR-ed together.
     */
    public static <T> Specification<T> search(String value, String... fields) {
        if (isBlank(value) || fields == null || fields.length == 0) return null;

        List<String> targets = new ArrayList<>(fields.length);
        for (String f : fields) {
            if (!isBlank(f)) targets.add(f.trim());
        }
        if (targets.isEmpty()) return null;

        String pattern = "%" + value.trim().toUpperCase() + "%";

        return (r, q, cb) -> {
            List<Predicate> predicates = new ArrayList<>(targets.size());
            for (String field : targets) {
                predicates.add(cb.like(cb.upper(stringPath(r, field)), pattern));
            }
            applyDistinctIfJoined(q, targets);
            return cb.or(predicates.toArray(new Predicate[0]));
        };
    }

    /**
     * Inclusive date range on a {@code LocalDateTime} field. Either bound may be omitted.
     */
    public static <T> Specification<T> dateRange(String field, String startDate, String endDate) {
        LocalDateTime start = parse(startDate, false, "startDate");
        LocalDateTime end = parse(endDate, true, "endDate");

        if (start != null && end != null) {
            if (end.isBefore(start)) {
                throw ValidationException.of("endDate", "must not be before startDate");
            }
            return (r, q, cb) -> cb.between(path(r, field), start, end);
        }
        if (start != null) {
            return (r, q, cb) -> cb.greaterThanOrEqualTo(path(r, field), start);
        }
        if (end != null) {
            return (r, q, cb) -> cb.lessThanOrEqualTo(path(r, field), end);
        }
        return null;
    }

    private static LocalDateTime parse(String value, boolean upper, String key) {
        if (isBlank(value)) return null;
        try {
            LocalDate d = LocalDate.parse(value.trim());
            return upper ? d.atTime(23, 59, 59, 999_000_000) : d.atStartOfDay();
        } catch (DateTimeParseException e) {
            throw ValidationException.of(key, "must be in yyyy-MM-dd format");
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    /**
     * Trims Strings and treats blank as absent; all other types pass through.
     */
    private static Object normalize(Object value) {
        if (value instanceof String s) {
            String t = s.trim();
            return t.isEmpty() ? null : t;
        }
        return value;
    }

    /**
     * Resolves a field name to a Path. {@code "status"} -> {@code root.get("status")};
     * {@code "vehicle.type"} -> LEFT JOIN on {@code vehicle}, then {@code .get("type")}.
     *
     * <p>LEFT rather than INNER so a null association doesn't silently drop rows,
     * and joins are reused so two specs on {@code vehicle.*} don't emit two joins.</p>
     */
    @SuppressWarnings("unchecked")
    private static <Y> Path<Y> path(From<?, ?> from, String field) {
        if (isBlank(field)) {
            throw new IllegalArgumentException("field must not be blank");
        }
        String f = field.trim();
        if (f.indexOf('.') < 0) return from.get(f);

        String[] parts = f.split("\\.");
        From<?, ?> current = from;
        for (int i = 0; i < parts.length - 1; i++) {
            current = joinOnce(current, parts[i]);
        }
        return current.get(parts[parts.length - 1]);
    }

    private static From<?, ?> joinOnce(From<?, ?> from, String attribute) {
        for (Join<?, ?> j : from.getJoins()) {
            if (j.getAttribute().getName().equals(attribute)) return j;
        }
        return from.join(attribute, JoinType.LEFT);
    }

    private static Expression<String> stringPath(From<?, ?> from, String field) {
        return path(from, field);
    }

    /**
     * A to-many join can duplicate rows, so de-duplicate — but never on the
     * count query Spring issues for {@code Page}, and {@code query} is null for
     * {@code exists(..)}.
     */
    private static void applyDistinctIfJoined(CriteriaQuery<?> query, List<String> fields) {
        if (query == null) return;
        Class<?> resultType = query.getResultType();
        if (resultType == Long.class || resultType == long.class) return;
        for (String f : fields) {
            if (f.indexOf('.') >= 0) {
                query.distinct(true);
                return;
            }
        }
    }

    /**
     * Kept for the {@code Root} call sites; {@code Root} is a {@code From}.
     */
    static <T, Y> Path<Y> path(Root<T> root, String field) {
        return path((From<?, ?>) root, field);
    }
}
