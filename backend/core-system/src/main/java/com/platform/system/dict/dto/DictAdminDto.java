package com.platform.system.dict.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * Admin CRUD shapes for managed dictionaries ({@code /admin/dict/**}).
 * Built-in (enum) dictionaries are NOT manageable here — they are code.
 */
public final class DictAdminDto {

    private DictAdminDto() {}

    // ── dict type ────────────────────────────────────────────────────

    public record TypeView(
            String id,
            String dictCode,
            Map<String, String> nameI18n,
            Integer builtin,
            String remark,
            Integer itemCount,
            OffsetDateTime updateTime) {}

    public record TypeCreateRequest(
            @NotBlank @Size(max = 64)
            @Pattern(regexp = "[a-z][a-z0-9_]*", message = "dictCode must be lower_snake_case")
            String dictCode,
            Map<String, String> nameI18n,
            @Size(max = 255) String remark) {}

    /** {@code null} = unchanged; {@code ""} / an empty map clears the field. */
    public record TypeUpdateRequest(
            Map<String, String> nameI18n,
            @Size(max = 255) String remark,
            // The version the form was loaded with, null = not checked (ConcurrentEdit.requireUnchanged).
            OffsetDateTime updateTime) {}

    // ── dict item ────────────────────────────────────────────────────

    public record ItemView(
            String id,
            String dictCode,
            String itemValue,
            Map<String, String> labelI18n,
            Integer sortNo,
            String cssClass,
            Integer status,
            OffsetDateTime updateTime) {}

    public record ItemCreateRequest(
            @NotBlank @Size(max = 64) String itemValue,
            Map<String, String> labelI18n,
            Integer sortNo,
            @Size(max = 64) String cssClass,
            Integer status) {}

    /**
     * {@code itemValue} is intentionally absent — values are frozen once created.
     * {@code null} = unchanged; {@code ""} / an empty map clears the field.
     */
    public record ItemUpdateRequest(
            Map<String, String> labelI18n,
            Integer sortNo,
            @Size(max = 64) String cssClass,
            Integer status,
            // The version the form was loaded with, null = not checked (ConcurrentEdit.requireUnchanged).
            OffsetDateTime updateTime) {}
}
