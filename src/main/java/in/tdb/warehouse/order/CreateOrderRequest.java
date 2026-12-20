package in.tdb.warehouse.order;

import in.tdb.warehouse.product.ProductRules;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateOrderRequest(
        @NotBlank @Size(max = 200) String destination,
        @NotBlank @Size(max = 64) String customerReference,
        @NotEmpty @Size(max = 50) List<@NotNull @Valid Line> items) {

    public record Line(
            @NotNull @Pattern(regexp = ProductRules.SKU_PATTERN, message = ProductRules.SKU_MESSAGE) String sku,
            @NotNull @Positive @Max(10_000) Integer quantity) {
    }
}
