package in.tdb.warehouse.order;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface DispatchOrderRepository extends JpaRepository<DispatchOrder, Long> {

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update DispatchOrder o set o.status = :to where o.id = :id and o.status = :from")
    int changeStatus(long id, OrderStatus from, OrderStatus to);
}
