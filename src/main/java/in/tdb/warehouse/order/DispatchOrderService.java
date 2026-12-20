package in.tdb.warehouse.order;

import in.tdb.warehouse.common.ApiException;
import in.tdb.warehouse.product.Product;
import in.tdb.warehouse.product.ProductRepository;
import java.time.Clock;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DispatchOrderService {

    private final DispatchOrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final Clock clock;

    public DispatchOrderService(DispatchOrderRepository orderRepository, ProductRepository productRepository,
                                Clock clock) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.clock = clock;
    }

    @Transactional
    public OrderResponse create(CreateOrderRequest request) {
        List<String> requestedSkus = request.items().stream().map(line -> Product.normalizeSku(line.sku())).toList();
        Set<String> distinctSkus = new LinkedHashSet<>(requestedSkus);
        if (distinctSkus.size() < requestedSkus.size()) {
            throw ApiException.badRequest("DUPLICATE_SKU", "Each SKU may appear only once in an order");
        }
        Map<String, Product> productsBySku = productRepository.findBySkuIn(distinctSkus).stream()
                .collect(Collectors.toMap(Product::getSku, Function.identity()));
        rejectUnknownOrInactive(distinctSkus, productsBySku);

        DispatchOrder order = new DispatchOrder(request.customerReference().trim(), request.destination().trim(),
                clock.instant());
        for (int i = 0; i < requestedSkus.size(); i++) {
            order.addItem(productsBySku.get(requestedSkus.get(i)), request.items().get(i).quantity());
        }
        return OrderResponse.from(orderRepository.saveAndFlush(order));
    }

    @Transactional(readOnly = true)
    public OrderResponse get(long id) {
        return OrderResponse.from(orderRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Dispatch order", id)));
    }

    private static void rejectUnknownOrInactive(Set<String> skus, Map<String, Product> productsBySku) {
        List<String> unknown = skus.stream().filter(sku -> !productsBySku.containsKey(sku)).sorted().toList();
        if (!unknown.isEmpty()) {
            throw ApiException.unprocessable("PRODUCT_NOT_FOUND", "Unknown SKU: " + String.join(", ", unknown));
        }
        List<String> inactive = skus.stream().filter(sku -> !productsBySku.get(sku).isActive()).sorted().toList();
        if (!inactive.isEmpty()) {
            throw ApiException.unprocessable("PRODUCT_INACTIVE", "Inactive SKU: " + String.join(", ", inactive));
        }
    }
}
