package in.tdb.warehouse.support;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntFunction;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(IntegrationTest.ClockConfig.class)
public abstract class IntegrationTest {

    protected static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    protected static final OffsetDateTime NOW = OffsetDateTime.parse("2027-01-05T10:00:00+05:30");

    private static final AtomicInteger SKUS = new AtomicInteger();
    private static final AtomicInteger REFERENCES = new AtomicInteger();

    @Autowired
    protected TestRestTemplate http;

    @Autowired
    protected MutableClock clock;

    @Autowired
    protected JdbcTemplate jdbc;

    @TestConfiguration
    static class ClockConfig {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock(NOW.toInstant(), IST);
        }
    }

    @BeforeEach
    void resetClock() {
        clock.set(NOW.toInstant());
    }

    protected ResponseEntity<JsonNode> post(String path, Object body) {
        return http.postForEntity(path, body, JsonNode.class);
    }

    protected ResponseEntity<JsonNode> put(String path, Object body) {
        return http.exchange(path, HttpMethod.PUT, new HttpEntity<>(body), JsonNode.class);
    }

    protected ResponseEntity<JsonNode> get(String path) {
        return http.exchange(path, HttpMethod.GET, null, JsonNode.class);
    }

    protected static String uniqueSku() {
        return "SKU-" + SKUS.incrementAndGet();
    }

    protected static String uniqueReference() {
        return "CUST-" + REFERENCES.incrementAndGet();
    }

    protected static Map<String, Object> productBody(String sku, String unitPrice, int onHand, boolean active) {
        Map<String, Object> body = new HashMap<>();
        body.put("sku", sku);
        body.put("name", "Product " + sku);
        body.put("unitPrice", new BigDecimal(unitPrice));
        body.put("onHand", onHand);
        body.put("active", active);
        return body;
    }

    protected String createProduct(String unitPrice, int onHand) {
        String sku = uniqueSku();
        ResponseEntity<JsonNode> response = post("/api/products", productBody(sku, unitPrice, onHand, true));
        assertThat(response.getStatusCode()).as("%s", response.getBody()).isEqualTo(HttpStatus.CREATED);
        return sku;
    }

    protected static Map<String, Object> line(String sku, int quantity) {
        return Map.of("sku", sku, "quantity", quantity);
    }

    protected static Map<String, Object> orderBody(String customerReference, String destination,
                                                   List<Map<String, Object>> items) {
        Map<String, Object> body = new HashMap<>();
        body.put("customerReference", customerReference);
        body.put("destination", destination);
        body.put("items", items);
        return body;
    }

    protected ResponseEntity<JsonNode> createOrder(String customerReference, String destination,
                                                   List<Map<String, Object>> items) {
        return post("/api/dispatch-orders", orderBody(customerReference, destination, items));
    }

    protected long createOrderId(String sku, int quantity) {
        ResponseEntity<JsonNode> response = createOrder(uniqueReference(), "Kochi", List.of(line(sku, quantity)));
        assertThat(response.getStatusCode()).as("%s", response.getBody()).isEqualTo(HttpStatus.CREATED);
        return response.getBody().get("id").asLong();
    }

    protected ResponseEntity<JsonNode> action(long orderId, String action) {
        return post("/api/dispatch-orders/" + orderId + "/" + action, null);
    }

    protected long confirmedOrder(String sku, int quantity) {
        long orderId = createOrderId(sku, quantity);
        ResponseEntity<JsonNode> confirmed = action(orderId, "confirm");
        assertThat(confirmed.getStatusCode()).as("%s", confirmed.getBody()).isEqualTo(HttpStatus.OK);
        return orderId;
    }

    protected int onHand(String sku) {
        return jdbc.queryForObject("select on_hand from product where sku = ?", Integer.class, sku);
    }

    protected int reserved(String sku) {
        return jdbc.queryForObject("select reserved from product where sku = ?", Integer.class, sku);
    }

    protected List<ResponseEntity<JsonNode>> simultaneously(int requests, IntFunction<ResponseEntity<JsonNode>> call)
            throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(requests);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<ResponseEntity<JsonNode>>> futures = new ArrayList<>();
            for (int i = 0; i < requests; i++) {
                int n = i;
                futures.add(pool.submit(() -> {
                    start.await();
                    return call.apply(n);
                }));
            }
            start.countDown();
            List<ResponseEntity<JsonNode>> responses = new ArrayList<>();
            for (Future<ResponseEntity<JsonNode>> f : futures) {
                responses.add(f.get(30, TimeUnit.SECONDS));
            }
            return responses;
        } finally {
            pool.shutdownNow();
        }
    }

    protected static BigDecimal money(JsonNode node) {
        return new BigDecimal(node.asText());
    }
}
