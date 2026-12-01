package com.fanproduction.gui.service;

import com.fanproduction.gui.dto.metadata.FieldMetadataDto;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Связи «поле количества → роль компонента» (US10.7.5f).
 * <p>
 * Количество компонента в таблице связано с полем карточки не через id,
 * а через роль («Место установки»): поле выбора с ролью «Лопасть»
 * соответствует полю количества, вычисленному по имени.
 * <p>
 * Пример: {@code bladeComponentId} с ролью «Лопасть» → поле {@code bladeCount}.
 */
public final class QuantityFieldBinding {

    private QuantityFieldBinding() {
    }

    /**
     * @param fields поля шаблона
     * @return карта «ключ поля количества → роль компонента»
     */
    public static Map<String, String> build(List<FieldMetadataDto> fields) {
        Map<String, String> result = new LinkedHashMap<>();
        if (fields == null) {
            return result;
        }
        for (FieldMetadataDto field : fields) {
            if (!"COMPONENT".equals(field.getReferenceType())) {
                continue;
            }
            String role = field.getRole();
            String quantityKey = ComponentQuantityResolver.quantityKeyFor(field.getName());
            if (role == null || role.isBlank() || quantityKey == null) {
                continue;
            }
            result.putIfAbsent(quantityKey, role);
        }
        return result;
    }
}
