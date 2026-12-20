package in.tdb.warehouse.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import in.tdb.warehouse.support.IntegrationTest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class ShipAndCancelTest extends IntegrationTest {

    @Test
    void shippingOrderForThreeWithTenOnHandAndThreeReservedLeavesSevenOnHandAndZeroReserved() {
        String sku = createProduct("10.00", 10);
        long orderId = confirmedOrder(sku, 3);
        assertThat(reserved(sku)).isEqualTo(3);

        ResponseEntity<JsonNode> shipped = action(orderId, "ship");

        assertThat(shipped.getStatusCode()).as("%s", shipped.getBody()).isEqualTo(HttpStatus.OK);
        assertThat(shipped.getBody().get("status").asText()).isEqualTo("SHIPPED");
        assertThat(shipped.getBody().get("shippedAt").asText()).isEqualTo("2027-01-05T04:30:00Z");
        assertThat(onHand(sku)).isEqualTo(7);
        assertThat(reserved(sku)).isZero();
    }

    @Test
    void cancellingConfirmedOrderFreesStockWithoutReducingOnHand() {
        String sku = createProduct("10.00", 10);
        long orderId = confirmedOrder(sku, 4);

        ResponseEntity<JsonNode> cancelled = action(orderId, "cancel");

        assertThat(cancelled.getStatusCode()).as("%s", cancelled.getBody()).isEqualTo(HttpStatus.OK);
        assertThat(cancelled.getBody().get("status").asText()).isEqualTo("CANCELLED");
        assertThat(reserved(sku)).isZero();
        assertThat(onHand(sku)).isEqualTo(10);
        assertThat(action(confirmedOrder(sku, 10), "confirm").getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void orderShipsExactlyOnceEvenWhenShippedConcurrently() throws Exception {
        String sku = createProduct("10.00", 10);
        long orderId = confirmedOrder(sku, 3);

        List<ResponseEntity<JsonNode>> responses = simultaneously(10, n -> action(orderId, "ship"));
        ResponseEntity<JsonNode> again = action(orderId, "ship");

        assertThat(responses).filteredOn(r -> r.getStatusCode() == HttpStatus.OK).hasSize(1);
        assertThat(responses).filteredOn(r -> r.getStatusCode() == HttpStatus.CONFLICT).hasSize(9);
        assertThat(again.getBody().get("code").asText()).isEqualTo("ORDER_NOT_CONFIRMED");
        assertThat(onHand(sku)).isEqualTo(7);
        assertThat(reserved(sku)).isZero();
    }

    @Test
    void pendingOrderCannotShipAndCancelsWithoutTouchingStock() {
        String sku = createProduct("10.00", 10);
        long orderId = createOrderId(sku, 2);

        ResponseEntity<JsonNode> ship = action(orderId, "ship");
        ResponseEntity<JsonNode> cancel = action(orderId, "cancel");

        assertThat(ship.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(ship.getBody().get("code").asText()).isEqualTo("ORDER_NOT_CONFIRMED");
        assertThat(cancel.getBody().get("status").asText()).isEqualTo("CANCELLED");
        assertThat(onHand(sku)).isEqualTo(10);
        assertThat(reserved(sku)).isZero();
        assertThat(action(orderId, "confirm").getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void shippedOrderCannotBeCancelled() {
        String sku = createProduct("10.00", 10);
        long orderId = confirmedOrder(sku, 2);
        action(orderId, "ship");

        ResponseEntity<JsonNode> cancel = action(orderId, "cancel");

        assertThat(cancel.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(cancel.getBody().get("code").asText()).isEqualTo("ORDER_SHIPPED");
        assertThat(onHand(sku)).isEqualTo(8);
    }

    @Test
    void repeatedOrConcurrentCancelReleasesTheReservationOnce() throws Exception {
        String sku = createProduct("10.00", 10);
        confirmedOrder(sku, 5);
        long orderId = confirmedOrder(sku, 4);

        List<ResponseEntity<JsonNode>> responses = simultaneously(10, n -> action(orderId, "cancel"));
        ResponseEntity<JsonNode> again = action(orderId, "cancel");

        assertThat(responses).allSatisfy(r -> assertThat(r.getStatusCode()).as("%s", r.getBody()).isEqualTo(HttpStatus.OK));
        assertThat(again.getBody().get("status").asText()).isEqualTo("CANCELLED");
        assertThat(reserved(sku)).isEqualTo(5);
        assertThat(onHand(sku)).isEqualTo(10);
    }

    @Test
    void racingShipAndCancelLeaveExactlyOneOutcomeWithConsistentStock() throws Exception {
        for (int round = 0; round < 10; round++) {
            String sku = createProduct("10.00", 10);
            long orderId = confirmedOrder(sku, 3);

            List<ResponseEntity<JsonNode>> responses = simultaneously(2, n -> action(orderId, n == 0 ? "ship" : "cancel"));

            assertThat(responses).filteredOn(r -> r.getStatusCode() == HttpStatus.OK).as("%s", responses).hasSize(1);
            assertThat(responses).filteredOn(r -> r.getStatusCode() != HttpStatus.OK).singleElement()
                    .satisfies(loser -> {
                        assertThat(loser.getStatusCode()).as("%s", loser.getBody()).isEqualTo(HttpStatus.CONFLICT);
                        assertThat(loser.getBody().get("code").asText()).isIn("ORDER_SHIPPED", "ORDER_NOT_CONFIRMED");
                    });
            assertThat(reserved(sku)).isZero();
            String status = jdbc.queryForObject("select status from dispatch_order where id = ?", String.class, orderId);
            assertThat(onHand(sku)).as("order ended %s", status).isEqualTo(status.equals("SHIPPED") ? 7 : 10);
        }
    }

    @Test
    void unknownOrderIs404ForShipAndCancel() {
        assertThat(action(999_999, "ship").getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(action(999_999, "cancel").getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
