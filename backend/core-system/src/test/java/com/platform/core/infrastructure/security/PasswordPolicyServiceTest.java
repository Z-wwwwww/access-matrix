package com.platform.core.infrastructure.security;

import com.platform.core.common.error.BusinessException;
import com.platform.core.common.error.ErrorCode;
import com.platform.core.infrastructure.config.properties.AppSecurityProperties;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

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

    @Test
    void aLeakedPasswordAndAnUnreachableCheckGetDifferentMessages() {
        assertRefused(HibpClient.Result.BREACHED, ErrorCode.VALIDATION_FAILED, "error.password.breached");
        assertRefused(HibpClient.Result.UNAVAILABLE, ErrorCode.EXTERNAL_SERVICE_ERROR, "error.password.checkUnavailable");
    }

    @Test
    void failOpenLetsAnUnreachableCheckPassButNotALeakedPassword() {
        assertThatCode(() -> withBreachCheck(HibpClient.Result.UNAVAILABLE, true).validate(ASCII_72))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> withBreachCheck(HibpClient.Result.BREACHED, true).validate(ASCII_72))
                .hasMessage("error.password.breached");
    }

    private static void assertRefused(HibpClient.Result result, ErrorCode code, String message) {
        assertThatThrownBy(() -> withBreachCheck(result, false).validate(ASCII_72))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.errorCode()).isEqualTo(code))
                .hasMessage(message);
    }

    private static PasswordPolicyService withBreachCheck(HibpClient.Result result, boolean failOpen) {
        HibpClient hibp = mock(HibpClient.class);
        when(hibp.check(ASCII_72)).thenReturn(result);
        return new PasswordPolicyService(new AppSecurityProperties(null, null, null, null,
                new AppSecurityProperties.PasswordPolicy(8, 128, true, true, true, true,
                        true, "http://unused", Duration.ofSeconds(1), failOpen), null), hibp);
    }
}
