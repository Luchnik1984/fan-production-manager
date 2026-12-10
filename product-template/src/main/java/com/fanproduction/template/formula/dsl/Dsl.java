package com.fanproduction.template.formula.dsl;

import java.util.ArrayList;
import java.util.List;

/**
 * Вычисление формул DSL 2.0 (US10.7.16).
 * <p>
 * Поддерживает инфиксные операторы, конкатенацию {@code &}, сравнения,
 * тернарный {@code ? :}, имена полей и вызовы функций.
 * <p>
 * Пример: {@code "AW-" & size & "Z"} или
 * {@code bladeCount > 3 ? "много" : "мало"}.
 */
public final class Dsl {

    /** Доступ к значению поля по имени. */
    @FunctionalInterface
    public interface FieldResolver {
        /** @return значение либо {@code null}, если поле пусто */
        String resolve(String name);
    }

    /** Вызов функции: имя и уже вычисленные аргументы. */
    @FunctionalInterface
    public interface FunctionInvoker {
        String invoke(String name, List<String> args);
    }

    private Dsl() {
    }

    /**
     * Вычисляет формулу.
     *
     * @param formula  текст формулы
     * @param fields   значения полей
     * @param functions функции (ROUND, PAD и т.д.)
     * @return строковый результат
     */
    /**
     * Проверяет формулу без вычисления (US10.8): нужна валидации шаблона.
     *
     * @throws DslException если формула не разбирается
     */
    public static void validate(String formula) {
        new Parser(new Lexer(formula).tokenize()).parseAll();
    }
    public static String evaluate(String formula, FieldResolver fields, FunctionInvoker functions) {
        Expr expr = new Parser(new Lexer(formula).tokenize()).parseAll();
        return Evaluator.eval(expr, fields, functions);
    }

    // ======================= AST =======================

    sealed interface Expr permits Num, Str, Field, Call, Unary, Binary, Ternary, MapLit {
    }

    record Num(double value) implements Expr {
    }

    record Str(String value) implements Expr {
    }

    record Field(String name) implements Expr {
    }

    record Call(String name, List<Expr> args) implements Expr {
    }

    record Unary(String op, Expr operand) implements Expr {
    }

    record Binary(String op, Expr left, Expr right) implements Expr {
    }

    record Ternary(Expr condition, Expr whenTrue, Expr whenFalse) implements Expr {
    }

    /** Литерал словаря для MAP: {380: 'D', 220: 'E'}. */
    record MapLit(List<Expr> keys, List<Expr> values) implements Expr {
    }

    // ======================= ПАРСЕР =======================

    static final class Parser {
        private final List<Lexer.Token> tokens;
        private int index;

        Parser(List<Lexer.Token> tokens) {
            this.tokens = tokens;
        }

        Expr parseAll() {
            Expr expr = parseTernary();
            if (current().type() != Lexer.Type.EOF) {
                throw new DslException("Лишний текст «" + current().text() + "»", current().pos());
            }
            return expr;
        }

        private Expr parseTernary() {
            Expr condition = parseConcat();
            if (current().type() == Lexer.Type.QUESTION) {
                consume();
                Expr whenTrue = parseTernary();
                expectOp(":");
                Expr whenFalse = parseTernary();
                return new Ternary(condition, whenTrue, whenFalse);
            }
            return condition;
        }

        private Expr parseConcat() {
            Expr left = parseComparison();
            while (isOp("&")) {
                consume();
                left = new Binary("&", left, parseComparison());
            }
            return left;
        }

        private Expr parseComparison() {
            Expr left = parseAdditive();
            while (current().type() == Lexer.Type.OP && isComparison(current().text())) {
                String op = current().text();
                consume();
                left = new Binary(op, left, parseAdditive());
            }
            return left;
        }

        private Expr parseAdditive() {
            Expr left = parseMultiplicative();
            while (isOp("+") || isOp("-")) {
                String op = current().text();
                consume();
                left = new Binary(op, left, parseMultiplicative());
            }
            return left;
        }

        private Expr parseMultiplicative() {
            Expr left = parseUnary();
            while (isOp("*") || isOp("/")) {
                String op = current().text();
                consume();
                left = new Binary(op, left, parseUnary());
            }
            return left;
        }

        private Expr parseUnary() {
            if (isOp("-")) {
                consume();
                return new Unary("-", parseUnary());
            }
            return parsePrimary();
        }

        private Expr parsePrimary() {
            Lexer.Token token = current();
            switch (token.type()) {
                case NUMBER -> {
                    consume();
                    return new Num(parseNumber(token.text(), token.pos()));
                }
                case STRING -> {
                    consume();
                    return new Str(token.text());
                }
                case IDENT -> {
                    consume();
                    if (current().type() == Lexer.Type.LPAREN) {
                        consume();
                        List<Expr> args = new ArrayList<>();
                        if (current().type() != Lexer.Type.RPAREN) {
                            args.add(parseTernary());
                            while (current().type() == Lexer.Type.COMMA) {
                                consume();
                                args.add(parseTernary());
                            }
                        }
                        if (current().type() != Lexer.Type.RPAREN) {
                            throw new DslException("Ожидалась «)»", current().pos());
                        }
                        consume();
                        return new Call(token.text(), args);
                    }
                    return new Field(token.text());
                }
                case LBRACE -> {
                    consume();
                    List<Expr> keys = new ArrayList<>();
                    List<Expr> values = new ArrayList<>();
                    if (current().type() != Lexer.Type.RBRACE) {
                        parsePair(keys, values);
                        while (current().type() == Lexer.Type.COMMA) {
                            consume();
                            parsePair(keys, values);
                        }
                    }
                    if (current().type() != Lexer.Type.RBRACE) {
                        throw new DslException("Ожидалась «}»", current().pos());
                    }
                    consume();
                    return new MapLit(keys, values);
                }
                case LPAREN -> {
                    consume();
                    Expr inner = parseTernary();
                    if (current().type() != Lexer.Type.RPAREN) {
                        throw new DslException("Ожидалась «)»", current().pos());
                    }
                    consume();
                    return inner;
                }
                default -> throw new DslException("Ожидалось выражение", token.pos());
            }
        }

