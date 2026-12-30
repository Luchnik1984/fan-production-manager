package com.fanproduction.gui.controller;

import com.fanproduction.core.enums.CardTemplateType;
import com.fanproduction.gui.client.ComponentClient;
import com.fanproduction.gui.client.MaterialClient;
import com.fanproduction.gui.client.ProductCardClient;
import com.fanproduction.gui.configurator.CardFieldConfigurator;
import com.fanproduction.gui.configurator.CardFormConfigurator;
import com.fanproduction.gui.configurator.FanCardConfigurator;
import com.fanproduction.gui.dto.ProductComponentItemDto;
import com.fanproduction.gui.dto.ProductMaterialItemDto;
import com.fanproduction.gui.dto.config.SelectableFieldConfig;
import com.fanproduction.gui.dto.metadata.FieldMetadataDto;
import com.fanproduction.gui.dto.response.*;
import com.fanproduction.gui.dto.request.ProductFullRequestDto;
import com.fanproduction.gui.factory.FieldControlFactory;
import com.fanproduction.gui.manager.ComponentChangeManager;
import com.fanproduction.gui.manager.MaterialChangeManager;
import com.fanproduction.gui.service.FieldMetadataService;
import com.fanproduction.gui.util.FieldVisibilityManager;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Modality;
import javafx.stage.Stage;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.util.*;

@Slf4j
public class CardFormController {

    private final Stage stage;
    private final ProductCardDto existingCard;
    private final Runnable onSaveCallback;
    private final Long templateVersionId;
    private final FieldMetadataService metadataService = new FieldMetadataService();
    private final FieldControlFactory controlFactory;

    // ========== FAN: метаданные формы ==========

    /** Полные метаданные FAN-формы (загружаются при cardType=FAN). */
    private DynamicFormMetadataDto fanFormMetadata;
    /** true, если инициализация формы не удалась — show() не откроет окно. */
    private boolean failed = false;

    /** Список полей FAN-формы (после конвертации). */
    private List<FieldMetadataDto> fanFields;

    // Контроллеры вкладок
    private ProductComponentsController componentsTabController;
    private ProductMaterialsController materialsTabController;

    // Менеджеры изменений
    @Getter
    private ComponentChangeManager componentManager;
    @Getter
    private MaterialChangeManager materialManager;
    @Getter
    private final String cardType;

    private final Map<String, Node> fieldControls = new HashMap<>();
    private final Map<String, FieldMetadataDto> fieldMetadata = new HashMap<>();
    /** Заголовки секций формы: группа → Label (US10.7.5b). */
    private final Map<String, Label> groupHeaders = new HashMap<>();

    /** Поля каждой секции: группа → ключи полей. */
    private final Map<String, java.util.List<String>> groupFieldKeys = new HashMap<>();

    private final Map<String, TextField> referenceFields = new HashMap<>();
    private final Map<String, Label> fieldLabels = new HashMap<>();
    private final Map<String, Label> fieldHints = new HashMap<>();
    private FieldVisibilityManager visibilityManager;

    /** Идёт подстановка вычисленных значений — не перезапускать пересчёт (US10.7.3). */
    private boolean applyingComputed = false;

    /** Идёт программная подстановка (pullFrom, видимость) — не считаем правкой пользователя. */
    private boolean programmaticUpdate = false;

    /** Поля, для которых уже настроена синхронизация количества компонента. */
    private final java.util.Set<String> quantitySyncInstalled = new java.util.HashSet<>();

    /** US10.9a: id выбранных связанных сущностей (мотор-колесо и др.). */
    private final Map<String, Long> selectedReferenceIds = new HashMap<>();

    /** US10.9a: значения, подставленные из связанной карточки (mw*). */
    private final Map<String, Object> pulledValues = new HashMap<>();

    /** Выбранные компоненты по полям: нужно для синхронизации количества. */
    private final Map<String, Long> selectedComponentIds = new HashMap<>();

    /** Вычисляемые поля, изменённые вручную: не перезаписываем до смены источников. */
    /** Пересчёт вычисляемых полей (US10.7.6b). */
    private com.fanproduction.gui.service.ComputedFieldEngine computedEngine;

    private final java.util.Set<String> manuallyEditedComputed = new java.util.HashSet<>();


    public CardFormController(Stage owner, String cardType, ProductCardDto existingCard, Runnable onSaveCallback) {
        this.stage = new Stage();
        this.stage.initModality(Modality.WINDOW_MODAL);
        this.stage.initOwner(owner);
        this.cardType = cardType;
        this.existingCard = existingCard;
        this.onSaveCallback = onSaveCallback;
        this.controlFactory = new FieldControlFactory(
                this.stage,
                this::autoFillFromSelection);
        this.templateVersionId = null;

        initUI();
    }

    /**
     * Конструктор для FAN-карточек с явно указанной версией шаблона.
     * <p>
     * Полная реализация — US8.4.b. Пока сохраняем {@code templateVersionId}
     * и делегируем в основной конструктор.
     *
     * @param owner              родительское окно
     * @param cardType           тип карточки ("DYNAMIC")
     * @param existingCard       существующая карточка (null при создании)
     * @param templateVersionId  ID версии шаблона
     * @param onSaveCallback     callback после сохранения
     */
    public CardFormController(Stage owner,
                              String cardType,
                              ProductCardDto existingCard,
                              Long templateVersionId,
                              Runnable onSaveCallback) {
        this.stage = new Stage();
        this.stage.initModality(Modality.WINDOW_MODAL);
        this.stage.initOwner(owner);
        this.cardType = cardType;
        this.existingCard = existingCard;
        this.onSaveCallback = onSaveCallback;
        this.templateVersionId = templateVersionId;
        this.controlFactory = new FieldControlFactory(
                this.stage,
                this::autoFillFromSelection);

        initUI();
    }

    private void initUI() {
        // 0. Для FAN — сначала загружаем метаданные шаблона.
        //    Если не удалось — форма не строится (иначе пользователь увидит пустое окно).
        if ("DYNAMIC".equals(cardType)) {
            if (!loadFanMetadata()) {
                this.failed = true;
                return;
            }
        }
        String title = existingCard == null ? "Создание карточки" : "Редактирование карточки";
        String displayName = getTypeDisplayName(cardType);
        if ("DYNAMIC".equals(cardType) && fanFormMetadata != null) {
            displayName = fanFormMetadata.getTemplateName()
                    + " (v" + fanFormMetadata.getVersion()
                    + ", " + fanFormMetadata.getStatus() + ")";
        }
        stage.setTitle(title + " — " + displayName);

        VBox mainLayout = new VBox(15);
        mainLayout.setPadding(new Insets(20));
        mainLayout.setStyle("-fx-background-color: #f5f5f5;");

        Label titleLabel = new Label(title);
        titleLabel.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");

        // 1. СОЗДАЁМ TabPane
        TabPane tabPane = new TabPane();
        tabPane.setPrefHeight(500);

        // --- Вкладка 1: Основные поля ---
        Tab mainTab = new Tab("Основные поля");
        mainTab.setClosable(false);
        GridPane formGrid = createFormGrid();
        ScrollPane scrollPane = new ScrollPane(formGrid);
        scrollPane.setFitToWidth(true);
        scrollPane.setPrefHeight(450);
        mainTab.setContent(scrollPane);
        tabPane.getTabs().add(mainTab);

        // --- Вкладка 2: Компоненты ---
        Tab componentsTab = createComponentsTab();
        tabPane.getTabs().add(componentsTab);

        // --- Вкладка 3: Материалы ---
        Tab materialsTab = createMaterialsTab();
        tabPane.getTabs().add(materialsTab);

        // ЗАГРУЖАЕМ ДАННЫЕ В ФОРМУ (С ФЛАГОМ SILENT)
        loadExistingCardData();

        // Пересчитываем видимость после загрузки (для existing-карточки)
        if (visibilityManager != null) {
            visibilityManager.recalcAll(collectAllValues());
            updateGroupHeaders();
        }

        // Передаём зависимости в конфигураторы
        CardFieldConfigurator configurator = CardFormConfigurator.getConfigurator(cardType);
        if (configurator instanceof FanCardConfigurator fanConf) {
            Long versionId = resolveTemplateVersionId();
            fanConf.setTemplateVersionId(versionId);
            fanConf.markInitialized();  // сбрасываем флаг, запоминаем lastAutoMarking
        }

        // 2. КНОПКИ
        Button saveButton = new Button("Сохранить");
        Button cancelButton = new Button("Отмена");
        Button refreshMarkingButton = new Button("🔄 Восстановить маркировку");

        // ========== ОТМЕНА ==========
        cancelButton.setOnAction(e -> {
            if (componentManager != null) componentManager.clear();
            if (materialManager != null) materialManager.clear();
            stage.close();
        });

        // ========== ЗАКРЫТИЕ ==========
        stage.setOnCloseRequest(event -> {
            if (componentManager != null) componentManager.clear();
            if (materialManager != null) materialManager.clear();
        });

        // Сохранение карточки
        saveButton.setStyle("-fx-background-color: #4CAF50; -fx-text-fill: white;");
        saveButton.setOnAction(e -> saveCard(saveButton));

        // Кнопка "Восстановить маркировку"
        refreshMarkingButton.setStyle("-fx-background-color: #2196F3; -fx-text-fill: white; -fx-font-weight: bold;");
        refreshMarkingButton.setOnAction(e -> handleRefreshMarkingButton());

        HBox buttonBox = new HBox(10);
        buttonBox.getChildren().addAll(saveButton, cancelButton, refreshMarkingButton);

        // 3. СБОРКА ГЛАВНОГО ЛЕЙАУТА
        mainLayout.getChildren().addAll(titleLabel, tabPane, buttonBox);

        Scene scene = new Scene(mainLayout, 900, 700);
        stage.setScene(scene);

        // ========== 5. ЗАГРУЖАЕМ ДОПОЛНИТЕЛЬНЫЕ ДАННЫЕ ДЛЯ РЕДАКТИРОВАНИЯ ==========
        loadAdditionalData();
    }

