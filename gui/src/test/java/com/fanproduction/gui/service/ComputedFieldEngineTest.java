package com.fanproduction.gui.service;

import com.fanproduction.gui.dto.metadata.FieldMetadataDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Пересчёт вычисляемых полей формы (US10.7.6).
 * <p>
 * Сценарии взяты из ручной проверки карточки осевого колеса.
 */
class ComputedFieldEngineTest {

    private static FieldMetadataDto computed(String key, String formula) {
        FieldMetadataDto field = new FieldMetadataDto();
        field.setName(key);
        field.setFormula(formula);
        return field;
    }

    /** Диаметр = size * (100 - trim). */
    private static final String DIAMETER_FORMULA =
            "ROUND(MULTIPLY(FIELD('size'), SUBTRACT(100, FIELD('trimCoefficient'))))";

    /** Формула колеса использует диаметр. */
    private static final String WHEEL_FORMULA =
            "CONCAT(FIELD('wheelDiameter'), '/', FIELD('bladeCount'))";

    private static ComputedFieldEngine engine() {
        return new ComputedFieldEngine(List.of(
                computed("wheelDiameter", DIAMETER_FORMULA),
                computed("wheelFormula", WHEEL_FORMULA)));
    }

    /** Простой вычислитель для теста: повторяет логику формул без сервера. */
    private static String evaluate(String formula, Map<String, Object> values) {
        if (formula.equals(DIAMETER_FORMULA)) {
            double size = ((Number) values.get("size")).doubleValue();
            double trim = ((Number) values.get("trimCoefficient")).doubleValue();
            return String.valueOf(Math.round(size * (100 - trim)));
        }
        if (formula.equals(WHEEL_FORMULA)) {
            return values.get("wheelDiameter") + "/" + values.get("bladeCount");
        }
        throw new IllegalArgumentException(formula);
    }

    @Test
    @DisplayName("диаметр считается раньше формулы и передаётся в неё")
    void diameterFeedsFormula() {
        ComputedFieldEngine engine = engine();
        Map<String, Object> values = new HashMap<>();
        values.put("size", 5.6);
        values.put("trimCoefficient", 2.0);
        values.put("bladeCount", 3);

        Map<String, String> results = engine.compute(values, ComputedFieldEngineTest::evaluate);

        assertThat(results.get("wheelDiameter")).isEqualTo("549");
        assertThat(results.get("wheelFormula")).isEqualTo("549/3");
    }

    @Test
    @DisplayName("ручная формула сохраняется, пока не изменится её вход")
    void manualValueSurvivesUntilDependencyChanges() {
        ComputedFieldEngine engine = engine();
        engine.markManuallyEdited("wheelFormula");

        Map<String, Object> values = new HashMap<>();
        values.put("size", 5.6);
        values.put("trimCoefficient", 2.0);
        values.put("bladeCount", 3);

        Map<String, String> results = engine.compute(values, ComputedFieldEngineTest::evaluate);

        assertThat(results).containsKey("wheelDiameter");
        assertThat(results).doesNotContainKey("wheelFormula");
    }

    @Test
    @DisplayName("смена типоразмера отменяет ручную правку формулы через диаметр")
    void sizeChangeInvalidatesFormulaThroughDiameter() {
        ComputedFieldEngine engine = engine();
        engine.markManuallyEdited("wheelDiameter");
        engine.markManuallyEdited("wheelFormula");

        engine.invalidateFor("size");

        assertThat(engine.isManuallyEdited("wheelDiameter")).isFalse();
        assertThat(engine.isManuallyEdited("wheelFormula")).isFalse();
    }

    @Test
    @DisplayName("смена ступицы не отменяет ручную формулу")
    void unrelatedFieldKeepsManualFormula() {
        ComputedFieldEngine engine = engine();
        engine.markManuallyEdited("wheelFormula");

        engine.invalidateFor("mountingHubDesignation");

        assertThat(engine.isManuallyEdited("wheelFormula")).isTrue();
    }

    @Test
    @DisplayName("разбор зависимостей из формулы")
    void parsesDependencies() {
        assertThat(ComputedFieldEngine.parseDependencies(WHEEL_FORMULA))
                .containsExactlyInAnyOrder("wheelDiameter", "bladeCount");
    }
}
