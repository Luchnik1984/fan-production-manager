package com.fanproduction.gui.help;
import javafx.scene.layout.Region;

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
    private static javafx.scene.layout.VBox bodyBox;
    private static TextField searchField;
    private static Label titleLabel;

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

        titleLabel = new Label();
        titleLabel.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");
        Label adminBadge = new Label("Только администратор");
        adminBadge.setStyle("-fx-background-color: #fff3cd; -fx-text-fill: #856404; -fx-padding: 2 6;");
        adminBadge.setVisible(false);

        VBoxHolder holder = new VBoxHolder(titleLabel, adminBadge);
        bodyBox = new javafx.scene.layout.VBox(6);
        bodyBox.setPadding(new Insets(0, 10, 10, 10));
        bodyBox.setFillWidth(true);
        javafx.scene.control.ScrollPane bodyScroll = new javafx.scene.control.ScrollPane(bodyBox);
        bodyScroll.setFitToWidth(true);
        bodyScroll.setStyle("-fx-background-color: transparent;");
        BorderPane right = new BorderPane(bodyScroll);
        right.setTop(holder.box);
        BorderPane.setMargin(holder.box, new Insets(10, 10, 6, 10));
        javafx.scene.layout.VBox.setVgrow(bodyScroll, Priority.ALWAYS);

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
        renderBody(t);

        javafx.scene.Node badge = ((HBox) titleLabel.getParent()).getChildren().get(1);
        badge.setVisible(isAdminOnly(t));
    }

    /** US10.9: разметка темы: заголовки-рубрики, абзацы, **жирный**, `код`, [[ссылка|id]]. */
    private static void renderBody(Topic t) {
        bodyBox.getChildren().clear();
        if (isAdminOnly(t)) {
            Label badge = new Label("🔒 Только администратор");
            badge.setStyle("-fx-background-color: #fff3cd; -fx-text-fill: #856404; -fx-padding: 3 8; -fx-font-weight: bold;");
            bodyBox.getChildren().add(badge);
        }
        String[] lines = t.body().split("\\n", -1);
        for (String line : lines) {
            if (line.isBlank()) {
                javafx.scene.layout.Region gap = new javafx.scene.layout.Region();
                gap.setMinHeight(4);
                bodyBox.getChildren().add(gap);
                continue;
            }
            String tr = line.trim();
            if (tr.matches("^-{3,}$")) {
                javafx.scene.control.Separator sep = new javafx.scene.control.Separator();
                sep.setPadding(new Insets(4, 0, 4, 0));
                bodyBox.getChildren().add(sep);
                continue;
            }
            boolean dashItem = tr.matches("^[-*]\\s+.*");
            boolean numItem = tr.matches("^\\d+\\.\\s+[а-яa-z].*");
            if (dashItem || numItem) {
                String marker = dashItem ? "•" : tr.substring(0, tr.indexOf('.') + 1);
                String restText = dashItem ? tr.replaceFirst("^[-*]\\s+", "")
                        : tr.replaceFirst("^\\d+\\.\\s+", "");
                Label markerLabel = new Label(marker);
                markerLabel.setMinWidth(Region.USE_PREF_SIZE);
                markerLabel.setStyle("-fx-text-fill: #1f3864; -fx-font-weight: bold;");
                javafx.scene.text.TextFlow restFlow = new javafx.scene.text.TextFlow();
                addRichText(restFlow, restText);
                javafx.scene.layout.HBox item = new javafx.scene.layout.HBox(6, markerLabel, restFlow);
                item.setPadding(new Insets(0, 0, 0, 16));
                HBox.setHgrow(restFlow, Priority.ALWAYS);
                restFlow.prefWidthProperty().bind(bodyBox.widthProperty().subtract(52));
                bodyBox.getChildren().add(item);
                continue;
            }            if (line.matches("^\\s*\\d+\\.\\s+[А-ЯA-Z].*") || line.trim().startsWith("#")) {
                Label h = new Label(line.trim().replaceFirst("^#+\\s*", ""));
                h.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #1f3864; -fx-padding: 8 0 2 0;");
                h.setWrapText(true);
                h.setMinWidth(Region.USE_PREF_SIZE);
                bodyBox.getChildren().add(h);
                continue;
            }
            javafx.scene.text.TextFlow flow = new javafx.scene.text.TextFlow();
            addRichText(flow, line);
            bodyBox.getChildren().add(flow);
        }
    }

    private static void addRichText(javafx.scene.text.TextFlow flow, String s) {
        int pos = 0;
        while (pos < s.length()) {
            int bold = s.indexOf("**", pos);
            int code = s.indexOf('`', pos);
            int link = s.indexOf("[[", pos);
            int next = minIndex(bold, code, link);
            if (next < 0 || next == pos && false) {
                flow.getChildren().add(new javafx.scene.text.Text(s.substring(pos)));
                break;
            }
            if (next > pos) {
                flow.getChildren().add(new javafx.scene.text.Text(s.substring(pos, next)));
            }
            if (next == bold) {
                int end = s.indexOf("**", next + 2);
                if (end < 0) { flow.getChildren().add(new javafx.scene.text.Text(s.substring(next))); break; }
                javafx.scene.text.Text tx = new javafx.scene.text.Text(s.substring(next + 2, end));
                tx.setStyle("-fx-font-weight: bold;");
                flow.getChildren().add(tx);
                pos = end + 2;
            } else if (next == code) {
                int end = s.indexOf('`', next + 1);
                if (end < 0) { flow.getChildren().add(new javafx.scene.text.Text(s.substring(next))); break; }
                javafx.scene.text.Text tx = new javafx.scene.text.Text(s.substring(next + 1, end));
                tx.setStyle("-fx-font-family: monospace; -fx-fill: #0b5394;");
                flow.getChildren().add(tx);
                pos = end + 1;
            } else {
                int end = s.indexOf("]]", next + 2);
                if (end < 0) { flow.getChildren().add(new javafx.scene.text.Text(s.substring(next))); break; }
                String inner = s.substring(next + 2, end);
                int bar = inner.indexOf('|');
                String label = bar >= 0 ? inner.substring(0, bar) : inner;
                String id = bar >= 0 ? inner.substring(bar + 1) : inner;
                javafx.scene.text.Text tx = new javafx.scene.text.Text(label);
                tx.setStyle("-fx-fill: #1565c0; -fx-underline: true; -fx-cursor: hand;");
                tx.setOnMouseClicked(e -> open(id));
                flow.getChildren().add(tx);
                pos = end + 2;
            }
        }
    }

    private static int minIndex(int a, int b, int c) {
        int r = -1;
        for (int v : new int[]{a, b, c}) if (v >= 0 && (r < 0 || v < r)) r = v;
        return r;
    }

    /** Раздел «Конструктор шаблонов» и его подразделы доступны только администратору. */
    private static boolean isAdminOnly(Topic t) {
        return t.adminOnly() || "templates".equals(t.id()) || t.id().startsWith("templates.");
    }

    /** US10.9: темы грузятся из Markdown-ресурсов (resources/help), а не из кода. */
    private static void loadFromResources() {
        try (java.io.InputStream idx = HelpCenter.class.getResourceAsStream("/help/index.txt")) {
            if (idx == null) return;
            String list = new String(idx.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            Map<String, Topic> loaded = new LinkedHashMap<>();
            for (String id : list.split("\\R")) {
                id = id.trim();
                if (id.isEmpty()) continue;
                try (java.io.InputStream in = HelpCenter.class.getResourceAsStream("/help/" + id + ".md")) {
                    if (in == null) continue;
                    String md = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                    Map<String, String> meta = new java.util.HashMap<>();
                    String body = md;
                    if (md.startsWith("---")) {
                        int end = md.indexOf("\n---", 3);
                        if (end > 0) {
                            for (String line : md.substring(3, end).split("\\R")) {
                                int p = line.indexOf(':');
                                if (p > 0) meta.put(line.substring(0, p).trim(), line.substring(p + 1).trim());
                            }
                            body = md.substring(end + 4);
                        }
                    }
                    String title = meta.getOrDefault("title", id);
                    String parent = meta.getOrDefault("parent", "");
                    boolean admin = "true".equalsIgnoreCase(meta.getOrDefault("admin", "false"));
                    // Markdown-ссылки help:id → внутренний вид ссылки справочника
                    body = body.replaceAll("\\[([^\\]]+)\\]\\(help:([^)]+)\\)", "[[$1|$2]]");
                    loaded.put(id, new Topic(id, title, parent.isEmpty() ? null : parent, admin, body.strip()));
                }
            }
            if (!loaded.isEmpty()) {
                TOPICS.clear();
                TOPICS.putAll(loaded);
            }
        } catch (Exception e) {
            System.err.println("Не удалось загрузить справку из resources/help: " + e.getMessage());
        }
    }

    static {
        loadFromResources();
    }}
