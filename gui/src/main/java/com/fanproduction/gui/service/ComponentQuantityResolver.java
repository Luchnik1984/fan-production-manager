package com.fanproduction.gui.service;

import java.util.OptionalDouble;
import java.util.function.Function;

/**
 * Определение количества компонента по полю карточки (US10.7.5f).
 * <p>
 * Компонент, выбранный в поле {@code bladeComponentId}, должен попасть
 * во вкладку «Компоненты» с количеством из поля {@code bladeCount},
 * а не с жёсткой единицей.
 * <p>
 * Соглашение об именах: {@code <база>ComponentId} → {@code <база>Count}.
 * Например, {@code bladeComponentId} → {@code bladeCount}.
 * Если поля с количеством нет — количество равно 1.
 */
public final class ComponentQuantityResolver {

    private static final String SUFFIX = "ComponentId";
    private static final double DEFAULT_QUANTITY = 1.0;

    private ComponentQuantityResolver() {
    }

    /**
     * @param selectableKey ключ поля выбора компонента
     * @param valueLookup   доступ к значению поля карточки по ключу
     * @return количество компонента (не меньше 1)
     */
    public static double resolve(String selectableKey, Function<String, Object> valueLookup) {
        String quantityKey = quantityKeyFor(selectableKey);
        if (quantityKey == null || valueLookup == null) {
            return DEFAULT_QUANTITY;
        }
        Object value = valueLookup.apply(quantityKey);
        return parsePositive(value);
    }

    /** Ключ поля с количеством для поля выбора компонента либо {@code null}. */
    public static String quantityKeyFor(String selectableKey) {
        if (selectableKey == null || !selectableKey.endsWith(SUFFIX)) {
            return null;
        }
        String base = selectableKey.substring(0, selectableKey.length() - SUFFIX.length());
        if (base.isEmpty()) {
            return null;
        }
        return base + "Count";
    }

    private static double parsePositive(Object value) {
        if (value == null) {
            return DEFAULT_QUANTITY;
        }
        try {
            double parsed = Double.parseDouble(String.valueOf(value).trim().replace(',', '.'));
            return parsed > 0 ? parsed : DEFAULT_QUANTITY;
        } catch (NumberFormatException e) {
            return DEFAULT_QUANTITY;
        }
    }
}
