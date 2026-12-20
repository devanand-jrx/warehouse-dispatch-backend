package in.tdb.warehouse.report;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import in.tdb.warehouse.support.IntegrationTest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class ShipmentReportTest extends IntegrationTest {

    private static final AtomicInteger REPORT_DAYS = new AtomicInteger();

    @Test
    void shipmentAtQuarterPastMidnightIstIsOnThatDateAndTotalEqualsSumBySku() {
        LocalDate day = uniqueReportDay();
        String widget = createProduct("125.00", 100);
        String gadget = createProduct("75.50", 100);
        long early = createOrder(uniqueReference(), "Kochi", List.of(line(widget, 4), line(gadget, 2)))
                .getBody().get("id").asLong();
        long later = confirmedOrder(widget, 1);
        long dayBefore = confirmedOrder(gadget, 3);
        action(early, "confirm");

        shipAt(early, day.atTime(0, 15));
        shipAt(later, day.atTime(18, 0));
        shipAt(dayBefore, day.minusDays(1).atTime(23, 45));

        JsonNode report = report(day);

        assertThat(report.get("lines")).hasSize(2);
        assertLine(report.get("lines").get(0), widget, 5, "625.00");
        assertLine(report.get("lines").get(1), gadget, 2, "151.00");
        assertThat(report.get("totalQuantity").asLong()).isEqualTo(7);
        assertThat(money(report.get("totalValue"))).isEqualByComparingTo("776.00");
        BigDecimal sumOfLines = money(report.get("lines").get(0).get("value")).add(money(report.get("lines").get(1).get("value")));
        assertThat(money(report.get("totalValue"))).isEqualByComparingTo(sumOfLines);
    }

    @Test
    void reportUsesPricesStoredOnOrdersAndIgnoresUnshippedOrders() {
        LocalDate day = uniqueReportDay();
        String sku = createProduct("19.99", 100);
        long shipped = confirmedOrder(sku, 3);
        long cancelled = confirmedOrder(sku, 2);
        confirmedOrder(sku, 1);
        action(cancelled, "cancel");
        put("/api/products/" + productId(sku), Map.of("name", "Repriced", "unitPrice", 50, "onHand", 100, "active", true));

        shipAt(shipped, day.atTime(10, 0));

        JsonNode report = report(day);
        assertThat(report.get("lines")).hasSize(1);
        assertLine(report.get("lines").get(0), sku, 3, "59.97");
        assertThat(money(report.get("totalValue"))).isEqualByComparingTo("59.97");
    }

    @Test
    void dayWithoutShipmentsHasNoLinesAndZeroTotalAndMissingDateIs400() {
        JsonNode empty = report(uniqueReportDay());
        ResponseEntity<JsonNode> missing = get("/api/reports/shipments");

        assertThat(empty.get("lines")).isEmpty();
        assertThat(empty.get("totalQuantity").asLong()).isZero();
        assertThat(money(empty.get("totalValue"))).isEqualByComparingTo("0.00");
        assertThat(missing.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    private static LocalDate uniqueReportDay() {
        return LocalDate.parse("2030-01-01").plusDays(2L * REPORT_DAYS.incrementAndGet());
    }

    private void shipAt(long orderId, LocalDateTime istTime) {
        clock.set(istTime.atZone(IST).toInstant());
        ResponseEntity<JsonNode> shipped = action(orderId, "ship");
        assertThat(shipped.getStatusCode()).as("%s", shipped.getBody()).isEqualTo(HttpStatus.OK);
    }

    private JsonNode report(LocalDate day) {
        ResponseEntity<JsonNode> response = get("/api/reports/shipments?date=" + day);
        assertThat(response.getStatusCode()).as("%s", response.getBody()).isEqualTo(HttpStatus.OK);
        return response.getBody();
    }

    private long productId(String sku) {
        return jdbc.queryForObject("select id from product where sku = ?", Long.class, sku);
    }

    private static void assertLine(JsonNode line, String sku, long quantity, String value) {
        assertThat(line.get("sku").asText()).isEqualTo(sku);
        assertThat(line.get("quantity").asLong()).isEqualTo(quantity);
        assertThat(money(line.get("value"))).isEqualByComparingTo(value);
    }
}
