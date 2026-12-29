package com.fanproduction.services.impl;

import com.fanproduction.repositories.product.DynamicCardRepository;
import com.fanproduction.template.service.TemplateUsageGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * US10.9-finish: подсчёт карточек, использующих версию/шаблон — для запрета удаления.
 */
@Component
@RequiredArgsConstructor
public class DynamicCardTemplateUsageGuard implements TemplateUsageGuard {

    private final DynamicCardRepository dynamicCardRepository;

    @Override
    public long countCardsByVersion(Long versionId) {
        return dynamicCardRepository.countByTemplateVersionId(versionId);
    }

    @Override
    public long countCardsByTemplate(Long templateId) {
        return dynamicCardRepository.countByProductTemplateId(templateId);
    }
}
