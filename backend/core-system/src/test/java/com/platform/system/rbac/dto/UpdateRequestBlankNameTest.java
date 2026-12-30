package com.platform.system.rbac.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/** A required name may be left out of an update (null = unchanged) but never blanked. */
class UpdateRequestBlankNameTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    private static DeptAdminDto.UpdateRequest dept(String name) {
        return new DeptAdminDto.UpdateRequest(null, name, null, null, null, null);
    }

    private static RoleDto.UpdateRequest role(String name) {
        return new RoleDto.UpdateRequest(name, null, null, null, null, null);
    }

    private static MenuAdminDto.UpdateRequest menu(String title) {
        return new MenuAdminDto.UpdateRequest(null, title, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null);
    }

    private static void assertRefused(Object request, String field) {
        assertThat(validator.validate(request)).singleElement().satisfies(v -> {
            assertThat(v.getPropertyPath()).hasToString(field);
            // The same localized text create's @NotBlank gives, not "must match <regex>".
            assertThat(v.getMessage()).isNotBlank().doesNotContain("{").doesNotContain("\\S");
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", " \n\t"})
    void blankIsRefused(String blank) {
        assertRefused(dept(blank), "name");
        assertRefused(role(blank), "name");
        assertRefused(menu(blank), "title");
    }

    @Test
    void absentAndRealNamesAreAccepted() {
        for (String name : new String[] {null, "HQ", " two\nlines "}) {
            assertThat(validator.validate(dept(name))).isEmpty();
            assertThat(validator.validate(role(name))).isEmpty();
            assertThat(validator.validate(menu(name))).isEmpty();
        }
    }
}
