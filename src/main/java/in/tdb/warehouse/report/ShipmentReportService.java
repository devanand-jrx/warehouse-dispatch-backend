package in.tdb.warehouse.report;

import in.tdb.warehouse.order.OrderStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ShipmentReportService {

    private final ShipmentQueries shipmentQueries;
    private final ZoneId businessZone;

    public ShipmentReportService(ShipmentQueries shipmentQueries, ZoneId businessZone) {
        this.shipmentQueries = shipmentQueries;
        this.businessZone = businessZone;
    }

    @Transactional(readOnly = true)
    public ShipmentReport forDate(LocalDate date) {
        Instant startOfDay = date.atStartOfDay(businessZone).toInstant();
        Instant startOfNextDay = date.plusDays(1).atStartOfDay(businessZone).toInstant();
        return ShipmentReport.of(date, shipmentQueries.shippedBySku(startOfDay, startOfNextDay, OrderStatus.SHIPPED));
    }
}
