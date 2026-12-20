package in.tdb.warehouse.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderPage(List<Summary> items, String nextCursor) {

    public record Summary(long id, String customerReference, String destination, OrderStatus status,
                          BigDecimal orderValue, Instant createdAt) {

        static Summary from(DispatchOrder order) {
            return new Summary(order.getId(), order.getCustomerReference(), order.getDestination(),
                    order.getStatus(), order.getOrderValue(), order.getCreatedAt());
        }
    }
}
