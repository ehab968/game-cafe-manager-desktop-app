package com.gamecafe.gamecafemanager.presentation.controller;

import com.gamecafe.gamecafemanager.domain.model.CashierReport;
import com.gamecafe.gamecafemanager.domain.model.User;
import com.gamecafe.gamecafemanager.domain.model.Station;
import com.gamecafe.gamecafemanager.domain.usecase.report.GetCashierReportUseCase;
import com.gamecafe.gamecafemanager.domain.usecase.user.GetUsersUseCase;
import com.gamecafe.gamecafemanager.domain.usecase.station.GetStationsUseCase;
import com.gamecafe.gamecafemanager.presentation.error.ApplicationErrorHandler;
import com.gamecafe.gamecafemanager.presentation.format.CashierReportFormatter;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TableCell;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/** Admin-only presentation of historical shift and collection records. */
public final class CashierReportsController {
    private final GetCashierReportUseCase useCase;
    private final GetUsersUseCase users;
    private final GetStationsUseCase stationsUseCase;
    private final ApplicationErrorHandler errors;
    private final CashierReportFormatter formatter=new CashierReportFormatter();
    private final ComboBox<User> cashier = new ComboBox<>();
    private final ComboBox<Long> shift = new ComboBox<>();
    private final ComboBox<Station> station = new ComboBox<>();
    private final ComboBox<String> operation = new ComboBox<>();
    private final DatePicker from = new DatePicker(LocalDate.now(CashierReportFormatter.BUSINESS_ZONE));
    private final DatePicker until = new DatePicker(LocalDate.now(CashierReportFormatter.BUSINESS_ZONE));
    private final Label total = metric("Total collected");
    private final Label gaming = metric("Net gaming");
    private final Label standalone = metric("Standalone products");
    private final Label sessionProducts = metric("Session products");
    private final Label discounts = metric("Gaming discounts");
    private final Label counts = metric("Completed sessions / sales / quantity");
    private final TableView<CashierReport.Row> sessions = table("Session");
    private final TableView<CashierReport.Row> sales = table("Product sale");
    private final TableView<CashierReport.Row> activity = table("Activity");
    private final TableView<CashierReport.Row> shifts = table("Shift");

    public CashierReportsController(GetCashierReportUseCase useCase, GetUsersUseCase users,
            GetStationsUseCase stationsUseCase,
            ApplicationErrorHandler errors) {
        this.useCase=Objects.requireNonNull(useCase);
        this.users=Objects.requireNonNull(users);
        this.stationsUseCase=Objects.requireNonNull(stationsUseCase);
        this.errors=Objects.requireNonNull(errors);
    }

    public Parent createView() {
        VBox page=new VBox(16);
        page.getStyleClass().add("page");
        Label title=new Label("Cashier Reports");
        title.getStyleClass().add("page-title");
        cashier.getItems().add(null);
        users.execute().forEach(cashier.getItems()::add);
        cashier.setConverter(new StringConverter<User>() {
            @Override public String toString(User value) {
                return value==null ? "All operators" : value.getUsername()
                        + " (" + value.getRole() + ")";
            }
            @Override public User fromString(String value) { return null; }
        });
        cashier.setValue(null);
        shift.getItems().add(null);
        shift.setConverter(new StringConverter<Long>() {
            @Override public String toString(Long value) {
                return value==null ? "All shifts" : "Shift #"+value;
            }
            @Override public Long fromString(String value) { return null; }
        });
        station.getItems().add(null);
        stationsUseCase.execute().forEach(station.getItems()::add);
        station.setConverter(new StringConverter<Station>() {
            @Override public String toString(Station value) {
                return value==null ? "All stations" : value.getName();
            }
            @Override public Station fromString(String value) { return null; }
        });
        operation.getItems().addAll("All operations","LOGIN","LOGOUT", "SESSION_STARTED",
                "SESSION_PRODUCT","CHECKOUT","PRODUCT_SALE");
        operation.setValue("All operations");
        FlowPane filters=new FlowPane(10,10);
        filters.getChildren().addAll(cashier,shift,station,operation,new Label("From"),from,
                new Label("To"),until,preset("Today",()->dates(0,0)),
                preset("Yesterday",()->dates(-1,-1)),
                preset("This week",()->{
                    from.setValue(LocalDate.now(CashierReportFormatter.BUSINESS_ZONE).with(
                            java.time.temporal.TemporalAdjusters.previousOrSame(
                                    java.time.DayOfWeek.MONDAY)));
                    until.setValue(LocalDate.now(CashierReportFormatter.BUSINESS_ZONE)); refresh();
                }),
                preset("This month",()->{
                    from.setValue(LocalDate.now(CashierReportFormatter.BUSINESS_ZONE).withDayOfMonth(1));
                    until.setValue(LocalDate.now(CashierReportFormatter.BUSINESS_ZONE)); refresh();
                }),preset("Apply",this::refresh));
        TilePane metrics=new TilePane(10,10);
        metrics.setPrefColumns(3);
        for(Label value : new Label[]{total,gaming,standalone,sessionProducts,discounts,counts}) {
            VBox card=new VBox(7,new Label(value.getUserData().toString()),value);
            card.getStyleClass().add("metric-card");
            card.setPrefWidth(210);
            metrics.getChildren().add(card);
        }
        TabPane tabs=new TabPane();
        tabs.getTabs().addAll(tab("Sessions",sessions),tab("Product Sales",sales),
                tab("Activity History",activity),tab("Shifts History",shifts));
        VBox.setVgrow(tabs,javafx.scene.layout.Priority.ALWAYS);
        page.getChildren().addAll(title,filters,metrics,tabs);
        ScrollPane scroll=new ScrollPane(page);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("page-scroll");
        refresh();
        return scroll;
    }

