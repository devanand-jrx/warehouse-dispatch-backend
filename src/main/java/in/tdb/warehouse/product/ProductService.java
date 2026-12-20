package in.tdb.warehouse.product;

import in.tdb.warehouse.common.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Transactional
    public ProductResponse create(CreateProductRequest request) {
        String sku = Product.normalizeSku(request.sku());
        if (productRepository.existsBySku(sku)) {
            throw ApiException.conflict("SKU_TAKEN", "SKU " + sku + " already exists");
        }
        Product product = new Product(sku, request.name(), request.unitPrice(), request.onHand(),
                request.activeOrDefault());
        return ProductResponse.from(productRepository.saveAndFlush(product));
    }

    @Transactional
    public ProductResponse update(long id, UpdateProductRequest request) {
        Product product = find(id);
        product.update(request.name(), request.unitPrice(), request.onHand(), request.active());
        return ProductResponse.from(productRepository.saveAndFlush(product));
    }

    @Transactional(readOnly = true)
    public ProductResponse get(long id) {
        return ProductResponse.from(find(id));
    }

    private Product find(long id) {
        return productRepository.findById(id).orElseThrow(() -> ApiException.notFound("Product", id));
    }
}
