package com.fanproduction.gui.service;

import com.fanproduction.gui.dto.metadata.FieldMetadataDto;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * Пересчёт вычисляемых полей формы карточки (US10.7.6).
 * <p>
 * Раньше логика была размазана между формой и конфигуратором маркировки,
 * из-за чего в режиме редактирования поля не обновлялись.
 * <p>
 * Правила:
 * <ul>
 *   <li>поля считаются в порядке зависимостей: сначала те, на которые
 *       ссылаются другие формулы;</li>
 *   <li>результат поля сразу попадает в набор значений, поэтому зависимые
 *       формулы видят новое значение;</li>
 *   <li>ручная правка поля отменяется только при изменении поля, от которого
 *       оно зависит напрямую или через цепочку;</li>
 *   <li>формулы выполняет переданный вычислитель (на практике — сервер).</li>
 * </ul>
 */
public class ComputedFieldEngine {

    private final List<FieldMetadataDto> computedFields;
    private final Map<String, Set<String>> directDependencies = new HashMap<>();
    private final Set<String> manuallyEdited = new HashSet<>();

    /**
     * @param fields все поля формы; берутся только те, у которых задана формула
     */
    public ComputedFieldEngine(List<FieldMetadataDto> fields) {
        this.computedFields = new ArrayList<>();
        if (fields != null) {
            for (FieldMetadataDto field : fields) {
                if (field.getFormula() != null && !field.getFormula().isBlank()) {
                    computedFields.add(field);
                    directDependencies.put(field.getName(), parseDependencies(field.getFormula()));
                }
            }
        }
    }

    public boolean isEmpty() {
        return computedFields.isEmpty();
    }

    /** Отметить поле как изменённое вручную. */
    public void markManuallyEdited(String fieldName) {
        manuallyEdited.add(fieldName);
    }

    public boolean isManuallyEdited(String fieldName) {
        return manuallyEdited.contains(fieldName);
    }

    /** Сбросить все ручные правки (кнопка «Восстановить маркировку»). */
    public void clearManualEdits() {
        manuallyEdited.clear();
    }

    /** Восстановить сохранённые ручные правки при открытии карточки. */
    public void restoreManualEdits(Iterable<String> fieldNames) {
        if (fieldNames == null) {
            return;
        }
        for (String name : fieldNames) {
            if (name != null) {
                manuallyEdited.add(name);
            }
        }
    }

    /**
     * Отменить ручные правки полей, зависящих от изменённого поля.
     *
     * @param changedKey ключ поля, которое изменил пользователь
     */
    public void invalidateFor(String changedKey) {
        Set<String> affected = dependentsOf(changedKey);
        manuallyEdited.removeAll(affected);
    }

    /** Все поля (транзитивно), зависящие от указанного. */
    public Set<String> dependentsOf(String changedKey) {
        Set<String> result = new java.util.LinkedHashSet<>();
        Set<String> changed = new HashSet<>();
        changed.add(changedKey);
        boolean added = true;

        while (added) {
            added = false;
            for (FieldMetadataDto field : computedFields) {
                if (changed.contains(field.getName())) {
                    continue;
                }
                Set<String> deps = directDependencies.getOrDefault(field.getName(), Set.of());
                for (String dep : deps) {
                    if (changed.contains(dep)) {
                        changed.add(field.getName());
                        result.add(field.getName());
                        added = true;
                        break;
                    }
                }
            }
        }
        return result;
    }

    /**
     * Вычислить поля, которые не были изменены вручную.
     *
     * @param values    текущие значения полей; результат дополняет карту
     * @param evaluator вычислитель формулы: (формула, значения) → строка
     * @return вычисленные значения (ключ → значение)
     */
    public Map<String, String> compute(Map<String, Object> values,
                                       BiFunction<String, Map<String, Object>, String> evaluator) {
        Map<String, String> results = new LinkedHashMap<>();
        if (evaluator == null) {
            return results;
        }

        for (FieldMetadataDto field : ordered()) {
            if (manuallyEdited.contains(field.getName())) {
                continue;
            }
            try {
                String result = evaluator.apply(field.getFormula(), values);
                if (result == null) {
                    continue;
                }
                results.put(field.getName(), result);
                values.put(field.getName(), result);
            } catch (Exception ignored) {
                // незаполненные зависимости — нормальная ситуация при вводе
            }
        }
        return results;
    }

    /** Поля в порядке зависимостей: сначала те, от которых зависят другие. */
    List<FieldMetadataDto> ordered() {
        List<FieldMetadataDto> result = new ArrayList<>(computedFields);
        result.sort(java.util.Comparator.comparingInt(this::depth));
        return result;
    }

    private int depth(FieldMetadataDto field) {
        return depth(field, 0);
    }

    private int depth(FieldMetadataDto field, int level) {
        if (level > 10) {
            return 0;
        }
        int max = 0;
        for (String dep : directDependencies.getOrDefault(field.getName(), Set.of())) {
            FieldMetadataDto target = findByName(dep);
            if (target != null) {
                max = Math.max(max, 1 + depth(target, level + 1));
            }
        }
        return max;
    }

    private FieldMetadataDto findByName(String name) {
        for (FieldMetadataDto field : computedFields) {
            if (field.getName().equals(name)) {
                return field;
            }
        }
        return null;
    }

    /** Извлекает ключи из {@code FIELD('ключ')} в формуле. */
    static Set<String> parseDependencies(String formula) {
        Set<String> result = new HashSet<>();
        if (formula == null) {
            return result;
        }
        int from = 0;
        while (true) {
            int start = formula.indexOf("FIELD('", from);
            if (start < 0) {
                break;
            }
            int end = formula.indexOf("')", start);
            if (end < 0) {
                break;
            }
            result.add(formula.substring(start + 7, end));
            from = end + 2;
        }
        return result;
    }


}
