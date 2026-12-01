CREATE TABLE IF NOT EXISTS component (
                                         id BIGSERIAL PRIMARY KEY,
                                         class_id BIGINT NOT NULL REFERENCES component_class(id) ON DELETE CASCADE,
    name VARCHAR(200) NOT NULL,
    designation VARCHAR(100) NOT NULL,
    vendor_code VARCHAR(100),
    unit_id BIGINT NOT NULL REFERENCES unit_of_measure(id),
    description VARCHAR(500),
    technical_specs JSONB,
    weight_kg DOUBLE PRECISION,
    material VARCHAR(100),
    created_at TIMESTAMP NOT NULL,
    created_by VARCHAR(100)
    );

CREATE INDEX IF NOT EXISTS idx_component_class_id ON component(class_id);
CREATE INDEX IF NOT EXISTS idx_component_name ON component(name);
CREATE INDEX IF NOT EXISTS idx_component_designation ON component(designation);
CREATE UNIQUE INDEX IF NOT EXISTS idx_component_designation_unique ON component(designation);
CREATE UNIQUE INDEX IF NOT EXISTS idx_component_vendor_code_unique ON component(vendor_code);
CREATE INDEX IF NOT EXISTS idx_component_unit_id ON component(unit_id);
-- US10.7.15: внутренний артикул компонента (CMP-000001)
ALTER TABLE component ADD COLUMN article VARCHAR(30);
CREATE UNIQUE INDEX idx_component_article_unique ON component (article);
COMMENT ON COLUMN component.article IS 'Внутренний артикул: CMP-000001, неизменяемый';
