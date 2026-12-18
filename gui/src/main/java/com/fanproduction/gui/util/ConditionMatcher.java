package com.fanproduction.gui.util;

import com.fanproduction.gui.dto.config.ConditionDto;

import java.util.List;
import java.util.Map;

/**
 * Проверка условий видимости/обязательности полей (US10.8).
 * <p>
 * Используется просмотром карточки, чтобы не показывать поля, скрытые
 * в форме (например, «Количество полюсов» при EC-двигателе).
 */
public final class ConditionMatcher {

    private ConditionMatcher() {
    }

    /** Выполняется ли условие при текущих значениях полей. */
    public static boolean matches(ConditionDto condition, Map<String, Object> values) {
        if (condition == null) {
            return true;
        }
        String field = condition.getField();
        if (field == null || field.isBlank()) {
            return true;
        }
        Object actual = values == null ? null : values.get(field);
        String operator = condition.getOperator() == null ? "" : condition.getOperator().toUpperCase();

        return switch (operator) {
            case "EQUALS" -> valuesEqual(actual, condition.getValue());
            case "NOT_EQUALS" -> !valuesEqual(actual, condition.getValue());
            case "EMPTY" -> isEmpty(actual);
            case "NOT_EMPTY" -> !isEmpty(actual);
            case "IN" -> inList(actual, condition.getValues());
            default -> true;
        };
    }

    private static boolean valuesEqual(Object actual, Object expected) {
        if (actual == null || expected == null) {
            return actual == null && expected == null;
        }
        String a = String.valueOf(actual).trim();
        String b = String.valueOf(expected).trim();
        if (a.equalsIgnoreCase(b)) {
            return true;
        }
        try {
            return Double.parseDouble(a.replace(',', '.')) == Double.parseDouble(b.replace(',', '.'));
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static boolean inList(Object actual, List<Object> expected) {
        if (expected == null) {
            return false;
        }
        return expected.stream().anyMatch(item -> valuesEqual(actual, item));
    }

    private static boolean isEmpty(Object value) {
        if (value == null) {
            return true;
        }
        if (value instanceof Boolean bool) {
            return !bool;
        }
        return String.valueOf(value).trim().isEmpty();
    }
}
