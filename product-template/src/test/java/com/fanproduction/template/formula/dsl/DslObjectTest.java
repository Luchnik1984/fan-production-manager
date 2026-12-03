package com.fanproduction.template.formula.dsl;

import com.fanproduction.template.formula.function.FormulaFunctions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Типизированный вычислитель DSL 2.0 (US10.7.16).
 */
class DslObjectTest {

    private final FormulaFunctions functions = new FormulaFunctions();

    DslObjectTest() {
        functions.init();
    }

    private String eval(String formula) {
        Map<String, Object> values = Map.of("size", 560.0, "trim", 2.0, "count", 9.0, "material", "PAG");
        Object result = DslObject.evaluate(formula, values::get, functions);
        return result == null ? null : FormulaFunctions.toStringValue(result);
    }

    @Test
    @DisplayName("старый синтаксис FIELD() и функции реестра работают")
    void legacySyntax() {
        assertThat(eval("FIELD('size')")).isEqualTo("560");
        assertThat(eval("ROUND(MULTIPLY(FIELD('size'), SUBTRACT(100, FIELD('trim'))))")).isEqualTo("54880");
    }

    @Test
    @DisplayName("новый синтаксис: инфикс, &, имена полей")
    void newSyntax() {
        assertThat(eval("size * (100 - trim)")).isEqualTo("54880");
        assertThat(eval("\"AW-\" & count & \"Z\"")).isEqualTo("AW-9Z");
    }

    @Test
    @DisplayName("тернарный оператор")
    void ternary() {
        assertThat(eval("count > 3 ? \"много\" : \"мало\"")).isEqualTo("много");
    }
}
