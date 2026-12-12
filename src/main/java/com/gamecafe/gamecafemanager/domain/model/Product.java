package com.gamecafe.gamecafemanager.domain.model;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * A sellable inventory item and its current catalog price.
 */
public final class Product {

    private final Long id;
    private final String name;
    private final BigDecimal currentPrice;
    private final BigDecimal price2;
    private final int stockQuantity;
    private final boolean enabled;

    public Product(
            Long id,
            String name,
            BigDecimal currentPrice,
            int stockQuantity,
            boolean enabled) {
        this(id, name, currentPrice, currentPrice, stockQuantity, enabled);
    }

    public Product(Long id, String name, BigDecimal price1, BigDecimal price2,
            int stockQuantity, boolean enabled) {
        this.id = id;
        this.name = Objects.requireNonNull(name, "name");
        this.currentPrice = Objects.requireNonNull(price1, "price1");
        this.price2 = Objects.requireNonNull(price2, "price2");
        this.stockQuantity = stockQuantity;
        this.enabled = enabled;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getCurrentPrice() {
        return currentPrice;
    }

    public BigDecimal getPrice1() { return currentPrice; }

    public BigDecimal getPrice2() { return price2; }

    public BigDecimal priceFor(ProductPriceOption option) {
        return Objects.requireNonNull(option, "option") == ProductPriceOption.PRICE_1
                ? currentPrice : price2;
    }

    public int getStockQuantity() {
        return stockQuantity;
    }

    public boolean isEnabled() {
        return enabled;
    }
}
