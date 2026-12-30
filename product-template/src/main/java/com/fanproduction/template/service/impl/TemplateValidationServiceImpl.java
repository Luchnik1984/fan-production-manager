package com.fanproduction.template.service.impl;

import com.fanproduction.template.entity.ProductTemplateVersion;
import com.fanproduction.template.enums.ConditionOperator;
import com.fanproduction.template.exception.TemplateValidationException;
import com.fanproduction.template.formula.FormulaEngine;
import com.fanproduction.template.model.Condition;
import com.fanproduction.template.model.FieldDefinition;
import com.fanproduction.template.model.MarkingRule;
import com.fanproduction.template.model.MarkingRuleElement;
import com.fanproduction.template.service.TemplateValidationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Реализация сервиса валидации шаблонов.
 * <p>
 * Проверяет:
 * <ul>
 *   <li>Дубликаты {@code key} в полях.</li>
 *   <li>{@code COMBOBOX} без {@code options}.</li>
 *   <li>{@code SELECTABLE} без {@code referenceType} или с недопустимым.</li>
 *   <li>{@code COMPUTED} без {@code formula} или с неверной формулой.</li>
 *   <li>{@code pullFrom}, ссылающийся на несуществующее поле.</li>
 *   <li>Пустое правило маркировки.</li>
 *   <li>{@code LITERAL}/{@code SEPARATOR} без {@code value}.</li>
 *   <li>{@code FIELD} без {@code fieldKey}.</li>
 *   <li>{@code CONDITION} без {@code field}, {@code operator}, с недостающими {@code value}/{@code values}.</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TemplateValidationServiceImpl implements TemplateValidationService {

    /** Допустимые типы ссылок для SELECTABLE. */
    private static final Set<String> VALID_REFERENCE_TYPES = Set.of(
            "MOTOR", "MOTOR_WHEEL", "RADIAL_WHEEL", "AXIAL_WHEEL", "COMPONENT"
    );

    private final FormulaEngine formulaEngine;

    // ==========================================================
    // PUBLIC API
    // ==========================================================

    @Override
    public void validate(ProductTemplateVersion version) {
        List<String> errors = collectErrors(version);
        if (!errors.isEmpty()) {
            throw new TemplateValidationException(
                    "Шаблон содержит ошибки:\n- " + String.join("\n- ", errors));
        }
    }

    @Override
    public List<String> collectErrors(ProductTemplateVersion version) {
        List<String> errors = new ArrayList<>();

        if (version == null) {
            errors.add("Версия шаблона не может быть null");
            return errors;
        }

        List<FieldDefinition> fields = version.getFieldsJson();
        MarkingRule rule = version.getMarkingRuleJson();

        Set<String> fieldKeys = validateFields(fields, errors);
        validateMarkingRule(rule, fieldKeys, errors);
        validateFormulaCycles(fields, errors);
        validateFormulaKeys(fields, errors);
        validateDefaultFrom(fields, errors);

        if (!errors.isEmpty()) {
            log.warn("Найдено {} ошибок валидации шаблона (versionId={})",
                    errors.size(), version.getId());
        }

        return errors;
    }

    // ==========================================================
    // ВАЛИДАЦИЯ ПОЛЕЙ
    // ==========================================================

    /**
     * Проверить список полей.
     *
     * @return множество всех уникальных ключей полей (для дальнейших проверок)
     */
    private Set<String> validateFields(List<FieldDefinition> fields, List<String> errors) {
        Set<String> keys = new HashSet<>();

        if (fields == null || fields.isEmpty()) {
            errors.add("Список полей не может быть пустым");
            return keys;
        }

        // Первый проход: сбор ключей и базовая валидация
        for (int i = 0; i < fields.size(); i++) {
            FieldDefinition field = fields.get(i);
            String path = "Поле[" + i + "]";

            if (field == null) {
                errors.add(path + ": null");
                continue;
            }

            String key = field.key();
            if (key == null || key.isBlank()) {
                errors.add(path + ": отсутствует key");
                continue;
            }

            if (!key.matches("[a-z][A-Za-z0-9_]*")) {
                errors.add("Поле " + key + ": недопустимый ключ (латиница, со строчной буквы, без пробелов)");
            }
            if (Set.of("name", "code", "fullMarking", "__manualComputed", "dynamicFields", "id", "cardType").contains(key)) {
                errors.add("Поле " + key + ": ключ занят системным полем");
            }
            if (!keys.add(key)) {
                errors.add("Дублирующийся key поля: '" + key + "'");
            }

            if (field.type() == null) {
                errors.add("Поле '" + key + "': отсутствует type");
                continue;
            }

            validateFieldType(field, errors);
        }

        // Второй проход: проверка pullFrom (нужны все ключи)
        for (FieldDefinition field : fields) {
            if (field == null || field.pullFrom() == null || field.pullFrom().isEmpty()) {
                continue;
            }
            for (Map.Entry<String, String> entry : field.pullFrom().entrySet()) {
                String targetKey = entry.getValue();
                if (targetKey != null && !keys.contains(targetKey)) {
                    errors.add("Поле '" + field.key() + "': pullFrom ссылается на несуществующее поле '"
                            + targetKey + "'");
                }
            }
        }

        return keys;
    }

    private void validateFieldType(FieldDefinition field, List<String> errors) {
        String key = field.key();

        switch (field.type()) {
            case COMBOBOX -> {
                if (field.options() == null || field.options().isEmpty()) {
                    errors.add("COMBOBOX-поле '" + key + "': отсутствует options");
                }
            }

            case SELECTABLE -> {
                String refType = field.referenceType();
                if (refType == null || refType.isBlank()) {
                    errors.add("SELECTABLE-поле '" + key + "': отсутствует referenceType");
                } else if (!VALID_REFERENCE_TYPES.contains(refType)) {
                    errors.add("SELECTABLE-поле '" + key + "': недопустимый referenceType '"
                            + refType + "' (допустимые: " + VALID_REFERENCE_TYPES + ")");
                }
            }

            case COMPUTED -> {
                String formula = field.formula();
                if (formula == null || formula.isBlank()) {
                    errors.add("COMPUTED-поле '" + key + "': отсутствует formula");
                } else {
                    try {
            com.fanproduction.template.formula.dsl.Dsl.validate(formula);
                    } catch (Exception e) {
                        errors.add("COMPUTED-поле '" + key + "': ошибка в формуле — "
                                + e.getMessage());
                    }
                }
            }

            default -> {
                // Остальные типы не требуют дополнительной валидации
            }
        }
    }

    // ==========================================================
    // ВАЛИДАЦИЯ ПРАВИЛА МАРКИРОВКИ
    // ==========================================================

    private void validateMarkingRule(MarkingRule rule,
                                     Set<String> fieldKeys,
                                     List<String> errors) {
        if (rule == null || rule.sequence() == null || rule.sequence().isEmpty()) {
            errors.add("Правило маркировки не может быть пустым");
            return;
        }

        validateSequence(rule.sequence(), "rule", errors);
    }

    private void validateSequence(List<MarkingRuleElement> sequence,
                                  String path,
                                  List<String> errors) {
        if (sequence == null || sequence.isEmpty()) {
            return;
        }

        for (int i = 0; i < sequence.size(); i++) {
            MarkingRuleElement element = sequence.get(i);
            validateElement(element, path + "[" + i + "]", errors);
        }
    }

    private void validateElement(MarkingRuleElement element,
                                 String path,
                                 List<String> errors) {
        if (element == null) {
            errors.add(path + ": null-элемент");
            return;
        }

        if (element.type() == null) {
            errors.add(path + ": отсутствует type");
            return;
        }

        switch (element.type()) {
            case LITERAL, SEPARATOR -> {
                if (element.value() == null) {
                    errors.add(path + ": " + element.type() + " без value");
                }
            }

            case FIELD -> {
                if (element.fieldKey() == null || element.fieldKey().isBlank()) {
                    errors.add(path + ": FIELD без fieldKey");
                }
            }

            case CONDITION -> validateConditionElement(element, path, errors);
        }
    }

    private void validateConditionElement(MarkingRuleElement element,
                                          String path,
                                          List<String> errors) {
        Condition condition = element.condition();
        if (condition == null) {
            errors.add(path + ": CONDITION без condition");
            return;
        }

        if (condition.field() == null || condition.field().isBlank()) {
            errors.add(path + ": CONDITION без field");
        }

        if (condition.operator() == null) {
            errors.add(path + ": CONDITION без operator");
        } else {
            validateConditionValue(condition, path, errors);
        }

        // Рекурсия по then / otherwise
        validateSequence(element.then(), path + ".then", errors);
        validateSequence(element.otherwise(), path + ".otherwise", errors);
    }

    private void validateConditionValue(Condition condition,
                                        String path,
                                        List<String> errors) {
        ConditionOperator operator = condition.operator();

        switch (operator) {
            case EQUALS, NOT_EQUALS -> {
                if (condition.value() == null) {
                    errors.add(path + ": CONDITION с оператором " + operator
                            + " требует value");
                }
            }
            case IN -> {
                if (condition.values() == null || condition.values().isEmpty()) {
                    errors.add(path + ": CONDITION с оператором IN требует values");
                }
            }
            case EMPTY, NOT_EMPTY -> {
                // value / values не требуются
            }
        }
    }

    /** US10.9: циклические зависимости формул (включая косвенные A → B → A). */
    private void validateFormulaCycles(List<FieldDefinition> fields, List<String> errors) {
        java.util.Set<String> keys = new java.util.HashSet<>();
        for (FieldDefinition f : fields) if (f.key() != null) keys.add(f.key());
        java.util.Map<String, java.util.Set<String>> deps = new java.util.HashMap<>();
        for (FieldDefinition f : fields) {
            java.util.Set<String> d = new java.util.HashSet<>();
            String formula = f.formula();
            if (formula != null && !formula.isBlank()) {
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("FIELD\\('([^']+)'\\)").matcher(formula);
                while (m.find()) if (keys.contains(m.group(1))) d.add(m.group(1));
                java.util.regex.Matcher b = java.util.regex.Pattern.compile("(?<![A-Za-z0-9_'])([a-zA-Z_][a-zA-Z0-9_]*)(?!\\s*\\()").matcher(formula);
                while (b.find()) if (keys.contains(b.group(1))) d.add(b.group(1));
            }
            if (f.key() != null) deps.put(f.key(), d);
        }
        java.util.Map<String, Integer> state = new java.util.HashMap<>();
        for (String k : keys) dfsCycle(k, deps, state, new java.util.ArrayDeque<>(), errors);
    }

    private void dfsCycle(String key, java.util.Map<String, java.util.Set<String>> deps,
                          java.util.Map<String, Integer> state, java.util.Deque<String> path, List<String> errors) {
        Integer st = state.get(key);
        if (st != null && st == 2) return;
        if (st != null && st == 1) {
            StringBuilder sb = new StringBuilder("Циклическая зависимость формул: ");
            boolean started = false;
            for (String p : path) {
                if (p.equals(key)) started = true;
                if (started) sb.append(p).append(" → ");
            }
            sb.append(key);
            errors.add(sb.toString());
            return;
        }
        state.put(key, 1);
        path.addLast(key);
        for (String d : deps.getOrDefault(key, java.util.Set.of())) dfsCycle(d, deps, state, path, errors);
        path.removeLast();
        state.put(key, 2);
    }

    /** US10.9: неизвестные ключи в формулах (FIELD('x') и голые идентификаторы). */
    private void validateFormulaKeys(List<FieldDefinition> fields, List<String> errors) {
        java.util.Set<String> known = new java.util.HashSet<>();
        for (FieldDefinition f : fields) if (f.key() != null) known.add(f.key());
        known.addAll(java.util.List.of("sys.typeCode", "sys.typeName", "sys.seriesName", "sys.speciesName", "sys.templateName"));
        java.util.Set<String> reported = new java.util.HashSet<>();
        for (FieldDefinition f : fields) {
            String formula = f.formula();
            if (formula == null || formula.isBlank()) continue;
            if (!formula.matches("(?s).*\\bFIELD\\s*\\(.*")) {
                // всё равно проверяем ниже
            }
            java.util.regex.Matcher fm = java.util.regex.Pattern.compile("FIELD\\(\\s*'([^']*)'\\s*\\)").matcher(formula);
            while (fm.find()) {
                String k = fm.group(1);
                if (!known.contains(k) && reported.add(f.key() + " " + k)) {
                    errors.add("Поле " + f.key() + ": неизвестный ключ '" + k + "' в формуле");
                }
            }
            String noStrings = formula.replaceAll("'[^']*'", "''").replaceAll("\"[^\"]*\"", "\"\"");
            java.util.regex.Matcher id = java.util.regex.Pattern.compile("[\\p{L}_][\\p{L}\\p{N}_]*").matcher(noStrings);
            while (id.find()) {
                String word = id.group();
                int p = id.end();
                while (p < noStrings.length() && Character.isWhitespace(noStrings.charAt(p))) p++;
                boolean fn = p < noStrings.length() && noStrings.charAt(p) == '(';
                if (fn || word.equals("true") || word.equals("false")) continue;
                if (!known.contains(word) && reported.add(f.key() + " " + word)) {
                    errors.add("Поле " + f.key() + ": неизвестный ключ '" + word + "' в формуле");
                }
            }
        }
    }

    /** US10.9: defaultFrom — sys.*, ключ обычного поля, без COMPUTED/себя/циклов; defaultFrom и defaultValue не вместе. */
    private void validateDefaultFrom(List<FieldDefinition> fields, List<String> errors) {
        java.util.Set<String> sys = java.util.Set.of("sys.typeCode", "sys.typeName", "sys.seriesName", "sys.speciesName", "sys.templateName");
        java.util.Map<String, FieldDefinition> byKey = new java.util.HashMap<>();
        for (FieldDefinition f : fields) if (f.key() != null) byKey.put(f.key(), f);
        java.util.Map<String, String> edges = new java.util.HashMap<>();
        for (FieldDefinition f : fields) {
            if (f.type() == com.fanproduction.template.enums.FieldType.COMPUTED
                    && f.defaultValue() != null && !f.defaultValue().isBlank()) {
                errors.add("Поле " + f.key() + ": COMPUTED не может иметь значение по умолчанию (defaultValue)");
            }
            String from = f.defaultFrom();
            if (from == null || from.isBlank()) continue;
            if (f.defaultValue() != null && !f.defaultValue().isBlank()) {
                errors.add("Поле " + f.key() + ": нельзя одновременно задать defaultValue и defaultFrom");
            }
            if (f.type() == com.fanproduction.template.enums.FieldType.COMPUTED) {
                errors.add("Поле " + f.key() + ": COMPUTED не может иметь defaultFrom");
            }
            if (sys.contains(from)) continue;
            if (from.equals(f.key())) { errors.add("Поле " + f.key() + ": defaultFrom не может ссылаться на само себя"); continue; }
            FieldDefinition src = byKey.get(from);
            if (src == null) { errors.add("Поле " + f.key() + ": неизвестный источник defaultFrom '" + from + "'"); continue; }
            if (src.type() == com.fanproduction.template.enums.FieldType.COMPUTED) {
                errors.add("Поле " + f.key() + ": defaultFrom не может ссылаться на COMPUTED-поле '" + from + "'");
                continue;
            }
            edges.put(f.key(), from);
        }
        // циклы defaultFrom (A→B→A)
        java.util.Map<String, Integer> state = new java.util.HashMap<>();
        for (String k : edges.keySet()) {
            java.util.Deque<String> path = new java.util.ArrayDeque<>();
            String cur = k;
            while (cur != null && edges.containsKey(cur)) {
                if (state.getOrDefault(cur, 0) == 2) break;
                if (path.contains(cur)) { errors.add("Циклическая зависимость defaultFrom: " + cur + " → ... → " + cur); break; }
                path.addLast(cur); state.put(cur, 1); cur = edges.get(cur);
            }
            for (String p : path) state.put(p, 2);
        }
    }
}
