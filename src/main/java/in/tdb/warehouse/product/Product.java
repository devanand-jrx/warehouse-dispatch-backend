package in.tdb.warehouse.product;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.Locale;

@Entity
@Table(name = "product")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private String sku;

    @Column(nullable = false)
    private String name;

    @Column(name = "unit_price", nullable = false)
    private BigDecimal unitPrice;

    @Column(name = "on_hand", nullable = false)
    private int onHand;

    @Column(nullable = false, insertable = false, updatable = false)
    private int reserved;

    @Column(nullable = false)
    private boolean active;

    protected Product() {
    }

    public Product(String sku, String name, BigDecimal unitPrice, int onHand, boolean active) {
        this.sku = sku;
        update(name, unitPrice, onHand, active);
    }

    public void update(String name, BigDecimal unitPrice, int onHand, boolean active) {
        this.name = name.trim();
        this.unitPrice = unitPrice;
        this.onHand = onHand;
        this.active = active;
    }

    public static String normalizeSku(String sku) {
        return sku.trim().toUpperCase(Locale.ROOT);
    }

    public Long getId() {
        return id;
    }

    public String getSku() {
        return sku;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public int getOnHand() {
        return onHand;
    }

    public int getReserved() {
        return reserved;
    }

    public int getAvailable() {
        return onHand - reserved;
    }

    public boolean isActive() {
        return active;
    }
}
