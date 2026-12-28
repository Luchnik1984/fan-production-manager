package com.fanproduction.gui.util;

import com.fanproduction.gui.dto.fan.FieldDefinitionDto;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Каталог доступных ключей полей для редакторов правил и условий.
 * <p>
 * Используется в {@code FieldBlockEditDialog} и {@code ConditionEditDialog}.
 * <p>
 * Состав:
 * <ol>
 *   <li>Поля текущего шаблона (из {@code version.getFieldsJson()}).</li>
 *   <li>Системные поля метаданных шаблона (US9.8):
 *       typeDesignation, typeName, seriesName, speciesName.</li>
 *   <li>Системные вычисляемые поля (ComputedFieldsLibrary).</li>
 * </ol>
 * <p>
 * Порядок сохраняется (LinkedHashSet): сначала поля шаблона,
 * потом системные метаданные, потом вычисляемые.
 */
public final class FieldKeysCatalog {

    /** Системные поля метаданных шаблона (US9.8). */
    public static final List<String> SYSTEM_METADATA_FIELDS = List.of(
            // US10.9a: пространство имён sys.* — тот же смысл, явный источник
            "sys.typeCode",
            "sys.typeName",
            "sys.seriesName",
            "sys.speciesName",
            "sys.templateName"
    );

    /** Системные вычисляемые поля (ComputedFieldsLibrary). */
    public static final List<String> SYSTEM_COMPUTED_FIELDS = List.of(
            "wheelSizeMarking", "voltageCode", "executionMarking",
            "sizeMarking", "powerMarking", "bladeMarking",
            "wheelDiameter", "wheelFormulaAxial", "wheelFormulaRadial",
            "fireproofMarking", "explosionMarking",
            "climateTypeMarking", "positionMarking", "connectionTypeMarking"
    );

    /** Все системные поля (метаданные + вычисляемые). */
    public static final List<String> ALL_SYSTEM_FIELDS;

    static {
        java.util.ArrayList<String> all = new java.util.ArrayList<>();
        all.addAll(SYSTEM_METADATA_FIELDS);
        all.addAll(SYSTEM_COMPUTED_FIELDS);
        ALL_SYSTEM_FIELDS = List.copyOf(all);
    }

    private FieldKeysCatalog() {
    }

    /**
     * Собрать полный список ключей:
     * поля шаблона + системные (метаданные + вычисляемые).
     */
    public static Set<String> collect(List<FieldDefinitionDto> templateFields) {
        Set<String> result = new LinkedHashSet<>();
        if (templateFields != null) {
            for (FieldDefinitionDto f : templateFields) {
                if (f != null && f.getKey() != null) {
                    result.add(f.getKey());
                }
            }
        }
        result.addAll(ALL_SYSTEM_FIELDS);
        return result;
    }
    /** US10.9: варианты выбора поля с подписями и группами источников. */
    public static List<FieldKeyOption> options(List<com.fanproduction.gui.dto.fan.FieldDefinitionDto> templateFields) {
        List<FieldKeyOption> result = new java.util.ArrayList<>();
        if (templateFields != null) {
            for (var f : templateFields) {
                if (f != null && f.getKey() != null) {
                    result.add(new FieldKeyOption(f.getKey(), f.getLabel(), "Поля шаблона"));
                }
            }
        }
        for (String key : SYSTEM_METADATA_FIELDS) {
            result.add(new FieldKeyOption(key, labelFor(key), "Системные"));
        }
        for (String key : SYSTEM_COMPUTED_FIELDS) {
            result.add(new FieldKeyOption(key, labelFor(key), "Вычисляемые"));
        }
        return result;
    }

    public static FieldKeyOption find(List<FieldKeyOption> options, String key) {
        if (key == null) return null;
        return options.stream().filter(o -> key.equals(o.key())).findFirst().orElse(null);
    }

    private static String labelFor(String key) {
        return switch (key) {
            case "typeDesignation" -> "Обозначение типа (устар. ключ)";
            case "sys.typeCode" -> "Обозначение типа";
            case "typeName" -> "Наименование типа (устар. ключ)";
            case "sys.typeName" -> "Наименование типа";
            case "seriesName" -> "Серия (устар. ключ)";
            case "sys.seriesName" -> "Серия";
            case "speciesName" -> "Вид (устар. ключ)";
            case "sys.speciesName" -> "Вид";
            case "sys.templateName" -> "Шаблон";
            case "wheelDiameter" -> "Диаметр колеса";
            case "wheelFormulaAxial" -> "Формула колеса (осевое)";
            case "wheelFormulaRadial" -> "Формула колеса (радиальное)";
            case "fireproofMarking" -> "Маркировка огнестойкости";
            case "explosionMarking" -> "Маркировка взрывозащиты";
            case "climateTypeMarking" -> "Маркировка климатического исполнения";
            case "positionMarking" -> "Маркировка положения";
            case "connectionTypeMarking" -> "Маркировка типа подключения";
            case "wheelSizeMarking" -> "Маркировка типоразмера колеса";
            case "voltageCode" -> "Код напряжения";
            case "executionMarking" -> "Маркировка исполнения";
            case "sizeMarking" -> "Маркировка типоразмера";
            case "powerMarking" -> "Маркировка мощности";
            case "bladeMarking" -> "Маркировка лопастей";
            default -> key;
        };
    }
}

