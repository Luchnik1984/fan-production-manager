package com.fanproduction.gui.dialog;

import com.fanproduction.core.dto.FieldInfoDto;
import com.fanproduction.gui.client.CardTypeFieldsClient;
import com.fanproduction.gui.client.FormulaPreviewClient;
import com.fanproduction.gui.component.ConditionEditor;
import com.fanproduction.gui.dto.config.OnSelectActionDto;
import com.fanproduction.gui.dto.fan.FieldDefinitionDto;
import com.fanproduction.gui.dto.fan.FieldType;
import com.fanproduction.gui.util.FieldKeysCatalog;
import com.fanproduction.gui.util.TemplateControllerHelper;
import com.fanproduction.gui.util.ComboBoxUtils;
import com.fanproduction.gui.component.PreviewPanel;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Window;
import lombok.extern.slf4j.Slf4j;

import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Диалог редактирования одного поля шаблона (US9.3 + рефакторинг US9.9.e.1).
 * <p>
 * <b>Что нового (US9.9.e.1):</b>
 * <ul>
 *   <li>{@code pullFrom} — {@link TableView} с двумя ComboBox (source из
 *       {@link CardTypeFieldsClient}, target из полей шаблона) + кнопки.</li>
 *   <li>{@code targetFieldName} — {@link ComboBox} полей шаблона.</li>
 *   <li>{@code visibleIf.field} / {@code requiredIf.field} — {@link ComboBox}
 *       полей шаблона + системные.</li>
 *   <li>{@code onSelect.action} — {@link ComboBox} ({@code ADD_TO_PRODUCT}).</li>
 *   <li>Русские подписи для технических терминов.</li>
 *   <li>Блок «Проверить формулу» для {@code COMPUTED} с предпросмотром
 *       через {@link FormulaPreviewClient}.</li>
 * </ul>
 * <p>
 * <b>Без изменений:</b> key, label, type, required, defaultValue, hint, order;
 * options (COMBOBOX); referenceType, role, addToProduct (SELECTABLE);
 * формула (COMPUTED); структура вкладок; словарь типов справа.
 */
@Slf4j
public class FieldEditDialog {

    // ==========================================================
    // КОНСТАНТЫ
    // ==========================================================

    private static final List<String> REFERENCE_TYPES = List.of(
            "MOTOR", "MOTOR_WHEEL", "RADIAL_WHEEL", "AXIAL_WHEEL", "COMPONENT");

    private static final List<String> CONDITION_OPERATORS = List.of(
            "EQUALS", "NOT_EQUALS", "NOT_EMPTY", "EMPTY", "IN");

    private static final List<String> ON_SELECT_ACTIONS = List.of("ADD_TO_PRODUCT");

    // ==========================================================
    // DTO ДЛЯ ТАБЛИЦЫ pullFrom
    // ==========================================================

    /** Строка таблицы pullFrom: source (поле связанной сущности) → target (поле шаблона). */
    public static class PullFromRow {
        private final SimpleStringProperty sourceKey = new SimpleStringProperty();
        private final SimpleStringProperty targetKey = new SimpleStringProperty();

        public PullFromRow() {}

        public PullFromRow(String sourceKey, String targetKey) {
            this.sourceKey.set(sourceKey);
            this.targetKey.set(targetKey);
        }

        public SimpleStringProperty sourceKeyProperty() { return sourceKey; }
        public SimpleStringProperty targetKeyProperty() { return targetKey; }

        public String getSourceKey() { return sourceKey.get(); }
        public void setSourceKey(String v) { sourceKey.set(v); }

        public String getTargetKey() { return targetKey.get(); }
        public void setTargetKey(String v) { targetKey.set(v); }
    }

    // ==========================================================
    // СОСТОЯНИЕ
    // ==========================================================

    private final Dialog<ButtonType> dialog;
    private final boolean isNew;
    private final String currentFieldKey;
    private final int displayOrder;
    private final Predicate<String> isKeyDuplicate;
    private final List<FieldDefinitionDto> templateFields;

    // --- Основные поля ---
    private final TextField keyField = new TextField();
    private final Label keyErrorLabel = new Label();
    private boolean autoKeySetting = false;
    private String lastAutoKey = null;
    private final TextField labelField = new TextField();
    private final ComboBox<FieldType> typeCombo = new ComboBox<>();
    private final CheckBox requiredCheck = new CheckBox("Обязательное поле");
    private final CheckBox readOnlyCheck = new CheckBox("Неизменяемое (только чтение)");
    private final TextField defaultValueField = new TextField();
    private final com.fanproduction.gui.component.GroupedFieldPicker defaultFromCombo = new com.fanproduction.gui.component.GroupedFieldPicker("Не выбран");
    private final TextField hintField = new TextField();
    private final TextField orderField = new TextField();

    /** Группа (секция) формы — редактируемый список типовых значений. */
    private final ComboBox<String> groupCombo = new ComboBox<>();

    // --- COMBOBOX ---
    private final TextArea optionsField = new TextArea();

    // --- SELECTABLE ---
    private final ComboBox<String> referenceTypeCombo = new ComboBox<>();
    private final ComboBox<String> targetFieldNameCombo = new ComboBox<>();
    private final TextField roleField = new TextField();
    private final CheckBox addToProductCheck = new CheckBox("Добавлять в компоненты изделия");

    // --- COMPUTED ---
    private final TextArea formulaArea = new TextArea();

    // --- pullFrom (tableView) ---
    private final ObservableList<PullFromRow> pullFromRows = FXCollections.observableArrayList();
    private TableView<PullFromRow> pullFromTable;
    private final ObservableList<String> cardTypeFieldKeys = FXCollections.observableArrayList();
    private final ObservableList<String> templateFieldKeysCache = FXCollections.observableArrayList();

    // --- Conditions ---
    private ConditionEditor visibleIfEditor;
    private ConditionEditor requiredIfEditor;

