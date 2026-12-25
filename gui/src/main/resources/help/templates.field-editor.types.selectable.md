---
id: templates.field-editor.types.selectable
title: SELECTABLE — выбор связанной карточки
parent: templates.field-editor.types
order: 106
admin: false
---

### НАЗНАЧЕНИЕ
- Поле-ссылка: пользователь нажимает «Выбрать» и выбирает существующую карточку
из связанного справочника (например, мотор-колесо из карточек MOTOR_WHEEL).
- В поле хранится идентификатор выбранной карточки, а показывается её маркировка.

#### НАСТРОЙКА
- Справочник (referenceType) — какой тип карточек выбирать (MOTOR_WHEEL и т.п.).
- pullFrom — какие значения выбранной карточки копировать в поля текущей карточки.
- «Действие при выборе» (onSelect) — что сделать при выборе (например, добавить в компоненты).

#### ПРИМЕР
- Поле «Мотор-колесо», key motorWheel, SELECTABLE, referenceType MOTOR_WHEEL, обязательное.
pullFrom: size→mwSize, bladeType→mwBladeType, fullMarking→mwFullMarking.
- При выборе RE280F-4D-AC0E значения mw* заполняются автоматически, из них считаются
wheelCode (FC280), motorCode (4D), mwheelMarking (RE280F-4D-AC0E).
