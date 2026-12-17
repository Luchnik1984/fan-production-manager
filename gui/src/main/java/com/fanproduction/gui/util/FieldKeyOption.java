package com.fanproduction.gui.util;

/**
 * US10.9: вариант выбора поля для редакторов правил и условий —
 * ключ, подпись и группа источника.
 */
public record FieldKeyOption(String key, String label, String group) {

    /** Текст в выпадающем списке: «Группа: Подпись (ключ)». */
    public String displayText() {
        String base = label != null && !label.isBlank() ? label : key;
        return group + ": " + base + " (" + key + ")";
    }

    @Override
    public String toString() {
        return displayText();
    }
}