    // --- onSelect ---
    private final ComboBox<String> onSelectActionCombo = new ComboBox<>();
    private final TextField onSelectRoleField = new TextField();
    private final TextField onSelectQuantityField = new TextField();

    // --- Секции ---
    private VBox comboBoxParams;
    private VBox selectableParams;
    private VBox computedParams;
    private VBox pullFromSection;
    private PreviewPanel formulaPreviewBlock;

    private final TabPane tabs;
    private final Tab mainTab;
    private final Tab advancedTab;

    private Label typeDictionaryLabel;

    private FieldDefinitionDto result;

    // ==========================================================
    // КОНСТРУКТОР
    // ==========================================================

    public FieldEditDialog(Window owner,
                           FieldDefinitionDto existing,
                           int defaultDisplayOrder,
                           Predicate<String> isKeyDuplicate,
                           List<FieldDefinitionDto> templateFields) {
        this.isNew = (existing == null);
        this.currentFieldKey = existing != null ? existing.getKey() : null;
        this.displayOrder = existing != null && existing.getDisplayOrder() != null
                ? existing.getDisplayOrder() : defaultDisplayOrder;
        this.isKeyDuplicate = isKeyDuplicate != null ? isKeyDuplicate : key -> false;
        this.templateFields = templateFields != null ? templateFields : List.of();
        this.templateFieldKeysCache.addAll(FieldKeysCatalog.collect(this.templateFields));
        this.groupCombo.setValue(existing != null ? existing.getGroup() : null);

        this.dialog = TemplateControllerHelper.buildDialog(
                isNew ? "Добавить поле" : "Редактировать поле: " + existing.getKey(), owner);
        dialog.setResizable(true);
        dialog.getDialogPane().setPrefWidth(1000);
        dialog.getDialogPane().setPrefHeight(720);

        tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        mainTab = new Tab("Основные", buildMainTab());
        mainTab.setClosable(false);
        tabs.getTabs().add(mainTab);

        advancedTab = new Tab("Дополнительно", buildAdvancedTab());
        advancedTab.setClosable(false);
        tabs.getTabs().add(advancedTab);

        dialog.getDialogPane().setContent(tabs);

        if (existing != null) {
            fromField(existing);
        } else {
            resetDefaults();
        }

        typeCombo.valueProperty().addListener((obs, old, val) -> {
            updateTypeSpecificVisibility(val);
            updateTypeDictionary(val);
            updateTypeTabHint(val);
            // Если SELECTABLE — загрузить поля связанной сущности
            if (val == FieldType.SELECTABLE) {
                loadCardTypeFields(referenceTypeCombo.getValue());
            }
        });

        referenceTypeCombo.valueProperty().addListener((obs, old, val) -> {
            if (typeCombo.getValue() == FieldType.SELECTABLE) {
                loadCardTypeFields(val);
            }
        });

        updateTypeSpecificVisibility(typeCombo.getValue());
        updateTypeDictionary(typeCombo.getValue());
        updateTypeTabHint(typeCombo.getValue());

        // Валидация ДО закрытия
        Button okButton = (Button) dialog.getDialogPane().lookupButton(
                dialog.getDialogPane().getButtonTypes().get(0));
        okButton.addEventFilter(ActionEvent.ACTION, event -> {
            FieldDefinitionDto collected = collectAndValidate();
            if (collected == null) {
                event.consume();
            } else {
                this.result = collected;
            }
        });
    }

    public FieldDefinitionDto showAndGet() {
        dialog.showAndWait();
        return result;
    }

    // ==========================================================
    // ВКЛАДКА «ОСНОВНЫЕ»
    // ==========================================================

