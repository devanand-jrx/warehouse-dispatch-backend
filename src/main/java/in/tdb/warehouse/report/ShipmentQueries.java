package in.tdb.warehouse.report;

import in.tdb.warehouse.order.DispatchOrderItem;
import in.tdb.warehouse.order.OrderStatus;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ShipmentQueries extends JpaRepository<DispatchOrderItem, Long> {

    @Query("""
            select new in.tdb.warehouse.report.SkuShipment(i.sku, sum(i.quantity), sum(i.lineValue))
            from DispatchOrderItem i join i.order o
            where o.status = :shipped and o.shippedAt >= :from and o.shippedAt < :to
            group by i.sku
            order by i.sku
            """)
    List<SkuShipment> shippedBySku(Instant from, Instant to, OrderStatus shipped);
}
