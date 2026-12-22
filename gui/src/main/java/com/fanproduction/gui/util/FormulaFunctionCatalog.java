package com.fanproduction.gui.util;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * US10.9: человеческие описания функций и готовых рецептов для конструктора формул.
 */
public final class FormulaFunctionCatalog {

    private FormulaFunctionCatalog() {
    }

    /** отображаемое имя -> что вставить в формулу. */
    public static Map<String, String> functions() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("CONCAT(…) — склеить строки", "CONCAT()");
        m.put("FLOOR(…) — округлить вниз", "FLOOR()");
        m.put("DIVIDE(…, …) — деление", "DIVIDE(, )");
        m.put("PAD(…) — дополнить", "PAD()");
        m.put("MAP(…, {…}) — подстановка по таблице", "MAP(, {})");
        return m;
    }

    public static String[][] recipes() {
        return new String[][]{
            {"Обозначение типа + серия",
                "FIELD('sys.typeCode') & \"-\" & FIELD('sys.seriesName')"},
            {"Код колеса + код двигателя",
                "FIELD('wheelCode') & \"-\" & FIELD('motorCode')"},
            {"Маркировка мотор-колеса", "FIELD('mwFullMarking')"}
        };
    }

    /** Справка для новичка (кнопка «📖 Справочник»). */
    public static String reference() {
        return """
            ФОРМУЛА ВЫЧИСЛЯЕМОГО ПОЛЯ
            ==========================
            Формула вычисляет значение одного поля карточки.
            Итоговая маркировка изделия собирается в «Правиле полной маркировки»
            (отдельный редактор).

            1. КАК ВЗЯТЬ ЗНАЧЕНИЕ ДРУГОГО ПОЛЯ
               FIELD('ключ')
               Например: FIELD('fanSize') — значение поля «Типоразмер».
               Ключ не нужно писать вручную: двойной клик по полю слева вставит его.

            2. ОПЕРАТОРЫ
               &   склеить строки:   "FC" & FIELD('mwSize')   → FC280
               +   сложить числа
               -   вычесть        *   умножить        /   разделить
               =   равно          <>  не равно
               ?:  если ... то ... иначе:
                   FIELD('mwVoltageType') = "Асинхронный (AC)" ? "AC" : "EC"
               ( ) скобки меняют порядок вычислений

            3. ФУНКЦИИ
               CONCAT(a, b, …)   склеить несколько значений
               FLOOR(x)          округлить вниз
               DIVIDE(a, b)      деление
               PAD(x, n, "0")    дополнить до длины n
               MAP(x, {…})       подстановка по таблице

            4. СИСТЕМНЫЕ ЗНАЧЕНИЯ sys.*
               sys.typeCode    — обозначение типа продукции (VRK-PatAIR)
               sys.typeName    — наименование типа (Вентилятор канальный)
               sys.seriesName  — серия (P)
               sys.speciesName — вид продукции
               sys.templateName— название шаблона
               Пример: FIELD('sys.typeCode') & "-" & FIELD('sys.seriesName')

            5. ПРОВЕРКА
               Строка «Результат» под формулой показывает значение на текущих
               значениях по умолчанию. Если формула с ошибкой — там будет текст ошибки.
               Кнопка «Проверить» запускает расчёт принудительно.
            """;
    }
}
