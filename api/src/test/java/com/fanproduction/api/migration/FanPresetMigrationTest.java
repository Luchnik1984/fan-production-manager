package com.fanproduction.api.migration;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fanproduction.template.model.FieldDefinition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * US10.8: пресет вентилятора должен читаться моделью шаблона.
 * <p>
 * Ошибка «Unrecognized field» в одной записи ломает выдачу всех пресетов,
 * поэтому JSON проверяется тестом.
 */
class FanPresetMigrationTest {

    @Test
    @DisplayName("fields_json пресета VRK-PatAIR-P разбирается в FieldDefinition")
    void fieldsJsonIsParsable() throws Exception {
        String sql = readMigration("V26__add_fan_preset.sql");
        String json = between(sql, "$json$");
        List<FieldDefinition> fields = new ObjectMapper()
                .readValue(json, new TypeReference<List<FieldDefinition>>() { });

        assertThat(fields).isNotEmpty();
        assertThat(fields).extracting(FieldDefinition::key)
                .contains("series", "fanType", "fanSize", "soundproof", "motorWheel",
                        "wheelCode", "motorCode", "climate");
        assertThat(fields.stream().filter(f -> "motorWheel".equals(f.key())).findFirst())
                .get()
                .extracting(FieldDefinition::referenceType)
                .isEqualTo("MOTOR_WHEEL");
    }

    @Test
    @DisplayName("marking_rule_json пресета разбирается в MarkingRule")
    void markingRuleIsParsable() throws Exception {
        String sql = readMigration("V26__add_fan_preset.sql");
        String json = between(sql, "$rule$");
        com.fanproduction.template.model.MarkingRule rule = new ObjectMapper()
                .readValue(json, com.fanproduction.template.model.MarkingRule.class);

        assertThat(rule).isNotNull();
        assertThat(rule.sequence()).isNotEmpty();
    }

    private String readMigration(String name) throws Exception {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("db/migration/" + name)) {
            assertThat(in).as("миграция %s в classpath", name).isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private String between(String text, String marker) {
        int start = text.indexOf(marker);
        int end = text.indexOf(marker, start + marker.length());
        assertThat(start).isGreaterThanOrEqualTo(0);
        assertThat(end).isGreaterThan(start);
        return text.substring(start + marker.length(), end);
    }
}
