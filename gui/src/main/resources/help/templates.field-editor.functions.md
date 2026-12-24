---
id: templates.field-editor.functions
title: Функции
parent: templates.field-editor
order: 13
admin: false
---

### ФУНКЦИИ DSL (сигнатура — описание — пример)

### АРИФМЕТИКА
#### ADD(a, b) — сложить; ADD(2, 3) → 5
#### SUBTRACT(a, b) — вычесть; SUBTRACT(5, 2) → 3
#### MULTIPLY(a, b) — умножить; MULTIPLY(4, 3) → 12
#### DIVIDE(a, b) — разделить; DIVIDE(FIELD('wheelSize'), 10) → 28 при 280
#### FLOOR(x) — округлить вниз; FLOOR(6.7) → 6
#### CEIL(x) — округлить вверх; CEIL(6.1) → 7
#### ROUND(x, знаков) — округлить; ROUND(6.375, 2) → 6.38

### СТРОКИ
#### CONCAT(a, b, …) — склеить; CONCAT('FC', FIELD('mwSize')) → FC280
#### UPPER(s) — верхний регистр; UPPER('fc') → FC
#### LOWER(s) — нижний регистр; LOWER('FC') → fc
#### TRIM(s) — убрать пробелы по краям; TRIM('  P  ') → P
#### FORMAT_NUMBER(x) — число без лишних нулей; FORMAT_NUMBER(6.300) → 6.3

### УСЛОВИЕ, СРАВНЕНИЕ, ЛОГИКА
#### IF(условие, да, нет) — если…то…иначе; IF(FIELD('soundproof'), '-Sh', '')
#### EQUALS(a, b)/NOT_EQUALS(a, b) — равно/не равно; EQUALS('AC','AC') → true
#### GREATER(a, b)/LESS(a, b) — больше/меньше; GREATER(280, 100) → true
#### AND(a, b), OR(a, b), NOT(a) — логика; AND(true, false) → false
#### EMPTY(x)/NOT_EMPTY(x) — пусто ли значение

### ПРОЧЕЕ
#### DEFAULT(x, значение) — если x пусто, вернуть значение; DEFAULT(FIELD('climate'), 'У2')
#### COALESCE(a, b, …) — первое непустое из значений
#### MAP(x, {ключ: значение, …}) — подстановка по таблице;
#### MAP(FIELD('voltage'), {380: 'D', 220: 'E'}) → D при 380

Список соответствует справочнику DSL репозитория (DslReferenceContent).

ПОШАГОВЫЕ ПРИМЕРЫ

Пример «CONCAT — склеить строки». Что получаем: FC280-4D.
- Поле wheelCode — COMPUTED → «🧩 Конструктор формулы…».
- «Вставить функцию…» → CONCAT() — в формулу вставится CONCAT().
- Заполняем аргументы: CONCAT(FIELD('wheelCode'), "-", FIELD('motorCode')).
- Живой результат: FC280-4D (значения по умолчанию) или подписи в уголках для незаполненных.

Пример «DIVIDE и FLOOR». Что получаем: 28 из размера 280 (280 / 10 = 28).
- Вставляем поле «Размер» или FIELD('wheelSize'), ставим кнопку /, пишем 10.
- FLOOR(FIELD('wheelSize') / 10) — при 280 → 28; при 285 → 28 (округление вниз).

Пример «IF — если…то…иначе». Что получаем: -Sh для шумоизолированного исполнения.
- IF(FIELD('soundproof'), "-Sh", "") — если soundproof = true → -Sh, иначе пусто.
- Вместо IF можно использовать оператор ?: — результат тот же.

Пример «MAP — подстановка по таблице». Что получаем: D при напряжении 380.
- MAP(FIELD('voltage'), {380: "D", 220: "E"}).
- Вставляем поле voltage, затем MAP-шаблон и пары «значение: результат» в фигурных скобках.
