package com.fanproduction.gui.util;

/**
 * Сравнение ролей компонентов (US10.7.13).
 * <p>
 * Роль приходит из разных источников: из шаблона («Лопасть»), из данных
 * компонента («Лопасть рабочего колеса») и из старых карточек («Лопатка
 * рабочего колеса»). Сравниваем по первому слову без учёта регистра,
 * чтобы «лопасть» и «Лопасть рабочего колеса» считались одной ролью.
 */
public final class RoleNames {

    private RoleNames() {
    }

    /** Первое слово роли в нижнем регистре либо {@code null}. */
    public static String normalize(String role) {
        if (role == null) {
            return null;
        }
        String trimmed = role.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        int space = trimmed.indexOf(' ');
        String first = space > 0 ? trimmed.substring(0, space) : trimmed;
        String lower = first.toLowerCase();
        // «Лопатка» и «Лопасть» — одна сущность
        if (lower.startsWith("лопатк")) {
            return "лопасть";
        }
        return lower;
    }

    /** Совпадают ли роли по нормализованному первому слову. */
    public static boolean matches(String left, String right) {
        String a = normalize(left);
        String b = normalize(right);
        return a != null && a.equals(b);
    }
}