    // ==========================================================
    // FAN: загрузка метаданных шаблона
    // ==========================================================

    /**
     * Загрузить метаданные FAN-формы.
     *
     * @return {@code true} — метаданные загружены, {@code false} — ошибка
     *         (пользователь уже увидел предупреждение, форма открываться не должна)
     */
    private boolean loadFanMetadata() {
        Long versionId = resolveTemplateVersionId();
        if (versionId == null) {
            showAlert("Ошибка",
                    "Не удалось определить версию шаблона FAN",
                    Alert.AlertType.ERROR);
            return false;
        }

        try {
            fanFormMetadata = metadataService.getFanFormMetadata(versionId);
            fanFields = metadataService.getFieldsForFan(versionId);
            return fanFormMetadata != null && fanFields != null;
        } catch (Exception e) {
            log.warn("Не удалось загрузить шаблон FAN (versionId={}): {}",
                    versionId, e.getMessage());
            showAlert("Ошибка",
                    "Не удалось загрузить шаблон FAN: " + e.getMessage(),
                    Alert.AlertType.ERROR);
            return false;
        }
    }

    /**
     * Определить ID версии шаблона:
     * <ol>
     *   <li>Из поля класса {@link #templateVersionId} (создание).</li>
     *   <li>Из {@code existingCard.fields.templateVersionId} (редактирование).</li>
     * </ol>
     */
    private Long resolveTemplateVersionId() {
        if (templateVersionId != null) {
            return templateVersionId;
        }

        if (existingCard != null && existingCard.getFields() != null) {
            Object tv = existingCard.getFields().get("templateVersionId");
            if (tv instanceof Number n) {
                return n.longValue();
            }
            if (tv instanceof String s) {
                try {
                    return Long.parseLong(s);
                } catch (NumberFormatException ignored) {
                    // пропускаем
                }
            }
        }
        return null;
    }


    /** US10.9: defaultFrom INITIAL — значение из sys.* или из другого обычного поля (рекурсивно, с защитой от циклов). */
    private Object resolveInitialDefault(FieldMetadataDto field, java.util.List<FieldMetadataDto> allFields,
                                        java.util.Set<String> visiting) {
        if (field == null) return null;
        String from = field.getDefaultFrom();
        if (from == null || from.isBlank() || !visiting.add(field.getName())) return null;
        Object value = null;
        if (from.startsWith("sys.") && fanFormMetadata != null) {
            value = switch (from) {
                case "sys.typeCode" -> fanFormMetadata.getTypeDesignation();
                case "sys.typeName" -> fanFormMetadata.getTypeName();
                case "sys.seriesName" -> fanFormMetadata.getSeriesName();
                case "sys.speciesName" -> fanFormMetadata.getSpeciesName();
                case "sys.templateName" -> fanFormMetadata.getTemplateName();
                default -> null;
            };
        } else {
            for (FieldMetadataDto src : allFields) {
                if (from.equals(src.getName())) {
                    if (!"computed".equalsIgnoreCase(src.getType())) {
                        value = resolveInitialDefault(src, allFields, visiting);
                        if (value == null) value = src.getDefaultValue();
                    }
                    break;
                }
            }
        }
        if (value == null) value = field.getDefaultValue();
        visiting.remove(field.getName());
        return value;
    }

    private GridPane createFormGrid() {
        GridPane grid = new GridPane();
        grid.setHgap(15);
        grid.setVgap(12);
        grid.setPadding(new Insets(10));

        // Устанавливаем процентную ширину колонок
        ColumnConstraints col1 = new ColumnConstraints();
        col1.setPercentWidth(30);
        col1.setHgrow(Priority.NEVER);

        ColumnConstraints col2 = new ColumnConstraints();
        col2.setPercentWidth(70);
        col2.setHgrow(Priority.ALWAYS);

        grid.getColumnConstraints().addAll(col1, col2);

        List<FieldMetadataDto> fields;
        if ("DYNAMIC".equals(cardType) && fanFields != null) {
            fields = fanFields;
        } else {
            fields = metadataService.getFieldsForType(cardType);
        }
        int row = 0;

        // Поле "Наименование" (для FAN — скрыто, name = fullMarking на сервере)
        boolean isFan = "DYNAMIC".equals(cardType);
        Label nameLabel = new Label("Наименование:");
        nameLabel.setStyle("-fx-font-weight: bold;");
        TextField nameField = new TextField();
        if (existingCard == null && "DYNAMIC".equals(cardType) && fanFormMetadata != null
                && fanFormMetadata.getTypeName() != null) {
            nameField.setText(fanFormMetadata.getTypeName());
        }
        if (existingCard != null && existingCard.getName() != null) {
            nameField.setText(existingCard.getName());
        }
        nameField.setPromptText("Введите наименование");
        grid.add(nameLabel, 0, row);
        grid.add(nameField, 1, row);
        fieldControls.put("name", nameField);

        // US10.9: «Наименование» — системное поле карточки (видимо для всех типов)
        row++;

        // Секции формы (US10.6): поля с одинаковой группой идут подряд,
        // при смене группы печатается заголовок. Поля без группы — «Основные».
        String currentGroup = "Основные";

        for (FieldMetadataDto field : fields) {
            // US10.9: name — системное поле, объявление в шаблоне игнорируем
            if ("name".equals(field.getName())) {
            if ("code".equals(field.getName())) {
                continue;
            }
                continue;
            }
            String fieldGroup = field.getGroup() == null || field.getGroup().isBlank()
                    ? "Основные"
                    : field.getGroup();
            if (!fieldGroup.equals(currentGroup)) {
                Label groupLabel = new Label(fieldGroup);
                groupLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 13px; "
                        + "-fx-text-fill: #2b5797; -fx-padding: 14 0 2 0;");
                grid.add(groupLabel, 0, row, 2, 1);
                groupHeaders.putIfAbsent(fieldGroup, groupLabel);
                row++;
                currentGroup = fieldGroup;
            }

            if ("separator".equals(field.getType())) {
                Separator separator = new Separator();
                separator.setPadding(new Insets(10, 0, 5, 0));
                grid.add(separator, 0, row, 2, 1);
                row++;

                Label titleLabel = new Label(field.getLabel());
                titleLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #555; -fx-font-size: 12px;");
                grid.add(titleLabel, 0, row, 2, 1);
                row++;
                continue;
            }

            Label label = new Label(field.getLabel() + (field.isRequired() ? " *" : ":"));
            label.setStyle("-fx-font-weight: bold;");

            Object fieldExistingValue = existingCard != null ? existingCard.getFields().get(field.getName()) : null;
            // US10.9: defaultFrom — начальное значение новой карточки из sys.* (только INITIAL)
            if (existingCard == null && field.getDefaultFrom() != null) {
                fieldExistingValue = resolveInitialDefault(field, fields, new java.util.HashSet<>());
            }
            Node control = createControlForField(field, fieldExistingValue);

            // Контейнер для поля и подсказки
            VBox fieldContainer = new VBox(2);
            fieldContainer.getChildren().add(control);

            if (field.getHint() != null && !field.getHint().isEmpty()) {
                Label hintLabel = new Label(field.getHint());
                hintLabel.setStyle("-fx-font-size: 10px; -fx-text-fill: #888;");
                fieldContainer.getChildren().add(hintLabel);
                fieldHints.put(field.getName(), hintLabel);
            }

            grid.add(label, 0, row);
            grid.add(fieldContainer, 1, row);
            groupFieldKeys.computeIfAbsent(fieldGroup, k -> new java.util.ArrayList<>())
                    .add(field.getName());
            fieldControls.put(field.getName(), control);
            fieldMetadata.put(field.getName(), field);
            fieldLabels.put(field.getName(), label);

            boolean isVisible = field.isVisible();
            label.setVisible(isVisible);
            label.setManaged(isVisible);
            fieldContainer.setVisible(isVisible);
            fieldContainer.setManaged(isVisible);

            row++;
        }

