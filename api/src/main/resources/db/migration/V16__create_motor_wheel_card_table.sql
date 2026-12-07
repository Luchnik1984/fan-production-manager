-- V16__create_motor_wheel_card_table.sql
-- Создание таблицы для мотор-колёс

CREATE TABLE IF NOT EXISTS motor_wheel_card (
                                                id BIGSERIAL PRIMARY KEY,
                                                manufacturer VARCHAR(100),
    manufacturer_marking VARCHAR(100),
    blade_type VARCHAR(30),
    size INTEGER,
    poles INTEGER,
    voltage_code VARCHAR(10),
    power_kw DOUBLE PRECISION,
    rated_speed_rpm INTEGER,
    actual_speed_rpm INTEGER,
    voltage INTEGER,
    weight_kg DOUBLE PRECISION,
    full_marking VARCHAR(200),
    motor_code VARCHAR(50),
    FOREIGN KEY (id) REFERENCES base_product_card(id) ON DELETE CASCADE
    );

CREATE INDEX IF NOT EXISTS idx_motor_wheel_size ON motor_wheel_card(size);
CREATE INDEX IF NOT EXISTS idx_motor_wheel_poles ON motor_wheel_card(poles);
CREATE INDEX IF NOT EXISTS idx_motor_wheel_blade_type ON motor_wheel_card(blade_type);
CREATE UNIQUE INDEX IF NOT EXISTS idx_motor_wheel_full_marking ON motor_wheel_card(LOWER(full_marking)) WHERE full_marking IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS idx_motor_wheel_manufacturer_marking ON motor_wheel_card(LOWER(manufacturer_marking)) WHERE manufacturer_marking IS NOT NULL;
-- US10.8: информационная маркировка двигателя (мотор-колесо)
ALTER TABLE motor_wheel_card ADD COLUMN IF NOT EXISTS motor_marking VARCHAR(150);
COMMENT ON COLUMN motor_wheel_card.motor_marking IS 'Маркировка двигателя, необязательная';

-- US10.8: тип электродвигателя, фазы и вычисляемые коды
ALTER TABLE motor_wheel_card ADD COLUMN IF NOT EXISTS motor_voltage_type VARCHAR(30);
ALTER TABLE motor_wheel_card ADD COLUMN IF NOT EXISTS phase_count INTEGER;
ALTER TABLE motor_wheel_card ADD COLUMN IF NOT EXISTS wheel_code VARCHAR(30);
ALTER TABLE motor_wheel_card ADD COLUMN IF NOT EXISTS motor_code VARCHAR(30);
