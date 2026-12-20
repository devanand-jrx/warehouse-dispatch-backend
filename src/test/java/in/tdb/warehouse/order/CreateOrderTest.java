package in.tdb.warehouse.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import in.tdb.warehouse.support.IntegrationTest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class CreateOrderTest extends IntegrationTest {

    @Test
    void fourAt125AndTwoAt75GiveOrderValue650() {
        String widget = createProduct("125.00", 50);
        String gadget = createProduct("75.00", 50);

        ResponseEntity<JsonNode> response = createOrder(uniqueReference(), "Kochi",
                List.of(line(widget, 4), line(gadget, 2)));

        assertThat(response.getStatusCode()).as("%s", response.getBody()).isEqualTo(HttpStatus.CREATED);
        JsonNode order = response.getBody();
        assertThat(order.get("status").asText()).isEqualTo("PENDING");
        assertThat(money(order.get("orderValue"))).isEqualByComparingTo("650.00");
        assertThat(money(order.get("items").get(0).get("lineValue"))).isEqualByComparingTo("500.00");
        assertThat(money(order.get("items").get(1).get("lineValue"))).isEqualByComparingTo("150.00");
    }

    @Test
    void orderWithUnknownSkuIsRejectedAndNothingIsSaved() {
        String known = createProduct("10.00", 5);
        String reference = uniqueReference();

        ResponseEntity<JsonNode> response = createOrder(reference, "Kochi",
                List.of(line(known, 1), line("NO-SUCH-SKU", 1)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(response.getBody().get("code").asText()).isEqualTo("PRODUCT_NOT_FOUND");
        assertThat(response.getBody().get("message").asText()).contains("NO-SUCH-SKU");
        assertThat(ordersFor(reference)).isZero();
    }

    @Test
    void orderWithInactiveProductIsRejected() {
        String sku = uniqueSku();
        post("/api/products", productBody(sku, "10.00", 5, false));

        ResponseEntity<JsonNode> response = createOrder(uniqueReference(), "Kochi", List.of(line(sku, 1)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(response.getBody().get("code").asText()).isEqualTo("PRODUCT_INACTIVE");
    }

    @Test
    void sameSkuTwiceInOneOrderIsRejectedEvenWithDifferentCase() {
        String sku = createProduct("10.00", 5);

        ResponseEntity<JsonNode> response = createOrder(uniqueReference(), "Kochi",
                List.of(line(sku, 1), line(sku.toLowerCase(), 2)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().get("code").asText()).isEqualTo("DUPLICATE_SKU");
    }

    @Test
    void zeroQuantityAndMissingLinesAreValidationErrors() {
        String sku = createProduct("10.00", 5);

        ResponseEntity<JsonNode> zero = createOrder(uniqueReference(), "Kochi", List.of(line(sku, 0)));
        ResponseEntity<JsonNode> empty = createOrder(uniqueReference(), "Kochi", List.of());

        assertThat(zero.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(zero.getBody().get("code").asText()).isEqualTo("VALIDATION_FAILED");
        assertThat(zero.getBody().get("fieldErrors").get(0).get("field").asText()).isEqualTo("items[0].quantity");
        assertThat(empty.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(empty.getBody().get("fieldErrors").get(0).get("field").asText()).isEqualTo("items");
    }

    @Test
    void orderKeepsUnitPriceFromCreationTimeAfterPriceChange() {
        String sku = createProduct("125.00", 10);
        long orderId = createOrderId(sku, 2);
        long productId = jdbc.queryForObject("select id from product where sku = ?", Long.class, sku);

        put("/api/products/" + productId, Map.of("name", "Renamed", "unitPrice", 999, "onHand", 10, "active", true));

        JsonNode order = get("/api/dispatch-orders/" + orderId).getBody();
        assertThat(money(order.get("items").get(0).get("unitPrice"))).isEqualByComparingTo("125.00");
        assertThat(money(order.get("orderValue"))).isEqualByComparingTo("250.00");
    }

    @Test
    void creatingPendingOrderDoesNotTouchStock() {
        String sku = createProduct("10.00", 3);

        createOrderId(sku, 5);

        assertThat(jdbc.queryForObject("select on_hand from product where sku = ?", Integer.class, sku)).isEqualTo(3);
    }

    @Test
    void getReturnsOrderWithItemsAndStatusAndUnknownIdIs404() {
        String sku = createProduct("12.50", 3);
        long orderId = createOrderId(sku, 2);

        JsonNode order = get("/api/dispatch-orders/" + orderId).getBody();
        ResponseEntity<JsonNode> missing = get("/api/dispatch-orders/999999");

        assertThat(order.get("status").asText()).isEqualTo("PENDING");
        assertThat(order.get("items").get(0).get("sku").asText()).isEqualTo(sku);
        assertThat(order.get("items").get(0).get("quantity").asInt()).isEqualTo(2);
        assertThat(money(order.get("orderValue"))).isEqualByComparingTo("25.00");
        assertThat(missing.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    private int ordersFor(String reference) {
        return jdbc.queryForObject("select count(*) from dispatch_order where customer_reference = ?",
                Integer.class, reference);
    }
}
