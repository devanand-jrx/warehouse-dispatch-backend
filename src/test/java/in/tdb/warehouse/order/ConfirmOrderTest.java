package in.tdb.warehouse.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import in.tdb.warehouse.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class ConfirmOrderTest extends IntegrationTest {

    @Test
    void withTenOnHandAndSevenReservedConfirmingFourFailsAndThreeSucceeds() {
        String sku = createProduct("10.00", 10);
        assertThat(confirm(createOrderId(sku, 7)).getStatusCode()).isEqualTo(HttpStatus.OK);
        long orderForFour = createOrderId(sku, 4);
        long orderForThree = createOrderId(sku, 3);

        ResponseEntity<JsonNode> four = confirm(orderForFour);
        ResponseEntity<JsonNode> three = confirm(orderForThree);

        assertThat(four.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(four.getBody().get("code").asText()).isEqualTo("INSUFFICIENT_STOCK");
        assertThat(status(orderForFour)).isEqualTo("PENDING");
        assertThat(three.getStatusCode()).as("%s", three.getBody()).isEqualTo(HttpStatus.OK);
        assertThat(three.getBody().get("status").asText()).isEqualTo("CONFIRMED");
        assertThat(reserved(sku)).isEqualTo(10);
        assertThat(onHand(sku)).isEqualTo(10);
    }

    @Test
    void twentyConcurrentOneUnitConfirmsAgainstFiveAvailableGiveExactlyFive() throws Exception {
        String sku = createProduct("10.00", 5);
        List<Long> orders = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            orders.add(createOrderId(sku, 1));
        }

        List<ResponseEntity<JsonNode>> responses = simultaneously(20, n -> confirm(orders.get(n)));

        assertThat(responses).allSatisfy(r -> assertThat(r.getStatusCode()).as("%s", r.getBody())
                .isIn(HttpStatus.OK, HttpStatus.CONFLICT));
        assertThat(responses).filteredOn(r -> r.getStatusCode() == HttpStatus.OK).hasSize(5);
        assertThat(responses).filteredOn(r -> r.getStatusCode() == HttpStatus.CONFLICT)
                .hasSize(15)
                .allSatisfy(r -> assertThat(r.getBody().get("code").asText()).isEqualTo("INSUFFICIENT_STOCK"));
        assertThat(reserved(sku)).isEqualTo(5);
        assertThat(confirmedCount(orders)).isEqualTo(5);
    }

    @Test
    void orderShortOnOneLineReservesNothingForItsOtherLines() {
        String plenty = createProduct("10.00", 50);
        String scarce = createProduct("10.00", 1);
        long orderId = createOrder(uniqueReference(), "Kochi", List.of(line(plenty, 5), line(scarce, 2)))
                .getBody().get("id").asLong();

        ResponseEntity<JsonNode> response = confirm(orderId);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().get("message").asText()).contains(scarce);
        assertThat(reserved(plenty)).isZero();
        assertThat(reserved(scarce)).isZero();
        assertThat(status(orderId)).isEqualTo("PENDING");
    }

    @Test
    void confirmingTheSameOrderTwiceOrConcurrentlyReservesOnce() throws Exception {
        String sku = createProduct("10.00", 100);
        long once = createOrderId(sku, 3);
        confirm(once);
        ResponseEntity<JsonNode> again = confirm(once);
        long raced = createOrderId(sku, 4);

        List<ResponseEntity<JsonNode>> responses = simultaneously(10, n -> confirm(raced));

        assertThat(again.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(again.getBody().get("code").asText()).isEqualTo("ORDER_NOT_PENDING");
        assertThat(responses).filteredOn(r -> r.getStatusCode() == HttpStatus.OK).hasSize(1);
        assertThat(responses).filteredOn(r -> r.getStatusCode() == HttpStatus.CONFLICT).hasSize(9);
        assertThat(reserved(sku)).isEqualTo(7);
    }

    @Test
    void productDeactivatedAfterOrderingCannotBeConfirmedAndUnknownOrderIs404() {
        String sku = createProduct("10.00", 10);
        long orderId = createOrderId(sku, 1);
        put("/api/products/" + productId(sku), Map.of("name", "Old", "unitPrice", 10, "onHand", 10, "active", false));

        ResponseEntity<JsonNode> response = confirm(orderId);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().get("code").asText()).isEqualTo("PRODUCT_INACTIVE");
        assertThat(confirm(999_999).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void onHandCannotBeEditedBelowReservedStock() {
        String sku = createProduct("10.00", 10);
        confirm(createOrderId(sku, 6));

        ResponseEntity<JsonNode> below = put("/api/products/" + productId(sku),
                Map.of("name", "Box", "unitPrice", 10, "onHand", 5, "active", true));
        ResponseEntity<JsonNode> equal = put("/api/products/" + productId(sku),
                Map.of("name", "Box", "unitPrice", 10, "onHand", 6, "active", true));

        assertThat(below.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(below.getBody().get("code").asText()).isEqualTo("STOCK_BELOW_RESERVED");
        assertThat(equal.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(equal.getBody().get("available").asInt()).isZero();
    }

    private ResponseEntity<JsonNode> confirm(long orderId) {
        return post("/api/dispatch-orders/" + orderId + "/confirm", null);
    }

    private long productId(String sku) {
        return jdbc.queryForObject("select id from product where sku = ?", Long.class, sku);
    }

    private int reserved(String sku) {
        return jdbc.queryForObject("select reserved from product where sku = ?", Integer.class, sku);
    }

    private int onHand(String sku) {
        return jdbc.queryForObject("select on_hand from product where sku = ?", Integer.class, sku);
    }

    private String status(long orderId) {
        return jdbc.queryForObject("select status from dispatch_order where id = ?", String.class, orderId);
    }

    private int confirmedCount(List<Long> orderIds) {
        return (int) orderIds.stream().filter(id -> status(id).equals("CONFIRMED")).count();
    }
}