        // Для FAN: добавляем поле «Полная маркировка» последним,
        // но только если шаблон сам его не объявил (иначе будет дубль)
        if (isFan && !fieldControls.containsKey("fullMarking")) {
            Label fmLabel = new Label("Полная маркировка *");
            fmLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #B71C1C;");

            TextField fmField = new TextField();
            fmField.setPromptText("Заполняется автоматически, можно редактировать вручную");
            fmField.setStyle("-fx-background-color: #FFFDE7;");

            // Заполняем текущим значением, если редактируем
            if (existingCard != null && existingCard.getFields() != null) {
                Object fm = existingCard.getFields().get("fullMarking");
                if (fm != null) {
                    fmField.setText(fm.toString());
                }
            }

            VBox fmContainer = new VBox(2, fmField);
            Label fmHint = new Label("Вычисляется автоматически. При ручном изменении не перезаписывается. " +
                    "Кнопка «Восстановить маркировку» вернёт автоматическое значение.");
            fmHint.setStyle("-fx-font-size: 10px; -fx-text-fill: #888;");
            fmContainer.getChildren().add(fmHint);

            grid.add(fmLabel, 0, row);
            grid.add(fmContainer, 1, row);

            fieldControls.put("fullMarking", fmField);
            fieldLabels.put("fullMarking", fmLabel);
            fieldHints.put("fullMarking", fmHint);
            row++;
        }

        // Инициализируем visibilityManager и регистрируем все поля с условиями
        initVisibilityManager(fields);

        // US10.7.5b: партнёрское и фирменное — взаимоисключающие
        if (fieldControls.get("isPartnerProduction") instanceof CheckBox partner
                && fieldControls.get("isOwnProduction") instanceof CheckBox own) {
            partner.selectedProperty().addListener((obs, was, nowOn) -> {
                if (Boolean.TRUE.equals(nowOn)) own.setSelected(false);
            });
            own.selectedProperty().addListener((obs, was, nowOn) -> {
                if (Boolean.TRUE.equals(nowOn)) partner.setSelected(false);
            });
        }

        updateGroupHeaders();

        // US10.7.4d: поля, заполняемые из выбранного компонента (pullFrom),
        // нельзя править вручную — иначе теряется связь с выбранным компонентом
        java.util.Set<String> pullTargets = fieldMetadata.values().stream()
                .filter(f -> f.getPullFrom() != null)
                .flatMap(f -> f.getPullFrom().values().stream())
                .collect(java.util.stream.Collectors.toSet());
        for (String target : pullTargets) {
            Node node = fieldControls.get(target);
            if (node instanceof TextField tf) {
                tf.setEditable(false);
                tf.setStyle("-fx-background-color: #F0F0F0; -fx-text-fill: #333;");
            }
        }

        CardFormConfigurator.configure(cardType, fieldControls, fieldLabels, fieldHints, existingCard != null);

        // US10.7.3: вычисляемые поля (COMPUTED) считаем сами — сервер только
        // проверяет формулу, но не подставляет значения при вводе
        setupComputedFields(fields);
        setupQuantityBindings(fields);

