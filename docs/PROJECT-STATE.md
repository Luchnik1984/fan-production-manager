# FanProductionManager — состояние проекта (handoff)

Обновлено: 2026-12-30. Читать первым в новом чате.

## Где мы

- Основная ветка: `v2-constructor`. Последний коммит основной ветки: `963d3e8` — merge PR #118 (`US10.9-finish → v2-constructor`).
- US10.7, US10.9 и US10.9-finish смержены в `v2-constructor`; ветка `US10.9-finish` на GitHub удалена после merge.
- Текущая рабочая ветка: `US10.9a-server-values` (от `v2-constructor`). US10.9a реализован, полная сборка и тесты зелёные; **ожидает ручной проверки** на рабочем ПК и PR → `v2-constructor`.
- Репозиторий пользователя: `C:\Users\Admin\IdeaProjects\fan-production-manager`.
- Клон агента (ноутбук): `C:\Users\Luchn\OneDrive\Документы\deepseek-harness\default-workspace\fan-production-manager` (ветка `US10.9a-server-values`).
- GitHub: `Luchnik1984/fan-production-manager`.

## Стек и правила работы

- Java 17, Spring Boot 3.5.11, JavaFX 17, PostgreSQL 15, Maven multi-module, Flyway, JWT, POI/docx4j/OpenPDF/Batik/jdwg.
- Модули: `core`, `product-template`, `repositories`, `services`, `journal`, `documents`, `api`, `gui`. Направление зависимостей: api → services/journal/documents; journal → core/product-template/repositories/services; documents → core/product-template/journal; services → core/repositories/product-template; gui → core/product-template (только DTO); обратные запрещены.
- Пользователь говорит по-русски. **Всегда полные пути** к файлам. **Сначала план и согласование, потом код**. Не «готово», пока не собрано/не проверено. После правок — ритуал: copy файлов по полным путям → `mvn clean install` → перезапуск API/GUI → `git add -A && git commit && git push`.
- Сборка: `mvn clean install -DargLine=-Djdk.attach.allowAttachSelf=true`. Maven repo агента: `-Dmaven.repo.local=...\default-workspace\.m2repo`.
- После изменения любой миграции V*.sql: `docker-compose down -v && docker-compose up -d`, запуск API (Flyway), потом GUI. Данные тестовые.
- Изменять существующие миграции можно (так делаем), но только с пересозданием БД.
- Ветки/релизы: новые US — в новой ветке, PR → `v2-constructor`, напоминать пользователю про merge на логических вехах.

## Что сделано (смержено в v2-constructor)

