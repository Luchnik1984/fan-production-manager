package com.fanproduction.template.service;

import com.fanproduction.template.entity.ProductTemplate;
import com.fanproduction.template.entity.ProductTemplateVersion;
import com.fanproduction.template.enums.TemplateStatus;
import com.fanproduction.template.exception.TemplateValidationException;
import com.fanproduction.template.repository.ProductTemplateRepository;
import com.fanproduction.template.repository.ProductTemplateVersionRepository;
import com.fanproduction.template.service.impl.ProductTemplateServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * US10.9-finish: запрет удаления версии/шаблона, используемых карточками
 * и шаблона, у которого есть не-DRAFT версии.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ProductTemplateSafeDeleteTest {

    @BeforeEach
    void injectGuard() {
        service.setUsageGuard(usageGuard);
    }


    @Mock ProductTemplateRepository templateRepository;
    @Mock ProductTemplateVersionRepository versionRepository;
    @Mock ApplicationEventPublisher eventPublisher;
    @Mock TemplateValidationService validationService;
    @Mock TemplateUsageGuard usageGuard;
    @InjectMocks ProductTemplateServiceImpl service;

    private ProductTemplate template(Long id) {
        ProductTemplate t = new ProductTemplate();
        t.setId(id);
        t.setName("Шаблон");
        return t;
    }

    private ProductTemplateVersion version(Long id, Long templateId, TemplateStatus status) {
        ProductTemplateVersion v = new ProductTemplateVersion();
        v.setId(id);
        v.setTemplateId(templateId);
        v.setVersion(1);
        v.setStatus(status);
        return v;
    }

    @Test
    void deleteVersionIsBlockedWhenCardsExist() {
        ProductTemplateVersion v = version(10L, 5L, TemplateStatus.DRAFT);
        when(versionRepository.findById(10L)).thenReturn(Optional.of(v));
        when(templateRepository.findById(5L)).thenReturn(Optional.of(template(5L)));
        when(usageGuard.countCardsByVersion(10L)).thenReturn(3L);

        assertThatThrownBy(() -> service.deleteVersion(10L, "admin"))
                .isInstanceOf(TemplateValidationException.class)
                .hasMessageContaining("карточек");
        verify(versionRepository, never()).delete(v);
    }

    @Test
    void deleteVersionDraftWithoutCardsIsAllowed() {
        ProductTemplateVersion v = version(11L, 5L, TemplateStatus.DRAFT);
        when(versionRepository.findById(11L)).thenReturn(Optional.of(v));
        when(templateRepository.findById(5L)).thenReturn(Optional.of(template(5L)));
        when(usageGuard.countCardsByVersion(11L)).thenReturn(0L);

        service.deleteVersion(11L, "admin");

        verify(versionRepository).delete(v);
    }

    @Test
    void deleteTemplateIsBlockedWhenCardsExist() {
        when(templateRepository.findById(7L)).thenReturn(Optional.of(template(7L)));
        when(usageGuard.countCardsByTemplate(7L)).thenReturn(2L);

        assertThatThrownBy(() -> service.deleteTemplate(7L, "admin"))
                .isInstanceOf(TemplateValidationException.class)
                .hasMessageContaining("карточек");
        verify(templateRepository, never()).delete(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void deleteTemplateIsBlockedWhenNonDraftVersionsExist() {
        when(templateRepository.findById(8L)).thenReturn(Optional.of(template(8L)));
        when(usageGuard.countCardsByTemplate(8L)).thenReturn(0L);
        when(versionRepository.findByTemplateIdOrderByVersionDesc(8L))
                .thenReturn(List.of(version(81L, 8L, TemplateStatus.PUBLISHED)));

        assertThatThrownBy(() -> service.deleteTemplate(8L, "admin"))
                .isInstanceOf(TemplateValidationException.class)
                .hasMessageContaining("опубликованные версии");
        verify(templateRepository, never()).delete(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void deleteTemplateWithOnlyDraftVersionsIsAllowed() {
        ProductTemplate t = template(9L);
        when(templateRepository.findById(9L)).thenReturn(Optional.of(t));
        when(usageGuard.countCardsByTemplate(9L)).thenReturn(0L);
        when(versionRepository.findByTemplateIdOrderByVersionDesc(9L))
                .thenReturn(List.of(version(91L, 9L, TemplateStatus.DRAFT)));

        service.deleteTemplate(9L, "admin");

        verify(templateRepository).delete(t);
    }
}
