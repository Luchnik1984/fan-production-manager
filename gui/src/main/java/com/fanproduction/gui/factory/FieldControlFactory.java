package com.fanproduction.gui.factory;

import com.fanproduction.gui.client.ComponentClient;
import com.fanproduction.gui.component.TreeSelectableComponentBox;
import com.fanproduction.gui.dto.SelectableItem;
import com.fanproduction.gui.dto.config.SelectableFieldConfig;
import com.fanproduction.gui.dto.metadata.FieldMetadataDto;
import com.fanproduction.gui.dto.response.ComponentDto;
import com.fanproduction.gui.dto.response.ProductCardDto;
import com.fanproduction.gui.client.ProductCardClient;
import com.fanproduction.gui.util.NumberFormatter;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Фабрика для создания контролов (полей ввода) на основе метаданных.
 */
public class FieldControlFactory {

    private final Stage ownerStage;
    private final BiConsumer<SelectableFieldConfig, Long> onSelectableSelected;

    public FieldControlFactory(Stage ownerStage,
                               BiConsumer<SelectableFieldConfig, Long> onSelectableSelected) {
        this.ownerStage = ownerStage;
        this.onSelectableSelected = onSelectableSelected;
    }

    /**
     * Создаёт контрол на основе метаданных поля
     *
     * @param field         метаданные поля
     * @param existingValue существующее значение (при редактировании)
     * @param fieldControls карта контролов (нужна для selectable типов)
     * @return созданный Node
     */
    public Node createControl(FieldMetadataDto field, Object existingValue, Map<String, Node> fieldControls) {
        Node node = switch (field.getType()) {
            case "text", "computed" -> createTextField(field, existingValue);
            case "number" -> createNumberField(field, existingValue);
            case "double" -> createDoubleField(field, existingValue);
            case "combobox" -> createComboBox(field, existingValue);
            case "boolean" -> createCheckBox(field, existingValue);
            case "selectable" -> createSelectableComboBox(field, existingValue, fieldControls);
            case "hidden" -> createHiddenField(field, existingValue);
            default -> createDefaultField(field, existingValue);
        };
        // US10.9: поле, помеченное в конструкторе как неизменяемое, нельзя менять
        if (field.isReadOnly()) {
            if (node instanceof TextField tf) {
                tf.setEditable(false);
                if (!"computed".equalsIgnoreCase(field.getType())) {
                    tf.setStyle("-fx-background-color: #f0f0f0; -fx-text-fill: #555;");
                }
            } else if (node instanceof javafx.scene.control.Control control) {
                control.setDisable(true);
            } else {
                node.setDisable(true);
            }
        }
        return node;
    }

    // ========== МЕТОДЫ СОЗДАНИЯ ==========

    private Node createTextField(FieldMetadataDto field, Object existingValue) {
        // US10.7.5n: целые числа показываем без «.0»
        if (existingValue instanceof Number num && num.doubleValue() == Math.floor(num.doubleValue())) {
            existingValue = String.valueOf(num.longValue());
        }
        if (existingValue instanceof String str && str.matches("-?\\d+\\.0+")) {
            existingValue = str.substring(0, str.indexOf('.'));
        }
        TextField textField = new TextField();
        if (existingValue != null) {
            textField.setText(String.valueOf(existingValue));
        }
        if (field.getDefaultValue() != null && existingValue == null) {
            textField.setText(field.getDefaultValue());
        }
        textField.setPromptText(field.getHint());

        // US10.7.4b: вычисляемое поле редактируемое — значение можно
        // поправить руками, пересчёт не затрёт правку до изменения источников

        if ("computed".equalsIgnoreCase(field.getType())) {
            if (field.isReadOnly()) {
                // вычисляемое и неизменяемое: серый фон, без ручной правки
                textField.setEditable(false);
                textField.setStyle("-fx-background-color: #f0f0f0; -fx-text-fill: #555;");
            } else {
                // US10.7.4b: значение можно поправить руками
                textField.setEditable(true);
                textField.setStyle("-fx-background-color: #FFFDE7;");
            }
            return textField;
        }

        // Если поле только для чтения
        if (field.isReadOnly()) {
            textField.setEditable(false);
            textField.setStyle("-fx-background-color: #f0f0f0; -fx-text-fill: #555;");
        }

        return textField;
    }


