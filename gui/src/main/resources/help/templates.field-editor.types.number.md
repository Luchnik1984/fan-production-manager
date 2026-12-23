---
id: templates.field-editor.types.number
title: NUMBER — целое число
parent: templates.field-editor.types
order: 102
admin: false
---

### НАЗНАЧЕНИЕ
- Целое число: количество полюсов, размер, количество. Вводятся только цифры.

#### ПРИМЕР
- Поле «Количество полюсов», ключ poles. В карточке — 4. 
- В формуле можно использовать FIELD('poles') и арифметику: FIELD('poles') + 1.

#### ОШИБКА
- Дробное значение (6,3) в NUMBER не введётся — используйте DOUBLE.
