package com.fanproduction.template.formula.dsl;

import com.fanproduction.template.formula.function.FormulaFunctions;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Вычислитель DSL 2.0 с типизированными значениями (US10.7.16, шаг B).
 * <p>
 * В отличие от {@link Dsl} не превращает значения в строки: поля отдаются
 * как есть ({@code Double}, {@code String}), а функции вызываются через
 * существующий реестр {@link FormulaFunctions}. За счёт этого {@code ROUND},
 * {@code IF}, {@code MAP} ведут себя ровно так же, как в прежнем движке —
 * это те же реализации.
 */
public final class DslObject {

    private DslObject() {
    }

    /**
     * @param formula   текст формулы
     * @param fields    значения полей как есть
     * @param functions реестр функций
     * @return результат вычисления (может быть {@code null})
     */
    public static Object evaluate(String formula,
                                  Function<String, Object> fields,
                                  FormulaFunctions functions) {
        Dsl.Expr expr = new Dsl.Parser(new Lexer(formula).tokenize()).parseAll();
        return eval(expr, fields, functions);
    }

    private static Object eval(Dsl.Expr expr,
                               Function<String, Object> fields,
                               FormulaFunctions functions) {
        if (expr instanceof Dsl.Num n) {
            return n.value();
        }
        if (expr instanceof Dsl.Str s) {
            return s.value();
        }
        if (expr instanceof Dsl.Field f) {
            // true/false — литералы, а не имена полей
            if ("true".equalsIgnoreCase(f.name())) {
                return Boolean.TRUE;
            }
            if ("false".equalsIgnoreCase(f.name())) {
                return Boolean.FALSE;
            }
            return fields.apply(f.name());
        }
        if (expr instanceof Dsl.Unary u) {
            Double value = FormulaFunctions.toNumber(eval(u.operand(), fields, functions));
            return value == null ? null : -value;
        }
        if (expr instanceof Dsl.Binary b) {
            return binary(b, fields, functions);
        }
        if (expr instanceof Dsl.Ternary t) {
            Boolean condition = FormulaFunctions.toBoolean(eval(t.condition(), fields, functions));
            return Boolean.TRUE.equals(condition)
                    ? eval(t.whenTrue(), fields, functions)
                    : eval(t.whenFalse(), fields, functions);
        }
        if (expr instanceof Dsl.MapLit map) {
            java.util.LinkedHashMap<String, Object> result = new java.util.LinkedHashMap<>();
            for (int i = 0; i < map.keys().size(); i++) {
                Object key = eval(map.keys().get(i), fields, functions);
                result.put(FormulaFunctions.toStringValue(key), eval(map.values().get(i), fields, functions));
            }
            return result;
        }
        if (expr instanceof Dsl.Call c) {
            // FIELD('key') — не функция реестра, а обращение к полю
            if ("FIELD".equalsIgnoreCase(c.name()) && c.args().size() == 1) {
                return fields.apply(String.valueOf(eval(c.args().get(0), fields, functions)));
            }
            List<Object> args = new ArrayList<>();
            for (Dsl.Expr arg : c.args()) {
                args.add(eval(arg, fields, functions));
            }
            return functions.call(c.name(), args);
        }
        throw new DslException("Неизвестное выражение", 0);
    }

    /** null печатаем пустой строкой, а не «null». */
    private static String text(Object value) {
        return value == null ? "" : FormulaFunctions.toStringValue(value);
    }

    private static Object binary(Dsl.Binary b,
                                 Function<String, Object> fields,
                                 FormulaFunctions functions) {
        if ("&".equals(b.op())) {
            Object left = eval(b.left(), fields, functions);
            Object right = eval(b.right(), fields, functions);
            return text(left) + text(right);
        }

        Object leftValue = eval(b.left(), fields, functions);
        Object rightValue = eval(b.right(), fields, functions);
        Double left = FormulaFunctions.toNumber(leftValue);
        Double right = FormulaFunctions.toNumber(rightValue);

        return switch (b.op()) {
            case "+" -> left == null || right == null ? null : left + right;
            case "-" -> left == null || right == null ? null : left - right;
            case "*" -> left == null || right == null ? null : left * right;
            case "/" -> left == null || right == null ? null : left / right;
            case ">" -> left != null && right != null && left > right;
            case "<" -> left != null && right != null && left < right;
            case ">=" -> left != null && right != null && left >= right;
            case "<=" -> left != null && right != null && left <= right;
            case "=" -> FormulaFunctions.valuesEqual(leftValue, rightValue);
            case "<>" -> !FormulaFunctions.valuesEqual(leftValue, rightValue);
            default -> throw new DslException("Неизвестный оператор «" + b.op() + "»", 0);
        };
    }
}
