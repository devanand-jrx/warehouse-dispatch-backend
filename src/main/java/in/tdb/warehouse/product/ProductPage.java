package in.tdb.warehouse.product;

import java.util.List;

public record ProductPage(List<ProductResponse> items, Long nextAfterId) {
}
