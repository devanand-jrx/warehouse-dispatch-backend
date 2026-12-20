package in.tdb.warehouse.order;

import in.tdb.warehouse.product.Product;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "dispatch_order")
public class DispatchOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "customer_reference", nullable = false)
    private String customerReference;

    @Column(nullable = false)
    private String destination;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false)
    private OrderStatus status;

    @Column(name = "order_value", nullable = false)
    private BigDecimal orderValue = BigDecimal.ZERO;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "shipped_at")
    private Instant shippedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<DispatchOrderItem> items = new ArrayList<>();

    protected DispatchOrder() {
    }

    public DispatchOrder(String customerReference, String destination, Instant createdAt) {
        this.customerReference = customerReference;
        this.destination = destination;
        this.status = OrderStatus.PENDING;
        this.createdAt = createdAt.truncatedTo(ChronoUnit.MICROS);
    }

    public void addItem(Product product, int quantity) {
        DispatchOrderItem item = new DispatchOrderItem(this, product, quantity);
        items.add(item);
        orderValue = orderValue.add(item.getLineValue());
    }

    void cancel(Instant at) {
        this.status = OrderStatus.CANCELLED;
        this.cancelledAt = at;
    }

    public Long getId() {
        return id;
    }

    public String getCustomerReference() {
        return customerReference;
    }

    public String getDestination() {
        return destination;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public BigDecimal getOrderValue() {
        return orderValue;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getShippedAt() {
        return shippedAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public List<DispatchOrderItem> getItems() {
        return items;
    }
}