    private void dates(int startOffset,int endOffset) {
        from.setValue(LocalDate.now(CashierReportFormatter.BUSINESS_ZONE).plusDays(startOffset));
        until.setValue(LocalDate.now(CashierReportFormatter.BUSINESS_ZONE).plusDays(endOffset));
        refresh();
    }
    private Button preset(String text,Runnable action) {
        Button button=new Button(text); button.setOnAction(event->action.run()); return button;
    }
    private Tab tab(String title,TableView<CashierReport.Row> table) {
        Tab tab=new Tab(title,table); tab.setClosable(false); return tab;
    }
    private TableView<CashierReport.Row> table(String kind) {
        TableView<CashierReport.Row> table=new TableView<>();
        TableColumn<CashierReport.Row,String> time=new TableColumn<>("Time");
        time.setCellValueFactory(c->new ReadOnlyStringWrapper(
                formatter.dateTime(c.getValue().getTime())));
        TableColumn<CashierReport.Row,String> operator=new TableColumn<>("Cashier");
        operator.setCellValueFactory(c->new ReadOnlyStringWrapper(c.getValue().getCashier()));
        TableColumn<CashierReport.Row,String> detail=new TableColumn<>("Details");
        detail.setCellValueFactory(c->new ReadOnlyStringWrapper(
                summary(kind,c.getValue())));
        detail.setCellFactory(column -> new TableCell<CashierReport.Row,String>() {
            private final Label text=new Label();
            {
                text.getStyleClass().add("cashier-report-detail-label");
                text.setWrapText(true);
                text.prefWidthProperty().bind(column.widthProperty().subtract(18));
            }
            @Override protected void updateItem(String value,boolean empty) {
                super.updateItem(value,empty);
                text.setText(empty ? "" : value);
                setGraphic(empty ? null : text);
            }
        });
        TableColumn<CashierReport.Row,String> amount=new TableColumn<>("Amount");
        amount.setCellValueFactory(c->new ReadOnlyStringWrapper(
                formatter.money(c.getValue().getAmount())));
        table.getColumns().addAll(time,operator,detail);
        if("Session".equals(kind) || "Product sale".equals(kind)) {
            table.getColumns().add(amount);
        }
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPrefHeight(360);
        table.setRowFactory(ignored -> {
            javafx.scene.control.TableRow<CashierReport.Row> row =
                    new javafx.scene.control.TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    new CashierReportDetailsDialog().show(kind,row.getItem(),
                            table.getScene()==null ? null : table.getScene().getWindow());
                }
            });
            return row;
        });
        return table;
    }
    private Label metric(String caption) {
        Label value=new Label("—"); value.setUserData(caption);
        value.getStyleClass().add("metric-value"); value.setWrapText(true);
        return value;
    }
    private String summary(String kind,CashierReport.Row row) {
        String raw=row.getDetails();
        if("Activity".equals(kind)) {
            int divider=raw.indexOf(" · ");
            return divider<0 ? formatter.label(raw)
                    : formatter.label(raw.substring(0,divider))+raw.substring(divider);
        }
        if("Session".equals(kind)) {
            return raw.replace(" · SINGLE"," · Single").replace(" · MULTI"," · Multi");
        }
        if("Product sale".equals(kind)) {
            return raw.replace("PRICE_1","Price 1").replace("PRICE_2","Price 2");
        }
        if("Shift".equals(kind)) {
            int divider=raw.indexOf(" · ");
            return divider<0 ? formatter.label(raw)
                    : formatter.label(raw.substring(0,divider))+raw.substring(divider);
        }
        return raw;
    }
    private void refresh() {
        try {
            if(from.getValue()==null || until.getValue()==null) { return; }
            ZoneId zone=CashierReportFormatter.BUSINESS_ZONE;
            java.time.Instant start=from.getValue().atStartOfDay(zone).toInstant();
            java.time.Instant end=until.getValue().plusDays(1).atStartOfDay(zone).toInstant();
            Long operatorId=cashier.getValue()==null?null:cashier.getValue().getId();
            CashierReport available=useCase.execute(start,end,operatorId,null);
            Long selectedShift=shift.getValue();
            shift.getItems().setAll((Long)null);
            available.getShifts().forEach(row->shift.getItems().add(row.getId()));
            if(selectedShift!=null && shift.getItems().contains(selectedShift)) {
                shift.setValue(selectedShift);
            } else {
                shift.setValue(null);
            }
            Long stationId=station.getValue()==null?null:station.getValue().getId();
            String activityType="All operations".equals(operation.getValue())
                    ? null : operation.getValue();
            CashierReport report=useCase.execute(start,end,operatorId,shift.getValue(),
                    stationId,activityType);
            sessions.setItems(FXCollections.observableArrayList(report.getSessions()));
            sales.setItems(FXCollections.observableArrayList(report.getSales()));
            activity.setItems(FXCollections.observableArrayList(report.getActivities()));
            shifts.setItems(FXCollections.observableArrayList(report.getShifts()));
            total.setText(formatter.money(report.getTotal()));
            gaming.setText(formatter.money(report.getGaming()));
            standalone.setText(formatter.money(report.getStandalone()));
            sessionProducts.setText(formatter.money(report.getSessionProducts()));
            discounts.setText(formatter.money(report.getDiscounts()));
            counts.setText(report.getSessions().size()+" / "+report.getSales().size()
                    +" / "+report.getQuantity());
        } catch(RuntimeException failure) {
            errors.show(null,"Cashier report unavailable",failure);
        }
    }
}
