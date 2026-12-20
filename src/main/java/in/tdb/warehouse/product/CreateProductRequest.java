package in.tdb.warehouse.product;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record CreateProductRequest(
        @NotNull @Pattern(regexp = ProductRules.SKU_PATTERN, message = ProductRules.SKU_MESSAGE) String sku,
        @NotBlank @Size(max = 200) String name,
        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal unitPrice,
        @NotNull @PositiveOrZero Integer onHand,
        Boolean active) {

    public boolean activeOrDefault() {
        return active == null || active;
    }
}
