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
    private final OrderSearchQuery orderSearchQuery;
    private final Clock clock;

    public DispatchOrderService(DispatchOrderRepository orderRepository, ProductRepository productRepository,
                                OrderSearchQuery orderSearchQuery, Clock clock) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.orderSearchQuery = orderSearchQuery;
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

    @Transactional(readOnly = true)
    public OrderPage search(OrderSearch search) {
        if (search.from() != null && search.to() != null && search.from().isAfter(search.to())) {
            throw ApiException.badRequest("INVALID_DATE_RANGE", "from must be on or before to");
        }
        List<DispatchOrder> rows = orderSearchQuery.findPagePlusOne(search);
        boolean hasMore = rows.size() > search.size();
        List<DispatchOrder> page = hasMore ? rows.subList(0, search.size()) : rows;
        String nextCursor = null;
        if (hasMore) {
            DispatchOrder last = page.get(page.size() - 1);
            nextCursor = new OrderSearchCursor(last.getCreatedAt(), last.getId()).encode();
        }
        return new OrderPage(page.stream().map(OrderPage.Summary::from).toList(), nextCursor);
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