- **DSL 2.0** — инфикс `+ - * /`, `&`, `= <> > < >= <=`, `?:`, `PAD`, `FIELD('ключ')`, словари `{...}`, `sys.*` в правилах маркировки. Старый parser/AST удалён (10 файлов), `FormulaEngine` только DSL: `evaluateToString`, `evaluateFieldDefinition`. Тесты переведены, документация `docs/dsl-2.0-spec.md` — только DSL 2.0.
- **Системные поля карточки:** `name` — системное поле формы для всех типов (в новой карточке default = наименование типа; пустое сохраняется пустым; в списке название = `name → наименование типа (productTypeName) → маркировка`). `fullMarking` — системное, обязательное, вычисляется правилом. `code` — системное, но **в форме создания/редактирования его нет**, только в просмотре. `name`/`fullMarking` убраны из пресетов V24/V26.
- **readOnly:** галочка «Неизменяемое (только чтение)» в конструкторе полей (модель `FieldDefinition.readOnly`, DTO, FieldEditDialog, FieldControlFactory блокирует контролы всех типов). COMPUTED и pullFrom-поля читаются только. **Серверной защиты от записи readOnly через API нет — запланировано.**
- **Ключи:** проверка формата/системных/дубликата на лету в FieldEditDialog, блокировка «ОК» при ошибке; автогенерация ключа транслитерацией из наименования; серверная проверка ключей.
- **Формулы:** `sys.typeCode/typeName/seriesName/speciesName/templateName` подставляются в GUI-предпросмотр вычисляемых полей; отдельный «Конструктор формулы» (дерево полей с группами, вставка FIELD, операторы/функции, живой результат с подстановкой подписей в «уголках», ошибки). Проверка само-ссылки, неизвестных ключей, циклов A→B→A (клиент + сервер). «ОК» при ошибке показывает окно «Ошибка формулы», не закрывается.
- **Функции DSL (реестр DslFunctions):** PAD, CONCAT, ADD, SUBTRACT, MULTIPLY, DIVIDE, ROUND(x) (унарный), FLOOR, CEIL, UPPER, LOWER, TRIM, FORMAT_NUMBER, IF, EQUALS, NOT_EQUALS, GREATER, LESS, AND, OR, NOT, EMPTY, NOT_EMPTY, DEFAULT, COALESCE (+ специальный FIELD). **MAP в реестре нет.** Тесты справки guard-ят расхождение.
- **Вентилятор:** мотор-колесо (`motorWheel`, pullFrom mw*), скрытые mw* сохраняются и загружаются (ProductCardMapper раскладывает dynamicFields + name), `wheelCode` = FC/BC & mwSize, `motorCode`, `mwheelMarking`, «Восстановить маркировку» использует mw* (pulledValues), список/сохранение имени, «Серия» разблокирована (удалён старый хардкод setEditable(false)). Запятая в DOUBLE сохраняется (`6,3`).
- **V24 пресет:** радиальное колесо — `wheelCode` теперь COMPUTED `FIELD('bladeMod')`; в JSON-строке SQL кавычка экранирована `\u0027`. Значения читаются.
- **Справка Help Center:** `gui\src\main\resources\help\*.md` (front matter: id,title,parent,order,admin) + `index.txt`; `gui\...\help\HelpCenter.java` — немодальное окно, дерево, поиск, ID-адресация, отрисовка Markdown-подмножества (рубрики `#`, `####`, списки `- `, `**жирный**`, `` `код` ``, `---`-разделитель, ссылки `[текст](help:id)`), темы admin-раздела «Конструктор шаблонов» помечены «Только администратор». Кнопки: меню Справка → Справочник, конструктор шаблонов, «?» у свойств FieldEditDialog, кнопки в редакторе правила/условия/конструкторе формулы. Старый `DslReferenceDialog/Content` удалён. Темы: все типы полей (TEXT/NUMBER/…/COMPUTED), свойства поля, onSelect, pullFrom, visibleIf, requiredIf, операторы, функции, правило маркировки + подтемы Литерал/Разделитель/Поле/Условие, жизненный цикл версий (DRAFT→PUBLISHED→LEGACY→DEPRECATED→ARCHIVED и обратные переходы). Тесты: `HelpContentIntegrityTest`, `HelpFunctionsCoverageTest`.
- **GroupedFieldPicker** — выбор поля в ConditionEditor (visibleIf/requiredIf/условие правила) и FieldBlockEditDialog («+ Поле»): MenuButton с группами-подменю; группы свёрнуты; «Поле шаблона / Системные / Вычисляемые». Единая группа «Системные» только с `sys.*`; старые ключи `typeDesignation…` из каталога удалены.
- **Предпросмотр условия:** при открытии существующего условия — только поле условия; sys.* подставляются из default шаблона (fanType→sys.typeCode/typeName, series→sys.seriesName). Ограничение: для нового условия/после смены поля список не перестраивается.
- **Предпросмотр шаблона** (`TemplatePreviewView.fxml` + `TemplatePreviewController`): колонка подписей 250px с переносом, левая панель maxWidth 700, divider 0.45. (Не путать с `PreviewPanel` — он в диалоге условия.)

## US10.9a — серверные `pullFrom`/`COMPUTED` (ветка `US10.9a-server-values`, 2026-12-30; ждёт ручной проверки)