        private static double parseNumber(String text, int pos) {
            try {
                return Double.parseDouble(text.replace(',', '.'));
            } catch (NumberFormatException e) {
                throw new DslException("Некорректное число «" + text + "»", pos);
            }
        }

        private void parsePair(List<Expr> keys, List<Expr> values) {
            keys.add(parseTernary());
            if (current().type() != Lexer.Type.COLON) {
                throw new DslException("Ожидалась «:» в словаре", current().pos());
            }
            consume();
            values.add(parseTernary());
        }

        private static boolean isComparison(String op) {
            return List.of(">", "<", ">=", "<=", "=", "<>").contains(op);
        }

        private Lexer.Token current() {
            return tokens.get(Math.min(index, tokens.size() - 1));
        }

        private void consume() {
            index++;
        }

        private boolean isOp(String text) {
            return current().type() == Lexer.Type.OP && current().text().equals(text);
        }

        private void expectOp(String text) {
            if (current().type() == Lexer.Type.COLON && text.equals(":")) {
                consume();
                return;
            }
            if (current().type() == Lexer.Type.OP && current().text().equals(text)) {
                consume();
                return;
            }
            throw new DslException("Ожидалось «" + text + "»", current().pos());
        }
    }

    // ======================= ВЫЧИСЛЕНИЕ =======================

    static final class Evaluator {

        private Evaluator() {
        }

        static String eval(Expr expr, FieldResolver fields, FunctionInvoker functions) {
            if (expr instanceof Num n) {
                return format(n.value());
            }
            if (expr instanceof Str s) {
                return s.value();
            }
            if (expr instanceof Field f) {
                return nullToEmpty(fields.resolve(f.name()));
            }
            if (expr instanceof Unary u) {
                return format(-number(eval(u.operand(), fields, functions)));
            }
            if (expr instanceof Binary b) {
                return binary(b, fields, functions);
            }
            if (expr instanceof Ternary t) {
                return truthy(eval(t.condition(), fields, functions))
                        ? eval(t.whenTrue(), fields, functions)
                        : eval(t.whenFalse(), fields, functions);
            }
            if (expr instanceof Call c) {
                return functions.invoke(c.name(), c.args().stream()
                        .map(a -> nullToEmpty(eval(a, fields, functions)))
                        .toList());
            }
            throw new DslException("Неизвестное выражение", 0);
        }

        private static String binary(Binary b, FieldResolver fields, FunctionInvoker functions) {
            String left = eval(b.left(), fields, functions);
            String right = eval(b.right(), fields, functions);
            return switch (b.op()) {
                case "&" -> joinValue(left) + joinValue(right);
                case "+" -> format(number(left) + number(right));
                case "-" -> format(number(left) - number(right));
                case "*" -> format(number(left) * number(right));
                case "/" -> format(number(left) / number(right));
                case ">" -> bool(number(left) > number(right));
                case "<" -> bool(number(left) < number(right));
                case ">=" -> bool(number(left) >= number(right));
                case "<=" -> bool(number(left) <= number(right));
                case "=" -> bool(equalsValues(left, right));
                case "<>" -> bool(!equalsValues(left, right));
                default -> throw new DslException("Неизвестный оператор «" + b.op() + "»", 0);
            };
        }

        private static boolean equalsValues(String left, String right) {
            String a = nullToEmpty(left).trim();
            String b = nullToEmpty(right).trim();
            try {
                return number(a) == number(b);
            } catch (NumberFormatException e) {
                return a.equals(b);
            }
        }

        private static double number(String value) {
            if (value == null || value.isBlank()) {
                return 0;
            }
            return Double.parseDouble(value.trim().replace(',', '.'));
        }

        private static boolean truthy(String value) {
            if (value == null || value.isBlank()) {
                return false;
            }
            String v = value.trim();
            if (v.equalsIgnoreCase("false")) {
                return false;
            }
            try {
                return number(v) != 0;
            } catch (NumberFormatException e) {
                return true;
            }
        }

        private static String bool(boolean value) {
            return value ? "1" : "0";
        }

        /** Целые — без «.0», дробные — с запятой. */
        static String format(double value) {
            if (value == Math.rint(value) && !Double.isInfinite(value)) {
                return String.valueOf((long) value);
            }
            return String.valueOf(value).replace('.', ',');
        }

        private static String nullToEmpty(String value) {
            return value == null ? "" : value;
        }

        /** Значение для конкатенации: числа печатаем по правилам формул. */
        private static String joinValue(String value) {
            String text = nullToEmpty(value);
            if (text.isBlank()) {
                return "";
            }
            try {
                return format(number(text));
            } catch (NumberFormatException e) {
                return text;
            }
        }
    }
}
