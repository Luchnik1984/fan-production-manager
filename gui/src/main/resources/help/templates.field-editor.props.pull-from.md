---
id: templates.field-editor.props.pull-from
title: pullFrom — откуда брать значения
parent: templates.field-editor.props
order: 132
admin: false
---

### НАЗНАЧЕНИЕ
- Автоматическое копирование значений из выбранной связанной карточки в поля текущей карточки.
- Карта: поле источника (у связанной карточки) → поле назначения (у текущей карточки).
- Настраивается на вкладке «Дополнительно» у поля-ссылки SELECTABLE.

#### ПОШАГОВЫЙ ПРИМЕР (вентилятор ← мотор-колесо)
1. В шаблоне вентилятора есть скрытые поля: mwBladeType, mwSize, mwPoles, mwVoltageCode,
   mwVoltageType, mwPhaseCount, mwFullMarking (тип HIDDEN).
2. У поля motorWheel (SELECTABLE, referenceType MOTOR_WHEEL) на вкладке «Дополнительно»
   задайте строки pullFrom: bladeType→mwBladeType, size→mwSize, poles→mwPoles,
   voltageCode→mwVoltageCode, motorVoltageType→mwVoltageType, phaseCount→mwPhaseCount,
   fullMarking→mwFullMarking.
3. Опубликуйте версию. В карточке выберите мотор-колесо → mw*-поля заполнятся автоматически.
4. Из них считаются COMPUTED-поля: mwheelMarking = FIELD('mwFullMarking'),
   wheelCode = (FIELD('mwBladeType') = "вперёдзагнутые (FC)" ? "FC" : "BC") & FIELD('mwSize'),
   motorCode — по типу двигателя, полюсам и коду напряжения.

## ВАЖНО!
- Поля-назначения обычно HIDDEN и не редактируются вручную (иначе связь с компонентом теряется).
- Ключи источника — это ключи полей связанной карточки (мотор-колеса); 
- Ключи назначения — ваши поля текущего шаблона.
