package com.fanproduction.template.formula.dsl;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * DSL 2.0: инфикс, конкатенация, тернарный оператор, имена полей (US10.7.16).
 */
class DslTest {

    private static final Map<String, String> FIELDS = Map.of(
            "size", "5.6",
            "trimCoefficient", "2",
            "bladeCount", "9",
            "wheelSeries", "AW-9Z",
            "material", "PAG");

    private static String eval(String formula) {
        return Dsl.evaluate(formula,
                name -> FIELDS.get(name),
                DslTest::callFunction);
    }

    /** Мини-набор функций для теста. */
    private static String callFunction(String name, List<String> args) {
        return switch (name) {
            case "ROUND" -> String.valueOf(Math.round(Double.parseDouble(args.get(0).replace(',', '.'))));
            case "PAD" -> {
                String fill = args.size() > 2 ? args.get(2) : "0";
                int width = Integer.parseInt(args.get(1));
                StringBuilder sb = new StringBuilder();
                while (sb.length() + args.get(0).length() < width) {
                    sb.append(fill);
                }
                yield sb + args.get(0);
            }
            default -> throw new IllegalArgumentException("неизвестная функция " + name);
        };
    }

    @Test
    @DisplayName("приоритеты и скобки")
    void precedence() {
        assertThat(eval("2 + 3 * 4")).isEqualTo("14");
        assertThat(eval("(2 + 3) * 4")).isEqualTo("20");
        assertThat(eval("10 - 2 - 3")).isEqualTo("5");
    }

    @Test
    @DisplayName("унарный минус")
    void unaryMinus() {
        assertThat(eval("-5 + 10")).isEqualTo("5");
        assertThat(eval("-(2 + 3)")).isEqualTo("-5");
    }

    @Test
    @DisplayName("имена полей без FIELD()")
    void fieldNames() {
        assertThat(eval("size * 100")).isEqualTo("560");
        assertThat(eval("ROUND(size * (100 - trimCoefficient))")).isEqualTo("549");
    }

    @Test
    @DisplayName("конкатенация & с числами и строками")
    void concat() {
        assertThat(eval("\"AW-\" & 9 & \"Z\"")).isEqualTo("AW-9Z");
        assertThat(eval("wheelSeries & \"(\" & size & \")\"")).isEqualTo("AW-9Z(5,6)");
    }

    @Test
    @DisplayName("сравнение и тернарный оператор")
    void ternary() {
        assertThat(eval("bladeCount > 3 ? \"много\" : \"мало\"")).isEqualTo("много");
        assertThat(eval("bladeCount < 3 ? \"много\" : \"мало\"")).isEqualTo("мало");
        assertThat(eval("bladeCount = 9 ? \"девять\" : \"другое\"")).isEqualTo("девять");
    }

    @Test
    @DisplayName("PAD с ведущими нулями и заполнителем")
    void pad() {
        assertThat(eval("PAD(7, 3)")).isEqualTo("007");
        assertThat(eval("PAD(3, 2, \" \")")).isEqualTo(" 3");
    }

    @Test
    @DisplayName("дробный результат печатается с запятой, целый — без .0")
    void numberFormat() {
        assertThat(eval("5 / 2")).isEqualTo("2,5");
        assertThat(eval("4 / 2")).isEqualTo("2");
    }

    @Test
    @DisplayName("ошибка с позицией")
    void parseError() {
        assertThatThrownBy(() -> eval("size &"))
                .isInstanceOf(DslException.class)
                .hasMessageContaining("позиция");
    }

    @Test
    @DisplayName("формула колеса из ТЗ")
    void wheelFormula() {
        assertThat(eval("wheelSeries & \"(\" & size & \")-\" & bladeCount & \"/\" & material"))
                .isEqualTo("AW-9Z(5,6)-9/PAG");
    }
}
