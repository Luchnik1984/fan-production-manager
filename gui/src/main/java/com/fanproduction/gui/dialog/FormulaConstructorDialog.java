package com.fanproduction.gui.dialog;

import com.fanproduction.gui.client.FormulaPreviewClient;
import com.fanproduction.gui.dto.fan.FieldDefinitionDto;
import com.fanproduction.gui.util.FormulaFunctionCatalog;
import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * US10.9: конструктор формулы для администратора — дерево полей с группами,
 * вставка функций/операторов, живой результат и справочник.
 */
public class FormulaConstructorDialog {

    /** Узел дерева: группа (key == null) или поле. */
    private record Node(String title, String key) {
        @Override
        public String toString() {
            return title;
        }
    }

    private static final String[][] SYS = {
            {"sys.typeCode", "Обозначение типа продукции"},
            {"sys.typeName", "Наименование типа продукции"},
            {"sys.seriesName", "Серия"},
            {"sys.speciesName", "Вид продукции"},
            {"sys.templateName", "Название шаблона"}
    };

    private final Dialog<String> dialog;
    private final TextArea formulaArea = new TextArea();
    private final Label resultLabel = new Label(" ");
    private final Label errorLabel = new Label(" ");
    private final PauseTransition debounce = new PauseTransition(Duration.millis(350));
    private final List<FieldDefinitionDto> fields;
    private final TreeView<Node> tree = new TreeView<>();
    private final TreeItem<Node> root = new TreeItem<>(new Node("Все поля", null));
    private final TextField searchField = new TextField();
    private final Map<String, Object> sampleValues = new HashMap<>();
    private final String excludedKey;
    private final String templateName;

