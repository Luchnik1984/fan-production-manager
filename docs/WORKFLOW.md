# WORKFLOW — работа с двух устройств и передача между чатами

## Устройства

- Рабочий ПК: `C:\Users\Admin\IdeaProjects\fan-production-manager` (репозиторий пользователя), копия агента `C:\Users\Admin\Documents\deepseek-harness\default-workspace\fan-production-manager`.
- Ноутбук: `C:\Users\Luchn\OneDrive\Документы\deepseek-harness\default-workspace\fan-production-manager` (свежий клон), старый `C:\Users\Luchn\IdeaProjects\fan-production-manager` — не рабочий (ветка Hot_fix-11, устарел).
- DSH-сессии и профиль на каждом устройстве свои. **Переписка чатов не синхронизируется.** Общий контекст = Git + документы в `docs/` + общая папка Y:.

## Общая папка (не Git)

`Y:\BaseText\Софт\для ноутбука Ивана\учёба\Программа журнала продукции` — доступна обоим устройствам.
Структура и что читать — `docs/EXTERNAL-DOCS.md`.
На рабочем ПК 2026-12-29 эта папка была недоступна (Access denied) — проверь доступ/путь перед использованием.
В Git лежат только выжимки/планы; исходные идеи, карточки, скриншоты, переписка — в Y:.

## Правило «эстафеты» между чатами

- Код и документы синхронизируются **только через Git**: `git push` (origin GitHub) с устройства A → `git pull` на устройстве B.
- В конце сессии/логического этапа обновить `docs/PROJECT-STATE.md` (обязательно), `docs/DECISIONS.md` (если изменились решения), `docs/BACKLOG.md` (если поменялась очередь) → commit → push.
- `docs/NEXT-SESSION.md`/`docs/START-HERE.md` — стабильная инструкция; менять при изменении порядка онбординга.
- Не требуется обновлять docs на каждый мелкий коммит — только в конце сессии/этапа.
- Не запускать одновременно работу над одним и тем же клоном/веткой на двух устройствах без sync (конфликты Git); начинать день с `git status`, `git fetch`, `git pull`.

## В начале сессии

1. `git status`, `git branch --show-current`, `git fetch --prune`, `git log --oneline -5 @{u}..HEAD` (есть ли незапушенные).
2. Если на GitHub нет ожидаемых коммитов — сказать пользователю, push не выполнен; не «додумывать».
3. Прочитать AGENTS.md/START-HERE/PROJECT-STATE/DECISIONS/BACKLOG (см. START-HERE).

## В конце сессии — сказать ассистенту:

> «Обнови docs/PROJECT-STATE.md (и DECISIONS/BACKLOG, если нужно) по итогам сессии, закоммить и запушь. После push сообщи хеш и что осталось.»

## Важные ограничения

- Песочница агента может не иметь прав писать в `.git` пользовательского клона/чужие каталоги (Access denied) — тогда пользователь копирует файлы и пушит сам; агент даёт точные команды.
- GUI пишет refresh-token в реестр Windows (`UserPreferences.saveRefreshToken`) — из песочницы Access denied; запускать GUI пользователю из своего терминала или с подтверждённым расширенным доступом.
- `.env`, локальная БД, Docker-тома, токены — не в Git; на устройстве восстанавливаются отдельно.
- Коммиты с readOnly-защитой могли быть перенесены патчем (другой хеш — то же содержимое): сверяй `git log`/`git show --stat`.

## Последняя известная проблема (2026-12-29)

`origin/US10.9-finish` = `eb99c31` (GitHub НЕ получил коммит readOnly). На ноутбуке в свежем клоне есть `2f1ea70` (readOnly + 6 тестов), не запушен. Нужно выполнить на ноутбуке:
`cd ...\fan-production-manager; git status; git log --oneline -2; git push origin US10.9-finish`
затем проверить `git ls-remote origin refs/heads/US10.9-finish` = 2f1ea70, и обновить рабочий ПК (`git pull`).
