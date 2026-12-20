package in.tdb.warehouse.product;

public final class ProductRules {

    public static final String SKU_PATTERN = "\\s*[A-Za-z0-9][A-Za-z0-9-]{0,39}\\s*";
    public static final String SKU_MESSAGE = "must be 1-40 letters, digits or '-'";

    private ProductRules() {
    }
}
