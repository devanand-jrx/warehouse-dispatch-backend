package in.tdb.warehouse.product;

import java.math.BigDecimal;

public record ProductResponse(long id, String sku, String name, BigDecimal unitPrice, int onHand, int reserved,
                              int available, boolean active) {

    static ProductResponse from(Product product) {
        return new ProductResponse(product.getId(), product.getSku(), product.getName(), product.getUnitPrice(),
                product.getOnHand(), product.getReserved(), product.getAvailable(), product.isActive());
    }
}
