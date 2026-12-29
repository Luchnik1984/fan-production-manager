package com.fanproduction.template.service;

/**
 * US10.9-finish: порт для проверки использования шаблона/версии карточками.
 * Реализация живёт в модуле services (у него есть доступ к repositories),
 * чтобы product-template не зависел от repositories.
 */
public interface TemplateUsageGuard {

    /** Сколько карточек создано по данной версии шаблона. */
    long countCardsByVersion(Long versionId);

    /** Сколько карточек создано по всем версиям данного шаблона. */
    long countCardsByTemplate(Long templateId);
}
