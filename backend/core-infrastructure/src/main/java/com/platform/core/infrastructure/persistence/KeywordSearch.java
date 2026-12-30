package com.platform.core.infrastructure.persistence;

import com.baomidou.mybatisplus.core.conditions.interfaces.Join;

import java.util.Arrays;
import java.util.stream.Collectors;

/** The keyword box of a list page: "contains", ignoring case, on any of some columns. */
public final class KeywordSearch {

    private KeywordSearch() {}

    /** Adds {@code AND (c1 ILIKE ? OR c2 ILIKE ? ...)}; a blank keyword adds nothing. */
    public static void apply(Join<?> wrapper, String keyword, String... columns) {
        if (keyword == null || keyword.isBlank()) return;
        String anyColumn = Arrays.stream(columns)
                .map(c -> c + " ILIKE {0}")
                .collect(Collectors.joining(" OR ", "(", ")"));
        wrapper.apply(anyColumn, pattern(keyword));
    }

    /** {@code %keyword%}, with the wildcards inside the keyword escaped (backslash is PostgreSQL's default). */
    public static String pattern(String keyword) {
        return "%" + keyword.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }
}
