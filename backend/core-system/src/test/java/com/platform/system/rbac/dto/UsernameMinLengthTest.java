package com.platform.system.rbac.dto;

import com.platform.system.platform.dto.TenantDto;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Keycloak refuses usernames shorter than 3 characters, so both create requests must name that field. */
class UsernameMinLengthTest {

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

    private static UserDto.CreateRequest user(String username) {
        return new UserDto.CreateRequest(username, null, "zl@example.com", "ZL", null, 1,
                UserDto.ProvisionMode.INVITE);
    }

    private static TenantDto.CreateRequest tenant(String adminUsername) {
        return new TenantDto.CreateRequest("acme", "Acme", "li@example.com", adminUsername);
    }

    @Test
    void aNewUserNeedsAtLeastThreeCharacters() {
        assertThat(validator.validate(user("zl"))).extracting(v -> v.getPropertyPath().toString())
                .containsExactly("username");
        assertThat(validator.validate(user("zli"))).isEmpty();
    }

    @Test
    void anExplicitTenantAdminNameNeedsAtLeastThreeCharacters_butMayBeLeftOut() {
        assertThat(validator.validate(tenant("li"))).extracting(v -> v.getPropertyPath().toString())
                .containsExactly("adminUsername");
        assertThat(validator.validate(tenant("lin"))).isEmpty();
        assertThat(validator.validate(tenant(""))).isEmpty();
        assertThat(validator.validate(tenant(null))).isEmpty();
    }
}
