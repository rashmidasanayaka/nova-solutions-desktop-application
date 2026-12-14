package lk.ijse.view;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import lk.ijse.model.MasterRecord;
import lk.ijse.util.IconUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** A responsive record list. Its columns always share the width of the screen. */
public class RecordTable extends VBox {
    private static final double ACTIONS_WIDTH = 104;
    private final VBox rows = new VBox();
    private final HBox header = new HBox();
    private final ScrollPane scrollPane = new ScrollPane(rows);
    private final List<String> keys = new ArrayList<>();
    private final List<String> labels = new ArrayList<>();
    private List<MasterRecord> records = new ArrayList<>();
    private Consumer<MasterRecord> editAction = record -> { };
    private Consumer<MasterRecord> removeAction = record -> { };
    private Consumer<MasterRecord> singleAction = null;
    private String singleActionIcon;
    private String singleActionTooltip;

    public RecordTable() {
        getStyleClass().add("record-table");
        header.getStyleClass().add("record-table-header");
        rows.getStyleClass().add("record-table-rows");
        scrollPane.setFitToWidth(true);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scrollPane.getStyleClass().add("record-table-scroll");
        VBox.setVgrow(scrollPane, Priority.ALWAYS);
        getChildren().addAll(header, scrollPane);
        widthProperty().addListener((observable, oldWidth, newWidth) -> render());
    }

    public void setColumns(List<String> columnKeys, List<String> columnLabels) {
        keys.clear();
        labels.clear();
        keys.addAll(columnKeys);
        labels.addAll(columnLabels);
        render();
    }

    public void setRecords(List<MasterRecord> newRecords) {
        records = new ArrayList<>(newRecords);
        render();
    }

    public void setOnEdit(Consumer<MasterRecord> action) {
        editAction = action;
        render();
    }

    public void setOnRemove(Consumer<MasterRecord> action) {
        removeAction = action;
        render();
    }

    public void setSingleAction(String icon, String tooltip, Consumer<MasterRecord> action) {
        singleActionIcon = icon;
        singleActionTooltip = tooltip;
        singleAction = action;
        render();
    }

    private void render() {
        if (keys.isEmpty()) return;
        header.getChildren().clear();
        rows.getChildren().clear();
        double available = Math.max(320, getWidth() - 18);
        double actionWidth = singleAction == null ? ACTIONS_WIDTH : 58;
        double dataWidth = Math.max(100, available - actionWidth);
        for (int i = 0; i < labels.size(); i++) {
            Label title = new Label(labels.get(i));
            title.getStyleClass().add("record-table-heading");
            title.setWrapText(true);
            title.setMinWidth(0);
            title.setMaxWidth(Double.MAX_VALUE);
            title.setPrefWidth(dataWidth / labels.size());
            HBox.setHgrow(title, Priority.ALWAYS);
            header.getChildren().add(title);
        }
        Label actionTitle = new Label("Actions");
        actionTitle.getStyleClass().add("record-table-heading");
        actionTitle.setMinWidth(actionWidth);
        actionTitle.setPrefWidth(actionWidth);
        actionTitle.setAlignment(Pos.CENTER);
        header.getChildren().add(actionTitle);

        for (int rowIndex = 0; rowIndex < records.size(); rowIndex++) {
            MasterRecord record = records.get(rowIndex);
            HBox row = new HBox();
            row.getStyleClass().add("record-table-row");
            row.getStyleClass().add(rowIndex % 2 == 0 ? "record-row-white" : "record-row-badge");
            row.setMinHeight(54);
            row.setAlignment(Pos.CENTER_LEFT);
            for (String key : keys) {
                Label cell = new Label(record.getValue(key));
                cell.getStyleClass().add("record-table-cell");
                cell.setWrapText(true);
                cell.setMinWidth(0);
                cell.setMaxWidth(Double.MAX_VALUE);
                cell.setPrefWidth(dataWidth / keys.size());
                HBox.setHgrow(cell, Priority.ALWAYS);
                row.getChildren().add(cell);
            }
            HBox actions;
            if (singleAction != null) {
                Button action = actionButton(singleActionIcon, singleActionTooltip, "table-icon-button");
                action.setDisable(!isActive(record));
                action.setOnAction(event -> singleAction.accept(record));
                actions = new HBox(action);
            } else {
                Button edit = actionButton("edit", "Edit record", "table-icon-button");
                edit.setOnAction(event -> editAction.accept(record));
                Button remove = actionButton("remove", "Remove record", "table-icon-button", "remove-icon-button");
                remove.setDisable(!isActive(record));
                remove.setOnAction(event -> removeAction.accept(record));
                actions = new HBox(5, edit, remove);
            }
            actions.setAlignment(Pos.CENTER);
            actions.setMinWidth(actionWidth);
            actions.setPrefWidth(actionWidth);
            row.getChildren().add(actions);
            rows.getChildren().add(row);
        }
    }

    private Button actionButton(String icon, String tooltip, String... styles) {
        Button button = new Button();
        button.setGraphic(IconUtil.create(icon));
        button.setTooltip(new Tooltip(tooltip));
        button.getStyleClass().addAll(styles);
        button.setMinWidth(40);
        button.setPrefWidth(40);
        return button;
    }

    private boolean isActive(MasterRecord record) {
        String status = record.getValue("status");
        if ("INACTIVE".equalsIgnoreCase(status) || "Inactive".equalsIgnoreCase(status)) return false;
        if ("ACTIVE".equalsIgnoreCase(status) || "Active".equalsIgnoreCase(status)) return true;
        if (!status.isEmpty()) return true;
        String active = record.getValue("is_active");
        return active.isEmpty() || "true".equalsIgnoreCase(active) || "1".equals(active)
                || "active".equalsIgnoreCase(active);
    }
}
