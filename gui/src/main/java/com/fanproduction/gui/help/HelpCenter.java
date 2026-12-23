package com.fanproduction.gui.help;

import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * US10.9: Help Center — единый справочник с адресацией тем по ID.
 * Окно немодальное: можно переключаться на карточки и диалоги.
 */
public final class HelpCenter {

    private HelpCenter() {
    }

    public record Topic(String id, String title, String parentId, boolean adminOnly, String body) {
    }

    private static final Map<String, Topic> TOPICS = new LinkedHashMap<>();
    private static Stage stage;
    private static TreeView<Topic> tree;
    private static TextArea bodyArea;
    private static TextField searchField;
    private static Label titleLabel;

    static {
        add("start", "Начало работы", null, false, """
                Справочник открывается в отдельном немодальном окне: им можно пользоваться,
                не закрывая карточки, шаблоны и диалоги.
                Слева — разделы, сверху — поиск. Кнопки «📖» в окнах открывают нужный раздел сразу.
                Темы с пометкой [Только администратор] доступны администратору.
                """);
        add("registration", "Регистрация и вход", null, false, """
                Регистрация: ENGINEER и MANAGER создают заявку, администратор её модерирует
                (статус PENDING → ACTIVE). ADMIN регистрируется по секретному ключу.
                Вход — по e-mail и паролю. Роли определяют доступные разделы.
                """);
        add("templates", "Конструктор шаблонов", null, false, """
                Конструктор шаблонов описывает продукцию: дерево классификации, шаблоны
                и правила маркировки. Открыть: главное окно → вкладка «Конструктор шаблонов».
                Путь создания: Подраздел → Тип → (Вид) → (Серия) → Шаблон → версия DRAFT →
                поля и правило → «Проверить» → «Опубликовать» → карточки.
                """);
        add("templates.tree", "Дерево продукции", "templates", false, """
                Дерево продукции — последовательность: Подраздел → Тип → Вид → Серия → Шаблон.
                Раздел/Подраздел группирует продукцию. Тип — обязательная основа (наименование
                типа обязательно). Вид — необязательный уровень. Серия — уровень перед шаблоном.
                Создавайте сверху вниз: сначала подраздел, затем тип, затем вид/серию.
                """);
        add("templates.tree.type", "Тип продукции: назначение и роль", "templates.tree", false, """
                Тип продукции — верхний рабочий уровень классификации. У типа есть:
                Наименование (обязательно; используется как префикс строки карточки, если
                у карточки пустое «Наименование») и Обозначение (например, VRK-PatAIR; входит
                в формулы через sys.typeCode).
                Назначение (card_role) — роль типа в изделии: определяет, куда компонент
                добавляется (в состав изделия, в материалы). Выберите назначение из списка.
                Роль используется, в частности, для полей «Добавить в компоненты изделия».
                После создания типа создайте вид (необязательно), серию и шаблон.
                """);
        add("templates.tree.species", "Вид продукции", "templates.tree", false, """
                Вид — необязательный уровень под типом. Отвечает за исполнение/форму
                (например, Прямоугольный). Если вид не нужен — создавайте серию сразу под типом.
                Доступен в формулах как sys.speciesName.
                """);
        add("templates.tree.series", "Серия продукции", "templates.tree", false, """
                Серия — уровень, к которому привязан шаблон. У серии есть имя (например, P).
                Доступна в формулах как sys.seriesName. Создайте серию → у серии создайте шаблон.
                """);
        add("templates.template", "Шаблон: создание, версии, жизненный цикл, пресеты", "templates", false, """
                Шаблон создаётся у серии: «➕ Создать шаблон». Версия шаблона проходит
                жизненный цикл: DRAFT (черновик, редактируется) → PUBLISHED (опубликована,
                неизменяема). Изменения — только через новую версию: «➕ Создать версию».
                Карточки сохраняют привязку к версии, по которой созданы.
                Пресеты: «📋 Применить пресет» заполняет поля готовым набором;
                «💾 Сохранить как пресет» сохраняет текущий набор полей.
                «✔ Проверить» проверяет поля, ключи, формулы, правило; «📢 Опубликовать» —
                публикует DRAFT.
                """);
        add("templates.field-editor", "Редактор полей", "templates", false, """
                Редактор полей (кнопка «📝 Редактор полей») описывает поля карточки:
                ключ, наименование, тип, обязательность, неизменяемое, значение по умолчанию,
                подсказка, порядок, группа, видимость (visibleIf), условная обязательность
                (requiredIf), действие при выборе (onSelect), pullFrom. Подробности — в темах
                «Типы полей» и «Редактор формул». Для типов, кроме COMPUTED, формула не нужна.
                """);
        add("templates.field-editor.types.computed", "Тип поля COMPUTED (вычисляемое)", "templates.field-editor", false, """
                COMPUTED — вычисляемое поле. Значение считается формулой (DSL) и показывается
                только для чтения. Формула задаётся в блоке «Формула поля» или в
                «🧩 Конструктор формулы…». Подробно: «Редактор формул», «Операторы», «Функции».
                Не ссылайтесь на само поле и не создавайте циклы — это ошибка.
                """);
        add("templates.field-editor.formula", "Редактор формул", "templates.field-editor", false, """
                Формула — выражение, вычисляющее значение поля карточки.
                Значение поля: FIELD('ключ') (например, FIELD('fanSize')).
                Системные: sys.typeCode, sys.typeName, sys.seriesName, sys.speciesName, sys.templateName.
                Операторы: & (склеить строки), + - * /, = <>, ?: (если…то…иначе).
                Функции: CONCAT, FLOOR, DIVIDE, PAD, MAP.
                Пример: FIELD('sys.typeCode') & "-" & FIELD('sys.seriesName').
                Конструктор формулы: дерево полей (двойной клик вставляет FIELD('ключ')),
                кнопки функций/операторов, живой результат (незаполненные поля показываются
                подписью в «уголках»), справочник. Неизвестный ключ, само-ссылка или цикл —
                ошибка в конструкторе и на проверке шаблона.
                Итоговая маркировка изделия собирается в «Правиле полной маркировки»,
                а не в формуле поля.
                """);
        add("templates.field-editor.operators", "Операторы", "templates.field-editor", false, """
                & — склеить строки: "FC" & FIELD('mwSize') → FC280.
                + - * / — арифметика чисел; = <> — сравнение; ?: — условие ? да : нет.
                ( ) — скобки. Приоритет уточняйте скобками.
                """);
        add("templates.field-editor.functions", "Функции", "templates.field-editor", false, """
                CONCAT(a, b, …) — склеить строки; FLOOR(x) — округлить вниз;
                DIVIDE(a, b) — деление; PAD(x, n, "0") — дополнить; MAP(x, {…}) — подстановка.
                Пример: CONCAT(FIELD('wheelCode'), '-', FIELD('motorCode')).
                """);
        add("templates.field-editor.on-select", "Действие при выборе (onSelect)", "templates.field-editor", false, """
                Side-effect SELECTABLE-поля при выборе связанной карточки:
                action = ADD_TO_PRODUCT, role — роль в составляемом изделии,
                quantity — количество. Пример: ступица → ADD_TO_PRODUCT, роль «Ступица», 1.
                """);
        add("templates.field-editor.pull-from", "pullFrom — откуда брать значения", "templates.field-editor", false, """
                Карта {поле источника → поле назначения}: значения выбранной связанной
                карточки копируются в поля текущей. Пример: size → mwSize, fullMarking → mwFullMarking.
                Поля-назначения обычно HIDDEN и не редактируются вручную.
                """);
        add("cards", "Карточки продукции", null, false, """
                Вкладка «Карточки»: список карточек и создание по шаблону. Системные поля:
                Наименование (можно оставить пустым), Полная маркировка (вычисляется правилом),
                Артикул (только в просмотре). Пустое наименование в списке заменяется
                наименованием типа продукции.
                """);
        add("admin.users", "Пользователи и модерация", null, true, """
                [Только администратор] ADMIN модерирует регистрации ENGINEER/MANAGER
                (PENDING → ACTIVE) и управляет ролями пользователей.
                """);
        add("admin.audit", "Аудит действий", null, true, """
                [Только администратор] Журнал аудита: кто и когда создавал/менял карточки,
                шаблоны, публиковал версии. Фильтры по пользователю, действию, дате.
                """);
    }

