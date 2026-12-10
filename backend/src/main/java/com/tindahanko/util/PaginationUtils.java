package com.tindahanko.util;

import java.util.Collections;
import java.util.List;
import java.util.Map;

public final class PaginationUtils {

    private PaginationUtils() {}

    public static <T> List<T> paginate(List<T> items, int page, int size, Map<String, Object> targetResponse) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        int totalElements = items.size();
        int totalPages = totalElements == 0 ? 1 : (int) Math.ceil((double) totalElements / safeSize);

        int fromIndex = safePage * safeSize;
        List<T> slice;
        if (fromIndex >= totalElements) {
            slice = Collections.emptyList();
        } else {
            int toIndex = Math.min(fromIndex + safeSize, totalElements);
            slice = items.subList(fromIndex, toIndex);
        }

        targetResponse.put("page", safePage);
        targetResponse.put("size", safeSize);
        targetResponse.put("totalElements", totalElements);
        targetResponse.put("totalPages", totalPages);
        targetResponse.put("hasNext", safePage + 1 < totalPages && totalElements > 0);
        targetResponse.put("hasPrevious", safePage > 0);
        return slice;
    }
}
