package com.fanproduction.gui.util;

/**
 * Нормализация чисел в значениях полей (US10.7.14).
 * <p>
 * Из сохранённых карточек приходят строки вида {@code "1109.0"}, и они
 * попадают в формулы и маркировку. Целые числа должны выглядеть как
 * {@code "1109"}; дробные ({@code "0.03"}) не меняются.
 */
public final class NumberTextNormalizer {

    private NumberTextNormalizer() {
    }

    /**
     * @param value значение поля
     * @return строка без «.0» для целых чисел, иначе исходное значение
     */
    public static Object normalize(Object value) {
        if (value instanceof Number number) {
            double d = number.doubleValue();
            if (d == Math.floor(d) && !Double.isInfinite(d)) {
                return String.valueOf((long) d);
            }
            return value;
        }
        if (value instanceof String text && text.matches("-?\\d+\\.0+")) {
            return text.substring(0, text.indexOf('.'));
        }
        return value;
    }
}
