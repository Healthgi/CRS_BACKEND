package com.example.crs.util;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Query;

/**
 * Parses comma-separated {@code officeId} query params and builds SQL filters.
 */
public final class OfficeIdUtils {

    private OfficeIdUtils() {
    }

    /**
     * @return null when blank (all offices); otherwise parsed IDs (e.g. {@code "1,2,6"} → {@code [1,2,6]}).
     */
    public static List<Long> parseOptionalOfficeIds(String officeId) {
        if (officeId == null || officeId.isBlank()) {
            return null;
        }
        List<Long> parsed = new ArrayList<>();
        for (String value : officeId.split(",")) {
            String trimmed = value.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            try {
                parsed.add(Long.valueOf(trimmed));
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Invalid officeId: " + trimmed);
            }
        }
        return parsed.isEmpty() ? null : parsed;
    }

    public static String officeFilter(List<Long> officeIds) {
        if (officeIds == null || officeIds.isEmpty()) {
            return "";
        }
        return "AND ar.OfficeID IN (:officeIds)";
    }

    public static void bindOfficeFilter(Query query, List<Long> officeIds) {
        if (officeIds != null && !officeIds.isEmpty()) {
            query.setParameter("officeIds", officeIds);
        }
    }
}
