package com.fanproduction.core.entity.product;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * Карточка мотор-колеса.
 * Используется в канальных вентиляторах с вперед-загнутыми лопастями.
 * Пример: RE280F-4D-AC0E
 * Расшифровка:
 * - RE: тип лопастей (впередзагнутые)
 * - 310: размер
 * - F: серия
 * - 4: количество полюсов
 * - D: рабочее напряжение (380В)
 * - AC0E: код двигателя
 */
@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "motor_wheel_card")
public class MotorWheelCardEntity extends BaseProductCard {

    /**
     * Производитель
     */
    @Column(name = "manufacturer", length = 100)
    private String manufacturer;

    /**
     * Маркировка производителя (уникальное поле)
     * Пример: RE280F-4D-AC0E или DYF4D-280-QW1a
     * Обязательное поле
     */
    @Column(name = "manufacturer_marking", nullable = false, length = 100, unique = true)
    private String manufacturerMarking;

    /**
     * Тип лопастей
     * - RO: впередзагнутые (Radial forward)
     * - RE: назадзагнутые (Radial backward)
     */
    @Column(name = "blade_type", length = 10)
    private String bladeType;

    /**
     * Размер мотор-колеса (например: 310)
     */
    @Column(name = "size")
    private Integer size;

    /**
     * Количество полюсов (2, 4, 6, 8)
     */
    @Column(name = "poles")
    private Integer poles;

    /**
     * Код напряжения
     * - E: 220В
     * - D: 380В
     */
    @Column(name = "voltage_code", length = 10)
    private String voltageCode;

    /**
     * Мощность (КВт)
     */
    @Column(name = "power_kw")
    private Double powerKw;

    /**
     * Скорость вращения для маркировки (об/мин)
     * Рассчитывается: 6000 / poles
     */
    @Column(name = "rated_speed_rpm")
    private Integer ratedSpeedRpm;

    /**
     * Фактическая скорость вращения (об/мин)
     */
    @Column(name = "actual_speed_rpm")
    private Integer actualSpeedRpm;

    /**
     * Рабочее напряжение (220, 380)
     */
    @Column(name = "voltage")
    private Integer voltage;

    /**
     * Масса (кг)
     */
    @Column(name = "weight_kg")
    private Double weightKg;

    /**
     * Код двигателя
     */
    @Column(name = "motor_code", length = 50)
    private String motorCode;

    /** US10.8: Асинхронный (AC) или электронно-коммутируемый (EC). */
    @Column(name = "motor_voltage_type", length = 30)
    private String motorVoltageType;

    /** US10.8: количество фаз для EC. */
    @Column(name = "phase_count")
    private Integer phaseCount;

    /** US10.8: вычисляемый код колеса (FC280 / BC500). */
    @Column(name = "wheel_code", length = 30)
    private String wheelCode;

    /** US10.8: информационная маркировка двигателя. */
    @Column(name = "motor_marking", length = 150)
    private String motorMarking;

      @Column(name = "full_marking", length = 500)
    private String fullMarking;

}
