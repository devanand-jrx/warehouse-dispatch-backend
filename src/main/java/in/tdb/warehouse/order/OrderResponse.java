package in.tdb.warehouse.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(long id, String customerReference, String destination, OrderStatus status,
                            BigDecimal orderValue, Instant createdAt, Instant shippedAt,
                            Instant cancelledAt, List<Line> items) {

    public record Line(String sku, BigDecimal unitPrice, int quantity, BigDecimal lineValue) {
    }

    static OrderResponse from(DispatchOrder order) {
        List<Line> lines = order.getItems().stream()
                .map(i -> new Line(i.getSku(), i.getUnitPrice(), i.getQuantity(), i.getLineValue()))
                .toList();
        return new OrderResponse(order.getId(), order.getCustomerReference(), order.getDestination(),
                order.getStatus(), order.getOrderValue(), order.getCreatedAt(), order.getShippedAt(),
                order.getCancelledAt(), lines);
    }
}
