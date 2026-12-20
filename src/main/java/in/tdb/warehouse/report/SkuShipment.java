package in.tdb.warehouse.report;

import java.math.BigDecimal;

public record SkuShipment(String sku, long quantity, BigDecimal value) {
}
