package in.tdb.warehouse.product;

import in.tdb.warehouse.common.ApiException;
import java.util.List;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {

    private static final String UNIQUE_SKU_CONSTRAINT = "uq_product_sku";

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Transactional
    public ProductResponse create(CreateProductRequest request) {
        String sku = Product.normalizeSku(request.sku());
        if (productRepository.existsBySku(sku)) {
            throw skuTaken(sku);
        }
        Product product = new Product(sku, request.name(), request.unitPrice(), request.onHand(),
                request.activeOrDefault());
        try {
            return ProductResponse.from(productRepository.saveAndFlush(product));
        } catch (DataIntegrityViolationException ex) {
            if (violatesUniqueSku(ex)) {
                throw skuTaken(sku);
            }
            throw ex;
        }
    }

    private static ApiException skuTaken(String sku) {
        return ApiException.conflict("SKU_TAKEN", "SKU " + sku + " already exists");
    }

    private static boolean violatesUniqueSku(DataIntegrityViolationException ex) {
        String cause = String.valueOf(ex.getMostSpecificCause().getMessage()).toLowerCase(Locale.ROOT);
        return cause.contains(UNIQUE_SKU_CONSTRAINT);
    }

    @Transactional
    public ProductResponse update(long id, UpdateProductRequest request) {
        Product product = productRepository.lockById(id).orElseThrow(() -> ApiException.notFound("Product", id));
        if (request.onHand() < product.getReserved()) {
            throw ApiException.conflict("STOCK_BELOW_RESERVED", "On-hand stock for " + product.getSku()
                    + " cannot go below its reserved stock of " + product.getReserved());
        }
        product.update(request.name(), request.unitPrice(), request.onHand(), request.active());
        return ProductResponse.from(productRepository.saveAndFlush(product));
    }

    @Transactional(readOnly = true)
    public ProductResponse get(long id) {
        return ProductResponse.from(find(id));
    }

    @Transactional(readOnly = true)
    public ProductPage list(Boolean active, long afterId, int size) {
        List<Product> rows = productRepository.findPageAfter(afterId, active, Limit.of(size + 1));
        boolean hasMore = rows.size() > size;
        List<Product> page = hasMore ? rows.subList(0, size) : rows;
        Long nextAfterId = hasMore ? page.get(page.size() - 1).getId() : null;
        return new ProductPage(page.stream().map(ProductResponse::from).toList(), nextAfterId);
    }

    private Product find(long id) {
        return productRepository.findById(id).orElseThrow(() -> ApiException.notFound("Product", id));
    }
}
