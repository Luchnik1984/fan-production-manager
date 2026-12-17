package com.fanproduction.api.mapper;

import com.fanproduction.core.entity.product.DynamicCardEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * US10.9: загрузка карточки возвращает динамические поля и наименование.
 */
class ProductCardMapperTest {

    @Test
    @DisplayName("dynamicFields раскладываются в fields, name попадает в fields")
    void dynamicFieldsMerged() {
        DynamicCardEntity card = new DynamicCardEntity();
        card.setName("Вентилятор канальный");
        card.setDynamicFields(Map.of("motorWheel", 1L, "mwSize", 280, "wheelCode", "FC280"));

        Map<String, Object> fields = new ProductCardMapper(null).toResponse(card).getFields();

        assertThat(fields).containsEntry("motorWheel", 1L);
        assertThat(fields).containsEntry("mwSize", 280);
        assertThat(fields).containsEntry("wheelCode", "FC280");
        assertThat(fields).containsEntry("name", "Вентилятор канальный");
        assertThat(fields).doesNotContainKey("dynamicFields");
    }
}
