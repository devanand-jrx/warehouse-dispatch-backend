package in.tdb.warehouse.order;

import in.tdb.warehouse.common.ApiException;
import in.tdb.warehouse.product.Product;
import in.tdb.warehouse.product.ProductRepository;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class StockReservation {

    private final ProductRepository productRepository;

    public StockReservation(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public void reserveAllOrThrow(List<DispatchOrderItem> items) {
        List<DispatchOrderItem> linesInProductIdOrder = items.stream()
                .sorted(Comparator.comparing(item -> item.getProduct().getId()))
                .toList();
        for (DispatchOrderItem line : linesInProductIdOrder) {
            long productId = line.getProduct().getId();
            if (productRepository.reserveIfAvailable(productId, line.getQuantity()) == 0) {
                throw whyNotReserved(productId, line);
            }
        }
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
