package com.fanproduction.template.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * US10.9a: пространство имён sys.* для служебных значений иерархии.
 */
class MarkingContextSysKeyTest {

    @Test
    @DisplayName("sys.typeCode — это обозначение типа")
    void typeCodeAlias() {
        assertThat(MarkingContext.resolveSysKey("sys.typeCode")).isEqualTo("typeDesignation");
    }

    @Test
    @DisplayName("sys.seriesName и sys.speciesName доступны как есть")
    void directNames() {
        assertThat(MarkingContext.resolveSysKey("sys.seriesName")).isEqualTo("seriesName");
        assertThat(MarkingContext.resolveSysKey("sys.speciesName")).isEqualTo("speciesName");
        assertThat(MarkingContext.resolveSysKey("sys.typeName")).isEqualTo("typeName");
    }

    @Test
    @DisplayName("обычные ключи не относятся к sys.*")
    void regularKeys() {
        assertThat(MarkingContext.resolveSysKey("fanSize")).isNull();
        assertThat(MarkingContext.resolveSysKey(null)).isNull();
    }
}
