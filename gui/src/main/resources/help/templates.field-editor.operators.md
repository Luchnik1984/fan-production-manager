---
id: templates.field-editor.operators
title: Операторы
parent: templates.field-editor
order: 12
admin: false
---

### ОПЕРАТОРЫ ФОРМУЛ

#### & (амперсанд) — склеивает строки.
- Альтернатива: функция [CONCAT(a, b, …)](help:templates.field-editor.functions) склеивает те же строки: `a & b` = `CONCAT(a, b)`.
- Пример: "FC" & FIELD('mwSize') → FC280
FIELD('sys.typeCode') & "-" & FIELD('sys.seriesName') → VRK-PatAIR-P

#### "+" — сложение чисел
- функция [ADD](help:templates.field-editor.functions)
#### "-" — вычитание 
- функция [SUBTRACT](help:templates.field-editor.functions)
#### "*" — умножение 
- функция [MULTIPLY](help:templates.field-editor.functions)
#### "/" — деление 
- функция [DIVIDE](help:templates.field-editor.functions)

- Пример: (FIELD('powerKw') * 1.2) → 30.0

#### 
#### "=" — равно (сравнение)
- функция [EQUALS](help:templates.field-editor.functions);
#### "<>" — не равно 
- функция [NOT_EQUALS](help:templates.field-editor.functions).
#### ">" — больше 
- функция [GREATER](help:templates.field-editor.functions)
#### "<" — меньше 
- функция [LESS](help:templates.field-editor.functions)

- Пример: FIELD('mwVoltageType') = "Асинхронный (AC)" → true

####
#### "?" : — условный оператор «если … то … иначе»
- функция [IF](help:templates.field-editor.functions).
- условие ? значение_да : значение_нет
- Пример: FIELD('mwVoltageType') = "Асинхронный (AC)" ? "AC" : "EC"

####
#### "( )" — скобки, меняют порядок вычисления.
- Пример: (FIELD('mwBladeType') = "вперёдзагнутые (FC)" ? "FC" : "BC") & FIELD('mwSize')

####
- Приоритет: сначала скобки, затем арифметика/склейка, затем сравнения,
затем ?: 
- Сомневаетесь — ставьте скобки.
- Подсказки на кнопках операторов в конструкторе формулы описывают каждый.

### ПОШАГОВЫЕ ПРИМЕРЫ

#### Пример «& — склеить строки». Что получаем: код колеса FC280.
- Создаём поле wheelCode, тип COMPUTED, открываем «🧩 Конструктор формулы…».
- Пишем строку "FC" в двойных кавычках (это литерал, не ключ поля).
- Нажимаем кнопку оператора & — в формулу вставится « & ».
- Двойной клик по полю «Размер колеса (МК)» (mwSize) — вставится FIELD('mwSize').
- Получилось: "FC" & FIELD('mwSize'). Живой результат: FC280 (если default размера 280),
  иначе «FC» и «Размер колеса (МК)» в уголках.

#### Пример «?: — если … то … иначе». Что получаем: AC для асинхронного двигателя, EC для остальных.
- Вставляем поле «Тип электродвигателя (МК)» (mwVoltageType).
- Нажимаем =, пишем "Асинхронный (AC)".
- Нажимаем ?, пишем "AC", нажимаем :, пишем "EC".
- Формула: FIELD('mwVoltageType') = "Асинхронный (AC)" ? "AC" : "EC".
- Живой результат: AC (если в карточке выбран асинхронный тип) или EC.

#### Пример «= — сравнение». FIELD('mwVoltageType') = "Асинхронный (AC)" даёт true или false.
- Сравнение нельзя писать одной ровной скобкой «=»; «не равно» — <>.