- При создании и обновлении DYNAMIC-карточки сервер теперь сам:
  1. применяет `defaultFrom` (только INITIAL, как раньше);
  2. подставляет `pullFrom` из выбранной карточки (`MOTOR`, `MOTOR_WHEEL`, `RADIAL_WHEEL`, `AXIAL_WHEEL`) или компонента (`COMPONENT`); для компонента доступны `designation`/`name`/`material`/`vendorCode`/`unit*`/`className`/`technicalSpecs`, для карточки — поля её сущности + `dynamicFields`;
  3. вычисляет все `COMPUTED`-поля формулами DSL (несколько проходов до стабилизации, порядок полей в шаблоне не важен, зависимости COMPUTED→COMPUTED разрешаются); формулы с `sys.*` получают серверные `sys.typeCode/typeName/seriesName/speciesName/templateName`;
  4. проверяет `required`/`visibleIf`/`requiredIf` и пересчитывает маркировку уже по серверным значениям.
- Защита readOnly производных полей: присланные клиентом значения `COMPUTED` и целей `pullFrom` не используются, а перезаписываются серверным результатом (и при create, и при update). Явные readOnly-поля (не производные) по-прежнему отклоняют изменение с ошибкой по варианту 1 от 2026-12-29.
- Если связанная сущность не выбрана, цели `pullFrom` очищаются; если выбранный ID не найден/некорректен либо нет `referenceType` — понятная ошибка без сохранения.
- Тесты: `DynamicCardServiceTest` — 9 новых сценариев (create/update, карточка/компонент, зависимости COMPUTED, `sys.*`, `defaultFrom`, подмена значения, отсутствующая ссылка); `RequiredFieldsValidationTest` обновлён под конструктор.
- Сборка: `mvn clean install "-DargLine=-Djdk.attach.allowAttachSelf=true"` — **BUILD SUCCESS** (все модули; services — 84 теста, gui — 16 (1 skipped), api — 14). Миграции `V*.sql` не менялись — пересоздание БД не требуется.
- **Первый оставшийся шаг:** ручная проверка US10.9a на рабочем ПК → PR `US10.9a-server-values → v2-constructor` → merge. После merge закрывается US10.9a; следующий пункт — **US10.11** (новая ветка от `v2-constructor`).

## Историческая очередь US10.9-finish (закрыта; пункты 4–6 перенесены в US10.14)