    private static void add(String id, String title, String parentId, boolean admin, String body) {
        TOPICS.put(id, new Topic(id, title, parentId, admin, body));
    }

    /** Открыть справочник на теме с данным ID (повторный вызов переключает тему). */
    public static void open(String topicId) {
        ensureStage();
        select(TOPICS.containsKey(topicId) ? topicId : "start");
        stage.show();
        stage.toFront();
    }

    private static void ensureStage() {
        if (stage != null) return;
        stage = new Stage();
        stage.initModality(Modality.NONE);
        stage.setTitle("📖 Справочник");

        tree = new TreeView<Topic>();
        // US10.9: в дереве только заголовок темы, без служебных полей record
        tree.setCellFactory(tv -> new javafx.scene.control.TreeCell<Topic>() {
            @Override
            protected void updateItem(Topic item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null
                        : (isAdminOnly(item) ? "🔒 " : "") + item.title());
                setStyle("-fx-padding: 4px 2px;");
            }
        });
        tree.setShowRoot(false);
        tree.setRoot(buildTree(null));
        tree.setMinWidth(280);
        tree.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> {
            if (b != null && b.getValue() != null) showTopic(b.getValue());
        });

        searchField = new TextField();
        searchField.setPromptText("Поиск по справочнику…");
        searchField.textProperty().addListener((o, a, b) -> tree.setRoot(buildTree(b)));

        bodyArea = new TextArea();
        bodyArea.setEditable(false);
        bodyArea.setWrapText(true);
        titleLabel = new Label();
        titleLabel.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");
        Label adminBadge = new Label("Только администратор");
        adminBadge.setStyle("-fx-background-color: #fff3cd; -fx-text-fill: #856404; -fx-padding: 2 6;");
        adminBadge.setVisible(false);

        VBoxHolder holder = new VBoxHolder(titleLabel, adminBadge);
        BorderPane right = new BorderPane(bodyArea);
        right.setTop(holder.box);
        BorderPane.setMargin(holder.box, new Insets(10, 10, 6, 10));
        BorderPane.setMargin(bodyArea, new Insets(0, 10, 10, 10));

        SplitPane split = new SplitPane();
        javafx.scene.layout.VBox left = new javafx.scene.layout.VBox(6, new Label("Разделы:"), searchField, tree);
        left.setPadding(new Insets(10));
        javafx.scene.layout.VBox.setVgrow(tree, Priority.ALWAYS);
        split.getItems().addAll(left, right);
        split.setDividerPositions(0.3);

        javafx.scene.control.MenuButton back = new javafx.scene.control.MenuButton("Назад");
        Scene scene = new Scene(split, 980, 640);
        stage.setScene(scene);
        stage.setMinWidth(760);
        stage.setMinHeight(480);

        stage.setOnHidden(e -> { stage = null; });
    }

    private static class VBoxHolder {
        final HBox box;
        VBoxHolder(Label titleLabel, Label adminBadge) {
            box = new HBox(10, titleLabel, adminBadge);
            box.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
            box.setUserData(adminBadge);
        }
    }

    private static TreeItem<Topic> buildTree(String query) {
        TreeItem<Topic> root = new TreeItem<>();
        Map<String, TreeItem<Topic>> items = new LinkedHashMap<>();
        String q = query == null ? "" : query.trim().toLowerCase();
        for (Topic t : TOPICS.values()) {
            if (!q.isEmpty() && !(t.title().toLowerCase().contains(q) || t.body().toLowerCase().contains(q))) continue;
            items.put(t.id(), new TreeItem<>(t));
        }
        for (Topic t : TOPICS.values()) {
            TreeItem<Topic> it = items.get(t.id());
            if (it == null) continue;
            if (t.parentId() != null && items.containsKey(t.parentId())) {
                items.get(t.parentId()).getChildren().add(it);
            } else {
                root.getChildren().add(it);
            }
        }
        for (TreeItem<Topic> it : items.values()) it.setExpanded(true);
        return root;
    }

    private static void select(String id) {
        TreeItem<Topic> item = find(tree.getRoot(), id);
        if (item != null) {
            tree.getSelectionModel().select(item);
            showTopic(item.getValue());
        }
    }

    private static TreeItem<Topic> find(TreeItem<Topic> node, String id) {
        if (node == null) return null;
        if (node.getValue() != null && id.equals(node.getValue().id())) return node;
        for (TreeItem<Topic> c : node.getChildren()) {
            TreeItem<Topic> r = find(c, id);
            if (r != null) return r;
        }
        return null;
    }

    private static void showTopic(Topic t) {
        titleLabel.setText(t.title());
        bodyArea.setText((isAdminOnly(t) ? "🔒 Только администратор\n\n" : "") + t.body());
        javafx.scene.Node badge = ((HBox) titleLabel.getParent()).getChildren().get(1);
        badge.setVisible(isAdminOnly(t));
    }

    /** Раздел «Конструктор шаблонов» и его подразделы доступны только администратору. */
    private static boolean isAdminOnly(Topic t) {
        return t.adminOnly() || "templates".equals(t.id()) || t.id().startsWith("templates.");
    }

    static {
        override("templates.field-editor.types.computed", """
                1. НАЗНАЧЕНИЕ
                COMPUTED — вычисляемое поле карточки: значение не вводят руками,
                оно рассчитывается формулой DSL и показывается только для чтения.
                Применяйте для кодов и производных значений: код колеса, код двигателя,
                маркировка мотор-колеса, «обозначение типа + серия».

                2. ГДЕ НАСТРАИВАЕТСЯ
                Конструктор шаблонов → серия → «📝 Редактор полей» → «➕ Добавить»
                или «✏ Редактировать» → Тип: COMPUTED → блок «Формула поля».
                Удобнее — кнопка «🧩 Конструктор формулы…».
                Новую версию поля сохраняют в DRAFT, затем «💾 Сохранить черновик»,
                «✔ Проверить», «📢 Опубликовать».

                3. ПРАВИЛА
                Значение другого поля — FIELD('ключ') (ключ вставляется двойным кликом
                в дереве конструктора). Системные значения — sys.*.
                Операторы: & + - * / = <> ?:; функции — см. раздел «Функции».
                Нельзя ссылаться на само поле (FIELD('тот_же_ключ')), создавать циклы
                A → B → A и использовать неизвестные ключи. Это ошибка в конструкторе,
                при «ОК» диалога поля, «✔ Проверить» и публикации.

                4. ПРИМЕРЫ
                mwheelMarking = mwFullMarking
                  — показать значение скрытого поля mwFullMarking.
                wheelCode = (mwBladeType = "вперёдзагнутые (FC)" ? "FC" : "BC") & mwSize
                  — при FC и размере 280: FC280.
                testSys = FIELD('sys.typeCode') & "-" & FIELD('sys.seriesName') & "-" & FIELD('fanSize')
                  — живой результат покажет VRK-PatAIR-P-«Типоразмер».

                5. ЖИВОЙ РЕЗУЛЬТАТ
                В конструкторе под формулой: известные значения (default шаблона, sys.*)
                подставляются как есть; незаполненные — подписью в «уголках»: «Типоразмер».
                Ошибки (само-ссылка, неизвестный ключ, синтаксис) — красным.
                «ОК» при ошибке показывает окно «Ошибка формулы» и не закрывается.

                6. ВАЖНО
                COMPUTED-формула считает значение ОДНОГО поля карточки.
                Итоговая маркировка изделия собирается в «Правиле полной маркировки» —
                это другой редактор.

                См. также: «Редактор формул», «Операторы», «Функции».
                """);

        override("templates.field-editor.formula", """
                1. ЧТО ТАКОЕ ФОРМУЛА
                Формула — выражение, возвращающее значение поля (не последовательность команд).
                Используется у полей типа COMPUTED; итоговая маркировка изделия задаётся
                в «Правиле полной маркировки», а не здесь.

                2. ЧТО МОЖНО В ФОРМУЛЕ
                • Значение поля: FIELD('ключ'), например FIELD('fanSize').
                  Ключ не пишите вручную: двойной клик по полю слева в «Конструкторе формулы».
                • Литералы: число 280; строка в двойных кавычках "FC"; true / false.
                • Системные значения: sys.typeCode (обозначение типа), sys.typeName
                  (наименование типа), sys.seriesName (серия), sys.speciesName (вид),
                  sys.templateName (название шаблона).
                • Операторы: & (склеить строки), + - * /, = <> (сравнение),
                  ?: (условие ? да : нет), скобки ( ).
                • Функции: полный список и примеры — раздел «Функции».

                3. ПРИМЕРЫ ОТ ПРОСТОГО К СЛОЖНОМУ
                FIELD('mwFullMarking')                         → RE280F-4D-AC0E
                "FC" & FIELD('mwSize')                         → FC280
                (FIELD('mwVoltageType') = "Асинхронный (AC)" ? FIELD('mwPoles') & FIELD('mwVoltageCode') : "EC" & FIELD('mwPhaseCount'))
                                                               → 4D
                FIELD('sys.typeCode') & "-" & FIELD('sys.seriesName')
                                                               → VRK-PatAIR-P
                CONCAT(FIELD('wheelCode'), '-', FIELD('motorCode')) → FC280-4D

                4. ПОРЯДОК РАБОТЫ
                Открыть поле типа COMPUTED → «🧩 Конструктор формулы…» → выбрать поле в дереве
                (двойной клик) или собрать формулу кнопками операторов/функций →
                смотреть «Результат» под формулой → «ОК» → «💾 Сохранить черновик» →
                «✔ Проверить» → «📢 Опубликовать».

                5. ЖИВОЙ РЕЗУЛЬТАТ
                Считается на значениях по умолчанию шаблона и sys.*. Поле без значения
                подставляется подписью в «уголках»: VRK-PatAIR-P-«Типоразмер».
                Например: VRK-PatAIR-P-«Типоразмер» — на месте «Типоразмер» будет
                значение, введённое в карточке.

                6. ОШИБКИ И ОГРАНИЧЕНИЯ
                • Неизвестный ключ: «Неизвестный ключ: … — выберите поле из дерева слева».
                • Ссылка поля на само себя: FIELD('testSys') внутри testSys — запрещена.
                • Циклы: A → B → A ловит серверная проверка шаблона.
                • Свойства поля testSys в дереве нет во время его редактирования.
                • При ошибке «ОК» в конструкторе показывает сообщение и не закрывается.

                См. также: «Операторы», «Функции», «Тип поля COMPUTED».
                """);

        override("templates.field-editor.operators", """
                ОПЕРАТОРЫ ФОРМУЛ

                & (амперсанд) — склеивает строки.
                  Пример: "FC" & FIELD('mwSize') → FC280
                  FIELD('sys.typeCode') & "-" & FIELD('sys.seriesName') → VRK-PatAIR-P

                + — сложение чисел; - — вычитание; * — умножение; / — деление.
                  Пример: (FIELD('powerKw') * 1.2) → 30.0

                = — равно (сравнение); <> — не равно.
                  Пример: FIELD('mwVoltageType') = "Асинхронный (AC)" → true

                ? : — условный оператор «если … то … иначе».
                  условие ? значение_да : значение_нет
                  Пример: FIELD('mwVoltageType') = "Асинхронный (AC)" ? "AC" : "EC"

                ( ) — скобки, меняют порядок вычисления.
                  Пример: (FIELD('mwBladeType') = "вперёдзагнутые (FC)" ? "FC" : "BC") & FIELD('mwSize')

                Приоритет: сначала скобки, затем арифметика/склейка, затем сравнения,
                затем ?: . Сомневаетесь — ставьте скобки.
                Подсказки на кнопках операторов в конструкторе формулы описывают каждый.
                """);

        override("templates.field-editor.functions", """
                ФУНКЦИИ DSL (сигнатура — описание — пример)

                АРИФМЕТИКА
                ADD(a, b) — сложить; ADD(2, 3) → 5
                SUBTRACT(a, b) — вычесть; SUBTRACT(5, 2) → 3
                MULTIPLY(a, b) — умножить; MULTIPLY(4, 3) → 12
                DIVIDE(a, b) — разделить; DIVIDE(FIELD('wheelSize'), 10) → 28 при 280
                FLOOR(x) — округлить вниз; FLOOR(6.7) → 6
                CEIL(x) — округлить вверх; CEIL(6.1) → 7
                ROUND(x, знаков) — округлить; ROUND(6.375, 2) → 6.38

                СТРОКИ
                CONCAT(a, b, …) — склеить; CONCAT('FC', FIELD('mwSize')) → FC280
                UPPER(s) — верхний регистр; UPPER('fc') → FC
                LOWER(s) — нижний регистр; LOWER('FC') → fc
                TRIM(s) — убрать пробелы по краям; TRIM('  P  ') → P
                FORMAT_NUMBER(x) — число без лишних нулей; FORMAT_NUMBER(6.300) → 6.3

                УСЛОВИЕ, СРАВНЕНИЕ, ЛОГИКА
                IF(условие, да, нет) — если…то…иначе; IF(FIELD('soundproof'), '-Sh', '')
                EQUALS(a, b)/NOT_EQUALS(a, b) — равно/не равно; EQUALS('AC','AC') → true
                GREATER(a, b)/LESS(a, b) — больше/меньше; GREATER(280, 100) → true
                AND(a, b), OR(a, b), NOT(a) — логика; AND(true, false) → false
                EMPTY(x)/NOT_EMPTY(x) — пусто ли значение

                ПРОЧЕЕ
                DEFAULT(x, значение) — если x пусто, вернуть значение; DEFAULT(FIELD('climate'), 'У2')
                COALESCE(a, b, …) — первое непустое из значений
                MAP(x, {ключ: значение, …}) — подстановка по таблице;
                  MAP(FIELD('voltage'), {380: 'D', 220: 'E'}) → D при 380

                Список соответствует справочнику DSL репозитория (DslReferenceContent).
                """);
    }

    private static void override(String id, String body) {
        Topic t = TOPICS.get(id);
        if (t != null) TOPICS.put(id, new Topic(t.id(), t.title(), t.parentId(), t.adminOnly(), body));
    }
}