    private Node createNumberField(FieldMetadataDto field, Object existingValue) {
        TextField numberField = new TextField();
        if (existingValue != null) {
            numberField.setText(NumberFormatter.formatNumber(existingValue));
        }
        if (field.getDefaultValue() != null && existingValue == null) {
            numberField.setText(field.getDefaultValue());
        }
        numberField.setPromptText("Введите число");
        numberField.textProperty().addListener((obs, old, newVal) -> {
            if (newVal != null && !newVal.matches("\\d*")) {
                numberField.setText(old);
            }
        });
        return numberField;
    }

    private Node createDoubleField(FieldMetadataDto field, Object existingValue) {
        TextField doubleField = new TextField();
        if (existingValue != null) {
            // US10.9: сохраняем запятую в дробных («6,3»), не меняем на точку
            doubleField.setText(NumberFormatter.formatNumber(existingValue).replace('.', ','));
        }
        if (field.getDefaultValue() != null && existingValue == null) {
            doubleField.setText(field.getDefaultValue());
        }
        doubleField.setPromptText(field.getHint() != null ? field.getHint() : "Введите число (например: 5,5)");
        doubleField.textProperty().addListener((obs, old, newVal) -> {
            if (newVal != null && !newVal.matches("\\d*([,.]\\d*)?")) {
                doubleField.setText(old);
            }
        });
        return doubleField;
    }

    private Node createComboBox(FieldMetadataDto field, Object existingValue) {
        String refType = field.getReferenceType();
        boolean isReference = refType != null && !refType.isEmpty();

        if (isReference) {
            ComboBox<SelectableItem> refComboBox = new ComboBox<>();
            refComboBox.setPromptText(field.getHint() != null ? field.getHint() : "Выберите");

            Long existingId = null;
            if (existingValue instanceof Number) {
                existingId = ((Number) existingValue).longValue();
            } else if (existingValue instanceof String) {
                try {
                    existingId = Long.parseLong((String) existingValue);
                } catch (NumberFormatException e) {
                    // Игнорируем
                }
            }

            loadReferenceData(refComboBox, refType, existingId);
            return refComboBox;
        } else {
            ComboBox<String> comboBox = new ComboBox<>();
            if (field.getOptions() != null) {
                comboBox.getItems().addAll(field.getOptions());
            }
            if (existingValue != null) {
                comboBox.setValue(String.valueOf(existingValue));
            }
            if (field.getDefaultValue() != null && existingValue == null) {
                comboBox.setValue(field.getDefaultValue());
            }
            if (field.getHint() != null && !field.getHint().isEmpty()) {
                comboBox.setPromptText(field.getHint());
            }
            return comboBox;
        }
    }

    private Node createCheckBox(FieldMetadataDto field, Object existingValue) {
        CheckBox checkBox = new CheckBox();
        if (existingValue instanceof Boolean) {
            checkBox.setSelected((Boolean) existingValue);
        }
        if (field.getDefaultValue() != null && existingValue == null) {
            checkBox.setSelected(Boolean.parseBoolean(field.getDefaultValue()));
        }
        return checkBox;
    }

    private Node createSelectableComboBox(FieldMetadataDto field,
                                          Object existingValue,
                                          Map<String, Node> fieldControls) {

        // addToProduct эффективен только для COMPONENT.
        // Для MOTOR / MOTOR_WHEEL / RADIAL_WHEEL / AXIAL_WHEEL — это ссылки на карточки,
        // а не на записи таблицы component. Их нельзя добавлять в product_components.
        boolean effectiveAddToProduct = field.isAddToProduct()
                && "COMPONENT".equals(field.getReferenceType());

        TreeSelectableComponentBox treeBox = buildTreeSelectableComponentBox(field, effectiveAddToProduct);

        if (existingValue instanceof Number) {
            treeBox.setSelectedId(((Number) existingValue).longValue());
        }

        return treeBox.getContainer();
    }