1. ~~**Серверная защита readOnly**~~ ✅ (смержено PR #118).
2. ~~**Безопасное удаление шаблона/версии**~~ ✅ (смержено PR #118).
3. ~~**source/defaultFrom**, дубли `fanType`/`series`, `sys.*`~~ ✅ (смержено PR #118).
4. **quantityFrom** (убрать соглашение `*ComponentId → *Count`).
5. Рефакторинг: общая фабрика форм, вынос логики из CardFormController, чистка FieldMetadataService (хардкод только MOTOR/MOTOR_WHEEL), единая валидация, удалить RoleNames.
6. Мелочи: удалить диагностические логи (`[SAVE]`, `[PULL]`, `[SELECT]`, `[QTY]`, `[REFRESH]`, `[COMPUTED]`, `[WRITE]`), поиск в списках полей, динамический фильтр предпросмотра условия, оставшиеся «?»/справка.

## После US10.9 / US10.9a (согласованный общий порядок)

- **US10.11** — версии/статусы в карточках, списках и журнале, путь миграции (`docs/US10.11-plan.md`); после приёмки US10.9a.
- **US10.12 / US10.13** — миграция карточек между версиями и архив (`docs/US10.12-plan.md`, `docs/US10.13-plan.md`).
- **US10.8** — деревья компонентов и материалов (разделы → категории → классы, контекстное меню, поиск, перетаскивание).
- **US10.10** — гибкая иерархия без `No_species`: раздел → тип → (вид необязательно) → (серия) → шаблон, хранение по parent_id, уникальность в пределах родителя, миграция. **Обязательно до US11.**
- **BOM** → **US11 Журнал изготовления** (`docs/US11-plan.md`) → **US12 ТЗ/документооборот** (`docs/US12-plan.md`) → **US15 merge rowspan** → **US13 паспорт/этикетки/шильдики** (`docs/US13-plan.md`).

## Известные ограничения / не сделано

- `sys.templateName` в живом результате конструктора формулы показывается как `«Имя шаблона»` (реальное имя шаблона не передаётся из TemplateEditorController).
- В пресетах пунктуация оформлена LITERAL-блоками вместо SEPARATOR (функционально одинаково; миграция не сделана).
- `mwheelMarking` — COMPUTED-копия `mwFullMarking` (витринное дублирование значения).
- `mwheelMarking`/`wheelCode`/`motorCode` в вентиляторе дублируют логику хардкод-расчёта мотор-колеса (план — вынести в один источник).
- В справке: `PreviewPanel` (общий) подписи с переносом; в TemplatePreviewView отдельная разметка. Часть тем — краткая, скриншотов нет.

## Полезные команды

```
cd C:\Users\Admin\IdeaProjects\fan-production-manager
mvn clean install
mvn -pl api spring-boot:run
docker-compose down -v ; docker-compose up -d
```

- Статус: `git status`, ветка: `git branch --show-current`, последний коммит: `git log --oneline -1`.
- Планы: `docs/US10.7-remaining-plan.md`, `docs/US11-plan.md`, `docs/US12-plan.md`, `docs/US13-plan.md`, `docs/dsl-2.0-spec.md`.
- Справка: `gui\src\main\resources\help\` (Markdown, один источник истины).

## Расхождение Git по US10.9-finish (закрыто 2026-12-30)

- `US10.9-finish` был запушен, затем смержен PR #118 в `v2-constructor` (`963d3e8`); ветка `US10.9-finish` удалена на GitHub.
- Локальная `v2-constructor` совпадает с `origin/v2-constructor` на момент merge. Актуальная работа — ветка `US10.9a-server-values`.

## Документы для чатов (добавлено 2026-12-29)

- `AGENTS.md` (корень) — обязательные правила/ритуал для агентов.
- `docs/START-HERE.md` — точка входа и готовый prompt первого сообщения.
- `docs/BACKLOG.md` — полная очередь.
- `docs/WORKFLOW.md` — работа с двух устройств, эстафета, Y:.
- `docs/EXTERNAL-DOCS.md` — материалы вне Git, общая папка Y: (с рабочего ПК 2026-12-29 Access denied).

## Принято по readOnly (серверная защита)

- Вариант 1: сервер сравнивает присланные значения с сохранёнными для явного readOnly при обновлении DYNAMIC-карточек; при попытке изменения — ошибка (несколько нарушений — понятное сообщение); неизменённое значение — проходит; сравнение чисел нормализовано (5 == 5.0), строки trim.
- Создание карточки с явным readOnly по-прежнему не блокируется (вариант 1; известное ограничение). COMPUTED и pullFrom с US10.9a сервер пересчитывает/подставляет и перезаписывает значения клиента (см. раздел US10.9a).
## Новые US10.11–US10.13 (проектные решения 2026-12-29, подробно в docs/US10.11-plan.md, US10.12-plan.md, US10.13-plan.md)

- **Карточка не имеет своего статуса**: статус карточки = статус её версии шаблона (derived). Отдельная архивация одной карточки не нужна. «Архивные» карточки — это карточки версии ARCHIVED; список/журнал показывают «Версия шаблона», «Статус версии»; фильтры по версии/статусу, пресеты; архивные скрыты по умолчанию (уточнить при реализации) и доступны через «Показать архивные»; read-only.
- **Журнал**: хранит снимок versionAtEntry (templateVersionId) и данные для печати; показывает ТЕКУЩИЙ статус этой версии (не статус на момент) и путь миграции текущей версии карточки: `v1 → … → v5.1 → v5.2 (PUBLISHED)` (первая → … → предпоследняя → последняя; полная цепочка в подсказке). Путь — по истории миграций карточки (from→to), не по арифметике номеров. Проведённые записи журнала не переписываются (кроме черновиков — можно обновить); новые записи — по текущей версии карточки.
- **Удаление используемой в журнале карточки запрещено** (понятная ошибка + FK RESTRICT); запись журнала самодостаточна (снимок). Проведённые записи не удаляются — отмена/сторно; черновые можно удалить/изменить.
- **US10.12 Миграция** только внутри одного шаблона (не между шаблонами): job `template_migration`, `card_migration_history` (from→to, migrationId, beforeSnapshot, revertedAt). Diff полей: unchanged/renamed(key map вручную)/type change/removed/added/defaults/options/readOnly/visibleIf/requiredIf/formulas. Dry-run по каждой карточке OK/WARNING/BLOCKED, сводка; при BLOCKED запуск запрещён (или осознанно только OK). Групповая миграция — основной режим; одна карточка — частный случай. Транзакция на карточку, повтор идемпотентен, откат по migrationId (если карточку не правили после). Журнал/документы не переписываются. Версия v1 после миграции остаётся; статус LEGACY→DEPRECATED→ARCHIVED — вручную; удалять нельзя, пока есть ссылки (журнал/история миграций).
- **US10.13 Архив**: архивация версии — единственный способ убрать её карточки из активного оборота; отдельного card.status нет. Архивные карточки read-only, доступны через фильтр; возврат — через смену статуса версии. Удалять версию с карточками/ссылками нельзя.

## ИТОГ 2026-12-30 — US10.9-finish ЗАКРЫТ (ручная проверка пройдена)

- readOnly на сервере (вариант 1) и в GUI; безопасное удаление версии/шаблона с карточками и шаблона с не-DRAFT версиями — сделано и проверено.
- defaultFrom (INITIAL): sys.* и ключи обычных полей шаблона; рекурсия, запрет COMPUTED/self/циклов/defaultValue-конфликта; серверная валидация + GUI; GroupedFieldPicker с «— не задан —»; блокировка «Значения по умолчанию» при выбранном источнике.
- COMPUTED: defaultValue/defaultFrom не применяются; в редакторе поля (в т.ч. существующего) оба заблокированы, галочка readOnly отмечена/неактивна; серверная валидация defaultValue для COMPUTED.
- Тесты: `TemplateValidationServiceTest` — defaultFrom (неизвестный ключ/COMPUTED/self/цикл/конфликт) + COMPUTED defaultValue; полная сборка BUILD SUCCESS.
- Пресет V26: поля fanType/series удалены; правило → sys.typeCode/sys.seriesName; FanPresetMigrationTest обновлён; V24 без старых ключей.
- PR #118 смержен в `v2-constructor` 2026-12-30 (`963d3e8`); ветка `US10.9-finish` удалена на GitHub.
- Следующий шаг: завершить US10.9a (реализован, ожидает ручной проверки), затем US10.11.

## Что перенесено из US10.9-finish в отдельные задачи

- **US10.9a — сделано (ветка `US10.9a-server-values`, ожидает ручной проверки):** серверная подстановка pullFrom и серверное вычисление COMPUTED при создании/сохранении; серверная защита readOnly для COMPUTED/pullFrom (перезапись значений клиента серверным результатом).
- **US10.14 — рефакторинг/полировка:** quantityFrom; общая фабрика форм; вынос логики из CardFormController; чистка FieldMetadataService; единая валидация; удалить RoleNames; убрать диагностические логи; поиск в выпадающих списках; динамический фильтр предпросмотра условия; реальное имя шаблона в sys.templateName; судьба tpl.*.
- **US10.11–10.13** уже описаны (docs/US10.11-plan.md, US10.12-plan.md, US10.13-plan.md) — версии/статусы/путь миграции, миграция карточек между версиями шаблона, архив.
- Очередь после ручной приёмки US10.9a: PR `US10.9a-server-values → v2-constructor`; merge; новая ветка → US10.11 → US10.12/US10.13 → US10.8 → US10.10 → BOM → US11 → US12 → US15 → US13.
