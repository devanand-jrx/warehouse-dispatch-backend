package in.tdb.warehouse.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import in.tdb.warehouse.support.IntegrationTest;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class OrderSearchTest extends IntegrationTest {

    private static final AtomicInteger DESTINATIONS = new AtomicInteger();

    @Test
    void pendingStatusAndDestinationFilterReturnsOnlyMatchingPendingOrders() {
        String sku = createProduct("10.00", 100);
        String destination = uniqueDestination();
        long pendingHere = orderAt(sku, destination, uniqueReference());
        long confirmedHere = orderAt(sku, destination, uniqueReference());
        jdbc.update("update dispatch_order set status = 'CONFIRMED' where id = ?", confirmedHere);
        orderAt(sku, uniqueDestination(), uniqueReference());

        List<JsonNode> items = items("/api/dispatch-orders?status=PENDING&destination=" + destination);

        assertThat(items).extracting(i -> i.get("id").asLong()).containsExactly(pendingHere);
        assertThat(items).allSatisfy(i -> {
            assertThat(i.get("status").asText()).isEqualTo("PENDING");
            assertThat(i.get("destination").asText()).isEqualTo(destination);
        });
    }

    @Test
    void adjacentPagesHaveNoRepeatedOrMissingRecords() {
        String sku = createProduct("10.00", 100);
        String destination = uniqueDestination();
        List<Long> created = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            clock.set(NOW.plusMinutes(i / 3).toInstant());
            created.add(orderAt(sku, destination, uniqueReference()));
        }

        List<Long> seen = new ArrayList<>();
        String cursor = null;
        int pages = 0;
        do {
            String url = "/api/dispatch-orders?size=3&destination=" + destination + (cursor == null ? "" : "&cursor=" + cursor);
            JsonNode page = get(url).getBody();
            page.get("items").forEach(i -> seen.add(i.get("id").asLong()));
            cursor = page.get("nextCursor").isNull() ? null : page.get("nextCursor").asText();
            pages++;
        } while (cursor != null);

        List<Long> newestFirst = new ArrayList<>(created);
        newestFirst.sort(Comparator.<Long>comparingInt(id -> created.indexOf(id) / 3).reversed()
                .thenComparing(Comparator.<Long>reverseOrder()));
        assertThat(pages).isEqualTo(3);
        assertThat(seen).containsExactlyElementsOf(newestFirst).doesNotHaveDuplicates();
    }

    @Test
    void dateFilterUsesIstCalendarDaysSoTwentyThreeThirtyIsThePreviousDay() {
        String sku = createProduct("10.00", 100);
        String destination = uniqueDestination();
        clock.set(OffsetDateTime.parse("2027-01-04T23:30:00+05:30").toInstant());
        long lateOnFourth = orderAt(sku, destination, uniqueReference());
        clock.set(OffsetDateTime.parse("2027-01-05T00:15:00+05:30").toInstant());
        long earlyOnFifth = orderAt(sku, destination, uniqueReference());

        List<JsonNode> fifth = items("/api/dispatch-orders?from=2027-01-05&to=2027-01-05&destination=" + destination);
        List<JsonNode> fourth = items("/api/dispatch-orders?to=2027-01-04&destination=" + destination);

        assertThat(fifth).extracting(i -> i.get("id").asLong()).containsExactly(earlyOnFifth);
        assertThat(fourth).extracting(i -> i.get("id").asLong()).containsExactly(lateOnFourth);
    }

    @Test
    void exactIstMidnightBelongsToTheNewDayAndTheLastMicrosecondToTheOldOne() {
        String sku = createProduct("10.00", 100);
        String destination = uniqueDestination();
        clock.set(OffsetDateTime.parse("2027-01-05T23:59:59.999999+05:30").toInstant());
        long lastMicroOfFifth = orderAt(sku, destination, uniqueReference());
        clock.set(OffsetDateTime.parse("2027-01-06T00:00:00+05:30").toInstant());
        long midnightOfSixth = orderAt(sku, destination, uniqueReference());

        List<JsonNode> fifth = items("/api/dispatch-orders?from=2027-01-05&to=2027-01-05&destination=" + destination);
        List<JsonNode> sixth = items("/api/dispatch-orders?from=2027-01-06&to=2027-01-06&destination=" + destination);

        assertThat(fifth).extracting(i -> i.get("id").asLong()).containsExactly(lastMicroOfFifth);
        assertThat(sixth).extracting(i -> i.get("id").asLong()).containsExactly(midnightOfSixth);
    }

    @Test
    void customerReferenceSearchIsExactNotPrefix() {
        String sku = createProduct("10.00", 100);
        String reference = uniqueReference();
        long exact = orderAt(sku, "Kochi", reference);
        orderAt(sku, "Kochi", reference + "0");

        List<JsonNode> items = items("/api/dispatch-orders?customerReference=" + reference);

        assertThat(items).extracting(i -> i.get("id").asLong()).containsExactly(exact);
    }

    @Test
    void invalidRangeCursorSizeAndStatusAreRejected() {
        assertThat(code("/api/dispatch-orders?from=2027-01-06&to=2027-01-05")).isEqualTo("INVALID_DATE_RANGE");
        assertThat(code("/api/dispatch-orders?cursor=not-a-cursor")).isEqualTo("INVALID_CURSOR");
        assertThat(code("/api/dispatch-orders?size=0")).isEqualTo("VALIDATION_FAILED");
        assertThat(code("/api/dispatch-orders?status=LOST")).isEqualTo("MALFORMED_REQUEST");
    }

    @Test
    void statusAndDestinationSearchUsesTheCompositeIndex() {
        String plan = explain("SELECT id FROM dispatch_order WHERE status = 'PENDING' AND destination = 'Kochi' "
                + "ORDER BY created_at DESC, id DESC LIMIT 21");

        assertThat(plan).containsIgnoringCase("idx_dispatch_order_status_destination_created_id");
    }

    @Test
    void customerReferenceSearchUsesItsIndex() {
        String plan = explain("SELECT id FROM dispatch_order WHERE customer_reference = 'CUST-1' "
                + "ORDER BY created_at DESC, id DESC LIMIT 21");

        assertThat(plan).containsIgnoringCase("idx_dispatch_order_customer_ref_created_id");
    }

    private static String uniqueDestination() {
        return "Depot-" + DESTINATIONS.incrementAndGet();
    }

    private long orderAt(String sku, String destination, String reference) {
        ResponseEntity<JsonNode> response = createOrder(reference, destination, List.of(line(sku, 1)));
        assertThat(response.getStatusCode()).as("%s", response.getBody()).isEqualTo(HttpStatus.CREATED);
        return response.getBody().get("id").asLong();
    }

    private List<JsonNode> items(String url) {
        ResponseEntity<JsonNode> response = get(url);
        assertThat(response.getStatusCode()).as("%s", response.getBody()).isEqualTo(HttpStatus.OK);
        List<JsonNode> items = new ArrayList<>();
        response.getBody().get("items").forEach(items::add);
        return items;
    }

    private String code(String url) {
        ResponseEntity<JsonNode> response = get(url);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        return response.getBody().get("code").asText();
    }

    private String explain(String sql) {
        return jdbc.queryForObject("EXPLAIN " + sql, String.class);
    }
}