    private Node buildMainTab() {
        GridPane grid = TemplateControllerHelper.buildGrid();
        int row = 0;

        keyField.setPromptText("series, ductSize, motorWheelId...");

        // US10.9: проверка ключа на лету и автогенерация из наименования
        keyField.textProperty().addListener((obs, old, val) -> {
            if (!autoKeySetting) { lastAutoKey = null; }
            updateKeyError();
        });
        labelField.textProperty().addListener((obs, old, val) -> {
            if (!isNew) { return; }
            String current = keyField.getText() == null ? "" : keyField.getText();
            if (current.isEmpty() || current.equals(lastAutoKey)) {
                String generated = generateKey(val);
                if (!generated.isEmpty() && isKeyDuplicate.test(generated)) {
                    String base = generated; int n = 2;
                    while (isKeyDuplicate.test(generated)) { generated = base + "_" + n++; }
                }
                autoKeySetting = true;
                try { keyField.setText(generated); } finally { autoKeySetting = false; }
                lastAutoKey = generated;
                updateKeyError();
            }
        });
        labelField.setPromptText("Серия, Типоразмер, Мотор-колесо...");
        defaultValueField.setPromptText("Необязательно");
        defaultFromCombo.setClearOptionText("— не задан —");
        java.util.List<com.fanproduction.gui.util.FieldKeyOption> fromOptions = new java.util.ArrayList<>();
        for (com.fanproduction.gui.util.FieldKeyOption o : com.fanproduction.gui.util.FieldKeysCatalog.options(templateFields)) {
            if ("Вычисляемые".equals(o.group())) continue;
            if (o.key().equals(currentFieldKey)) continue;
            fromOptions.add(o);
        }
        defaultFromCombo.setOptions(fromOptions);
        defaultFromCombo.setPrefWidth(320);
        defaultFromCombo.valueProperty().addListener((o, a, b) -> defaultValueField.setDisable(b != null));
        defaultValueField.textProperty().addListener((o, a, b) -> defaultFromCombo.setDisable(b != null && !b.isBlank()));
        hintField.setPromptText("Подсказка под полем");

        typeCombo.getItems().setAll(FieldType.values());
        typeCombo.valueProperty().addListener((o, a, b) -> applyComputedReadOnly(b));
        typeCombo.setPrefWidth(220);

        orderField.setText(String.valueOf(displayOrder));
        orderField.setPrefWidth(100);

        // Группа (секция) формы: типовые значения + возможность ввести своё
        groupCombo.setEditable(true);
        groupCombo.getItems().setAll("Основные", "Электрика", "Исполнение",
                "Комплектующие", "Аэродинамика", "Габариты");
        groupCombo.setPrefWidth(220);
        groupCombo.getEditor().setPromptText("Например, Электрика");

        // US10.9: сначала Наименование, затем Ключ поля
        grid.add(helpLabel("Наименование:*", "templates.field-editor.props.label"), 0, row);
        grid.add(labelField, 1, row++);
        grid.add(helpLabel("Ключ поля:*", "templates.field-editor.props.key"), 0, row);
        grid.add(keyField, 1, row++);
        keyErrorLabel.setStyle("-fx-text-fill: #c62828; -fx-font-size: 11px;");
        grid.add(keyErrorLabel, 1, row++);
        grid.add(helpLabel("Тип:*", "templates.field-editor.types"), 0, row);
        grid.add(typeCombo, 1, row++);
        grid.add(new Label(""), 0, row);
        grid.add(withHelp(requiredCheck, "templates.field-editor.props.required"), 1, row++);
        grid.add(withHelp(readOnlyCheck, "templates.field-editor.props.readonly"), 1, row++);
        grid.add(helpLabel("Источник значения по умолчанию:", "templates.field-editor.props.default-from"), 0, row);
        grid.add(defaultFromCombo, 1, row++);
        grid.add(helpLabel("Значение по умолчанию:", "templates.field-editor.props.default"), 0, row);
        grid.add(defaultValueField, 1, row++);
        grid.add(helpLabel("Подсказка:", "templates.field-editor.props.hint"), 0, row);
        grid.add(hintField, 1, row++);
        grid.add(helpLabel("Порядок отображения:", "templates.field-editor.props.order"), 0, row);
        grid.add(orderField, 1, row++);
        grid.add(helpLabel("Группа (секция):", "templates.field-editor.props.group"), 0, row);
        grid.add(groupCombo, 1, row++);

        typeDictionaryLabel = new Label();
        typeDictionaryLabel.setWrapText(true);
        typeDictionaryLabel.setStyle(
                "-fx-background-color: #F5F5F5; -fx-padding: 15; " +
                        "-fx-border-color: #E0E0E0; -fx-border-radius: 3; " +
                        "-fx-font-size: 11px;");

        ScrollPane dictScroll = new ScrollPane(typeDictionaryLabel);
        dictScroll.setFitToWidth(true);
        dictScroll.setPrefWidth(320);
        dictScroll.setMinWidth(260);
        dictScroll.setStyle("-fx-background-color: transparent;");

        VBox dictContainer = new VBox(5, new Label("Описание типа:"), dictScroll);
        dictContainer.getChildren().get(0).setStyle("-fx-font-weight: bold;");
        VBox.setVgrow(dictScroll, Priority.ALWAYS);

        VBox leftBox = new VBox(grid);
        leftBox.setPadding(new Insets(0, 15, 0, 0));
        HBox.setHgrow(leftBox, Priority.ALWAYS);

        HBox split = new HBox(10, leftBox, dictContainer);
        split.setPadding(new Insets(10));

        return split;
    }

    private void updateTypeDictionary(FieldType type) {
        if (typeDictionaryLabel == null) return;
        typeDictionaryLabel.setText(describeType(type));
    }

    private String describeType(FieldType type) {
        if (type == null) return "Выберите тип поля.";
        return switch (type) {
            case TEXT -> """
                    TEXT — обычное текстовое поле.
                    
                    Пример: «P», «40-20», «VRK-PatAIR».
                    
                    • Обязательные поля: ключ, наименование.
                    • Параметров на «Дополнительно» нет.
                    """;
            case NUMBER -> """
                    NUMBER — целое число.
                    
                    Пример: 4 (полюсность), 8 (количество лопастей).
                    """;
            case DOUBLE -> """
                    DOUBLE — дробное число.
                    
                    Пример: 5.5 (мощность кВт), 22.2 (размер колеса).
                    """;
            case BOOLEAN -> """
                    BOOLEAN — галочка (да / нет).
                    
                    Пример: isPartnerProduction, fireproof.
                    """;
            case COMBOBOX -> """
                    COMBOBOX — выпадающий список.
                    
                    ⚠ На «Дополнительно» ОБЯЗАТЕЛЬНО:
                      • options — варианты через запятую
                        (например: «2, 4, 6, 8»).
                    """;
            case SELECTABLE -> """
                    SELECTABLE — выбор связанной сущности.
                    
                    ⚠ На «Дополнительно» ОБЯЗАТЕЛЬНО:
                      • referenceType — тип сущности
                        (MOTOR, MOTOR_WHEEL, RADIAL_WHEEL,
                        AXIAL_WHEEL, COMPONENT).
                    
                    Необязательно:
                      • targetFieldName — куда сохранять
                        отображаемое имя;
                      • роль компонента;
                      • addToProduct — добавлять в компоненты;
                      • pullFrom — наследование полей.
                    """;
            case COMPUTED -> """
                    COMPUTED — вычисляемое поле (формула DSL).
                    
                    ⚠ На «Дополнительно» ОБЯЗАТЕЛЬНО:
                      • formula — выражение на DSL.
                    
                    Нажмите «▶ Вычислить» для проверки
                    формулы на тестовых значениях.
                    """;
            case SEPARATOR -> """
                    SEPARATOR — заголовок-разделитель.
                    
                    • Значение поля — заголовок секции.
                    • В правиле маркировки не участвует.
                    """;
            case HIDDEN -> """
                    HIDDEN — скрытое поле.
                    
                    • Не показывается пользователю.
                    • Может участвовать в маркировке через FIELD(...).
                    """;
        };
    }

    private void updateTypeTabHint(FieldType type) {
        if (advancedTab == null) return;
        boolean needsAdvanced = type == FieldType.COMBOBOX
                || type == FieldType.SELECTABLE
                || type == FieldType.COMPUTED;
        advancedTab.setText(needsAdvanced ? "Дополнительно ⚠" : "Дополнительно");
    }

