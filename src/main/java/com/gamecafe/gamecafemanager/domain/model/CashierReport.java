package com.gamecafe.gamecafemanager.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Collections;
import java.util.Objects;

/** Historical operator activity and collected revenue for one report period. */
public final class CashierReport {
    /** Typed historical values; the presentation layer chooses their display format. */
    public static final class Field {
        private final String label;
        private final Object value;
        public Field(String label, Object value) {
            this.label=Objects.requireNonNull(label);
            this.value=value;
        }
        public String getLabel() { return label; }
        public Object getValue() { return value; }
    }
    public static final class Section {
        private final String title;
        private final List<Field> fields;
        public Section(String title, List<Field> fields) {
            this.title=Objects.requireNonNull(title);
            this.fields=Collections.unmodifiableList(Objects.requireNonNull(fields));
        }
        public String getTitle() { return title; }
        public List<Field> getFields() { return fields; }
    }
    public static final class ProductLine {
        private final String name, priceOption, addedBy;
        private final BigDecimal unitPrice, subtotal;
        private final long quantity;
        public ProductLine(String name, String priceOption, BigDecimal unitPrice,
                long quantity, BigDecimal subtotal, String addedBy) {
            this.name=name; this.priceOption=priceOption; this.unitPrice=unitPrice;
            this.quantity=quantity; this.subtotal=subtotal; this.addedBy=addedBy;
        }
        public String getName() { return name; }
        public String getPriceOption() { return priceOption; }
        public BigDecimal getUnitPrice() { return unitPrice; }
        public long getQuantity() { return quantity; }
        public BigDecimal getSubtotal() { return subtotal; }
        public String getAddedBy() { return addedBy; }
    }
    public static final class Row {
        private final long id;
        private final Instant time;
        private final String cashier;
        private final String details;
        private final BigDecimal amount;
        private final List<Section> sections;
        private final List<ProductLine> products;
        public Row(long id, Instant time, String cashier, String details, BigDecimal amount) {
            this(id,time,cashier,details,amount,Collections.emptyList(),Collections.emptyList());
        }
        public Row(long id, Instant time, String cashier, String details, BigDecimal amount,
                List<Section> sections, List<ProductLine> products) {
            this.id=id; this.time=time; this.cashier=cashier;
            this.details=details; this.amount=amount;
            this.sections=Collections.unmodifiableList(Objects.requireNonNull(sections));
            this.products=Collections.unmodifiableList(Objects.requireNonNull(products));
        }
        public long getId() { return id; }
        public Instant getTime() { return time; }
        public String getCashier() { return cashier; }
        public String getDetails() { return details; }
        public BigDecimal getAmount() { return amount; }
        public List<Section> getSections() { return sections; }
        public List<ProductLine> getProducts() { return products; }
    }

    private final List<Row> sessions, sales, activities, shifts;
    private final BigDecimal gaming, sessionProducts, standalone, discounts;
    private final long quantity;
    public CashierReport(List<Row> sessions, List<Row> sales, List<Row> activities,
            List<Row> shifts, BigDecimal gaming, BigDecimal sessionProducts,
            BigDecimal standalone, BigDecimal discounts, long quantity) {
        this.sessions=sessions; this.sales=sales; this.activities=activities; this.shifts=shifts;
        this.gaming=gaming; this.sessionProducts=sessionProducts;
        this.standalone=standalone; this.discounts=discounts; this.quantity=quantity;
    }
    public List<Row> getSessions() { return sessions; }
    public List<Row> getSales() { return sales; }
    public List<Row> getActivities() { return activities; }
    public List<Row> getShifts() { return shifts; }
    public BigDecimal getGaming() { return gaming; }
    public BigDecimal getSessionProducts() { return sessionProducts; }
    public BigDecimal getStandalone() { return standalone; }
    public BigDecimal getDiscounts() { return discounts; }
    public BigDecimal getTotal() { return gaming.add(sessionProducts).add(standalone); }
    public long getQuantity() { return quantity; }
}
