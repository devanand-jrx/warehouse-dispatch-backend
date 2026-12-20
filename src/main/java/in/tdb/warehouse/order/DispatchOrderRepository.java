package in.tdb.warehouse.order;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface DispatchOrderRepository extends JpaRepository<DispatchOrder, Long> {

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update DispatchOrder o set o.status = :to where o.id = :id and o.status = :from")
    int changeStatus(long id, OrderStatus from, OrderStatus to);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update DispatchOrder o set o.status = :shipped, o.shippedAt = :at
            where o.id = :id and o.status = :confirmed
            """)
    int markShipped(long id, Instant at, OrderStatus confirmed, OrderStatus shipped);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from DispatchOrder o where o.id = :id")
    Optional<DispatchOrder> lockById(long id);
}