    // ==========================================================
    // ВКЛАДКА «ДОПОЛНИТЕЛЬНО»
    // ==========================================================

    private Node buildAdvancedTab() {
        VBox content = new VBox(15);
        content.setPadding(new Insets(15));

        Label typeSectionTitle = new Label("Параметры типа");
        typeSectionTitle.setStyle("-fx-font-weight: bold;");

        comboBoxParams = wrapSection(buildComboBoxParams());
        selectableParams = wrapSection(buildSelectableParams());
        computedParams = wrapSection(buildComputedParams());

        pullFromSection = wrapSection(buildPullFromSection());

        Label conditionsTitle = new Label("Условия");
        conditionsTitle.setStyle("-fx-font-weight: bold;");

        visibleIfEditor = new ConditionEditor(
                "Показывать, только если:", templateFields, 220);
        requiredIfEditor = new ConditionEditor(
                "Обязательно, только если:", templateFields, 220);
        VBox conditionsBox = new VBox(10);
        conditionsBox.getChildren().addAll(
                withHelp(new Label("Показывать только если (visibleIf):"), "templates.field-editor.props.visible-if"),
                visibleIfEditor,
                withHelp(new Label("Обязательно только если (requiredIf):"), "templates.field-editor.props.required-if"),
                requiredIfEditor);

        Label sideTitle = new Label("Действие при выборе");
        sideTitle.setStyle("-fx-font-weight: bold;");

        GridPane sideGrid = TemplateControllerHelper.buildGrid();
        sideGrid.setPadding(new Insets(0));
        int row = 0;
        onSelectActionCombo.getItems().setAll(ON_SELECT_ACTIONS);
        onSelectActionCombo.setPrefWidth(220);
        onSelectActionCombo.setPromptText("Действие при выборе");   // ← задаём ДО installClearOption
        ComboBoxUtils.installClearOption(onSelectActionCombo, "— не выбрано —");
        onSelectRoleField.setPromptText("Ступица");
        onSelectQuantityField.setPromptText("1.0");

        sideGrid.add(new Label("Действия:"), 0, row);
        sideGrid.add(onSelectActionCombo, 1, row++);
        sideGrid.add(new Label("Роли:"), 0, row);
        sideGrid.add(onSelectRoleField, 1, row++);
        sideGrid.add(new Label("Количества:"), 0, row);
        sideGrid.add(onSelectQuantityField, 1, row++);

        content.getChildren().addAll(
                typeSectionTitle, comboBoxParams, selectableParams, computedParams,
                new Separator(),
                conditionsTitle, conditionsBox,
                new Separator(),
                pullFromSection,
                new Separator(),
                withHelp(sideTitle, "templates.field-editor.props.on-select"), sideGrid);

        return wrapInScroll(content);
    }

    // ==========================================================
    // COMBOBOX PARAMS
    // ==========================================================

    private Node buildComboBoxParams() {
        GridPane grid = TemplateControllerHelper.buildGrid();
        grid.setPadding(new Insets(0));
        optionsField.setPromptText("2, 4, 6, 8 — через запятую");
        optionsField.setPrefRowCount(3);
        optionsField.setWrapText(true);
        optionsField.setPrefWidth(350);
        // US10.9: поле авторасширяется по содержимому (от 3 до 10 строк)
        optionsField.textProperty().addListener((o, a, b) -> {
            int lines = 1;
            int chars = b == null ? 0 : b.length();
            if (b != null) for (int k = 0; k < b.length(); k++) if (b.charAt(k) == '\n') lines++;
            int wrapped = (int) Math.ceil(chars / 45.0);
            optionsField.setPrefRowCount(Math.max(3, Math.min(10, Math.max(lines, wrapped))));
        });
        grid.add(new Label("options (через запятую):*"), 0, 0);
        grid.add(optionsField, 1, 0);
        return grid;
    }

    // ==========================================================
    // SELECTABLE PARAMS
    // ==========================================================

    private Node buildSelectableParams() {
        GridPane grid = TemplateControllerHelper.buildGrid();
        grid.setPadding(new Insets(0));

        referenceTypeCombo.getItems().setAll(REFERENCE_TYPES);
        referenceTypeCombo.setPrefWidth(220);
        referenceTypeCombo.setPromptText("Тип связанной сущности"); // ← задаём ДО installClearOption
        ComboBoxUtils.installClearOption(referenceTypeCombo, "— не выбрано —");

        targetFieldNameCombo.setPrefWidth(320);
        targetFieldNameCombo.setMaxWidth(Double.MAX_VALUE);
        targetFieldNameCombo.setPromptText("Поле для сохранения отображаемого имени");
        targetFieldNameCombo.setEditable(false);
        targetFieldNameCombo.setItems(templateFieldKeysCache);
        ComboBoxUtils.installClearOption(targetFieldNameCombo, "— не выбрано —");

        roleField.setPromptText("Роль компонента (например, Ступица колеса)");

        int row = 0;
        grid.add(new Label("Тип связанной сущности (referenceType):*"), 0, row);
        grid.add(referenceTypeCombo, 1, row++);
        grid.add(new Label("Поле для отображения (targetFieldName):"), 0, row);
        grid.add(targetFieldNameCombo, 1, row++);
        grid.add(new Label("Роль (role):"), 0, row);
        grid.add(roleField, 1, row++);
        grid.add(new Label(""), 0, row);
        grid.add(addToProductCheck, 1, row++);
        return grid;
    }

    // ==========================================================
    // COMPUTED PARAMS + ПРЕДПРОСМОТР ФОРМУЛЫ
    // ==========================================================

