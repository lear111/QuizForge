package io.github.lear111.quizforge.auth.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RegistrationValidatorTest {

    private static final String PASSWORD = "a".repeat(15);

    @Test
    void normalizesOnlyTheOutermostUsernameWhitespaceAndChecksTheBounds() {
        assertThat(RegistrationValidator.validateCredentials("\u00a0Alice\u3000", PASSWORD).username())
                .isEqualTo("Alice");
        assertThat(RegistrationValidator.validateCredentials("a".repeat(2), PASSWORD).errors())
                .containsEntry("username", "LENGTH");
        assertThat(RegistrationValidator.validateCredentials("a".repeat(3), PASSWORD).errors()).isEmpty();
        assertThat(RegistrationValidator.validateCredentials("a".repeat(32), PASSWORD).errors()).isEmpty();
        assertThat(RegistrationValidator.validateCredentials("a".repeat(33), PASSWORD).errors())
                .containsEntry("username", "LENGTH");
        assertThat(RegistrationValidator.validateCredentials("Al ice", PASSWORD).errors())
                .containsEntry("username", "FORMAT");
        assertThat(RegistrationValidator.validateCredentials("名字Alice", PASSWORD).errors())
                .containsEntry("username", "FORMAT");
    }

    @Test
    void preservesPasswordWhitespaceAndCountsUnicodeCodePoints() {
        String fifteenCodePoints = " " + "😀".repeat(13) + " ";
        String maximum = "😀".repeat(128);
        assertThat(RegistrationValidator.validate("Alice", fifteenCodePoints, fifteenCodePoints).errors()).isEmpty();
        assertThat(RegistrationValidator.validate("Alice", maximum, maximum).errors()).isEmpty();
        assertThat(RegistrationValidator.validateCredentials("Alice", "😀".repeat(14)).errors())
                .containsEntry("password", "LENGTH");
        assertThat(RegistrationValidator.validateCredentials("Alice", "😀".repeat(129)).errors())
                .containsEntry("password", "LENGTH");
        assertThat(RegistrationValidator.validate("Alice", fifteenCodePoints, fifteenCodePoints.strip()).errors())
                .containsEntry("confirmPassword", "MISMATCH");
        assertThat(RegistrationValidator.validateCredentials("Alice", "\uD83D" + PASSWORD).errors())
                .containsEntry("password", "INVALID_CHARACTER");
    }
}
