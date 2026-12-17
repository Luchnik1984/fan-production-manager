package com.fanproduction.api.mapper;

import com.fanproduction.api.dto.response.ProductCardResponse;
import com.fanproduction.core.entity.product.BaseProductCard;
import org.springframework.stereotype.Component;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

/**
 * Маппер для преобразования сущностей карточек в DTO.
 * Использует рефлексию для извлечения всех полей сущности.
 */
@Component
public class ProductCardMapper {

    private final com.fanproduction.template.repository.ProductTypeRepository productTypeRepository;

    public ProductCardMapper(com.fanproduction.template.repository.ProductTypeRepository productTypeRepository) {
        this.productTypeRepository = productTypeRepository;
    }

    /**
     * Преобразует сущность карточки в DTO с динамическими полями
     */
    public ProductCardResponse toResponse(BaseProductCard card) {
        if (card == null) {
            return null;
        }

        return ProductCardResponse.builder()
                .id(card.getId())
                .name(card.getName())
                .code(card.getCode())
                .cardType(card.getCardType())
                .createdAt(card.getCreatedAt())
                .updatedAt(card.getUpdatedAt())
                .createdBy(card.getCreatedBy())
                .fields(extractFields(card))
                .build();
    }

    /**
     * Извлекает все специфичные поля сущности (кроме базовых)
     */
    private Map<String, Object> extractFields(BaseProductCard card) {
        Map<String, Object> fields = new HashMap<>();
        Class<?> clazz = card.getClass();

        // Проходим по всем полям класса (включая родительские, но исключая BaseProductCard)
        while (clazz != null && clazz != BaseProductCard.class && clazz != Object.class) {
            for (Field field : clazz.getDeclaredFields()) {
                field.setAccessible(true);
                try {
                    Object value = field.get(card);
                    // US10.9: динамические поля карточки раскладываем по ключам,
                    // иначе motorWheel, mw* и другие не возвращаются при открытии
                    if ("dynamicFields".equals(field.getName()) && value instanceof Map<?, ?> dynamic) {
                        dynamic.forEach((k, v) -> {
                            if (k != null && v != null) {
                                fields.put(String.valueOf(k), v);
                            }
                        });
                        continue;
                    }
                    if (value != null) {
                        fields.put(field.getName(), value);
                    }
                } catch (IllegalAccessException e) {
                    // Игнорируем
                }
            }
            clazz = clazz.getSuperclass();
        }

        // US10.9: наименование типа продукции для строки списка
        if (card instanceof com.fanproduction.core.entity.product.DynamicCardEntity dynamicCard
                && dynamicCard.getProductTypeId() != null && productTypeRepository != null) {
            productTypeRepository.findById(dynamicCard.getProductTypeId())
                    .ifPresent(type -> fields.put("productTypeName", type.getName()));
        }

        // US10.9: name лежит в BaseProductCard, который не обходим рефлексией
        if (card.getName() != null) {
            fields.putIfAbsent("name", card.getName());
        }

        return fields;
    }
}