        return grid;
    }

    /**
     * US10.7.3: пересчёт COMPUTED-полей при изменении любого поля формы.
     * <p>
     * Формулы выполняет сервер (FormulaPreviewClient): DSL один для сервера
     * и клиента, дублировать парсер не нужно. Первый расчёт запускается сразу
     * после построения формы, дальше — с задержкой 400 мс после правки.
     */
    /**
     * US10.7.5b: заголовок секции виден, только если в ней есть
     * хотя бы одно видимое поле. Иначе при партнёрском колесе
     * оставались пустые заголовки «Хаб» и «Лопасть».
     */
    private void updateGroupHeaders() {
        groupHeaders.forEach((group, label) -> {
            java.util.List<String> keys = groupFieldKeys.getOrDefault(group, java.util.List.of());
            boolean anyVisible = keys.stream().anyMatch(key -> {
                Node node = fieldControls.get(key);
                return node != null && node.isVisible();
            });
            label.setVisible(anyVisible);
            label.setManaged(anyVisible);
        });
    }

    /** US10.9: системные значения sys.* для формул вычисляемых полей. */
    private Map<String, Object> withSysValues(Map<String, Object> values) {
        Map<String, Object> result = new java.util.HashMap<>(values);
        if (fanFormMetadata != null) {
            putIfNotNull(result, "sys.typeCode", fanFormMetadata.getTypeDesignation());
            putIfNotNull(result, "sys.typeName", fanFormMetadata.getTypeName());
            putIfNotNull(result, "sys.seriesName", fanFormMetadata.getSeriesName());
            putIfNotNull(result, "sys.speciesName", fanFormMetadata.getSpeciesName());
            putIfNotNull(result, "sys.templateName", fanFormMetadata.getTemplateName());
        }
        return result;
    }

    private static void putIfNotNull(Map<String, Object> map, String key, Object value) {
        if (value != null) map.put(key, value);
    }

    private void setupComputedFields(List<FieldMetadataDto> fields) {
        computedEngine = new com.fanproduction.gui.service.ComputedFieldEngine(
                new java.util.ArrayList<>(fields));

        // US10.7.5f: в редактировании компоненты уже выбраны — включаем
        // синхронизацию количества сразу, иначе изменение числа не применяется
        if (existingCard != null && existingCard.getFields() != null) {
            for (String key : fieldControls.keySet()) {
                if (!key.endsWith("ComponentId")) {
                    continue;
                }
                Object raw = existingCard.getFields().get(key);
                if (raw instanceof Number number) {
                    selectedComponentIds.put(key, number.longValue());
                    attachQuantitySync(key);
                }
            }
        }

        List<FieldMetadataDto> computed = fields.stream()
                .filter(f -> f.getFormula() != null && !f.getFormula().isBlank())
                .toList();
        if (computed.isEmpty()) {
            return;
        }

        // сохранённые ручные правки и значения, загруженные в поля
        if (existingCard != null) {
            Object manual = existingCard.getFields() != null
                    ? existingCard.getFields().get("__manualComputed")
                    : null;
            if (manual instanceof java.util.Collection<?> list) {
                for (Object item : list) {
                    if (item != null) {
                        manuallyEditedComputed.add(String.valueOf(item));
                    }
                }
            }
            for (FieldMetadataDto f : computed) {
                Node node = fieldControls.get(f.getName());
                if (node instanceof TextField tf && tf.getText() != null && !tf.getText().isBlank()) {
                    manuallyEditedComputed.add(f.getName());
                }
            }
        }

        final javafx.animation.PauseTransition debounce =
                new javafx.animation.PauseTransition(javafx.util.Duration.millis(400));
        debounce.setOnFinished(e -> recomputeComputedFields(computed, manuallyEditedComputed));

        java.util.Set<String> computedKeys = computed.stream()
                .map(FieldMetadataDto::getName)
                .collect(java.util.stream.Collectors.toSet());

        Runnable schedule = () -> {
            if (!applyingComputed) {
                debounce.playFromStart();
            }
        };

        for (Map.Entry<String, Node> entry : fieldControls.entrySet()) {
            String key = entry.getKey();
            Node control = entry.getValue();

            if ("fullMarking".equals(key)) {
                continue;
            }

            boolean isComputed = computedKeys.contains(key);
            Runnable onEdit = isComputed
                    ? () -> manuallyEditedComputed.add(key)
                    : () -> {
                        // отменяем ручные правки только у полей, зависящих от изменённого
                        manuallyEditedComputed.removeAll(computedEngine.dependentsOf(key));
                        schedule.run();
                    };

            if (control instanceof TextField tf) {
                tf.textProperty().addListener((obs, oldV, newV) -> {
                    if (!applyingComputed && !programmaticUpdate) {
                        onEdit.run();
                    }
                });
            } else if (control instanceof TextArea ta) {
                ta.textProperty().addListener((obs, oldV, newV) -> {
                    if (!applyingComputed && !programmaticUpdate) {
                        onEdit.run();
                    }
                });
            } else if (control instanceof ComboBox<?> cb) {
                cb.valueProperty().addListener((obs, oldV, newV) -> {
                    if (!applyingComputed && !programmaticUpdate) {
                        onEdit.run();
                    }
                });
            } else if (control instanceof CheckBox ch) {
                ch.selectedProperty().addListener((obs, oldV, newV) -> {
                    if (!applyingComputed && !programmaticUpdate) {
                        onEdit.run();
                    }
                });
            }
        }

        // US10.7.6d: при открытии карточки маркировку не пересобираем —
        // компоненты ещё не восстановлены, и частичный preview затёр бы сохранённое значение
        if (existingCard == null) {
            debounce.playFromStart();
        }
    }

    /** Считает все COMPUTED-поля в фоновом потоке и подставляет результаты. */
    /**
     * Сортирует вычисляемые поля по зависимостям: поле, на которое ссылаются
     * другие формулы, вычисляется раньше (US10.7.5q).
     */
    private List<FieldMetadataDto> sortByDependencies(List<FieldMetadataDto> fields) {
        List<FieldMetadataDto> result = new java.util.ArrayList<>(fields);
        result.sort(java.util.Comparator.comparingInt(f -> depth(f, fields, 0)));
        return result;
    }

    private int depth(FieldMetadataDto field, List<FieldMetadataDto> all, int level) {
        String formula = field.getFormula();
        if (formula == null || level > 10) {
            return 0;
        }
        int max = 0;
        for (FieldMetadataDto other : all) {
            if (other == field) continue;
            if (formula.contains("FIELD('" + other.getName() + "')")) {
                max = Math.max(max, 1 + depth(other, all, level + 1));
            }
        }
        return max;
    }

    private void recomputeComputedFields(List<FieldMetadataDto> computed) {
        recomputeComputedFields(computed, java.util.Set.of());
    }

    private void recomputeComputedFields(List<FieldMetadataDto> computed,
                                         java.util.Set<String> skipKeys) {
        if (computedEngine == null || computedEngine.isEmpty()) {
            refreshFullMarkingSafe();
            return;
        }

        // ручные правки передаём движку: он сам решит, что пересчитывать
        computedEngine.clearManualEdits();
        computedEngine.restoreManualEdits(skipKeys);

        final Map<String, Object> values = collectAllValues();
        new Thread(() -> {
            Map<String, String> results = computedEngine.compute(values, (formula, vals) -> {
                try {
                    return com.fanproduction.gui.client.FormulaPreviewClient.preview(formula, withSysValues(vals));
                } catch (Exception e) {
                    return null;
                }
            });
            if (results.isEmpty()) {
                return;
            }
            javafx.application.Platform.runLater(() -> {
                applyingComputed = true;
                try {
                    results.forEach((key, value) -> setFieldValue(key, value, false));
                } finally {
                    applyingComputed = false;
                }
                refreshFullMarkingSafe();
            });
        }, "computed-fields").start();
    }

    /**
     * Инициализировать {@link FieldVisibilityManager} и зарегистрировать
     * все поля формы с их условиями {@code visibleIf} / {@code requiredIf}.
     */
    private void initVisibilityManager(java.util.List<FieldMetadataDto> fields) {
        visibilityManager = new FieldVisibilityManager(fieldControls, fieldLabels);

        for (FieldMetadataDto field : fields) {
            String key = field.getName();

            // Компонент поля должен существовать в fieldControls
            if (!fieldControls.containsKey(key)) continue;

            visibilityManager.register(
                    key,
                    field.getVisibleIf(),
                    field.getRequiredIf(),
                    field.isRequired(),
                    field.getLabel()
            );
        }

        // Подписываемся на изменения всех полей
        registerVisibilityListeners();

        // Первичный пересчёт — на основе текущих значений
        visibilityManager.recalcAll(collectAllValues());
            updateGroupHeaders();
    }

    /**
     * Подписать listeners на все поля — для пересчёта видимости.
     */
    private void registerVisibilityListeners() {
        for (Map.Entry<String, Node> entry : fieldControls.entrySet()) {
            Node control = entry.getValue();
            if (control instanceof TextField tf) {
                tf.textProperty().addListener((obs, o, n) -> recalcVisibility());
            } else if (control instanceof ComboBox<?> cb) {
                cb.valueProperty().addListener((obs, o, n) -> recalcVisibility());
            } else if (control instanceof CheckBox ch) {
                ch.selectedProperty().addListener((obs, o, n) -> recalcVisibility());
            }
        }
    }

    /**
     * Пересчитать видимость и обязательность полей.
     */
    private void recalcVisibility() {
        if (visibilityManager == null) return;
        visibilityManager.recalcAll(collectAllValues());
            updateGroupHeaders();
    }

    /**
     * Собрать текущие значения всех полей формы.
     */
    private Map<String, Object> collectAllValues() {
        Map<String, Object> values = new HashMap<>();
        if (!manuallyEditedComputed.isEmpty()) {
            values.put("__manualComputed", new java.util.ArrayList<>(manuallyEditedComputed));
        }

        for (Map.Entry<String, Node> entry : fieldControls.entrySet()) {
            String key = entry.getKey();
            Node control = entry.getValue();

            FieldMetadataDto meta = fieldMetadata.get(key);
            boolean dataField = meta != null && "HIDDEN".equalsIgnoreCase(meta.getType());

            // US10.7.4: поля, скрытые условием, не сохраняем (иначе дефолты
            // «огнестойкости» попадают в карточку исполнения «C»).
            // US10.8: HIDDEN-поля — это данные (mw*), их сохраняем всегда.
            if (control != null && !control.isVisible() && !dataField) {
                continue;
            }

            Object value = com.fanproduction.gui.util.FieldValueExtractor.extract(control);
            if (value == null) {
                continue;
            }
            if (value instanceof String text && text.isBlank()) {
                continue;
            }
            values.put(key, com.fanproduction.gui.util.NumberTextNormalizer.normalize(value));
        }

        // US10.9a: значения полей выбора берём из карты выбранного, даже если контрол
        // не отдаёт userData (HBox/Label) — иначе motorWheel терялся при сохранении
        selectedReferenceIds.forEach(values::putIfAbsent);
        // значения из связанной карточки важнее пустых контролов
        pulledValues.forEach(values::put);
        // при редактировании сохраняем ранее выбранные ссылки, даже если контрол их не отдал
        if (existingCard != null && existingCard.getFields() != null) {
            existingCard.getFields().forEach((key, value) -> {
                if (value instanceof Number number && fieldControls.containsKey(key)) {
                    values.putIfAbsent(key, number.longValue());
                }
            });
        }
        log.info("[SAVE] полей к сохранению: {}, ключи: {}", values.size(), values.keySet());
        return values;
    }

    private Node createControlForField(FieldMetadataDto field, Object existingValue) {
        return controlFactory.createControl(field, existingValue, fieldControls);
    }

    /**
     * Устанавливает значение поля
     * @param fieldName имя поля
     * @param value значение
     * @param silent если true - не вызывать notifyFieldChanged (для инициализации)
     */
    private void setFieldValue(String fieldName, Object value, boolean silent) {
        Node control = fieldControls.get(fieldName);
        if (control == null) return;

        programmaticUpdate = true;
        try {
        String textValue = value != null ? value.toString() : "";
        // US10.9: дробные показываем с запятой («6,3»), а не Double.toString() «6.3»
        if (value != null && fieldMetadata.containsKey(fieldName)
                && "double".equals(fieldMetadata.get(fieldName).getType())) {
            textValue = com.fanproduction.gui.util.NumberFormatter.formatNumber(value).replace('.', ',');
        }
        // US10.7.5l: диагностика — кто программно перезаписывает вычисляемое поле
        if (fieldMetadata.containsKey(fieldName)
                && fieldMetadata.get(fieldName).getFormula() != null
                && !applyingComputed && !silent) {
            StringBuilder trace = new StringBuilder("[WRITE] " + fieldName + " = " + textValue);
            StackTraceElement[] stack = Thread.currentThread().getStackTrace();
            for (int k = 2; k < Math.min(stack.length, 8); k++) {
                trace.append(" | ").append(stack[k].getClassName()).append(".")
                        .append(stack[k].getMethodName()).append(":")
                        .append(stack[k].getLineNumber());
            }
            log.info(trace.toString());
        }

        if (control instanceof TextField textField) {
            if (!textField.getText().equals(textValue)) {
                textField.setText(textValue);
            }
        } else if (control instanceof Label label) {
            label.setText(textValue);
        } else if (control instanceof ComboBox<?> comboBox) {
            setComboBoxValue(comboBox, value);
        } else if (control instanceof CheckBox checkBox) {
            if (value instanceof Boolean b) {
                checkBox.setSelected(b);
            } else if (value != null) {
                checkBox.setSelected(Boolean.parseBoolean(value.toString()));
            }
        }
        } finally {
            programmaticUpdate = false;
        }
    }

    /**
     * Установить значение в ComboBox.
     * <ul>
     *   <li>Для {@code ComboBox<String>} — setValue по строке.</li>
     *   <li>Для {@code ComboBox<SelectableItem>} или подобных — поиск по {@code toString()}.</li>
     * </ul>
     */
    @SuppressWarnings("unchecked")
    private void setComboBoxValue(ComboBox<?> comboBox, Object value) {
        if (value == null) {
            comboBox.setValue(null);
            return;
        }

        if (comboBox.getItems().isEmpty()) return;

        Object first = comboBox.getItems().get(0);

        // ComboBox<String>
        if (first instanceof String) {
            ((ComboBox<String>) comboBox).setValue(value.toString());
            return;
        }

        // ComboBox<SelectableItem> и подобные
        for (Object item : comboBox.getItems()) {
            if (item != null && item.toString().equals(value.toString())) {
                ((ComboBox<Object>) comboBox).setValue(item);
                return;
            }
        }

        // Не нашли — ставим первое (или ничего не делаем)
    }

    /**
    * СТАРЫЙ МЕТОД setFieldValue (для обратной совместимости)
    */
    private void setFieldValue(String fieldName, Object value) {
        setFieldValue(fieldName, value, false);
    }

    /**
     * МЕТОД ДЛЯ ЗАГРУЗКИ ДАННЫХ В ФОРМУ (С ФЛАГОМ SILENT)
     * Заполняет форму данными из существующей карточки.
     * Вызывается только при редактировании
     */
    private void loadExistingCardData() {
        if (existingCard == null) return;

        Map<String, Object> fields = existingCard.getFields();
        if (fields == null) return;

        // FAN: разворачиваем dynamicFields в плоскую структуру
        // (на сервере они хранятся в отдельном JSONB-поле)
        if ("DYNAMIC".equals(cardType)) {
            Object dynamicFieldsObj = fields.get("dynamicFields");
            if (dynamicFieldsObj instanceof Map<?, ?> df) {
                for (Map.Entry<?, ?> entry : df.entrySet()) {
                    String key = entry.getKey().toString();
                    Object value = entry.getValue();
                    if (value != null) {
                        setFieldValue(key, value, true);
                    }
                }
            }
        }

        for (Map.Entry<String, Object> entry : fields.entrySet()) {
            String fieldName = entry.getKey();
            Object value = entry.getValue();

            if (value == null) continue;

            // Пропускаем служебные поля
            if ("id".equals(fieldName) || "code".equals(fieldName) ||
                    "cardType".equals(fieldName) || "createdAt".equals(fieldName) ||
                    "updatedAt".equals(fieldName) || "createdBy".equals(fieldName)) {
                continue;
            }

            // Устанавливаем с silent = true
            setFieldValue(fieldName, value, true);
        }
    }

    /**
     *  Метод обновления FullMarking через кнопку.
     */
    /** Перестроить полную маркировку, не падая при отсутствии конфигуратора. */
    /**
     * US10.7.5f: при изменении числа (например, «Количество лопастей»)
     * обновляет количество уже добавленного компонента.
     */
    private void attachQuantitySync(String selectableKey) {
        if (!quantitySyncInstalled.add(selectableKey)) {
            return;
        }
        String quantityKey = com.fanproduction.gui.service.ComponentQuantityResolver
                .quantityKeyFor(selectableKey);
        if (quantityKey == null) {
            return;
        }
        Node countControl = fieldControls.get(quantityKey);
        if (!(countControl instanceof TextField tf)) {
            return;
        }
        tf.textProperty().addListener((obs, oldV, newV) -> {
            Long componentId = selectedComponentIds.get(selectableKey);
            if (componentId != null) {
                double quantity = com.fanproduction.gui.service.ComponentQuantityResolver
                        .resolve(selectableKey, key -> com.fanproduction.gui.util.FieldValueExtractor
                                .extract(fieldControls.get(key)));
                componentManager.updateQuantityLocal(componentId, quantity);
            }
        });
    }

    /**
     * US10.7.5f: количество компонента связано с полем через роль
     * («Место установки»), а не через id — работает и при редактировании.
     */
    private void setupQuantityBindings(List<FieldMetadataDto> fields) {
        java.util.Map<String, String> bindings =
                com.fanproduction.gui.service.QuantityFieldBinding.build(fields);
        bindings.forEach((quantityKey, role) -> {
            Node node = fieldControls.get(quantityKey);
            if (!(node instanceof TextField tf)) {
                return;
            }
            tf.textProperty().addListener((obs, oldV, newV) -> {
                if (programmaticUpdate || applyingComputed) {
                    return;
                }
                updateQuantityByRole(role, parseQuantity(newV));
            });
        });
    }

    /** Количество по роли: меняем строку с таким «Местом установки». */
    private void updateQuantityByRole(String role, double quantity) {
        log.info("[QTY-BY-ROLE] role={}, quantity={}, rows={}", role, quantity,
                componentsTabController != null ? componentsTabController.getItems().size() : -1);
        if (componentsTabController == null || role == null) {
            return;
        }
        for (var item : componentsTabController.getItems()) {
            if (com.fanproduction.gui.util.RoleNames.matches("Лопасть", item.getPosition())) {
                componentManager.updateQuantityLocal(item.getComponentId(), quantity);
                log.info("[QTY-BY-ROLE] matched id={} position={}", item.getComponentId(), item.getPosition());
            }
        }
    }

    /** Разбор количества из текста поля. */
    private double parseQuantity(String text) {
        if (text == null || text.isBlank()) {
            return 1.0;
        }
        try {
            double value = Double.parseDouble(text.trim().replace(',', '.'));
            return value > 0 ? value : 1.0;
        } catch (NumberFormatException e) {
            return 1.0;
        }
    }

    /**
     * US10.7.14: обновить поля, подставленные из компонентов, по данным справочника.
     * <p>
     * Карточка хранит снимок данных компонента. Кнопка перечитывает выбранные
     * компоненты и обновляет связанные поля (обозначение, материал), после чего
     * пересобирает маркировку. Перед выполнением спрашиваем подтверждение:
     * изменение компонента меняет документ.
     */
    public void refreshFromComponents() {
        javafx.scene.control.Alert confirm = new javafx.scene.control.Alert(
                javafx.scene.control.Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Обновить из компонентов");
        confirm.setHeaderText("Изменение компонента приведёт к изменению карточки");
        confirm.setContentText("Подтянуть актуальные данные компонентов и пересобрать маркировку?");
        if (confirm.showAndWait().filter(b -> b.getButtonData() == javafx.scene.control.ButtonBar.ButtonData.OK_DONE)
                .isEmpty()) {
            return;
        }

        java.util.Map<String, Long> ids = new java.util.HashMap<>(selectedComponentIds);
        if (existingCard != null && existingCard.getFields() != null) {
            for (java.util.Map.Entry<String, Object> entry : existingCard.getFields().entrySet()) {
                if (entry.getKey().endsWith("ComponentId") && entry.getValue() instanceof Number number) {
                    ids.putIfAbsent(entry.getKey(), number.longValue());
                }
            }
        }

        java.util.Map<String, Long> idsByRole = new java.util.HashMap<>();
        if (componentsTabController != null) {
            for (var item : componentsTabController.getItems()) {
                if (item.getPosition() != null) {
                    idsByRole.put(item.getPosition(), item.getComponentId());
                }
            }
        }
        log.info("[REFRESH] строк в таблице: {}, полей с pullFrom: {}",
                idsByRole.size(),
                fieldMetadata.values().stream().filter(f -> f.getPullFrom() != null).count());
        int updated = 0;
        java.util.Set<String> changedFields = new java.util.HashSet<>();
        try {
            for (FieldMetadataDto field : fieldMetadata.values()) {
                if (!"COMPONENT".equals(field.getReferenceType())) {
                    continue;
                }
                java.util.Map<String, String> pullFrom = field.getPullFrom();
                if (pullFrom == null || pullFrom.isEmpty()) {
                    continue;
                }
                Long componentId = ids.get(field.getName());
                if (componentId == null && field.getRole() != null) {
                    componentId = idsByRole.get(field.getRole());
                }
                log.info("[REFRESH] поле={}, role={}, id={}", field.getName(), field.getRole(), componentId);
                if (componentId == null) {
                    continue;
                }
                var component = com.fanproduction.gui.client.ComponentClient.getComponentById(componentId);
                java.util.Map<String, Object> source = new java.util.HashMap<>();
                source.put("designation", component.getDesignation());
                source.put("name", component.getName());
                source.put("material", component.getMaterial());
                source.put("vendorCode", component.getVendorCode());

                for (java.util.Map.Entry<String, String> mapping : pullFrom.entrySet()) {
                    Object value = source.get(mapping.getKey());
                    if (value == null) {
                        continue;
                    }
                    Object current = collectAllValues().get(mapping.getValue());
                    if (!String.valueOf(value).equals(String.valueOf(current))) {
                        setFieldValue(mapping.getValue(), value, true);
                        changedFields.add(mapping.getValue());
                        updated++;
                    }
                }
            }
        } catch (Exception e) {
            showAlert("Ошибка", "Не удалось обновить из компонентов: " + e.getMessage(),
                    javafx.scene.control.Alert.AlertType.ERROR);
            return;
        }

        boolean manualEditCancelled = false;
        if (!changedFields.isEmpty() && computedEngine != null) {
            for (String changed : changedFields) {
                if (manuallyEditedComputed.containsAll(computedEngine.dependentsOf(changed))
                        && !computedEngine.dependentsOf(changed).isEmpty()) {
                    manualEditCancelled = true;
                }
                manuallyEditedComputed.removeAll(computedEngine.dependentsOf(changed));
            }
            refreshAllComputedFields();
        }
        refreshFullMarkingSafe();
        showAlert("Обновление", updated == 0
                        ? "Изменений нет — данные компонентов совпадают с карточкой"
                        : "Обновлено полей: " + updated + ". Маркировка пересобрана"
                        + (manualEditCancelled
                        ? ". Формула пересобрана — ручная правка отменена"
                        : ""),
                javafx.scene.control.Alert.AlertType.INFORMATION);
    }

    private void refreshFullMarkingSafe() {
        try {
            CardFieldConfigurator configurator = CardFormConfigurator.getConfigurator(cardType);
            if (configurator != null) {
                configurator.refreshFullMarking(fieldControls);
            }
        } catch (Exception e) {
            log.debug("refreshFullMarking: {}", e.getMessage());
        }
    }

    /** Пересчитать все вычисляемые поля (после сброса ручных правок). */
    private void refreshAllComputedFields() {
        List<FieldMetadataDto> computed = fieldMetadata.values().stream()
                .filter(f -> f.getFormula() != null && !f.getFormula().isBlank())
                .toList();
        if (!computed.isEmpty()) {
            recomputeComputedFields(computed, manuallyEditedComputed);
        } else {
            refreshFullMarkingSafe();
        }
    }
    private void handleRefreshMarkingButton() {
        CardFieldConfigurator configurator = CardFormConfigurator.getConfigurator(cardType);
        if (configurator == null) {
            showAlert("Внимание", "Для этого типа карточки нет конфигуратора", Alert.AlertType.WARNING);
            return;
        }

        try {
            // Принудительно обновляем: ручные правки полей сбрасываются
            manuallyEditedComputed.clear();
            refreshAllComputedFields();
            configurator.forceSetFullMarking(fieldControls);

            showAlert("Успешно", "Полная маркировка восстановлена до автоматического значения", Alert.AlertType.INFORMATION);
        } catch (Exception e) {
            showAlert("Ошибка", "Не удалось восстановить маркировку: " + e.getMessage(), Alert.AlertType.ERROR);
            e.printStackTrace();
        }
    }

    private Object getControlValue(Node control, String fieldName, FieldMetadataDto metadata) {
        if (control instanceof TextField) {
            String text = ((TextField) control).getText().trim();
            if (text.isEmpty()) return null;
            if (metadata != null) {
                if ("number".equals(metadata.getType())) {
                    try {
                        return Integer.parseInt(text);
                    } catch (NumberFormatException e) {
                        return text;
                    }
                } else if ("double".equals(metadata.getType())) {
                    try {
                        return Double.parseDouble(text.replace(',', '.'));
                    } catch (NumberFormatException e) {
                        return text;
                    }
                }
            }
            return text;
        } else if (control instanceof ComboBox) {
            return ((ComboBox<?>) control).getValue();
        } else if (control instanceof CheckBox) {
            return ((CheckBox) control).isSelected();
        } else if (control instanceof HBox container) {
            if (container.getChildren().size() >= 2 && container.getChildren().get(1) instanceof Label label) {
                Object userData = label.getUserData();
                if (userData instanceof Number) {
                    return ((Number) userData).longValue();
                }
            }
        }
        return null;
    }

    private void saveCard(Button saveButton) {
        // СБОР ДАННЫХ ИЗ ФОРМЫ
        Map<String, Object> fields = new HashMap<>();

        for (Map.Entry<String, Node> entry : fieldControls.entrySet()) {
            String fieldName = entry.getKey();
            Node control = entry.getValue();
            FieldMetadataDto metadata = fieldMetadata.get(fieldName);

            Object value = getControlValue(control, fieldName, metadata);
            if (value != null) {
                fields.put(fieldName, value);
            }
        }

        // US10.9a: выбранные связанные сущности (мотор-колесо) — в сохранение
        selectedReferenceIds.forEach(fields::putIfAbsent);
        pulledValues.forEach(fields::putIfAbsent);
        for (Map.Entry<String, TextField> entry : referenceFields.entrySet()) {
            String fieldName = entry.getKey();
            TextField refField = entry.getValue();
            Object value = refField.getUserData();
            if (value != null) {
                fields.put(fieldName, value);
            }
        }

        // ПОЛУЧАЕМ НАИМЕНОВАНИЕ
        String name = "";
        Node nameControl = fieldControls.get("name");
        if (nameControl instanceof TextField) {
            name = ((TextField) nameControl).getText().trim();
        }

        // FAN: добавляем templateVersionId в fields
        if ("DYNAMIC".equals(cardType) && fanFormMetadata != null) {
            fields.put("templateVersionId", fanFormMetadata.getTemplateVersionId());

            // Служебные поля для отображения (не участвуют в маркировке)
            // US10.9a: если fanType есть в шаблоне — не затираем его значением типа
            if (fanFormMetadata.getTypeName() != null && !fieldControls.containsKey("fanType")) {
                fields.put("fanType", fanFormMetadata.getTypeName());
            }
            // fanSubtype = имя вида («Прямоугольный»), не серия
            if (fanFormMetadata.getSpeciesName() != null) {
                fields.put("fanSubtype", fanFormMetadata.getSpeciesName());
            }
        }

        // FAN: если name пустое — автозаполняем из fullMarking
        if ("DYNAMIC".equals(cardType) && name.isEmpty() && !fieldControls.containsKey("name")) {
            Node fmControl = fieldControls.get("fullMarking");
            if (fmControl instanceof TextField fmField) {
                String fm = fmField.getText() != null ? fmField.getText().trim() : "";
                if (!fm.isEmpty()) {
                    name = fm;
                    // обновляем скрытое поле, чтобы ушло в fields
                    if (nameControl instanceof TextField nameTextField) {
                        nameTextField.setText(fm);
                    }
                }
            }
        }

        if (fieldControls.containsKey("name")) {
            fields.put("name", name);
        }

        final String finalName = name;
        final Map<String, Object> finalFields = fields;
        final Long finalId = existingCard != null ? existingCard.getId() : null;
        final boolean isNewCard = (existingCard == null);
        final Long existingCardId = getCurrentCardId();

        // ВАЛИДАЦИЯ
        if (finalName.isEmpty() && !fieldControls.containsKey("name")) {
            showAlert("Ошибка", "Наименование обязательно для заполнения", Alert.AlertType.ERROR);
            return;
        }

        // Проверяем обязательные поля (только видимые и эффективно обязательные)
        for (Map.Entry<String, FieldMetadataDto> entry : fieldMetadata.entrySet()) {
            FieldMetadataDto field = entry.getValue();
            String key = field.getName();

            boolean isRequired;
            if (visibilityManager != null) {
                isRequired = visibilityManager.isEffectiveRequired(key);
            } else {
                isRequired = field.isRequired();
            }

            if (!isRequired) continue;

            Object value = finalFields.get(key);
            if (value == null || (value instanceof String && ((String) value).isEmpty())) {
                showAlert("Ошибка",
                        "Поле '" + field.getLabel() + "' обязательно для заполнения",
                        Alert.AlertType.ERROR);
                return;
            }
        }

        // Получаем конфигуратор для данного типа карточки
        CardFieldConfigurator configurator = CardFormConfigurator.getConfigurator(cardType);
        if (configurator != null) {
            // Передаём fieldControls, finalFields, fieldLabels
            if (!configurator.validate(fieldControls, finalFields, fieldLabels)) {
                return; // Ошибка уже показана в конфигураторе
            }
        }

        /// СОХРАНЕНИЕ
        saveButton.setDisable(true);
        saveButton.setText("Сохранение...");

        final Long currentCardId = getCurrentCardId();

        new Thread(() -> {
            try {
                ApiResponse<ProductCardDto> response = saveFullCard(
                        cardType, finalName, finalFields, currentCardId);

                Platform.runLater(() -> {
                    if (response.isSuccess()) {
                        showAlert("Успешно",
                                "Карточка " + (currentCardId == null ? "создана" : "обновлена"),
                                Alert.AlertType.INFORMATION);
                        if (onSaveCallback != null) {
                            onSaveCallback.run();
                        }
                        stage.close();
                    } else {
                        saveButton.setDisable(false);
                        saveButton.setText("Сохранить");
                        showAlert("Ошибка", response.getMessage(), Alert.AlertType.ERROR);
                    }
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    saveButton.setDisable(false);
                    saveButton.setText("Сохранить");
                    showAlert("Ошибка", "Ошибка сохранения: " + e.getMessage(), Alert.AlertType.ERROR);
                });
                e.printStackTrace();
            }
        }).start();
    }

    /**
     * Сохранить карточку атомарно: карточка + компоненты + материалы.
     * <p>
     * Используется для всех типов карточек.
     *
     * @param cardType       тип карточки
     * @param name           наименование
     * @param fields         поля
     * @param existingCardId ID существующей карточки или {@code null} для новой
     */
    private ApiResponse<ProductCardDto> saveFullCard(String cardType,
                                                     String name,
                                                     Map<String, Object> fields,
                                                     Long existingCardId) throws Exception {
        ProductFullRequestDto request = new ProductFullRequestDto();
        request.setCardType(cardType);
        request.setName(name);
        request.setFields(fields);

        // Компоненты и материалы — из менеджеров
        if (componentManager != null) {
            componentManager.buildRequest(request);
        } else {
            request.setComponents(java.util.List.of());
            request.setComponentsToRemove(java.util.List.of());
        }
        if (materialManager != null) {
            materialManager.buildRequest(request);
        } else {
            request.setMaterials(java.util.List.of());
            request.setMaterialsToRemove(java.util.List.of());
        }

        if (existingCardId == null) {
            return ProductCardClient.createFullCard(request);
        } else {
            return ProductCardClient.updateFullCard(existingCardId, request);
        }
    }


    public String getTypeDisplayName(String cardType) {
        try {
            return CardTemplateType.valueOf(cardType).getDisplayName();
        } catch (IllegalArgumentException e) {
            return cardType;
        }
    }

    public void showAlert(String title, String message, Alert.AlertType type) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    public void show() {
        if (failed) {
            // Окно не строилось — показывать нечего.
            // Пользователь уже увидел предупреждение с причиной.
            return;
        }
        stage.showAndWait();
    }

    /**
     * Преобразует напряжение в код напряжения
     * @param voltage напряжение (220, 380, null)
     * @return код напряжения (E, D, или пустая строка)
     */
    private String getVoltageCode(Object voltage) {
        if (voltage == null) return "";
        String voltageStr = voltage.toString();
        if (voltageStr.equals("220")) return "E";
        if (voltageStr.equals("380")) return "D";
        return "";
    }

    private Tab createComponentsTab() {
        return createTab("/com/fanproduction/gui/view/ProductComponentsView.fxml",
                "Компоненты",
                ProductComponentsController.class);
    }

    private Tab createMaterialsTab() {
        return createTab("/com/fanproduction/gui/view/ProductMaterialsView.fxml",
                "Материалы",
                ProductMaterialsController.class);
    }

    /**
     * Универсальный метод для создания вкладки компонентов или материалов
     * @param fxmlPath путь к FXML файлу
     * @param tabTitle название вкладки
     * @param controllerClass класс контроллера
     * @return настроенная вкладка
     */
    private <T> Tab createTab(String fxmlPath, String tabTitle, Class<T> controllerClass) {
        Tab tab = new Tab(tabTitle);
        tab.setClosable(false);

        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(fxmlPath));
            Parent content = loader.load();
            T controller = loader.getController();

            Long cardId = getCurrentCardId();

            if (controller instanceof ProductComponentsController) {
                this.componentsTabController = (ProductComponentsController) controller;
                componentsTabController.setParentController(this);
                this.componentManager = new ComponentChangeManager(componentsTabController, this);
                componentsTabController.refresh(cardId);  // null → пустой список
            } else if (controller instanceof ProductMaterialsController) {
                this.materialsTabController = (ProductMaterialsController) controller;
                materialsTabController.setParentController(this);
                this.materialManager = new MaterialChangeManager(materialsTabController, this);
                materialsTabController.refresh(cardId);  // null → пустой список
            }

            tab.setContent(content);
        } catch (IOException e) {
            e.printStackTrace();
            VBox errorBox = new VBox(10);
            errorBox.setStyle("-fx-padding: 20px;");
            errorBox.getChildren().add(new Label("Ошибка загрузки " + tabTitle + ": " + e.getMessage()));
            tab.setContent(errorBox);
        }

        return tab;
    }


    private Long getCurrentCardId() {
        return existingCard != null ? existingCard.getId() : null;
    }


    /**
     * Загружает дополнительные данные для редактирования карточки
     * (например, имя компонента ступицы для радиального колеса)
     */
    private void loadAdditionalData() {
        if (existingCard == null) return;
        // US10.9: сохранённые данные мотор-колеса (mw*) и id — в карту подстановки,
        // чтобы «Восстановить маркировку» считала коды по реальным данным
        if (existingCard.getFields() != null) {
            existingCard.getFields().forEach((key, value) -> {
                if (key != null && key.startsWith("mw") && value != null) {
                    pulledValues.put(key, value);
                }
            });
            Object mwId = existingCard.getFields().get("motorWheel");
            if (mwId instanceof Number number) {
                selectedReferenceIds.put("motorWheel", number.longValue());
            }
        }

        String cardType = existingCard.getCardType();
        Map<String, Object> fields = existingCard.getFields();

        if ("RADIAL_WHEEL".equals(cardType)) {
            Object hubComponentId = fields.get("hubComponentId");
            if (hubComponentId instanceof Number) {
                loadComponentDesignation(((Number) hubComponentId).longValue(), "hubName");
            }
        } else if ("AXIAL_WHEEL".equals(cardType)) {
            // Лопасть
            Object bladeId = fields.get("bladeComponentId");
            if (bladeId instanceof Number) {
                loadComponentDesignation(((Number) bladeId).longValue(), "bladeName");
            }
            // Хаб
            Object hubId = fields.get("wheelHubComponentId");
            if (hubId instanceof Number) {
                loadComponentDesignation(((Number) hubId).longValue(), "wheelHubName");
            }
            // Установочная ступица
            Object setupHubId = fields.get("hubComponentId");
            if (setupHubId instanceof Number) {
                loadComponentDesignation(((Number) setupHubId).longValue(), "hubName");
            }
        }
    }

    /**
     * Загружает отображаемое имя компонента (designation, если есть, иначе name)
     * и устанавливает его в указанное поле.
     *
     * @param componentId ID компонента
     * @param targetField имя поля, в которое нужно установить значение
     */
    private void loadComponentDesignation(Long componentId, String targetField) {
        new Thread(() -> {
            try {
                ComponentDto component = ComponentClient.getComponentById(componentId);
                String displayName = component.getDesignation() != null && !component.getDesignation().isEmpty()
                        ? component.getDesignation()
                        : component.getName();
                Platform.runLater(() -> setFieldValue(targetField, displayName, true));
            } catch (Exception e) {
                System.err.println("Failed to load component designation for " + targetField + ": " + e.getMessage());
            }
        }).start();
    }

    /**
     * Загружает имя компонента и обновляет элемент в таблице компонентов.
     * Используется менеджером компонентов.
     */
    public void loadComponentNameAndUpdate(Long componentId, ProductComponentItemDto item) {
        new Thread(() -> {
            try {
                ComponentDto component = ComponentClient.getComponentById(componentId);
                Platform.runLater(() -> {
                    item.setName(component.getName());
                    item.setDesignation(component.getDesignation());
                    item.setVendorCode(component.getVendorCode());
                    item.setUnitCode(component.getUnitCode());
                    item.setClassName(component.getClassName());
                    item.setDescription(component.getDescription());
                    if (componentsTabController != null) {
                        componentsTabController.refreshItem(item);
                    }
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    item.setName("Ошибка загрузки");
                    if (componentsTabController != null) {
                        componentsTabController.refreshItem(item);
                    }
                });
            }
        }).start();
    }

    /**
     * Загружает имя материала и обновляет элемент в таблице материалов.
     * Используется менеджером материалов.
     */
    public void loadMaterialNameAndUpdate(Long materialId, ProductMaterialItemDto item) {
        new Thread(() -> {
            try {
                MaterialDto material = MaterialClient.getMaterialById(materialId);
                Platform.runLater(() -> {
                    item.setName(material.getName());
                    item.setDesignation(material.getDesignation());
                    item.setClassName(material.getClassName());
                    item.setStandard(material.getStandard());
                    item.setSpecification(material.getSpecification());
                    item.setMaterialType(material.getMaterialType());
                    item.setVendorCode(material.getVendorCode());
                    item.setUnitCode(material.getUnitCode());
                    if (materialsTabController != null) {
                        materialsTabController.refreshItem(item);
                    }
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    item.setName("Ошибка загрузки");
                    if (materialsTabController != null) {
                        materialsTabController.refreshItem(item);
                    }
                });
            }
        }).start();
    }

    /**
     * Удаляет все компоненты с указанной ролью и дополнительно по ID.
     * Используется при замене компонента через основные поля.
     */
    private void removeComponentFromProductByRole(String role, Long componentIdToRemove) {
        if (role == null && componentIdToRemove == null) return;
        if (componentManager == null) return;

        // 1. Удаляем все компоненты с указанной ролью
        if (role != null && !role.isEmpty()) {
            List<ProductComponentItemDto> toRemove = new ArrayList<>();
            for (ProductComponentItemDto item : componentsTabController.getItems()) {
                if (com.fanproduction.gui.util.RoleNames.matches(role, item.getPosition())) {
                    toRemove.add(item);
                }
            }
            for (ProductComponentItemDto item : toRemove) {
                componentManager.forceRemoveLocal(item.getComponentId());
            }
        }

        // 2. Если передан componentId, удаляем и его (на случай, если он не был найден по роли)
        if (componentIdToRemove != null) {
            // Проверяем, не был ли уже удалён
            boolean stillExists = componentsTabController.getItems().stream()
                    .anyMatch(item -> item.getComponentId().equals(componentIdToRemove));
            if (stillExists) {
                componentManager.forceRemoveLocal(componentIdToRemove);
            }
        }
    }

    /**
     * Обработчик изменения количества компонента в таблице.
     * Если карточка осевого колеса и компонент — лопасть, обновляем поле bladeCount.
     */
    public void onComponentQuantityUpdated(Long componentId, Double newQuantity) {
        if (!"AXIAL_WHEEL".equals(cardType)) return;
        if (componentsTabController == null) return;

        // Ищем компонент с таким ID и ролью "Лопасть рабочего колеса"
        ProductComponentItemDto bladeComponent = null;
        for (ProductComponentItemDto item : componentsTabController.getItems()) {
            if (item.getComponentId().equals(componentId) && com.fanproduction.gui.util.RoleNames.matches("Лопасть", item.getPosition())) {
                bladeComponent = item;
                break;
            }
        }

        if (bladeComponent == null) return;

        // Обновляем поле bladeCount
        setFieldValue("bladeCount", newQuantity.intValue(), true);

        // Обновляем маркировку и формулу
        CardFieldConfigurator configurator = CardFormConfigurator.getConfigurator(cardType);
        if (configurator != null) {
            configurator.refreshFullMarking(fieldControls);
        }
    }

    /**
     * Универсальная автоподстановка при выборе значения в SELECTABLE-поле.
     * <p>
     * Работает для всех типов ссылок:
     * <ul>
     *   <li>{@code COMPONENT} — загружает {@link ComponentDto}.</li>
     *   <li>{@code MOTOR}, {@code MOTOR_WHEEL}, {@code RADIAL_WHEEL},
     *       {@code AXIAL_WHEEL} — загружает {@link ProductCardDto}.</li>
     * </ul>
     * <p>
     * Применяет:
     * <ol>
     *   <li>{@code targetFieldName} — displayName выбранной сущности.</li>
     *   <li>{@code fieldName} — ID выбранной сущности.</li>
     *   <li>{@code pullFrom} — маппинг полей из связанной сущности в поля формы.</li>
     *   <li>{@code addToProduct} — добавление компонента в таблицу
     *       (только для referenceType=COMPONENT).</li>
     *   <li>{@code onComponentSelected} — callback конфигуратора.</li>
     * </ol>
     */
    private void autoFillFromSelection(SelectableFieldConfig config, Long selectedId) {
        if (config == null || selectedId == null) return;

        new Thread(() -> {
            try {
                Map<String, Object> sourceFields = loadSourceFields(config.referenceType(), selectedId);
                log.info("[PULL] {} id={} поля: {}", config.fieldName(), selectedId, sourceFields.keySet());
                String displayName = computeDisplayName(config.referenceType(), sourceFields);

                Platform.runLater(() -> {
                    // addToProduct эффективен только для COMPONENT
                    boolean canAddToProduct = config.addToProduct()
                            && "COMPONENT".equals(config.referenceType());

                    // 1. Удаляем старый компонент (если есть)
                    if (canAddToProduct) {
                        removeComponentFromProductByRole(config.role(), selectedId);
                    }

                    // 2. targetFieldName ← displayName
                    String targetFieldName = config.targetFieldName();
                    if (targetFieldName != null && !targetFieldName.isEmpty()) {
                        setFieldValue(targetFieldName, displayName, true);
                    }

                    // 3. fieldName ← selectedId
                    setFieldValue(config.fieldName(), selectedId, true);
                    selectedReferenceIds.put(config.fieldName(), selectedId);

                    applyPullFrom(config, sourceFields);

                    // US10.8: показываем маркировку выбранного МК в отдельном поле
                    if (fieldControls.containsKey("mwFullMarking")) {
                        setFieldValue("mwFullMarking", displayName, true);
                    }

                    // 5. addToProduct — добавляем в таблицу (только для COMPONENT)
                    if (canAddToProduct) {
                        boolean alreadyExists = componentsTabController.getItems().stream()
                                .anyMatch(item -> item.getComponentId().equals(selectedId));
                        if (!alreadyExists) {
                            String role = config.role() != null ? config.role() : "Компонент";
                            double quantity = com.fanproduction.gui.service.ComponentQuantityResolver.resolve(
                                    config.fieldName(),
                                    key -> com.fanproduction.gui.util.FieldValueExtractor.extract(fieldControls.get(key)));
                            log.info("[QTY] {} -> key={} value={} quantity={}",
                                    config.fieldName(),
                                    com.fanproduction.gui.service.ComponentQuantityResolver.quantityKeyFor(config.fieldName()),
                                    com.fanproduction.gui.util.FieldValueExtractor.extract(fieldControls.get(
                                            com.fanproduction.gui.service.ComponentQuantityResolver.quantityKeyFor(config.fieldName()))),
                                    quantity);
                            componentManager.addLocal(selectedId, quantity, role, null);
                            attachQuantitySync(config.fieldName());
                            selectedComponentIds.put(config.fieldName(), selectedId);
                        }
                    }

                    // 6. Callback конфигуратора
                    CardFieldConfigurator configurator = CardFormConfigurator.getConfigurator(cardType);
                    if (configurator != null) {
                        configurator.onComponentSelected(config.fieldName(), selectedId, fieldControls);
                        configurator.refreshFullMarking(fieldControls);
                    }
                });
            } catch (Exception e) {
                e.printStackTrace();
                Platform.runLater(() -> showAlert("Ошибка",
                        "Не удалось загрузить компонент: " + e.getMessage(),
                        Alert.AlertType.ERROR));
            }
        }).start();
    }

    // ==========================================================
    // ЗАГРУЗКА СВЯЗАННОЙ СУЩНОСТИ
    // ==========================================================

    /**
     * Загрузить поля связанной сущности в плоскую Map.
     */
    private Map<String, Object> loadSourceFields(String referenceType, Long id) throws Exception {
        if (referenceType == null) return new HashMap<>();

        // COMPONENT — через ComponentClient
        if ("COMPONENT".equals(referenceType)) {
            ComponentDto c = ComponentClient.getComponentById(id);
            Map<String, Object> m = new HashMap<>();
            m.put("id", c.getId());
            m.put("name", c.getName());
            m.put("designation", c.getDesignation());
            m.put("vendorCode", c.getVendorCode());
            m.put("unitId", c.getUnitId());
            m.put("unitCode", c.getUnitCode());
            m.put("unitName", c.getUnitName());
            m.put("className", c.getClassName());
            m.put("classId", c.getClassId());
            m.put("description", c.getDescription());
            m.put("weightKg", c.getWeightKg());
            m.put("material", c.getMaterial());
            if (c.getTechnicalSpecs() != null) {
                m.putAll(c.getTechnicalSpecs());
            }
            return m;
        }

        // MOTOR, MOTOR_WHEEL, RADIAL_WHEEL, AXIAL_WHEEL — через ProductCardClient
        ApiResponse<ProductCardDto> response = ProductCardClient.getCardById(id);
        if (response != null && response.isSuccess() && response.getData() != null) {
            ProductCardDto card = response.getData();
            Map<String, Object> m = new HashMap<>();
            m.put("id", card.getId());
            m.put("name", card.getName());
            m.put("code", card.getCode());
            m.put("cardType", card.getCardType());
            if (card.getFields() != null) {
                m.putAll(card.getFields());
            }
            return m;
        }

        throw new RuntimeException("Не удалось загрузить сущность: " + referenceType + " id=" + id);
    }

    /**
     * Определить displayName для сохранения в targetFieldName.
     */
    private String computeDisplayName(String referenceType, Map<String, Object> sourceFields) {
        // Для компонентов — designation (например, «SM1210»)
        if ("COMPONENT".equals(referenceType)) {
            Object designation = sourceFields.get("designation");
            if (designation != null && !designation.toString().isEmpty()) {
                return designation.toString();
            }
            Object name = sourceFields.get("name");
            return name != null ? name.toString() : "";
        }

        // Для остальных — fullMarking или name
        Object fullMarking = sourceFields.get("fullMarking");
        if (fullMarking != null && !fullMarking.toString().isEmpty()) {
            return fullMarking.toString();
        }
        Object name = sourceFields.get("name");
        return name != null ? name.toString() : "";
    }

    /**
     * Применить маппинг {@code pullFrom} к полям формы.
     */
    private void applyPullFrom(SelectableFieldConfig config, Map<String, Object> sourceFields) {
        if (config.pullFrom() == null || config.pullFrom().isEmpty()) {
            return;
        }

        for (Map.Entry<String, String> entry : config.pullFrom().entrySet()) {
            String sourceKey = entry.getKey();
            String targetKey = entry.getValue();
            if (sourceKey == null || targetKey == null) {
                continue;
            }

            Object value = sourceFields.get(sourceKey);
            if (value == null) {
                continue;
            }
            // US10.9a: храним подставленное значение независимо от наличия контрола
            pulledValues.put(targetKey, value);
            if (fieldControls.containsKey(targetKey)) {
                setFieldValue(targetKey, value, true);
            }
        }

        // US10.8: после подстановки пересчитываем вычисляемые поля (коды, маркировка)
        refreshAllComputedFields();
    }

}
