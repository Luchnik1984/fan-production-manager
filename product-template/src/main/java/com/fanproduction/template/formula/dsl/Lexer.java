package com.fanproduction.template.formula.dsl;

import java.util.ArrayList;
import java.util.List;

/**
 * Лексер формул DSL 2.0 (US10.7.16).
 * <p>
 * Понимает числа (целые и с запятой/точкой), строки в кавычках, имена полей
 * и функций, операторы {@code + - * / & > < >= <= = <>}, тернарный
 * {@code ? :}, скобки и запятые.
 */
public final class Lexer {

    public enum Type { NUMBER, STRING, IDENT, OP, LPAREN, RPAREN, LBRACE, RBRACE, COMMA, QUESTION, COLON, EOF }

    public record Token(Type type, String text, int pos) {
        @Override
        public String toString() {
            return type + "(" + text + ")@" + pos;
        }
    }

    private final String src;
    private int pos;

    public Lexer(String src) {
        this.src = src == null ? "" : src;
    }

    public List<Token> tokenize() {
        List<Token> tokens = new ArrayList<>();
        while (true) {
            Token token = next();
            tokens.add(token);
            if (token.type() == Type.EOF) {
                return tokens;
            }
        }
    }

    private Token next() {
        skipSpaces();
        if (pos >= src.length()) {
            return new Token(Type.EOF, "", pos);
        }
        int start = pos;
        char c = src.charAt(pos);

        if (Character.isDigit(c)) {
            return number(start);
        }
        if (c == '\'' || c == '"') {
            return string(c, start);
        }
        if (Character.isLetter(c) || c == '_') {
            return ident(start);
        }

        pos++;
        return switch (c) {
            case '(' -> new Token(Type.LPAREN, "(", start);
            case ')' -> new Token(Type.RPAREN, ")", start);
            case ',' -> new Token(Type.COMMA, ",", start);
            case '?' -> new Token(Type.QUESTION, "?", start);
            case '{' -> new Token(Type.LBRACE, "{", start);
            case '}' -> new Token(Type.RBRACE, "}", start);
            case ':' -> new Token(Type.COLON, ":", start);
            case '+', '-', '*', '/', '&' -> new Token(Type.OP, String.valueOf(c), start);
            case '>', '<', '=' -> {
                if (pos < src.length() && src.charAt(pos) == '=') {
                    pos++;
                    yield new Token(Type.OP, c + "=", start);
                }
                if (c == '<' && pos < src.length() && src.charAt(pos) == '>') {
                    pos++;
                    yield new Token(Type.OP, "<>", start);
                }
                yield new Token(Type.OP, String.valueOf(c), start);
            }
            default -> throw new DslException("Недопустимый символ «" + c + "»", start);
        };
    }

    private Token number(int start) {
        while (pos < src.length() && Character.isDigit(src.charAt(pos))) {
            pos++;
        }
        // разделитель дробной части — только если за ним цифра,
        // иначе запятая остаётся разделителем аргументов
        if (pos + 1 < src.length()
                && (src.charAt(pos) == '.' || src.charAt(pos) == ',')
                && Character.isDigit(src.charAt(pos + 1))) {
            pos++;
            while (pos < src.length() && Character.isDigit(src.charAt(pos))) {
                pos++;
            }
        }
        return new Token(Type.NUMBER, src.substring(start, pos), start);
    }

    private Token string(char quote, int start) {
        pos++;
        StringBuilder sb = new StringBuilder();
        while (pos < src.length() && src.charAt(pos) != quote) {
            sb.append(src.charAt(pos++));
        }
        if (pos >= src.length()) {
            throw new DslException("Не закрыта кавычка", start);
        }
        pos++;
        return new Token(Type.STRING, sb.toString(), start);
    }

    private Token ident(int start) {
        while (pos < src.length()
                && (Character.isLetterOrDigit(src.charAt(pos)) || src.charAt(pos) == '_')) {
            pos++;
        }
        return new Token(Type.IDENT, src.substring(start, pos), start);
    }

    private void skipSpaces() {
        while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) {
            pos++;
        }
    }
}