    private TreeSelectableComponentBox buildTreeSelectableComponentBox(FieldMetadataDto field, boolean effectiveAddToProduct) {
        SelectableFieldConfig config = new SelectableFieldConfig(
                field.getName(),
                field.getReferenceType(),
                field.getTargetFieldName(),
                field.getRole(),
                effectiveAddToProduct,
                field.getPullFrom()
        );

        // ========== ПЕРЕДАЁМ Consumer, КОТОРЫЙ ЗАХВАТЫВАЕТ КОНФИГ ==========
        // ← Consumer<Long>
        // ← конфиг из замыкания
        return new TreeSelectableComponentBox(
                ownerStage,
                config,
                id -> {  // ← Consumer<Long>
                    if (onSelectableSelected != null) {
                        onSelectableSelected.accept(config, id);  // ← конфиг из замыкания
                    }
                }
        );
    }

    private Node createHiddenField(FieldMetadataDto field, Object existingValue) {
        TextField hiddenField = new TextField();
        hiddenField.setVisible(false);
        hiddenField.setManaged(false);
        if (existingValue != null) {
            hiddenField.setText(String.valueOf(existingValue));
        }
        return hiddenField;
    }

    private Node createDefaultField(FieldMetadataDto field, Object existingValue) {
        TextField defaultField = new TextField();
        if (existingValue != null) {
            defaultField.setText(String.valueOf(existingValue));
        }
        return defaultField;
    }

    /**
     * Загружает справочные данные для ComboBox
     */
    private void loadReferenceData(ComboBox<SelectableItem> comboBox, String referenceType, Long existingId) {
        comboBox.getItems().clear();
        comboBox.getItems().add(new SelectableItem(null, "Загрузка..."));

        new Thread(() -> {
            try {
                List<ProductCardDto> items = switch (referenceType) {
                    case "MOTOR_WHEEL" -> ProductCardClient.getCardsByType("MOTOR_WHEEL");
                    case "RADIAL_WHEEL" -> ProductCardClient.getCardsByType("RADIAL_WHEEL");
                    case "MOTOR" -> ProductCardClient.getCardsByType("MOTOR");
                    case "AXIAL_WHEEL" -> ProductCardClient.getCardsByType("AXIAL_WHEEL");
                    case "COMPONENT" -> convertComponentsToProductCards(ComponentClient.getAllComponents());
                    default -> new ArrayList<>();
                };

                // Подготовка данных вне UI потока
                List<SelectableItem> comboItems = new ArrayList<>();
                SelectableItem preselectedItem = null;

                for (ProductCardDto dto : items) {
                    String fullMarking = (String) dto.getFields().get("fullMarking");
                    String displayName;
                    if (fullMarking != null && !fullMarking.isEmpty()) {
                        displayName = fullMarking;
                    } else {
                        displayName = dto.getName() + " (" + dto.getCode() + ")";
                    }
                    SelectableItem item = new SelectableItem(dto.getId(), displayName);
                    comboItems.add(item);

                    if (existingId != null && existingId.equals(dto.getId())) {
                        preselectedItem = item;
                    }
                }

                final List<SelectableItem> finalItems = comboItems;
                final SelectableItem finalPreselected = preselectedItem;

                // Обновление UI
                Platform.runLater(() -> {
                    comboBox.getItems().clear();
                    if (!finalItems.isEmpty()) {
                        comboBox.getItems().addAll(finalItems);
                        if (finalPreselected != null) {
                            comboBox.setValue(finalPreselected);
                        }
                    } else {
                        comboBox.getItems().add(new SelectableItem(null, "Нет данных"));
                    }
                });

            } catch (Exception e) {
                Platform.runLater(() -> {
                    comboBox.getItems().clear();
                    comboBox.getItems().add(new SelectableItem(null, "Ошибка загрузки"));
                });
                e.printStackTrace();
            }
        }).start();
    }

    /**
     * Конвертирует ComponentDto в ProductCardDto для совместимости с SelectableItem
     */
    private List<ProductCardDto> convertComponentsToProductCards(List<ComponentDto> components) {
        List<ProductCardDto> result = new ArrayList<>();
        for (ComponentDto comp : components) {
            ProductCardDto dto = new ProductCardDto();
            dto.setId(comp.getId());
            dto.setName(comp.getName());
            dto.setCode(comp.getVendorCode());

            Map<String, Object> fields = new HashMap<>();
            fields.put("fullMarking", comp.getName());
            dto.setFields(fields);

            result.add(dto);
        }
        return result;
    }

}