    public FormulaConstructorDialog(Window owner, String formula, List<FieldDefinitionDto> templateFields,
                                 String excludedKey, String templateName) {
        this.excludedKey = excludedKey;
        this.templateName = templateName;
        this.fields = templateFields != null ? templateFields : List.of();
        this.dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Конструктор формулы");
        dialog.setResizable(true);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        dialog.setResultConverter(bt -> bt == ButtonType.OK ? formulaArea.getText() : null);

        formulaArea.setText(formula == null ? "" : formula);
        formulaArea.setPrefRowCount(6);
        formulaArea.setWrapText(true);
        formulaArea.setMinWidth(380);

        resultLabel.setStyle("-fx-text-fill: #2e7d32; -fx-font-weight: bold;");
        errorLabel.setStyle("-fx-text-fill: #c62828;");
        errorLabel.setWrapText(true);
        errorLabel.setMinWidth(Region.USE_PREF_SIZE);
        errorLabel.setMaxWidth(520);

        // дерево полей
        searchField.setPromptText("Поиск поля…");
        searchField.setMinWidth(Region.USE_PREF_SIZE);
        searchField.setPrefWidth(280);
        searchField.textProperty().addListener((o, a, b) -> rebuildTree(b));
        tree.setRoot(root);
        tree.setShowRoot(false);
        tree.setMinWidth(Region.USE_PREF_SIZE);
        tree.setPrefWidth(320);
        tree.setPrefHeight(420);
        rebuildTree("");
        tree.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                TreeItem<Node> item = tree.getSelectionModel().getSelectedItem();
                if (item != null && item.getValue().key() != null) {
                    insertField(item.getValue().key());
                }
            }
        });
        buildSampleValues();

        VBox left = new VBox(6, new Label("Поля (двойной клик — вставить):"), searchField, tree);
        HBox.setHgrow(tree, Priority.ALWAYS);

        // функции / операторы / рецепты
        MenuButton functions = new MenuButton("Вставить функцию…");
        FormulaFunctionCatalog.functions().forEach((label, snippet) -> {
            MenuItem mi = new MenuItem(label);
            mi.setOnAction(e -> insertText(snippet));
            functions.getItems().add(mi);
        });
        MenuButton recipes = new MenuButton("Готовые формулы…");
        for (String[] r : FormulaFunctionCatalog.recipes()) {
            MenuItem mi = new MenuItem(r[0]);
            mi.setOnAction(e -> { formulaArea.setText(r[1]); updatePreview(); });
            recipes.getItems().add(mi);
        }
        Button check = new Button("Проверить");
        check.setOnAction(e -> updatePreview());
        functions.setTooltip(new javafx.scene.control.Tooltip("Вставить функцию: CONCAT, FLOOR, DIVIDE, PAD, MAP"));
        recipes.setTooltip(new javafx.scene.control.Tooltip("Готовые примеры формул"));
        Button reference = new Button("📖 Справочник");
        reference.setTooltip(new javafx.scene.control.Tooltip("Как писать формулы: поля, операторы, функции, sys.*"));
        reference.setOnAction(e -> {
            TextArea ref = new TextArea(FormulaFunctionCatalog.reference());
            ref.setEditable(false);
            ref.setWrapText(true);
            ref.setPrefColumnCount(78);
            ref.setPrefRowCount(32);
            Dialog<Void> rd = new Dialog<>();
            rd.initOwner(dialog.getOwner());
            rd.setTitle("Справочник по формулам");
            rd.getDialogPane().setContent(ref);
            rd.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
            rd.getDialogPane().setMinWidth(Region.USE_PREF_SIZE);
            rd.setOnShown(ev -> rd.getDialogPane().getScene().getWindow().sizeToScene());
            rd.showAndWait();
        });
        FlowPane ops = new FlowPane(5, 5);
        ops.setAlignment(Pos.CENTER_LEFT);
        ops.getChildren().addAll(functions, recipes, reference);
        ops.setMinWidth(Region.USE_PREF_SIZE);
        java.util.Map<String, String> opHints = new java.util.LinkedHashMap<>();
        opHints.put("&", "Склеивает строки: \"FC\" & FIELD('mwSize') → FC280");
        opHints.put("+", "Сложение чисел");
        opHints.put("-", "Вычитание чисел");
        opHints.put("*", "Умножение чисел");
        opHints.put("/", "Деление чисел");
        opHints.put("=", "Равно: сравнение двух значений");
        opHints.put("<>", "Не равно: сравнение двух значений");
        opHints.put("?", "«Если»: условие ? значение_да : значение_нет");
        opHints.put(":", "«Иначе»: вторая часть условного оператора ?:");
        opHints.put("(", "Открыть скобку");
        opHints.put(")", "Закрыть скобку");
        FlowPane opRow = new FlowPane(5, 5);
        opRow.setAlignment(Pos.CENTER_LEFT);
        opRow.setMinWidth(Region.USE_PREF_SIZE);
        for (String op : opHints.keySet()) {
            Button b = new Button(op);
            b.setMinWidth(Region.USE_PREF_SIZE);
            b.setTooltip(new javafx.scene.control.Tooltip(opHints.get(op)));
            b.setOnAction(e -> insertText(" " + op + " "));
            opRow.getChildren().add(b);
        }

        VBox right = new VBox(6,
                new Label("Формула (как в Excel, значение поля — FIELD('ключ')):"),
                formulaArea, ops, opRow,
                new Label("Результат на значениях по умолчанию:"), resultLabel, errorLabel);
        VBox.setVgrow(formulaArea, Priority.ALWAYS);

        HBox content = new HBox(12, left, right);
        content.setPadding(new Insets(12));
        HBox.setHgrow(right, Priority.ALWAYS);
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().setMinWidth(Region.USE_PREF_SIZE);
        dialog.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        dialog.setOnShown(e -> dialog.getDialogPane().getScene().getWindow().sizeToScene());
        javafx.scene.Node okButton = dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
            String problem = validateFormula(formulaArea.getText(), fields, excludedKey);
            if (problem == null) {
                String err = errorLabel.getText();
                if (err != null && !err.isBlank()) problem = err.trim();
            }
            if (problem != null) {
                ev.consume();
                javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR);
                alert.initOwner(dialog.getOwner());
                alert.setTitle("Ошибка формулы");
                alert.setHeaderText(null);
                alert.setContentText(problem);
                alert.showAndWait();
            }
        });

        formulaArea.textProperty().addListener((o, a, b) -> {
            debounce.setOnFinished(ev -> updatePreview());
            debounce.playFromStart();
        });
        updatePreview();
    }

    private void setOkEnabled(boolean enabled) {
        javafx.scene.Node ok = dialog.getDialogPane().lookupButton(ButtonType.OK);
        if (ok != null) ok.setDisable(false);
    }

    private void insertField(String key) {
        insertText("FIELD('" + key + "')");
    }

    private void insertText(String text) {
        formulaArea.insertText(formulaArea.getCaretPosition(), text);
        formulaArea.requestFocus();
    }

    private void rebuildTree(String filter) {
        root.getChildren().clear();
        String f = filter == null ? "" : filter.trim().toLowerCase();

        List<TreeItem<Node>> templateItems = new ArrayList<>();
        List<TreeItem<Node>> computedItems = new ArrayList<>();
        for (FieldDefinitionDto fd : fields) {
            if (fd == null || fd.getKey() == null) continue;
            if (excludedKey != null && excludedKey.equals(fd.getKey())) continue;
            if ("COMPUTED".equals(String.valueOf(fd.getType()))) {
                computedItems.add(leaf(fd.getLabel() + "   [" + fd.getKey() + "]", fd.getKey(), f));
            } else {
                templateItems.add(leaf(safe(fd.getLabel()) + "   [" + fd.getKey() + "]", fd.getKey(), f));
            }
        }
        templateItems.removeIf(java.util.Objects::isNull);
        computedItems.removeIf(java.util.Objects::isNull);
        if (!templateItems.isEmpty()) {
            TreeItem<Node> g = new TreeItem<>(new Node("Поля шаблона", null));
            g.getChildren().addAll(templateItems);
            g.setExpanded(true);
            root.getChildren().add(g);
        }

        List<TreeItem<Node>> sysItems = new ArrayList<>();
        for (String[] s : SYS) {
            String title = s[0] + " — " + s[1];
            if (f.isEmpty() || title.toLowerCase().contains(f)) {
                sysItems.add(new TreeItem<>(new Node(title, s[0])));
            }
        }
        if (!sysItems.isEmpty()) {
            TreeItem<Node> g = new TreeItem<>(new Node("Системные sys.*", null));
            g.getChildren().addAll(sysItems);
            g.setExpanded(!f.isEmpty());
            root.getChildren().add(g);
        }

        if (!computedItems.isEmpty()) {
            TreeItem<Node> g = new TreeItem<>(new Node("Вычисляемые поля", null));
            g.getChildren().addAll(computedItems);
            g.setExpanded(f.isEmpty());
            root.getChildren().add(g);
        }
    }

    private TreeItem<Node> leaf(String title, String key, String filter) {
        if (!filter.isEmpty() && !title.toLowerCase().contains(filter)) return null;
        return new TreeItem<>(new Node(title, key));
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }

    private void buildSampleValues() {
        for (FieldDefinitionDto fd : fields) {
            if (fd == null || fd.getKey() == null) continue;
            if (fd.getDefaultValue() != null && !fd.getDefaultValue().isEmpty()) {
                sampleValues.put(fd.getKey(), fd.getDefaultValue());
            }
        }
        for (FieldDefinitionDto fd : fields) {
            if (fd == null || fd.getKey() == null || excludedKey != null && excludedKey.equals(fd.getKey())) continue;
            if (!sampleValues.containsKey(fd.getKey())) {
                sampleValues.put(fd.getKey(), "«" + (fd.getLabel() == null ? fd.getKey() : fd.getLabel()) + "»");
            }
        }
        Object fanType = sampleValues.get("fanType");
        Object series = sampleValues.get("series");
        sampleValues.put("sys.typeCode", fanType != null ? fanType : "«Обозначение типа продукции»");
        sampleValues.put("sys.seriesName", series != null ? series : "«Серия»");
        sampleValues.put("sys.templateName", templateName != null && !templateName.isBlank() ? templateName : "«Имя шаблона»");
        sampleValues.putIfAbsent("sys.typeName", "«Наименование типа продукции»");
        sampleValues.putIfAbsent("sys.speciesName", "«Вид продукции»");
    }
    public static String validateFormula(String formula, List<FieldDefinitionDto> fields, String excludedKey) {
        if (formula == null || formula.isBlank()) return null;
        if (excludedKey != null && formula.replaceAll("\\s+", "").contains("FIELD('" + excludedKey + "')")) {
            return "Поле не может ссылаться на само себя (FIELD('" + excludedKey + "'))";
        }
        java.util.Set<String> known = new java.util.HashSet<>();
        if (fields != null) for (FieldDefinitionDto fd : fields) if (fd != null && fd.getKey() != null) known.add(fd.getKey());
        for (String[] s : SYS) known.add(s[0]);
        java.util.regex.Matcher fm = java.util.regex.Pattern.compile("FIELD\\(\\s*'([^']*)'\\s*\\)").matcher(formula);
        while (fm.find()) if (!known.contains(fm.group(1))) return "Неизвестный ключ: " + fm.group(1) + " — выберите поле из дерева слева";
        String noStrings = formula.replaceAll("'[^']*'", "''").replaceAll("\"[^\"]*\"", "\"\"");
        java.util.regex.Matcher id = java.util.regex.Pattern.compile("[\\p{L}_][\\p{L}\\p{N}_]*").matcher(noStrings);
        while (id.find()) {
            String word = id.group();
            int p = id.end();
            while (p < noStrings.length() && Character.isWhitespace(noStrings.charAt(p))) p++;
            boolean fn = p < noStrings.length() && noStrings.charAt(p) == '(';
            if (fn || word.equals("true") || word.equals("false")) continue;
            if (!known.contains(word)) return "Неизвестный ключ: " + word + " — выберите поле из дерева слева";
        }
        return null;
    }
    private void updatePreview() {
        String formula = formulaArea.getText() == null ? "" : formulaArea.getText().trim();
        if (formula.isEmpty()) {
            resultLabel.setText(" ");
            errorLabel.setText(" ");
            return;
        }
        // US10.9: ссылка поля на самого себя запрещена
        if (excludedKey != null && formula.replaceAll("\\s+", "")
                .contains("FIELD('" + excludedKey + "')")) {
            resultLabel.setText(" ");
            errorLabel.setText("Поле не может ссылаться на само себя (FIELD('" + excludedKey + "'))");
            setOkEnabled(false);
            return;
        }
        String unknown = findUnknownKey(formula);
        if (unknown != null) {
            resultLabel.setText(" ");
            errorLabel.setText("Неизвестный ключ: " + unknown + " — выберите поле из дерева слева");
            setOkEnabled(false);
            return;
        }
        try {
            String result = FormulaPreviewClient.preview(formula, sampleValues);
            setOkEnabled(true);
            resultLabel.setText(result == null || result.isEmpty() ? "(пусто)" : result);
            errorLabel.setText(" ");
        } catch (Exception ex) {
            resultLabel.setText(" ");
            String msg = ex.getMessage();
            errorLabel.setText("Ошибка: " + (msg == null ? ex.getClass().getSimpleName() : msg));
            setOkEnabled(false);
        }
    }

    private java.util.Set<String> knownKeys() {
        java.util.Set<String> keys = new java.util.HashSet<>();
        for (FieldDefinitionDto fd : fields) if (fd != null && fd.getKey() != null) keys.add(fd.getKey());
        for (String[] s : SYS) keys.add(s[0]);
        return keys;
    }

    /** Возвращает первый неизвестный ключ формулы или null. */
    private String findUnknownKey(String formula) {
        java.util.Set<String> known = knownKeys();
        // FIELD('ключ') — проверяем аргумент
        java.util.regex.Matcher fm = java.util.regex.Pattern.compile("FIELD\\(\\s*'([^']*)'\\s*\\)").matcher(formula);
        while (fm.find()) {
            String k = fm.group(1);
            if (!known.contains(k)) return k;
        }
        // строковые литералы убираем, чтобы не проверять текст в кавычках
        String noStrings = formula.replaceAll("'[^']*'", "''").replaceAll("\"[^\"]*\"", "\"\"");
        java.util.regex.Matcher id = java.util.regex.Pattern.compile("[\\p{L}_][\\p{L}\\p{N}_]*").matcher(noStrings);
        while (id.find()) {
            String word = id.group();
            int p = id.end();
            while (p < noStrings.length() && Character.isWhitespace(noStrings.charAt(p))) p++;
            boolean isFunction = p < noStrings.length() && noStrings.charAt(p) == '(';
            if (isFunction || word.equals("true") || word.equals("false")) continue;
            if (!known.contains(word)) return word;
        }
        return null;
    }
    public java.util.Optional<String> showAndWait() {
        return dialog.showAndWait();
    }
}
