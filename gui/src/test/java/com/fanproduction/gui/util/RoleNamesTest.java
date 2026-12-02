package com.fanproduction.gui.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Сравнение ролей компонентов (US10.7.13).
 */
class RoleNamesTest {

    @Test
    @DisplayName("«Лопасть» и «Лопасть рабочего колеса» — одна роль")
    void bladeRolesMatch() {
        assertThat(RoleNames.matches("Лопасть", "Лопа" + "тка рабочего колеса")).isTrue();
    }

    @Test
    @DisplayName("старое «Лопасть рабочего колеса» тоже совпадает")
    void oldBladeRoleMatches() {
        assertThat(RoleNames.matches("Лопасть", "Лопасть рабочего колеса")).isTrue();
    }

    @Test
    @DisplayName("разные роли не совпадают")
    void differentRolesDoNotMatch() {
        assertThat(RoleNames.matches("Лопасть", "Ступица")).isFalse();
        assertThat(RoleNames.matches("Ступица", "Установочная ступица")).isFalse();
    }

    @Test
    @DisplayName("пустые роли не совпадают")
    void emptyRolesDoNotMatch() {
        assertThat(RoleNames.matches(null, "Лопасть")).isFalse();
        assertThat(RoleNames.matches("  ", "  ")).isFalse();
    }
}
