package in.tdb.warehouse.order;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Repository;

@Repository
public class OrderSearchQuery {

    private final EntityManager entityManager;
    private final ZoneId businessZone;

    public OrderSearchQuery(EntityManager entityManager, ZoneId businessZone) {
        this.entityManager = entityManager;
        this.businessZone = businessZone;
    }

    public List<DispatchOrder> findPagePlusOne(OrderSearch search) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<DispatchOrder> query = cb.createQuery(DispatchOrder.class);
        Root<DispatchOrder> order = query.from(DispatchOrder.class);
        Path<Instant> createdAt = order.get("createdAt");
        Path<Long> id = order.get("id");

        List<Predicate> where = new ArrayList<>();
        if (search.status() != null) {
            where.add(cb.equal(order.get("status"), search.status()));
        }
        if (search.destination() != null) {
            where.add(cb.equal(order.get("destination"), search.destination()));
        }
        if (search.customerReference() != null) {
            where.add(cb.equal(order.get("customerReference"), search.customerReference()));
        }
        if (search.from() != null) {
            where.add(cb.greaterThanOrEqualTo(createdAt, search.from().atStartOfDay(businessZone).toInstant()));
        }
        if (search.to() != null) {
            where.add(cb.lessThan(createdAt, search.to().plusDays(1).atStartOfDay(businessZone).toInstant()));
        }
        if (search.after() != null) {
            Instant afterCreatedAt = search.after().createdAt();
            where.add(cb.or(
                    cb.lessThan(createdAt, afterCreatedAt),
                    cb.and(cb.equal(createdAt, afterCreatedAt), cb.lessThan(id, search.after().id()))));
        }

        query.select(order).where(where.toArray(Predicate[]::new)).orderBy(cb.desc(createdAt), cb.desc(id));
        return entityManager.createQuery(query).setMaxResults(search.size() + 1).getResultList();
    }
}
