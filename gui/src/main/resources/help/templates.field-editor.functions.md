---
id: templates.field-editor.functions
title: Функции
parent: templates.field-editor
order: 13
admin: false
---

### ФУНКЦИИ DSL (сигнатура — описание — пример)

### АРИФМЕТИКА

- ADD(a, b) — сложить; ADD(2, 3) → 5. Дублирует оператор [+](help:templates.field-editor.operators).
- SUBTRACT(a, b) — вычесть; SUBTRACT(5, 2) → 3. Дублирует оператор [-](help:templates.field-editor.operators).
- MULTIPLY(a, b) — умножить; MULTIPLY(4, 3) → 12. Дублирует оператор [*](help:templates.field-editor.operators).
- DIVIDE(a, b) — разделить; DIVIDE(FIELD('wheelSize'), 10) → 28 при 280. Дублирует оператор [/](help:templates.field-editor.operators).
- FLOOR(x) — округлить вниз; FLOOR(6.7) → 6
- CEIL(x) — округлить вверх; CEIL(6.1) → 7
- ROUND(x) — округлить до целого (как Math.rint); ROUND(6.7) → 7, ROUND(6.3) → 6
---

### СТРОКИ

- CONCAT(a, b, …) — склеить строки; пример: CONCAT('FC', FIELD('mwSize')) → FC280. Это функциональный аналог оператора [& (амперсанд)](help:templates.field-editor.operators): `a & b` = `CONCAT(a, b)`.
- UPPER(s) — верхний регистр; UPPER('fc') → FC
- LOWER(s) — нижний регистр; LOWER('FC') → fc
- TRIM(s) — убрать пробелы по краям; TRIM('  P  ') → P
- FORMAT_NUMBER(x) — число без лишних нулей; FORMAT_NUMBER(6.300) → 6.3
---

### УСЛОВИЕ, СРАВНЕНИЕ, ЛОГИКА

- IF(условие, да, нет) — если…то…иначе; IF(FIELD('soundproof'), '-Sh', ''). Дублирует оператор [?:](help:templates.field-editor.operators).
- EQUALS(a, b) — равно; EQUALS('AC','AC') → true. Дублирует оператор [=](help:templates.field-editor.operators).
- NOT_EQUALS(a, b) — не равно; NOT_EQUALS(1, 2) → true. Дублирует оператор [<>](help:templates.field-editor.operators).
- GREATER(a, b) — больше; GREATER(280, 100) → true. Дублирует оператор [>](help:templates.field-editor.operators).
- LESS(a, b) — меньше; LESS(5, 3) → false. Дублирует оператор [<](help:templates.field-editor.operators).
- AND(a, b), OR(a, b), NOT(a) — логика; AND(true, false) → false
- EMPTY(x)/NOT_EMPTY(x) — пусто ли значение
--- 

### ПРОЧЕЕ

- DEFAULT(x, значение) — если x пусто, вернуть значение; DEFAULT(FIELD('climate'), 'У2')
- COALESCE(a, b, …) — первое непустое из значений
- PAD(x, n, "0") — дополнить значение до длины n слева;
- PAD(FIELD('mwSize'), 3, "0") → 280 при 280 (число 28 → 028); PAD('FC', 5) → FC000 (по умолчанию "0")

*Список соответствует реестру функций DSL в коде (DslFunctions).
---

### ПОШАГОВЫЕ ПРИМЕРЫ

#### Пример «CONCAT — склеить строки». Что получаем: FC280-4D.
- Поле wheelCode — COMPUTED → «🧩 Конструктор формулы…».
- «Вставить функцию…» → CONCAT() — в формулу вставится CONCAT().
- Заполняем аргументы: CONCAT(FIELD('wheelCode'), "-", FIELD('motorCode')).
- Живой результат: FC280-4D (значения по умолчанию) или подписи в уголках для незаполненных.

#### Пример «DIVIDE и FLOOR». Что получаем: 28 из размера 280 (280 / 10 = 28).
- Вставляем поле «Размер» или FIELD('wheelSize'), ставим кнопку /, пишем 10.
- FLOOR(FIELD('wheelSize') / 10) — при 280 → 28; при 285 → 28 (округление вниз).

#### Пример «IF — если…то…иначе». Что получаем: -Sh для шумоизолированного исполнения.
- IF(FIELD('soundproof'), "-Sh", "") — если soundproof = true → -Sh, иначе пусто.
- Вместо IF можно использовать оператор ?: — результат тот же.

#### Пример «PAD — дополнить нулями». Что получаем: 028 из размера 28 (дробное поле).
- Вставляем FIELD('mwSize') и функцию PAD() → PAD(FIELD('mwSize'), 3, "0").
- Третий аргумент необязателен; по умолчанию дополняет нулями: PAD('FC', 5) → FC000.
- Для PAD выберите поле, затем функцию PAD() и укажите длину: PAD(FIELD('mwSize'), 3, "0").