    private Node buildComputedParams() {
        VBox container = new VBox(10);

        GridPane grid = TemplateControllerHelper.buildGrid();
        grid.setPadding(new Insets(0));

        formulaArea.setPromptText("FLOOR(DIVIDE(FIELD('wheelSize'), 10))");
        formulaArea.setPrefRowCount(4);
        formulaArea.setWrapText(true);

        Button helpButton = new Button("📖");
        helpButton.setTooltip(new Tooltip("Справочник по DSL"));
        helpButton.setOnAction(e -> com.fanproduction.gui.help.HelpCenter.open("templates.field-editor.formula"));

        Button constructorButton = new Button("🧩 Конструктор формулы…");
        constructorButton.setOnAction(e -> new com.fanproduction.gui.dialog.FormulaConstructorDialog(
                dialog.getOwner(), formulaArea.getText(), templateFields, currentFieldKey, null).showAndWait()
                .ifPresent(formulaArea::setText));
        HBox formulaBox = new HBox(5, formulaArea, helpButton, constructorButton);
        HBox.setHgrow(formulaArea, Priority.ALWAYS);
        formulaArea.setMaxWidth(Double.MAX_VALUE);

        javafx.scene.control.Tooltip formulaTip = new javafx.scene.control.Tooltip("Значение этого поля в карточке. Итоговая маркировка собирается в «Правиле полной маркировки».");
        Tooltip.install(formulaArea, formulaTip);
        grid.add(new Label("Формула поля:*"), 0, 0);
        grid.add(formulaBox, 1, 0);

        Label hint = new Label(
                "Примеры: MAP(FIELD('voltage'), {380: 'D', 220: 'E'}), " +
                        "FLOOR(DIVIDE(FIELD('wheelSize'), 10)), CONCAT(FIELD('series'), '-', FIELD('size'))");
        hint.setStyle("-fx-text-fill: #888; -fx-font-family: monospace; -fx-font-size: 10px;");
        hint.setWrapText(true);
        grid.add(hint, 1, 1);

        container.getChildren().add(grid);
        return container;
    }

    // ==========================================================
    // PULLFROM SECTION (TableView)
    // ==========================================================

