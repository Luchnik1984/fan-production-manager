package com.fanproduction.template.formula.dsl;

/**
 * Ошибка формулы DSL 2.0 с позицией (US10.7.16).
 */
public class DslException extends RuntimeException {

    private final int position;

    public DslException(String message, int position) {
        super(message + " (позиция " + position + ")");
        this.position = position;
    }

    public int getPosition() {
        return position;
    }
}
