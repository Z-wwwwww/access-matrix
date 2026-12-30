package com.platform.core.infrastructure.security;

import com.platform.core.common.error.BusinessException;
import com.platform.core.common.error.ErrorCode;
import com.platform.core.infrastructure.config.properties.AppSecurityProperties;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/** The policy must refuse exactly what BCrypt cannot encode: more than 72 UTF-8 bytes. */
class PasswordPolicyServiceTest {

    private static final String ASCII_72 = "Aa1!" + "x".repeat(68);
    private static final String CHINESE_70 = "Aa1!" + "密".repeat(22);   // 26 characters, 70 bytes
    private static final String CHINESE_73 = "Aa1!" + "密".repeat(23);   // 27 characters, 73 bytes

    private final PasswordPolicyService policy = new PasswordPolicyService(
            new AppSecurityProperties(null, null, null, null, null, null), mock(HibpClient.class));
    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder(4);

    @Test
    void whatThePolicyAcceptsBCryptCanEncode() {
        for (String password : new String[]{ASCII_72, CHINESE_70}) {
            assertThatCode(() -> policy.validate(password)).doesNotThrowAnyException();
            assertThat(bcrypt.matches(password, bcrypt.encode(password))).isTrue();
        }
    }

    @Test
    void overSeventyTwoBytesIsRefusedWithATranslatableMessage() {
        for (String password : new String[]{ASCII_72 + "x", CHINESE_73, "Aa1!" + "x".repeat(200)}) {
            assertThatThrownBy(() -> bcrypt.encode(password)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> policy.validate(password))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.VALIDATION_FAILED))
                    .hasMessage("error.password.tooLong");
        }
    }
}
