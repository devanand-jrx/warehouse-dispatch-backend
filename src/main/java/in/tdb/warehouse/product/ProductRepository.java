package in.tdb.warehouse.product;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ProductRepository extends JpaRepository<Product, Long> {

    boolean existsBySku(String sku);

    List<Product> findBySkuIn(Collection<String> skus);

    @Query("select p from Product p where p.id > :afterId and (:active is null or p.active = :active) order by p.id")
    List<Product> findPageAfter(long afterId, Boolean active, Limit limit);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    Optional<Product> lockById(long id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Product p set p.reserved = p.reserved + :quantity
            where p.id = :id and p.active = true and p.onHand - p.reserved >= :quantity
            """)
    int reserveIfAvailable(long id, int quantity);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Product p set p.reserved = p.reserved - :quantity where p.id = :id and p.reserved >= :quantity")
    int releaseReserved(long id, int quantity);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Product p set p.onHand = p.onHand - :quantity, p.reserved = p.reserved - :quantity
            where p.id = :id and p.reserved >= :quantity
            """)
    int removeShippedStock(long id, int quantity);
}
