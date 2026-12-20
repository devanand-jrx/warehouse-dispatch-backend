package in.tdb.warehouse.order;

import java.time.LocalDate;

public record OrderSearch(OrderStatus status, String destination, String customerReference, LocalDate from,
                          LocalDate to, OrderSearchCursor after, int size) {
}
