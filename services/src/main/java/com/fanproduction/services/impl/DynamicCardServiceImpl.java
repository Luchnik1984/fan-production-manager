package com.fanproduction.services.impl;

import com.fanproduction.services.article.ArticleGenerator;
import com.fanproduction.services.ComponentService;
import com.fanproduction.core.entity.component.ComponentClassEntity;
import com.fanproduction.core.entity.component.ComponentEntity;
import com.fanproduction.core.entity.dictionary.UnitOfMeasureEntity;
import com.fanproduction.core.entity.product.BaseProductCard;
import com.fanproduction.template.entity.ProductType;
import com.fanproduction.template.repository.ProductTypeRepository;
import com.fanproduction.core.entity.product.DynamicCardEntity;
import com.fanproduction.core.entity.product.FanCardFields;
import com.fanproduction.core.enums.AuditAction;
import com.fanproduction.core.event.AuditEvent;
import com.fanproduction.repositories.product.DynamicCardRepository;
import com.fanproduction.repositories.product.ProductCardRepository;
import com.fanproduction.services.DynamicCardService;
import com.fanproduction.services.exception.DynamicCardCreationException;
import com.fanproduction.template.entity.ProductTemplate;
import com.fanproduction.template.entity.ProductTemplateVersion;
import com.fanproduction.template.enums.TemplateStatus;
import com.fanproduction.template.model.FieldDefinition;
import com.fanproduction.template.model.MarkingRule;
import com.fanproduction.template.entity.ProductSeries;
import com.fanproduction.template.entity.ProductSpecies;
import com.fanproduction.template.repository.ProductSeriesRepository;
import com.fanproduction.template.repository.ProductSpeciesRepository;
import com.fanproduction.template.repository.ProductTemplateRepository;
import com.fanproduction.template.repository.ProductTemplateVersionRepository;
import com.fanproduction.template.enums.FieldType;
import com.fanproduction.template.formula.FormulaEngine;
import com.fanproduction.template.service.MarkingEngine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Реализация сервиса карточек, создаваемых по шаблону (dynamic_card).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DynamicCardServiceImpl implements DynamicCardService {

    /**
     * Системные поля {@link DynamicCardEntity} — те, что хранятся в отдельных колонках
     * таблицы {@code dynamic_card}.
     * <p>
     * Ссылка на общий набор {@link FanCardFields#SYSTEM_FIELDS}, вычисляемый
     * автоматически через reflection. Подробности — в javadoc {@link FanCardFields}.
     */
    private static final Set<String> SYSTEM_FIELDS = FanCardFields.SYSTEM_FIELDS;

    /**
     * Технические поля, которые не сбрасываются при обновлении.
     * Управляются отдельными методами (миграция карточки на новую версию).
     */
    private static final Set<String> TECHNICAL_FIELDS = Set.of(
            "templateVersionId", "productTypeId",
            "productTemplateId"
    );

    private final DynamicCardRepository fanCardRepository;
    private final ProductTemplateRepository productTemplateRepository;
    private final ProductTemplateVersionRepository productTemplateVersionRepository;
    private final ProductSeriesRepository productSeriesRepository;
    private final ProductSpeciesRepository productSpeciesRepository;
    private final MarkingEngine markingEngine;
    private final ApplicationEventPublisher eventPublisher;
    private final ProductTypeRepository productTypeRepository;
    private final ArticleGenerator articleGenerator;
    private final FormulaEngine formulaEngine;
    private final ProductCardRepository productCardRepository;
    private final ComponentService componentService;

    /**
     * Определить тип продукции по шаблону:
     * шаблон → серия → вид → тип.
     * <p>
     * Нужен, чтобы у карточки была прямая ссылка {@code product_type_id}
     * (миграция V34), а не только косвенная через шаблон.
     *
     * @return ID типа продукции или {@code null}, если цепочка не полная
     */
    /** US10.9: defaultFrom (INITIAL) — sys.* или ключ обычного поля; только для отсутствующих ключей. */
    private Map<String, Object> applyDefaultFrom(List<FieldDefinition> fields,
                                                 Map<String, Object> values,
                                                 Map<String, Object> sysValues) {
        Map<String, Object> result = new HashMap<>(values != null ? values : Map.of());
        if (fields == null) return result;
        Map<String, FieldDefinition> byKey = new HashMap<>();
        for (FieldDefinition f : fields) if (f.key() != null) byKey.put(f.key(), f);
        for (FieldDefinition f : fields) {
            if (f.defaultFrom() == null || result.containsKey(f.key())) continue;
            Object value = resolveInitialFieldValue(f, byKey, result, sysValues, new java.util.HashSet<>());
            if (value != null) result.put(f.key(), value);
        }
        return result;
    }

    private Object resolveInitialFieldValue(FieldDefinition f, Map<String, FieldDefinition> byKey,
                                            Map<String, Object> result, Map<String, Object> sysValues,
                                            java.util.Set<String> visiting) {
        if (result.containsKey(f.key())) return result.get(f.key());
        if (f.defaultFrom() == null || !visiting.add(f.key())) return null;
        String from = f.defaultFrom();
        Object value = null;
        if (from.startsWith("sys.")) {
            value = sysValues != null ? sysValues.get(from) : null;
        } else {
            FieldDefinition src = byKey.get(from);
            if (src != null && src.type() != com.fanproduction.template.enums.FieldType.COMPUTED) {
                value = resolveInitialFieldValue(src, byKey, result, sysValues, visiting);
            }
        }
        if (value == null && f.defaultValue() != null && !f.defaultValue().isBlank()) value = f.defaultValue();
        visiting.remove(f.key());
        return value;
    }

    /** US10.9: имя карточки по умолчанию — наименование типа продукции. */
    private String defaultNameFor(Long productTypeId, ProductTemplate template) {
        if (productTypeId != null) {
            ProductType type = productTypeRepository.findById(productTypeId).orElse(null);
            if (type != null && type.getName() != null && !type.getName().isBlank()) {
                return type.getName();
            }
        }
        return template != null && template.getName() != null ? template.getName() : "";
    }


    private Long resolveProductTypeId(ProductTemplate template) {
        if (template.getSeriesId() == null) {
            return null;
        }
        return productSeriesRepository.findById(template.getSeriesId())
                .flatMap((ProductSeries series) -> productSpeciesRepository.findById(series.getSpeciesId()))
                .map(ProductSpecies::getTypeId)
                .orElse(null);
    }

    /**
     * US10.9a: системные значения иерархии для формул COMPUTED/defaultFrom.
     * Ключи совпадают с пространством {@code sys.*} в GUI.
     */
    private Map<String, Object> resolveSysValues(ProductTemplate template) {
        Map<String, Object> result = new HashMap<>();
        if (template == null) {
            return result;
        }

        Long productTypeId = resolveProductTypeId(template);
        ProductType type = productTypeId != null
                ? productTypeRepository.findById(productTypeId).orElse(null) : null;
        if (type != null) {
            if (type.getDesignation() != null) result.put("sys.typeCode", type.getDesignation());
            if (type.getName() != null) result.put("sys.typeName", type.getName());
        }

        ProductSeries series = template.getSeriesId() != null
                ? productSeriesRepository.findById(template.getSeriesId()).orElse(null) : null;
        if (series != null) {
            if (series.getName() != null) result.put("sys.seriesName", series.getName());
            ProductSpecies species = series.getSpeciesId() != null
                    ? productSpeciesRepository.findById(series.getSpeciesId()).orElse(null) : null;
            if (species != null && species.getName() != null) {
                result.put("sys.speciesName", species.getName());
            }
        }
        if (template.getName() != null) {
            result.put("sys.templateName", template.getName());
        }
        return result;
    }

    /** Нужны ли системные значения для COMPUTED-формул или defaultFrom. */
    private boolean needsSysValues(List<FieldDefinition> fields) {
        if (fields == null) return false;
        return fields.stream().anyMatch(f ->
                (f.defaultFrom() != null && f.defaultFrom().startsWith("sys."))
                        || isComputedSysReference(f));
    }

    private boolean hasComputedSysReference(List<FieldDefinition> fields) {
        return fields != null && fields.stream().anyMatch(this::isComputedSysReference);
    }

    private boolean isComputedSysReference(FieldDefinition field) {
        return field.type() == FieldType.COMPUTED
                && field.formula() != null
                && field.formula().contains("sys.");
    }

    // ==========================================================
    // US10.9a: СЕРВЕРНЫЕ ЗНАЧЕНИЯ (pullFrom, COMPUTED)
    // ==========================================================

    /**
     * Подставить значения из связанных сущностей и вычислить COMPUTED-поля.
     * <p>
     * Сервер не доверяет значениям этих полей, пришедшим от клиента:
     * pullFrom-цели всегда пересобираются из выбранной сущности, а
     * COMPUTED-поля — из формул (в том числе с зависимостями между собой).
     */
    private Map<String, Object> resolveDerivedValues(List<FieldDefinition> fields,
                                                     Map<String, Object> values,
                                                     Map<String, Object> sysValues) {
        Map<String, Object> result = new HashMap<>(values != null ? values : Map.of());
        applyPullFrom(fields, result);
        applyComputed(fields, result, sysValues);
        return result;
    }

    /**
     * Подставить значения {@code pullFrom} из выбранной карточки или компонента.
     * Если связанная сущность не выбрана, цели pullFrom очищаются — старые
     * значения не должны переживать смену/очистку выбора.
     */
    private void applyPullFrom(List<FieldDefinition> fields, Map<String, Object> values) {
        if (fields == null) return;
        for (FieldDefinition field : fields) {
            Map<String, String> mapping = field.pullFrom();
            if (mapping == null || mapping.isEmpty()) continue;

            Long relatedId = toRelatedId(values.get(field.key()));
            Map<String, Object> source = relatedId != null
                    ? loadRelatedSource(field, relatedId) : null;

            for (Map.Entry<String, String> entry : mapping.entrySet()) {
                String targetKey = entry.getValue();
                if (targetKey == null) continue;
                Object value = source != null ? source.get(entry.getKey()) : null;
                if (value != null) {
                    values.put(targetKey, value);
                } else {
                    values.remove(targetKey);
                }
            }
        }
    }

    private Long toRelatedId(Object value) {
        if (value == null) return null;
        if (value instanceof Number number) return number.longValue();
        String text = value.toString().trim();
        if (text.isEmpty()) return null;
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            throw new DynamicCardCreationException(
                    "Некорректный идентификатор связанной записи: " + value);
        }
    }

    private Map<String, Object> loadRelatedSource(FieldDefinition field, Long id) {
        String referenceType = field.referenceType();
        if (referenceType == null || referenceType.isBlank()) {
            throw new DynamicCardCreationException(
                    "Для поля '" + field.key() + "' с pullFrom не указан referenceType");
        }

        if ("COMPONENT".equals(referenceType)) {
            ComponentEntity component = componentService.getComponentById(id)
                    .orElseThrow(() -> new DynamicCardCreationException(
                            "Связанный компонент не найден: id=" + id
                                    + " (поле '" + field.key() + "')"));
            return componentSource(component);
        }

        BaseProductCard card = productCardRepository.findById(id)
                .orElseThrow(() -> new DynamicCardCreationException(
                        "Связанная карточка не найдена: id=" + id
                                + " (поле '" + field.key() + "')"));
        return cardSource(card);
    }

    /** Поля связанной карточки — те же имена, что отдаёт ProductCardMapper GUI. */
    private Map<String, Object> cardSource(BaseProductCard card) {
        Map<String, Object> result = new HashMap<>();
        if (card.getId() != null) result.put("id", card.getId());
        if (card.getName() != null) result.put("name", card.getName());
        if (card.getCode() != null) result.put("code", card.getCode());
        if (card.getCardType() != null) result.put("cardType", card.getCardType());

        Class<?> clazz = card.getClass();
        while (clazz != null && clazz != BaseProductCard.class && clazz != Object.class) {
            for (Field field : clazz.getDeclaredFields()) {
                if (java.lang.reflect.Modifier.isStatic(field.getModifiers())) continue;
                field.setAccessible(true);
                try {
                    Object value = field.get(card);
                    if ("dynamicFields".equals(field.getName()) && value instanceof Map<?, ?> dynamic) {
                        dynamic.forEach((key, item) -> {
                            if (key != null && item != null) {
                                result.put(String.valueOf(key), item);
                            }
                        });
                    } else if (value != null) {
                        result.put(field.getName(), value);
                    }
                } catch (IllegalAccessException ignored) {
                    // как и в ProductCardMapper: недоступное поле пропускаем
                }
            }
            clazz = clazz.getSuperclass();
        }
        return result;
    }

    /** Поля связанного компонента в том же наборе, что готовит GUI для pullFrom. */
    private Map<String, Object> componentSource(ComponentEntity component) {
        Map<String, Object> result = new HashMap<>();
        if (component.getId() != null) result.put("id", component.getId());
        if (component.getName() != null) result.put("name", component.getName());
        if (component.getDesignation() != null) result.put("designation", component.getDesignation());
        if (component.getArticle() != null) result.put("article", component.getArticle());
        if (component.getVendorCode() != null) result.put("vendorCode", component.getVendorCode());
        if (component.getUnitId() != null) result.put("unitId", component.getUnitId());
        if (component.getClassId() != null) result.put("classId", component.getClassId());
        if (component.getDescription() != null) result.put("description", component.getDescription());
        if (component.getWeightKg() != null) result.put("weightKg", component.getWeightKg());
        if (component.getMaterial() != null) result.put("material", component.getMaterial());

        if (component.getClassId() != null) {
            ComponentClassEntity componentClass = componentService
                    .getComponentClassById(component.getClassId()).orElse(null);
            if (componentClass != null && componentClass.getName() != null) {
                result.put("className", componentClass.getName());
            }
        }
        if (component.getUnitId() != null) {
            UnitOfMeasureEntity unit = componentService.getUnitById(component.getUnitId()).orElse(null);
            if (unit != null) {
                if (unit.getCode() != null) result.put("unitCode", unit.getCode());
                if (unit.getName() != null) result.put("unitName", unit.getName());
            }
        }
        if (component.getTechnicalSpecs() != null) {
            component.getTechnicalSpecs().forEach((key, value) -> {
                if (key != null && value != null) {
                    result.put(String.valueOf(key), value);
                }
            });
        }
        return result;
    }

    /**
     * Вычислить все COMPUTED-поля. Формулы выполняются несколько проходов,
     * чтобы полевые зависимости разрешались независимо от порядка полей в шаблоне.
     * Значения, пришедшие от клиента для COMPUTED, предварительно удаляются.
     */
    private void applyComputed(List<FieldDefinition> fields,
                               Map<String, Object> values,
                               Map<String, Object> sysValues) {
        if (fields == null) return;
        List<FieldDefinition> computed = new ArrayList<>();
        for (FieldDefinition field : fields) {
            if (field.type() == FieldType.COMPUTED
                    && field.formula() != null && !field.formula().isBlank()) {
                computed.add(field);
            }
        }
        if (computed.isEmpty()) return;

        Map<String, Object> context = new HashMap<>(values);
        context.keySet().removeIf(key -> key != null && key.startsWith("sys."));
        if (sysValues != null) context.putAll(sysValues);
        for (FieldDefinition field : computed) {
            context.remove(field.key());
            values.remove(field.key());
        }

        int maxPasses = computed.size() + 1;
        for (int pass = 0; pass < maxPasses; pass++) {
            boolean changed = false;
            for (FieldDefinition field : computed) {
                String result;
                try {
                    result = formulaEngine.evaluateFieldDefinition(field, context);
                } catch (RuntimeException e) {
                    throw new DynamicCardCreationException(
                            "Ошибка вычисления поля '" + field.key() + "': " + e.getMessage(), e);
                }

                if (result != null && !result.isBlank()) {
                    if (!Objects.equals(context.get(field.key()), result)
                            || !Objects.equals(values.get(field.key()), result)) {
                        changed = true;
                    }
                    context.put(field.key(), result);
                    values.put(field.key(), result);
                } else {
                    if (context.remove(field.key()) != null || values.remove(field.key()) != null) {
                        changed = true;
                    }
                }
            }
            if (!changed) break;
        }
    }

    // ==========================================================
    // CREATE
    // ==========================================================

    @Override
    @Transactional
    public DynamicCardEntity createFromTemplate(Long templateVersionId,
                                            Map<String, Object> values,
                                            String createdBy) {
        ProductTemplateVersion version = loadVersionForCreation(templateVersionId);
        ProductTemplate template = loadTemplate(version.getTemplateId());

        List<FieldDefinition> fields = version.getFieldsJson();
        MarkingRule rule = version.getMarkingRuleJson();

        validateTemplateContent(fields, rule);
        Map<String, Object> sysValues = needsSysValues(fields)
                ? resolveSysValues(template) : Map.of();
        // US10.9: defaultFrom — подставить sys.*-значение для отсутствующих ключей новой карточки
        Map<String, Object> effectiveValues = applyDefaultFrom(fields, values, sysValues);
        // US10.9a: сервер сам подставляет pullFrom и вычисляет COMPUTED
        effectiveValues = resolveDerivedValues(fields, effectiveValues, sysValues);
        validateRequiredFields(effectiveValues, fields);

        DynamicCardEntity card = new DynamicCardEntity();
        card.setCardType("DYNAMIC");
        card.setTemplateVersionId(templateVersionId);
        card.setProductTemplateId(template.getId());

        card.setCreatedBy(createdBy);

        card.setProductTypeId(resolveProductTypeId(template));
        applyValuesToCard(card, effectiveValues, defaultNameFor(card.getProductTypeId(), template));

        String marking = computeMarking(card, rule, fields, effectiveValues, templateVersionId);
        ensureMarkingUnique(marking, null);

        card.setFullMarking(marking);
        card.setCode(articleGenerator.next(resolveArticlePrefix(card.getProductTypeId())));
        if (card.getName() == null) {
            card.setName(marking);
        }
        DynamicCardEntity saved = fanCardRepository.save(card);

        publishAudit(createdBy, AuditAction.CREATE_CARD,
                "Создана карточка по шаблону: " + marking);

        log.info("Карточка по шаблону создана: id={}, templateVersionId={}, marking={}",
                saved.getId(), templateVersionId, marking);

        return saved;
    }

    // ==========================================================
    // UPDATE
    // ==========================================================

    @Override
    @Transactional
    public DynamicCardEntity updateFromValues(Long cardId,
                                          Map<String, Object> values,
                                          String updatedBy) {
        DynamicCardEntity card = loadCard(cardId);
        ProductTemplateVersion version = loadVersionForCard(card);

        List<FieldDefinition> fields = version.getFieldsJson();
        MarkingRule rule = version.getMarkingRuleJson();

        validateTemplateContent(fields, rule);
        validateReadOnlyFields(card, fields, values);
        Map<String, Object> sysValues = Map.of();
        if (hasComputedSysReference(fields)) {
            ProductTemplate template = loadTemplate(version.getTemplateId());
            sysValues = resolveSysValues(template);
        }
        Map<String, Object> effectiveValues = resolveDerivedValues(fields, values, sysValues);
        validateRequiredFields(effectiveValues, fields);

        String oldMarking = card.getFullMarking();

        applyValuesToCard(card, effectiveValues, card.getName());

        String newMarking = computeMarking(card, rule, fields, effectiveValues, version.getId());
        ensureMarkingUnique(newMarking, cardId);

        card.setFullMarking(newMarking);
        if (card.getName() == null) {
            card.setName(newMarking);
        }

        DynamicCardEntity saved = fanCardRepository.save(card);

        String auditDetails = oldMarking != null && !oldMarking.equals(newMarking)
                ? "Обновлена карточка по шаблону: маркировка '" + oldMarking + "' → '" + newMarking + "'"
                : "Обновлена карточка по шаблону: " + newMarking;
        publishAudit(updatedBy, AuditAction.UPDATE_CARD, auditDetails);

        log.info("Карточка по шаблону обновлена: id={}, marking={}", cardId, newMarking);

        return saved;
    }

    // ==========================================================
    // RECALCULATE
    // ==========================================================

    @Override
    @Transactional
    public DynamicCardEntity recalculateMarking(Long cardId, String updatedBy) {
        DynamicCardEntity card = loadCard(cardId);
        ProductTemplateVersion version = loadVersionForCard(card);

        List<FieldDefinition> fields = version.getFieldsJson();
        MarkingRule rule = version.getMarkingRuleJson();

        validateTemplateContent(fields, rule);

        String oldMarking = card.getFullMarking();
        String newMarking = computeMarking(card, rule, fields, null, version.getId() );
        ensureMarkingUnique(newMarking, cardId);

        card.setFullMarking(newMarking);
        if (card.getName() == null) {
            card.setName(newMarking);
        }

        DynamicCardEntity saved = fanCardRepository.save(card);

        String auditDetails = oldMarking != null && !oldMarking.equals(newMarking)
                ? "Пересчитана маркировка карточки: '" + oldMarking + "' → '" + newMarking + "'"
                : "Пересчитана маркировка карточки: " + newMarking;
        publishAudit(updatedBy, AuditAction.UPDATE_CARD, auditDetails);

        log.info("Маркировка карточки пересчитана: id={}, marking={}", cardId, newMarking);

        return saved;
    }

    // ==========================================================
    // ЗАГРУЗКА И ПРОВЕРКИ
    // ==========================================================

    private DynamicCardEntity loadCard(Long cardId) {
        DynamicCardEntity card = fanCardRepository.findById(cardId)
                .orElseThrow(() -> new DynamicCardCreationException(
                        "Карточка не найдена: " + cardId));

        if (!"DYNAMIC".equals(card.getCardType())) {
            throw new DynamicCardCreationException(
                    "Карточка не является динамической: " + card.getCardType());
        }
        return card;
    }

    private ProductTemplateVersion loadVersionForCreation(Long templateVersionId) {
        ProductTemplateVersion version = productTemplateVersionRepository.findById(templateVersionId)
                .orElseThrow(() -> new DynamicCardCreationException(
                        "Версия шаблона не найдена: " + templateVersionId));

        if (version.getStatus() != TemplateStatus.PUBLISHED
                && version.getStatus() != TemplateStatus.LEGACY) {
            throw new DynamicCardCreationException(
                    "Создавать карточки можно только по версиям PUBLISHED или LEGACY. "
                            + "Текущий статус: " + version.getStatus());
        }
        return version;
    }

    private ProductTemplateVersion loadVersionForCard(DynamicCardEntity card) {
        if (card.getTemplateVersionId() == null) {
            throw new DynamicCardCreationException(
                    "У карточки нет привязки к версии шаблона");
        }

        ProductTemplateVersion version = productTemplateVersionRepository
                .findById(card.getTemplateVersionId())
                .orElseThrow(() -> new DynamicCardCreationException(
                        "Версия шаблона не найдена: " + card.getTemplateVersionId()));

        if (version.getStatus() == TemplateStatus.DRAFT
                || version.getStatus() == TemplateStatus.ARCHIVED) {
            throw new DynamicCardCreationException(
                    "Обновление карточек по версии в статусе " + version.getStatus() + " запрещено");
        }
        return version;
    }

    private ProductTemplate loadTemplate(Long templateId) {
        return productTemplateRepository.findById(templateId)
                .orElseThrow(() -> new DynamicCardCreationException(
                        "Шаблон не найден: " + templateId));
    }

    private void validateTemplateContent(List<FieldDefinition> fields, MarkingRule rule) {
        if (fields == null || fields.isEmpty()) {
            throw new DynamicCardCreationException("У шаблона нет полей");
        }
        if (rule == null || rule.sequence() == null || rule.sequence().isEmpty()) {
            throw new DynamicCardCreationException("У шаблона нет правила маркировки");
        }
    }

    /** Видимо ли поле при текущих значениях карточки (US10.7.5c). */
    private boolean isFieldVisible(FieldDefinition field, Map<String, Object> values) {
        return field.visibleIf() == null || markingEngine.evaluateCondition(field.visibleIf(), values);
    }
    /**
     * US10.9: серверная защита полей с {@code readOnly=true}.
     * <p>
     * Через API нельзя изменить значение такого поля: допустимо только
     * прислать прежнее значение (штатное сохранение формы GUI) или не
     * присылать его, если оно и раньше было пустым. Попытка изменить или
     * очистить поле отклоняется с перечнем нарушений.
     */
    private void validateReadOnlyFields(DynamicCardEntity card,
                                        List<FieldDefinition> fields,
                                        Map<String, Object> values) {
        Map<String, Object> safeValues = values != null ? values : Map.of();
        Map<String, Object> storedDynamic = card.getDynamicFields() != null
                ? card.getDynamicFields()
                : Map.of();

        List<String> violations = new ArrayList<>();
        for (FieldDefinition field : fields) {
            if (!Boolean.TRUE.equals(field.readOnly())) {
                continue;
            }
            // US10.9a: COMPUTED и цели pullFrom — производные поля.
            // Их нельзя изменить произвольно: сервер сам пересчитает/подставит
            // значение ниже, поэтому прежнее значение с формой не сверяем.
            if (field.type() == FieldType.COMPUTED || isPullFromTarget(field.key(), fields)) {
                continue;
            }
            Object incoming = safeValues.get(field.key());
            Object current = readStoredValue(card, storedDynamic, field.key());
            if (!isSameValue(current, incoming)) {
                String label = field.label();
                violations.add(label != null && !label.isBlank()
                        ? "«" + label + "» (" + field.key() + ")"
                        : field.key());
            }
        }

        if (!violations.isEmpty()) {
            throw new DynamicCardCreationException(
                "Нельзя изменить поля только для чтения: " + String.join(", ", violations));
        }
    }

    private boolean isPullFromTarget(String key, List<FieldDefinition> fields) {
        if (key == null || fields == null) return false;
        for (FieldDefinition field : fields) {
            if (field.pullFrom() != null && field.pullFrom().values().contains(key)) {
                return true;
            }
        }
        return false;
    }

    /** Текущее значение поля карточки: системная колонка или dynamicFields. */
    private Object readStoredValue(DynamicCardEntity card,
                                   Map<String, Object> dynamicFields,
                                   String key) {
        if (SYSTEM_FIELDS.contains(key)) {
            try {
                Field field = DynamicCardEntity.class.getDeclaredField(key);
                field.setAccessible(true);
                return field.get(card);
            } catch (Exception ignored) {
                return null;
            }
        }
        return dynamicFields.get(key);
    }

    /**
     * Сравнение значений без ложных отличий: числа сравниваются по значению
     * ({@code 5} и {@code 5.0} равны), строки — без крайних пробелов.
     */
    private boolean isSameValue(Object current, Object incoming) {
        if (current == null || incoming == null) {
            return current == null && incoming == null;
        }
        if (current instanceof Number a && incoming instanceof Number b) {
            try {
                return new BigDecimal(a.toString()).compareTo(new BigDecimal(b.toString())) == 0;
            } catch (NumberFormatException ignored) {
                // необычное числовое представление — сравниваем как есть
            }
        }
        if (current instanceof String a && incoming instanceof String b) {
            return a.trim().equals(b.trim());
        }
        return Objects.equals(current, incoming);
    }

    /** Проверка обязательных полей; package-private для тестов (US10.7.5d). */
    void validateRequiredFields(Map<String, Object> values, List<FieldDefinition> fields) {
        if (values == null) values = Map.of();

        for (FieldDefinition field : fields) {
            // US10.7.5d: скрытое поле не может быть обязательным —
            // при партнёрском колесе хаб и лопасть скрыты и не должны
            // блокировать сохранение
            if (!isFieldVisible(field, values)) {
                continue;
            }

            boolean required = field.required();
            if (field.requiredIf() != null) {
                required = markingEngine.evaluateCondition(field.requiredIf(), values);
            }
            if (!required) {
                continue;
            }

            Object value = values.get(field.key());
            if (value == null || (value instanceof String s && s.isBlank())) {
                throw new DynamicCardCreationException(
                        "Обязательное поле не заполнено: " + field.label());
            }
        }
    }

    // ==========================================================
    // ПРИМЕНЕНИЕ ЗНАЧЕНИЙ К КАРТОЧКЕ
    // ==========================================================

    /**
     * Применить значения из {@code values} к карточке.
     * <p>
     * Семантика «форма отправляется целиком»:
     * <ul>
     *   <li>Все системные поля (кроме {@link #TECHNICAL_FIELDS}) сначала сбрасываются.</li>
     *   <li>Затем применяются значения из {@code values}.</li>
     *   <li>Поля, которых нет в {@code values}, остаются null.</li>
     *   <li>Пользовательские поля идут в {@code dynamicFields}.</li>
     *   <li>{@code fullMarking} вычисляется отдельно — не из values.</li>
     * </ul>
     *
     * @param defaultName имя по умолчанию, если в {@code values} нет {@code name}
     */
    private void applyValuesToCard(DynamicCardEntity card,
                                   Map<String, Object> values,
                                   String defaultName) {
        Map<String, Object> safeValues = values != null ? values : Map.of();

        // name
        if (safeValues.containsKey("name")) {
            Object nameValue = safeValues.get("name");
            // US10.9: пустое имя разрешено и сохраняется пустым
            card.setName(nameValue == null ? "" : nameValue.toString().trim());
        } else if (card.getName() == null && defaultName != null) {
            card.setName(defaultName);
        }

        // Сброс системных полей (кроме технических и fullMarking)
        for (String fieldName : SYSTEM_FIELDS) {
            if (TECHNICAL_FIELDS.contains(fieldName)) continue;
            if ("fullMarking".equals(fieldName)) continue;
            setSystemField(card, fieldName, null);
        }

        // Применение значений
        Map<String, Object> dynamicFields = new HashMap<>();

        for (Map.Entry<String, Object> entry : safeValues.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();

            if ("name".equals(key)) continue;
            if ("fullMarking".equals(key)) continue;
            if ("code".equals(key)) continue;

            if (SYSTEM_FIELDS.contains(key)) {
                setSystemField(card, key, value);
            } else if (value != null) {
                dynamicFields.put(key, value);
            }
        }

        card.setDynamicFields(dynamicFields);
    }

    private void setSystemField(DynamicCardEntity card, String fieldName, Object value) {
        try {
            Field field = DynamicCardEntity.class.getDeclaredField(fieldName);
            field.setAccessible(true);
            Object converted = convertValue(value, field.getType());
            field.set(card, converted);
        } catch (NoSuchFieldException e) {
            log.warn("Поле '{}' не найдено в DynamicCardEntity, игнорируем", fieldName);
        } catch (Exception e) {
            throw new DynamicCardCreationException(
                    "Ошибка установки поля '" + fieldName + "': " + e.getMessage(), e);
        }
    }

    // ==========================================================
    // ВЫЧИСЛЕНИЕ МАРКИРОВКИ
    // ==========================================================

    /**
     * Определить полную маркировку карточки.
     * <p>
     * Логика:
     * <ol>
     *   <li>Если в {@code values} передан непустой {@code fullMarking} —
     *       используем его (пользователь отредактировал вручную).</li>
     *   <li>Иначе — вычисляем через {@link MarkingEngine}.</li>
     * </ol>
     *
     * @param card           карточка (с уже применёнными values)
     * @param rule           правило маркировки
     * @param fields         определения полей
     * @param valuesFromForm значения из формы (могут содержать fullMarking)
     * @return итоговая маркировка
     */
    private String computeMarking(DynamicCardEntity card,
                                  MarkingRule rule,
                                  List<FieldDefinition> fields,
                                  Map<String, Object> valuesFromForm,
                                  Long templateVersionId) {
        // 1. Ручное редактирование
        if (valuesFromForm != null) {
            Object manual = valuesFromForm.get("fullMarking");
            if (manual != null) {
                String manualStr = manual.toString().trim();
                if (!manualStr.isEmpty()) {
                    log.debug("Используется маркировка, заданная вручную: {}", manualStr);
                    return manualStr;
                }
            }
        }

        // 2. Автоматическое вычисление
        Map<String, Object> markingValues = buildMarkingValues(card, card.getDynamicFields());

        String marking;
        try {
            marking = markingEngine.evaluate(rule, markingValues, fields, templateVersionId);
        } catch (Exception e) {
            throw new DynamicCardCreationException(
                    "Ошибка вычисления маркировки: " + e.getMessage(), e);
        }

        if (marking == null || marking.isBlank()) {
            throw new DynamicCardCreationException(
                    "Не удалось вычислить полную маркировку (пустой результат)");
        }
        return marking;
    }

    private Map<String, Object> buildMarkingValues(DynamicCardEntity card,
                                                   Map<String, Object> dynamicFields) {
        Map<String, Object> result = new HashMap<>();
        if (dynamicFields != null) {
            result.putAll(dynamicFields);
        }

        for (String fieldName : SYSTEM_FIELDS) {
            try {
                Field field = DynamicCardEntity.class.getDeclaredField(fieldName);
                field.setAccessible(true);
                Object value = field.get(card);
                if (value != null) {
                    result.put(fieldName, value);
                }
            } catch (Exception ignored) {
                // Игнорируем — поле могло быть не установлено
            }
        }
        return result;
    }

    /**
     * Проверить, что маркировка уникальна.
     *
     * @param excludeCardId ID карточки, которую нужно исключить из проверки
     *                      (для update/recalculate). При создании — {@code null}.
     */
    private void ensureMarkingUnique(String marking, Long excludeCardId) {
        Optional<DynamicCardEntity> existing = fanCardRepository.findByFullMarkingIgnoreCase(marking);
        if (existing.isPresent()) {
            if (excludeCardId == null || !existing.get().getId().equals(excludeCardId)) {
                throw new DynamicCardCreationException(
                        "Карточка с маркировкой '" + marking + "' уже существует");
            }
        }
    }

    // ==========================================================
    // ПРИВЕДЕНИЕ ТИПОВ
    // ==========================================================

    private Object convertValue(Object value, Class<?> targetType) {
        if (value == null) return null;
        if (targetType.isInstance(value)) return value;

        String str = value.toString().trim();
        if (str.isEmpty()) return null;

        try {
            if (targetType == Long.class || targetType == long.class) {
                return Long.parseLong(str);
            }
            if (targetType == Integer.class || targetType == int.class) {
                return Integer.parseInt(str);
            }
            if (targetType == Double.class || targetType == double.class) {
                return Double.parseDouble(str.replace(',', '.'));
            }
            if (targetType == Boolean.class || targetType == boolean.class) {
                return Boolean.parseBoolean(str);
            }
            if (targetType == String.class) {
                return str;
            }
        } catch (NumberFormatException e) {
            throw new DynamicCardCreationException(
                    "Не удалось преобразовать '" + value + "' к типу " + targetType.getSimpleName());
        }
        return value;
    }

    // ==========================================================
    // ВСПОМОГАТЕЛЬНЫЕ
    // ==========================================================

    /** Префикс артикула: code_prefix типа продукции (US10.7.7). */
    private String resolveArticlePrefix(Long productTypeId) {
        if (productTypeId == null) {
            return "GEN";
        }
        return productTypeRepository.findById(productTypeId)
                .map(ProductType::getCodePrefix)
                .orElse("GEN");
    }


    private void publishAudit(String username, AuditAction action, String details) {
        String actor = (username != null && !username.isBlank()) ? username : "system";
        eventPublisher.publishEvent(new AuditEvent(this, actor, action, details));
    }

}
