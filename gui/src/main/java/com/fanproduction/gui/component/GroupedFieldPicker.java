package com.fanproduction.gui.component;

import com.fanproduction.gui.util.FieldKeyOption;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * US10.9: выпадающий выбор поля полей шаблона с группами.
 * По умолчанию видны только группы (свёрнуты); клик по группе раскрывает вложенный список полей.
 */
public class GroupedFieldPicker extends MenuButton {

    private final ObjectProperty<FieldKeyOption> value = new SimpleObjectProperty<>();
    private List<FieldKeyOption> options = List.of();
    private final String prompt;
    private String clearOptionText;

    public GroupedFieldPicker() {
        this("Выберите поле…");
    }

    public GroupedFieldPicker(String prompt) {
        this.prompt = prompt;
        setText(prompt);
        value.addListener((o, a, b) -> setText(b == null ? prompt : b.displayText()));
    }

    public void setOptions(List<FieldKeyOption> opts) {
        this.options = opts != null ? opts : List.of();
        getItems().clear();
        if (clearOptionText != null) {
            MenuItem clear = new MenuItem(clearOptionText);
            clear.setOnAction(e -> value.set(null));
            getItems().add(clear);
        }
        Map<String, Menu> groups = new LinkedHashMap<>();
        for (FieldKeyOption opt : options) {
            String g = opt.group() == null || opt.group().isBlank() ? "Поля" : opt.group();
            Menu menu = groups.computeIfAbsent(g, Menu::new);
            MenuItem item = new MenuItem(opt.displayText());
            item.setOnAction(e -> value.set(opt));
            menu.getItems().add(item);
        }
        getItems().clear();
        if (clearOptionText != null) {
            MenuItem clear = new MenuItem(clearOptionText);
            clear.setOnAction(e -> value.set(null));
            getItems().add(clear);
        }
        getItems().addAll(groups.values());
        value.set(null);
    }

    public void setClearOptionText(String text) { this.clearOptionText = text; }

    public ObjectProperty<FieldKeyOption> valueProperty() {
        return value;
    }

    public FieldKeyOption getValue() {
        return value.get();
    }

    public void setValue(FieldKeyOption option) {
        value.set(option);
    }

    /** Выбрать поле по ключу (например, при открытии существующего условия). */
    public void selectByKey(String key) {
        if (key == null) { value.set(null); return; }
        value.set(options.stream().filter(o -> key.equals(o.key())).findFirst().orElse(null));
    }

    public void clearSelection() {
        value.set(null);
    }
}
