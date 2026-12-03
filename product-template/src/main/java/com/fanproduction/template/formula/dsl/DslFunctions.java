package com.fanproduction.template.formula.dsl;

import com.fanproduction.template.formula.function.FormulaFunctions;

import java.util.List;

/**
 * Функции DSL 2.0 (US10.7.16): новые и старые имена в одном месте.
 * <p>
 * Покрывает функции пресетов: CONCAT, ROUND, MULTIPLY, SUBTRACT, ADD,
 * DIVIDE, FLOOR, CEIL, UPPER, LOWER, TRIM, FORMAT_NUMBER, IF, EQUALS,
 * NOT_EQUALS, GREATER, LESS, AND, OR, NOT, EMPTY, NOT_EMPTY, DEFAULT,
 * COALESCE, FIELD и новую PAD.
 */
public final class DslFunctions {

    private DslFunctions() {
    }

    public static String invoke(String name, List<String> args, Dsl.FieldResolver fields) {
        return switch (name.toUpperCase()) {
            case "FIELD" -> fields.resolve(arg(args, 0));
            case "PAD" -> pad(arg(args, 0), arg(args, 1), args.size() > 2 ? arg(args, 2) : "0");
            case "CONCAT" -> String.join("", args);
            case "ADD" -> number(args, 0, 1);
            case "SUBTRACT" -> numberText(num(arg(args, 0)) - num(arg(args, 1)));
            case "MULTIPLY" -> numberText(num(arg(args, 0)) * num(arg(args, 1)));
            case "DIVIDE" -> numberText(num(arg(args, 0)) / num(arg(args, 1)));
            case "ROUND" -> numberText(Math.rint(num(arg(args, 0))));
            case "FLOOR" -> numberText(Math.floor(num(arg(args, 0))));
            case "CEIL" -> numberText(Math.ceil(num(arg(args, 0))));
            case "UPPER" -> arg(args, 0).toUpperCase();
            case "LOWER" -> arg(args, 0).toLowerCase();
            case "TRIM" -> arg(args, 0).trim();
            case "FORMAT_NUMBER" -> FormulaFunctions.formatNumber(num(arg(args, 0)));
            case "IF" -> truthy(arg(args, 0)) ? arg(args, 1) : arg(args, 2);
            case "EQUALS" -> bool(FormulaFunctions.valuesEqual(arg(args, 0), arg(args, 1)));
            case "NOT_EQUALS" -> bool(!FormulaFunctions.valuesEqual(arg(args, 0), arg(args, 1)));
            case "GREATER" -> bool(num(arg(args, 0)) > num(arg(args, 1)));
            case "LESS" -> bool(num(arg(args, 0)) < num(arg(args, 1)));
            case "AND" -> bool(args.stream().allMatch(DslFunctions::truthy));
            case "OR" -> bool(args.stream().anyMatch(DslFunctions::truthy));
            case "NOT" -> bool(!truthy(arg(args, 0)));
            case "EMPTY" -> bool(isEmpty(arg(args, 0)));
            case "NOT_EMPTY" -> bool(!isEmpty(arg(args, 0)));
            case "DEFAULT" -> isEmpty(arg(args, 0)) ? arg(args, 1) : arg(args, 0);
            case "COALESCE" -> args.stream().filter(a -> !isEmpty(a)).findFirst().orElse("");
            default -> throw new IllegalArgumentException("неизвестная функция " + name);
        };
    }

    private static String number(List<String> args, int a, int b) {
        return numberText(num(arg(args, a)) + num(arg(args, b)));
    }

    static String pad(String value, String widthText, String fill) {
        int width = (int) num(widthText);
        String pad = fill == null || fill.isEmpty() ? "0" : fill;
        StringBuilder sb = new StringBuilder();
        while (sb.length() + value.length() < width) {
            sb.append(pad);
        }
        return sb + value;
    }

    static String arg(List<String> args, int index) {
        return index < args.size() && args.get(index) != null ? args.get(index) : "";
    }

    static double num(String value) {
        if (value == null || value.isBlank()) {
            return 0;
        }
        return Double.parseDouble(value.trim().replace(',', '.'));
    }

    static boolean truthy(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        String v = value.trim();
        if (v.equalsIgnoreCase("false")) {
            return false;
        }
        try {
            return num(v) != 0;
        } catch (NumberFormatException e) {
            return true;
        }
    }

    static boolean isEmpty(String value) {
        return value == null || value.trim().isEmpty();
    }

    static String bool(boolean value) {
        return value ? "1" : "0";
    }

    /** Целые без «.0», дробные с запятой. */
    static String numberText(double value) {
        if (value == Math.rint(value) && !Double.isInfinite(value)) {
            return String.valueOf((long) value);
        }
        return String.valueOf(value).replace('.', ',');
    }
}
