package com.gamecafe.gamecafemanager.presentation.controller;

import com.gamecafe.gamecafemanager.domain.model.CashierReport;
import com.gamecafe.gamecafemanager.presentation.format.CashierReportFormatter;
import com.gamecafe.gamecafemanager.presentation.style.UiStyles;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

/** Read-only detail view over persisted report snapshots. */
public final class CashierReportDetailsDialog {
    private final CashierReportFormatter formatter=new CashierReportFormatter();

    public void show(String title, CashierReport.Row row, Window owner) {
        Dialog<Void> dialog=new Dialog<>();
        UiStyles.apply(dialog.getDialogPane());
        dialog.setTitle(title + " details");
        dialog.setHeaderText(title + " #" + row.getId());
        dialog.setResizable(true);
        if(owner!=null) { dialog.initOwner(owner); }
        VBox content=new VBox(16);
        content.setPadding(new Insets(18));
        content.setFillWidth(true);
        for(CashierReport.Section section : row.getSections()) {
            content.getChildren().add(section(section));
            if("Cashier information".equals(section.getTitle()) && !row.getProducts().isEmpty()) {
                content.getChildren().add(products(row));
            }
        }
        if(row.getSections().isEmpty()) {
            content.getChildren().add(section(new CashierReport.Section(title,
                    java.util.List.of(new CashierReport.Field("Details",row.getDetails())))));
        }
        ScrollPane scroll=new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportWidth(720);
        scroll.setPrefViewportHeight(530);
        dialog.getDialogPane().setContent(scroll);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.showAndWait();
    }

    private VBox section(CashierReport.Section section) {
        Label heading=new Label(section.getTitle());
        heading.getStyleClass().add("section-title");
        GridPane grid=new GridPane();
        grid.setHgap(22);
        grid.setVgap(10);
        ColumnConstraints labels=new ColumnConstraints(190);
        ColumnConstraints values=new ColumnConstraints();
        values.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(labels,values);
        int index=0;
        for(CashierReport.Field field:section.getFields()) {
            Label caption=new Label(field.getLabel());
            caption.getStyleClass().add("metric-label");
            boolean enumField="Status".equals(field.getLabel())
                    || "Mode".equals(field.getLabel())
                    || "Price option".equals(field.getLabel())
                    || "Operation".equals(field.getLabel());
            Label value=new Label(enumField && field.getValue() instanceof String
                    ? formatter.label((String)field.getValue())
                    : formatter.value(field.getValue()));
            value.setWrapText(true);
            value.setMaxWidth(Double.MAX_VALUE);
            if("Final total".equals(field.getLabel())) {
                value.getStyleClass().add("metric-value");
            }
            grid.add(caption,0,index);
            grid.add(value,1,index++);
        }
        VBox card=new VBox(12,heading,grid);
        card.getStyleClass().add("section-card");
        card.setPadding(new Insets(16));
        return card;
    }

    private VBox products(CashierReport.Row row) {
        TableView<CashierReport.ProductLine> table=new TableView<>(
                FXCollections.observableArrayList(row.getProducts()));
        table.setEditable(false);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.getColumns().addAll(column("Product",CashierReport.ProductLine::getName),
                column("Price option",p->formatter.label(p.getPriceOption())),
                column("Unit price",p->formatter.money(p.getUnitPrice())),
                column("Quantity",p->Long.toString(p.getQuantity())),
                column("Subtotal",p->formatter.money(p.getSubtotal())),
                column("Added by",CashierReport.ProductLine::getAddedBy));
        table.setPrefHeight(Math.min(280,58+row.getProducts().size()*31));
        VBox card=new VBox(12,new Label("Session products"),table);
        card.getStyleClass().add("section-card");
        card.setPadding(new Insets(16));
        return card;
    }

    private TableColumn<CashierReport.ProductLine,String> column(String title,
            java.util.function.Function<CashierReport.ProductLine,String> value) {
        TableColumn<CashierReport.ProductLine,String> column=new TableColumn<>(title);
        column.setCellValueFactory(cell->new ReadOnlyStringWrapper(value.apply(cell.getValue())));
        return column;
    }
}