    private Node buildPullFromSection() {
        VBox box = new VBox(8);

        Label title = new Label("Наследование полей (pullFrom):");
        title.setStyle("-fx-font-weight: bold;");

        Label hint = new Label(
                """
                        При выборе значения в этом поле — значения из связанной сущности \
                        автоматически подставятся в указанные поля шаблона.""");
        hint.setStyle("-fx-text-fill: #888; -fx-font-size: 10px;");
        hint.setWrapText(true);

        pullFromTable = new TableView<>();
        pullFromTable.setItems(pullFromRows);
        pullFromTable.setEditable(true);
        pullFromTable.setPrefHeight(160);
        pullFromTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<PullFromRow, String> sourceCol = new TableColumn<>("Поле в связанной сущности");
        sourceCol.setCellValueFactory(cd -> cd.getValue().sourceKeyProperty());
        sourceCol.setCellFactory(col -> new ComboInTableCell(cardTypeFieldKeys, 0));
        sourceCol.setPrefWidth(240);

        TableColumn<PullFromRow, String> targetCol = new TableColumn<>("Поле в шаблоне");
        targetCol.setCellValueFactory(cd -> cd.getValue().targetKeyProperty());
        targetCol.setCellFactory(col -> new ComboInTableCell(templateFieldKeysCache, 1));
        targetCol.setPrefWidth(240);

        TableColumn<PullFromRow, Void> deleteCol = new TableColumn<>("");
        deleteCol.setCellFactory(col -> new TableCell<>() {
            private final Button deleteBtn = new Button("✖");
            {
                deleteBtn.setStyle("-fx-background-color: transparent; -fx-text-fill: red;");
                deleteBtn.setOnAction(e -> {
                    PullFromRow row = getTableRow() != null ? getTableRow().getItem() : null;
                    if (row != null) pullFromRows.remove(row);
                });
            }
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : deleteBtn);
            }
        });
        deleteCol.setPrefWidth(40);
        deleteCol.setResizable(false);

        pullFromTable.getColumns().add(sourceCol);
        pullFromTable.getColumns().add(targetCol);
        pullFromTable.getColumns().add(deleteCol);

        Button addPairButton = new Button("+ Добавить пару");
        addPairButton.setOnAction(e -> pullFromRows.add(new PullFromRow()));

        box.getChildren().addAll(withHelp(title, "templates.field-editor.props.pull-from"), hint, pullFromTable, addPairButton);
        return box;
    }

    /**
     * ComboBox в ячейке таблицы pullFrom.
     * <p>
     * <b>Ключевое:</b> ComboBox ссылается на тот же {@link ObservableList}, что
     * и источник данных (а не на копию). При изменении списка (например, при
     * асинхронной загрузке полей связанной сущности) ComboBox обновится
     * автоматически — без {@code TableView.refresh()}.
     * <p>
     * Индекс колонки ({@code 0} — source, {@code 1} — target) передаётся
     * явно, чтобы избежать сравнения по идентичности колонок
     * ({@code getTableColumn() == getTableView().getColumns().get(0)}).
     */
    private static class ComboInTableCell extends TableCell<PullFromRow, String> {
        private final ComboBox<String> combo;
        private final int columnIndex;

        ComboInTableCell(ObservableList<String> options, int columnIndex) {
            this.columnIndex = columnIndex;
            this.combo = new ComboBox<>(options);   // ← ссылка, не копия
            this.combo.setPrefWidth(200);
            this.combo.setEditable(false);
            this.combo.valueProperty().addListener((obs, old, val) -> {
                if (getIndex() < 0 || getIndex() >= getTableView().getItems().size()) return;
                PullFromRow row = getTableView().getItems().get(getIndex());
                if (row != null) {
                    if (columnIndex == 0) {
                        row.setSourceKey(val);
                    } else {
                        row.setTargetKey(val);
                    }
                }
            });
        }

        @Override
        protected void updateItem(String item, boolean empty) {
            super.updateItem(item, empty);
            if (empty) {
                setGraphic(null);
            } else {
                combo.setValue(getItem());
                setGraphic(combo);
            }
        }
    }

    /**
     * Асинхронно загружает ключи полей связанной сущности по referenceType.
     * <p>
     * Результат пишется в {@link #cardTypeFieldKeys} (ObservableList), на который
     * ссылаются ComboBox'ы в ячейках pullFrom-таблицы. При {@code setAll} —
     * ComboBox'ы обновляются автоматически.
     */
    private void loadCardTypeFields(String referenceType) {
        if (referenceType == null || referenceType.isBlank()) {
            cardTypeFieldKeys.clear();
            return;
        }

        new Thread(() -> {
            try {
                List<FieldInfoDto> fields = CardTypeFieldsClient.getFields(referenceType);
                List<String> keys = fields.stream()
                        .map(FieldInfoDto::key)
                        .collect(Collectors.toList());
                log.info("FieldEditDialog: загружено {} полей для referenceType={}",
                        keys.size(), referenceType);
                Platform.runLater(() -> cardTypeFieldKeys.setAll(keys));
            } catch (Exception e) {
                log.warn("FieldEditDialog: не удалось загрузить поля для {}: {}",
                        referenceType, e.getMessage(), e);
            }
        }, "FieldEditDialog-cardTypeFields").start();
    }

    // ==========================================================
    // ВИДИМОСТЬ
    // ==========================================================

    private void updateTypeSpecificVisibility(FieldType type) {
        boolean isCombo = type == FieldType.COMBOBOX;
        boolean isSelectable = type == FieldType.SELECTABLE;
        boolean isComputed = type == FieldType.COMPUTED;

        setVisible(comboBoxParams, isCombo);
        setVisible(selectableParams, isSelectable);
        setVisible(computedParams, isComputed);
        setVisible(pullFromSection, isSelectable);
    }

    private void setVisible(Node node, boolean visible) {
        if (node == null) return;
        node.setVisible(visible);
        node.setManaged(visible);
    }

    // ==========================================================
    // ЗАПОЛНЕНИЕ
    // ==========================================================

    private void resetDefaults() {
        keyField.setText("");
        labelField.setText("");
        typeCombo.setValue(FieldType.TEXT);
        requiredCheck.setSelected(false);
        defaultValueField.setText("");
        defaultFromCombo.clearSelection();
        defaultValueField.setDisable(false);
        defaultFromCombo.setDisable(false);
        hintField.setText("");
        orderField.setText(String.valueOf(displayOrder));
    }

    private void fromField(FieldDefinitionDto f) {
        keyField.setText(f.getKey());
        updateKeyError();
        labelField.setText(f.getLabel());
        typeCombo.setValue(f.getType() != null ? f.getType() : FieldType.TEXT);
        requiredCheck.setSelected(f.isRequired());
        readOnlyCheck.setSelected(Boolean.TRUE.equals(f.getReadOnly()));
        defaultValueField.setText(f.getDefaultValue() != null ? f.getDefaultValue() : "");
        defaultFromCombo.selectByKey(f.getDefaultFrom());
        defaultValueField.setDisable(defaultFromCombo.getValue() != null);
        defaultFromCombo.setDisable(defaultValueField.getText() != null && !defaultValueField.getText().isBlank());
        applyComputedReadOnly(typeCombo.getValue());
        hintField.setText(f.getHint() != null ? f.getHint() : "");
        orderField.setText(f.getDisplayOrder() != null
                ? String.valueOf(f.getDisplayOrder()) : String.valueOf(displayOrder));

        if (f.getOptions() != null) {
            optionsField.setText(String.join(", ", f.getOptions()));
        }
        referenceTypeCombo.setValue(f.getReferenceType());
        targetFieldNameCombo.setValue(f.getTargetFieldName());
        roleField.setText(f.getRole() != null ? f.getRole() : "");
        addToProductCheck.setSelected(Boolean.TRUE.equals(f.getAddToProduct()));
        formulaArea.setText(f.getFormula() != null ? f.getFormula() : "");

        // pullFrom — заполнить строки
        if (f.getPullFrom() != null && !f.getPullFrom().isEmpty()) {
            for (Map.Entry<String, String> e : f.getPullFrom().entrySet()) {
                pullFromRows.add(new PullFromRow(e.getKey(), e.getValue()));
            }
            // Загрузить cardTypeFields для referenceType
            if (f.getReferenceType() != null && !f.getReferenceType().isBlank()) {
                loadCardTypeFields(f.getReferenceType());
            }
        }

        visibleIfEditor.setCondition(f.getVisibleIf());
        requiredIfEditor.setCondition(f.getRequiredIf());

        if (f.getOnSelect() != null) {
            onSelectActionCombo.setValue(f.getOnSelect().getAction());
            onSelectRoleField.setText(f.getOnSelect().getRole() != null ? f.getOnSelect().getRole() : "");
            onSelectQuantityField.setText(f.getOnSelect().getQuantity() != null
                    ? String.valueOf(f.getOnSelect().getQuantity()) : "");
        }
    }

    // ==========================================================
    // ВАЛИДАЦИЯ И СБОР
    // ==========================================================


    /** US10.9: COMPUTED всегда только для чтения; для остальных типов галочка снова доступна. */
    private void applyComputedReadOnly(FieldType type) {
        boolean computed = type == FieldType.COMPUTED;
        if (computed) {
            readOnlyCheck.setSelected(true);
            readOnlyCheck.setDisable(true);
            readOnlyCheck.setTooltip(new Tooltip("Вычисляемое поле всегда только для чтения"));
            defaultValueField.setDisable(true);
            defaultFromCombo.setDisable(true);
        } else {
            if (readOnlyCheck.isDisabled()) readOnlyCheck.setSelected(false);
            readOnlyCheck.setDisable(false);
            readOnlyCheck.setTooltip(null);
            boolean hasSource = defaultFromCombo.getValue() != null;
            boolean hasDefault = defaultValueField.getText() != null && !defaultValueField.getText().isBlank();
            defaultValueField.setDisable(hasSource);
            defaultFromCombo.setDisable(hasDefault);
        }
    }

    private FieldDefinitionDto collectAndValidate() {
        String key = keyField.getText().trim();
        String label = labelField.getText().trim();
        FieldType type = typeCombo.getValue();

        if (key.isEmpty()) {
            alert("Ключ поля обязателен");
            focusField(keyField, mainTab);
            return null;
        }
        String keyProblem = validateKeyMessage(key);
        if (keyProblem != null) {
            alert(keyProblem);
            focusField(keyField, mainTab);
            return null;
        }
        if (isKeyDuplicate.test(key)) {
            alert("Поле с ключом '" + key + "' уже существует");
            focusField(keyField, mainTab);
            return null;
        }
        if (label.isEmpty()) {
            alert("Наименование обязательно");
            focusField(labelField, mainTab);
            return null;
        }
        if (type == null) {
            alert("Тип обязателен");
            focusField(typeCombo, mainTab);
            return null;
        }

        if (type == FieldType.COMBOBOX && optionsField.getText().trim().isEmpty()) {
            alert("Для COMBOBOX необходимо указать options " +
                    "(вкладка «Дополнительно» → «Параметры типа» → options)");
            tabs.getSelectionModel().select(advancedTab);
            focusField(optionsField, advancedTab);
            return null;
        }
        if (type == FieldType.SELECTABLE) {
            if (referenceTypeCombo.getValue() == null || referenceTypeCombo.getValue().isEmpty()) {
                alert("Для SELECTABLE необходимо указать referenceType " +
                        "(вкладка «Дополнительно» → «Параметры типа» → referenceType)");
                tabs.getSelectionModel().select(advancedTab);
                focusField(referenceTypeCombo, advancedTab);
                return null;
            }
        }
        if (type == FieldType.COMPUTED) {
            String formulaProblem = FormulaConstructorDialog.validateFormula(formulaArea.getText(), templateFields, currentFieldKey);
            if (formulaProblem != null) {
                alert(formulaProblem);
                focusField(formulaArea, advancedTab);
                return null;
            }
        }
        if (type == FieldType.COMPUTED && formulaArea.getText().trim().isEmpty()) {
            alert("Для COMPUTED необходимо указать formula " +
                    "(вкладка «Дополнительно» → «Параметры типа» → formula)");
            tabs.getSelectionModel().select(advancedTab);
            focusField(formulaArea, advancedTab);
            return null;
        }

        // Валидация pullFrom: targetKey ∈ fieldsJson
        Set<String> templateKeys = templateFields.stream()
                .map(FieldDefinitionDto::getKey)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        for (PullFromRow row : pullFromRows) {
            String src = row.getSourceKey();
            String tgt = row.getTargetKey();
            if (src == null || src.isBlank() || tgt == null || tgt.isBlank()) {
                alert("В таблице «Наследование полей» есть незаполненные строки. " +
                        "Заполните оба поля или удалите строку.");
                tabs.getSelectionModel().select(advancedTab);
                return null;
            }
            if (!templateKeys.contains(tgt)) {
                alert("Поле-приёмник '" + tgt + "' не найдено в шаблоне. " +
                        "Создайте его в редакторе полей или выберите другое.");
                tabs.getSelectionModel().select(advancedTab);
                return null;
            }
        }

        FieldDefinitionDto dto = new FieldDefinitionDto();
        dto.setKey(key);
        dto.setLabel(label);
        dto.setType(type);
        dto.setRequired(requiredCheck.isSelected());
        dto.setReadOnly(readOnlyCheck.isSelected());
        dto.setDefaultValue(emptyToNull(defaultValueField.getText()));
        dto.setDefaultFrom(defaultFromCombo.getValue() == null ? null : defaultFromCombo.getValue().key());
        if (type == FieldType.COMPUTED) {
            // US10.9: вычисляемое поле не использует defaultValue/defaultFrom
            dto.setDefaultValue(null);
            dto.setDefaultFrom(null);
        }
        if (dto.getDefaultValue() != null && dto.getDefaultFrom() != null) {
            alert("Нельзя одновременно задать значение по умолчанию и источник значения по умолчанию");
            return null;
        }
        dto.setHint(emptyToNull(hintField.getText()));
        try {
            dto.setDisplayOrder(Integer.parseInt(orderField.getText().trim()));
        } catch (NumberFormatException e) {
            dto.setDisplayOrder(displayOrder);
        }
        dto.setGroup(emptyToNull(groupCombo.getEditor().getText()));

        if (type == FieldType.COMBOBOX) {
            dto.setOptions(parseList(optionsField.getText()));
        }
        if (type == FieldType.SELECTABLE) {
            dto.setReferenceType(referenceTypeCombo.getValue());
            dto.setTargetFieldName(emptyToNull(targetFieldNameCombo.getValue()));
            dto.setRole(emptyToNull(roleField.getText()));
            dto.setAddToProduct(addToProductCheck.isSelected());
            dto.setPullFrom(collectPullFromFromTable());
        }
        if (type == FieldType.COMPUTED) {
            dto.setFormula(emptyToNull(formulaArea.getText()));
        }

        dto.setVisibleIf(visibleIfEditor.getCondition());
        dto.setRequiredIf(requiredIfEditor.getCondition());
        dto.setOnSelect(parseOnSelect());

        return dto;
    }

    private void focusField(Node field, Tab tab) {
        if (tab != null) {
            tabs.getSelectionModel().select(tab);
        }
        if (field != null) {
            field.requestFocus();
        }
    }

    // ==========================================================
    // ПАРСЕРЫ
    // ==========================================================

    private List<String> parseList(String text) {
        if (text == null || text.isBlank()) return null;
        return Arrays.stream(text.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }

    private Map<String, String> collectPullFromFromTable() {
        if (pullFromRows.isEmpty()) return null;
        Map<String, String> result = new LinkedHashMap<>();
        for (PullFromRow row : pullFromRows) {
            String src = row.getSourceKey();
            String tgt = row.getTargetKey();
            if (src != null && !src.isBlank() && tgt != null && !tgt.isBlank()) {
                result.put(src, tgt);
            }
        }
        return result.isEmpty() ? null : result;
    }

    private OnSelectActionDto parseOnSelect() {
        String action = onSelectActionCombo.getValue();
        if (action == null || action.isEmpty()) return null;

        OnSelectActionDto a = new OnSelectActionDto();
        a.setAction(action);
        a.setRole(emptyToNull(onSelectRoleField.getText()));
        String q = onSelectQuantityField.getText() != null
                ? onSelectQuantityField.getText().trim() : "";
        if (!q.isEmpty()) {
            try {
                a.setQuantity(Double.parseDouble(q));
            } catch (NumberFormatException ignored) {
                // пропускаем
            }
        }
        return a;
    }

    private String emptyToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private void alert(String message) {
        TemplateControllerHelper.showAlert(
                dialog.getOwner(), "Ошибка", message, Alert.AlertType.WARNING);
    }

    private VBox wrapSection(Node content) {
        VBox box = new VBox(content);
        box.setPadding(new Insets(5, 0, 5, 0));
        return box;
    }

    private Node wrapInScroll(Node node) {
        ScrollPane scroll = new ScrollPane(node);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: transparent;");
        return scroll;
    }

    /** US10.9: полная проверка ключа — одна для подсветки и для кнопки «ОК». */
    private String validateKeyMessage(String key) {
        if (!key.matches("[a-z][A-Za-z0-9_]*")) {
            return "Ключ: латиница, начинается со строчной буквы, без пробелов (пример: fanSize)";
        }
        if (java.util.Set.of("name", "code", "fullMarking", "__manualComputed", "dynamicFields", "id", "cardType").contains(key)) {
            return "Ключ \"" + key + "\" — системный, выберите другое имя";
        }
        if (isKeyDuplicate.test(key)) {
            return "Поле с ключом \"" + key + "\" уже есть в шаблоне";
        }
        return null;
    }

    private void updateKeyError() {
        String key = keyField.getText() == null ? "" : keyField.getText().trim();
        String error = null;
        if (!key.isEmpty()) {
            if (!key.matches("[a-z][A-Za-z0-9_]*")) {
                error = "Ключ: латиница, начинается со строчной буквы, без пробелов (пример: fanSize)";
            } else if (java.util.Set.of("name", "code", "fullMarking", "__manualComputed", "dynamicFields", "id", "cardType").contains(key)) {
                error = "Ключ \"" + key + "\" — системный, выберите другое имя";
            } else if (isKeyDuplicate.test(key)) {
                error = "Поле с ключом \"" + key + "\" уже есть в шаблоне";
            }
        }
        keyErrorLabel.setText(error == null ? "" : error);
        keyField.setStyle(error == null ? "" : "-fx-border-color: #c62828;");
    }

    private static String generateKey(String label) {
        if (label == null) return "";
        String s = label.toLowerCase();
        String[][] map = {
            {"а","a"},{"б","b"},{"в","v"},{"г","g"},{"д","d"},{"е","e"},{"ё","e"},{"ж","zh"},{"з","z"},{"и","i"},
            {"й","y"},{"к","k"},{"л","l"},{"м","m"},{"н","n"},{"о","o"},{"п","p"},{"р","r"},{"с","s"},{"т","t"},
            {"у","u"},{"ф","f"},{"х","kh"},{"ц","ts"},{"ч","ch"},{"ш","sh"},{"щ","shch"},{"ъ",""},{"ы","y"},
            {"ь",""},{"э","e"},{"ю","yu"},{"я","ya"}
        };
        for (String[] p : map) s = s.replace(p[0], p[1]);
        s = s.replaceAll("[^a-z0-9]+", " ").trim().replaceAll(" ", "_");
        if (s.isEmpty()) return "";
        if (!Character.isLetter(s.charAt(0)) || Character.isUpperCase(s.charAt(0))) s = "f_" + s;
        s = s.replaceAll("_+", "_").replaceAll("_$", "");
        String base = s; int n = 2;
        return s;
    }
    /** US10.9: понятная справка для новичка (тот же текст, что в конструкторе формулы). */
    private void showFormulaReference() {
        javafx.scene.control.TextArea ref = new javafx.scene.control.TextArea(
                com.fanproduction.gui.util.FormulaFunctionCatalog.reference());
        ref.setEditable(false);
        ref.setWrapText(true);
        ref.setPrefColumnCount(78);
        ref.setPrefRowCount(32);
        javafx.scene.control.Dialog<Void> rd = new javafx.scene.control.Dialog<>();
        rd.initOwner(dialog.getOwner());
        rd.setTitle("Справочник по формулам");
        rd.getDialogPane().setContent(ref);
        rd.getDialogPane().getButtonTypes().add(javafx.scene.control.ButtonType.CLOSE);
        rd.getDialogPane().setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        rd.setOnShown(ev -> rd.getDialogPane().getScene().getWindow().sizeToScene());
        rd.showAndWait();
    }

    /** US10.9: подпись свойства с кнопкой «?», открывающей тему справки. */
    private static javafx.scene.Node helpLabel(String text, String topicId) {
        javafx.scene.control.Label label = new javafx.scene.control.Label(text);
        return withHelp(label, topicId);
    }

    private static javafx.scene.layout.HBox withHelp(javafx.scene.Node node, String topicId) {
        javafx.scene.control.Button q = new javafx.scene.control.Button("?");
        q.setStyle("-fx-padding: 0 4; -fx-font-size: 10px;");
        q.setTooltip(new javafx.scene.control.Tooltip("Открыть справку по этому свойству"));
        q.setOnAction(e -> com.fanproduction.gui.help.HelpCenter.open(topicId));
        javafx.scene.layout.HBox box = new javafx.scene.layout.HBox(4, node, q);
        box.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        return box;
    }}
