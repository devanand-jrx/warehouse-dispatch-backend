package in.tdb.warehouse.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ShipmentReport(LocalDate date, List<SkuShipment> lines, long totalQuantity, BigDecimal totalValue) {

    static ShipmentReport of(LocalDate date, List<SkuShipment> lines) {
        long totalQuantity = lines.stream().mapToLong(SkuShipment::quantity).sum();
        BigDecimal totalValue = lines.stream().map(SkuShipment::value).reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2);
        return new ShipmentReport(date, lines, totalQuantity, totalValue);
    }
}
