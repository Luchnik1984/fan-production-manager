package com.fanproduction.gui.help;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** US10.9: справочник функций должен соответствовать реестру DslFunctions. */
class HelpFunctionsCoverageTest {

    /** Имена из switch в DslFunctions (кроме FIELD — это обращение к полю). */
    private static final List<String> REGISTRY = List.of(
            "PAD", "CONCAT", "ADD", "SUBTRACT", "MULTIPLY", "DIVIDE", "ROUND", "FLOOR", "CEIL",
            "UPPER", "LOWER", "TRIM", "FORMAT_NUMBER", "IF", "EQUALS", "NOT_EQUALS", "GREATER",
            "LESS", "AND", "OR", "NOT", "EMPTY", "NOT_EMPTY", "DEFAULT", "COALESCE");

    @Test
    void everyRegistryFunctionIsDocumentedAndNoPhantoms() throws Exception {
        String md;
        try (InputStream in = HelpFunctionsCoverageTest.class
                .getResourceAsStream("/help/templates.field-editor.functions.md")) {
            assertThat(in).isNotNull();
            md = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        for (String fn : REGISTRY) {
            assertThat(md).as("описание функции " + fn).contains(fn + "(");
        }
        assertThat(md).as("MAP не существует в DslFunctions").doesNotContain("MAP(");
    }
}
