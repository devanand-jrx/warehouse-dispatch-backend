package in.tdb.warehouse.order;

import in.tdb.warehouse.common.ApiException;
import in.tdb.warehouse.product.Product;
import in.tdb.warehouse.product.ProductRepository;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToIntBiFunction;
import org.springframework.stereotype.Component;

@Component
public class StockReservation {

    private final ProductRepository productRepository;

    public StockReservation(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public void reserveAllOrThrow(List<DispatchOrderItem> items) {
        for (DispatchOrderItem line : inProductIdOrder(items)) {
            long productId = line.getProduct().getId();
            if (productRepository.reserveIfAvailable(productId, line.getQuantity()) == 0) {
                throw whyNotReserved(productId, line);
            }
        }
    }

    public void releaseAll(long orderId, List<DispatchOrderItem> items) {
        applyToEveryLine(orderId, items, productRepository::releaseReserved);
    }

    public void removeShippedStock(long orderId, List<DispatchOrderItem> items) {
        applyToEveryLine(orderId, items, productRepository::removeShippedStock);
    }

    private static void applyToEveryLine(long orderId, List<DispatchOrderItem> items,
                                         ToIntBiFunction<Long, Integer> stockUpdate) {
        for (DispatchOrderItem line : inProductIdOrder(items)) {
            if (stockUpdate.applyAsInt(line.getProduct().getId(), line.getQuantity()) == 0) {
                throw new IllegalStateException("Reserved stock for " + line.getSku()
                        + " is below the quantity held by order " + orderId);
            }
        }
    }

    private static List<DispatchOrderItem> inProductIdOrder(List<DispatchOrderItem> items) {
        return items.stream().sorted(Comparator.comparing(item -> item.getProduct().getId())).toList();
    }

    private ApiException whyNotReserved(long productId, DispatchOrderItem line) {
        Product product = productRepository.findById(productId).orElseThrow();
        if (!product.isActive()) {
            return ApiException.conflict("PRODUCT_INACTIVE", "Product " + line.getSku() + " is inactive");
        }
        return ApiException.conflict("INSUFFICIENT_STOCK", "Not enough stock for " + line.getSku()
                + ": requested " + line.getQuantity() + ", available " + product.getAvailable());
    }
}
