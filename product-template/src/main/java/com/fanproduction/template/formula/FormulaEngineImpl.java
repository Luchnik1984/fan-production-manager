package com.fanproduction.template.formula;

import com.fanproduction.template.formula.exception.FormulaException;
import com.fanproduction.template.formula.function.FormulaFunctions;
import com.fanproduction.template.model.FieldDefinition;
import com.fanproduction.template.service.ComputedFieldsLibrary;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Реализация движка исполнения формул DSL.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FormulaEngineImpl implements FormulaEngine {

    private final FormulaFunctions formulaFunctions;
    private final ComputedFieldsLibrary computedFieldsLibrary;

    // ==========================================================
    // PARSE
    // ==========================================================

    // ==========================================================
    // EVALUATE
    // ==========================================================

    @Override
    public String evaluateToString(String formula, Map<String, Object> values) {
        Map<String, Object> safeValues = values != null ? values : Map.of();
        try {
            Object result = com.fanproduction.template.formula.dsl.DslObject
                    .evaluate(formula, key -> resolveField(key, safeValues), formulaFunctions);
            return result == null ? null : FormulaFunctions.toStringValue(result);
        } catch (com.fanproduction.template.formula.dsl.DslException e) {
            throw new FormulaException(e.getMessage());
        }
    }

    @Override
    public String evaluateFieldDefinition(FieldDefinition field, Map<String, Object> values) {
        if (field == null) return null;
        if (field.formula() == null || field.formula().isBlank()) {
            log.debug("Поле '{}' не имеет формулы — пропущено", field.key());
            return null;
        }

        try {
            return evaluateToString(field.formula(), values);
        } catch (FormulaException e) {
            log.warn("Ошибка вычисления поля '{}' по формуле '{}': {}",
                    field.key(), field.formula(), e.getMessage());
            return null;
        }
    }

    // ==========================================================
    // РАЗРЕШЕНИЕ ПОЛЕЙ
    // ==========================================================

    /**
     * Разрешить значение поля:
     * <ol>
     *   <li>Сначала ищем прямое значение в {@code values}.</li>
     *   <li>Если нет — пытаемся через {@link ComputedFieldsLibrary}.</li>
     *   <li>Если и там нет — возвращаем {@code null}.</li>
     * </ol>
     */
    private Object resolveField(String fieldName, Map<String, Object> values) {
        if (fieldName == null) return null;

        Object direct = values.get(fieldName);
        if (direct != null) return direct;

        if (computedFieldsLibrary.isRegistered(fieldName)) {
            try {
                return computedFieldsLibrary.evaluate(fieldName, values);
            } catch (Exception e) {
                log.warn("Ошибка вычисления системного поля '{}': {}", fieldName, e.getMessage());
                return null;
            }
        }

        return null;
    }
}
