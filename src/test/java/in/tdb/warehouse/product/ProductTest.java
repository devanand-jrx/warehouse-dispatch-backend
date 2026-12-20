package in.tdb.warehouse.product;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import in.tdb.warehouse.support.IntegrationTest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class ProductTest extends IntegrationTest {

    @Test
    void createdProductIsStoredWithUpperCaseSkuAndActiveByDefault() {
        String sku = uniqueSku().toLowerCase();
        Map<String, Object> body = productBody(sku, "125.00", 10, true);
        body.remove("active");

        ResponseEntity<JsonNode> response = post("/api/products", body);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody().get("sku").asText()).isEqualTo(sku.toUpperCase());
        assertThat(response.getBody().get("active").asBoolean()).isTrue();
        assertThat(get("/api/products/" + response.getBody().get("id").asLong()).getBody().get("onHand").asInt())
                .isEqualTo(10);
    }

    @Test
    void duplicateSkuInAnyCaseIsRejected() {
        String sku = createProduct("10.00", 1);

        ResponseEntity<JsonNode> response = post("/api/products", productBody(sku.toLowerCase(), "11.00", 1, true));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().get("code").asText()).isEqualTo("SKU_TAKEN");
    }

    @Test
    void simultaneousCreatesOfOneSkuGiveOneProductAndSkuTakenForTheRest() throws Exception {
        String sku = uniqueSku();

        List<ResponseEntity<JsonNode>> responses = simultaneously(10,
                n -> post("/api/products", productBody(n % 2 == 0 ? sku : sku.toLowerCase(), "10.00", 1, true)));

        assertThat(responses).filteredOn(r -> r.getStatusCode() == HttpStatus.CREATED).hasSize(1);
        assertThat(responses).filteredOn(r -> r.getStatusCode() != HttpStatus.CREATED)
                .hasSize(9)
                .allSatisfy(r -> {
                    assertThat(r.getStatusCode()).as("%s", r.getBody()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(r.getBody().get("code").asText()).isEqualTo("SKU_TAKEN");
                });
        assertThat(jdbc.queryForObject("select count(*) from product where sku = ?", Integer.class, sku)).isEqualTo(1);
    }

    @Test
    void priceWithThreeDecimalsOrNegativeStockIsRejected() {
        ResponseEntity<JsonNode> price = post("/api/products", productBody(uniqueSku(), "1.005", 1, true));
        ResponseEntity<JsonNode> stock = post("/api/products", productBody(uniqueSku(), "1.00", -1, true));

        assertThat(price.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(price.getBody().get("fieldErrors").get(0).get("field").asText()).isEqualTo("unitPrice");
        assertThat(stock.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(stock.getBody().get("fieldErrors").get(0).get("field").asText()).isEqualTo("onHand");
    }

    @Test
    void updateChangesFieldsAndUnknownProductIs404() {
        long id = post("/api/products", productBody(uniqueSku(), "10.00", 1, true)).getBody().get("id").asLong();

        ResponseEntity<JsonNode> updated = put("/api/products/" + id,
                Map.of("name", "Box", "unitPrice", "20.50", "onHand", 7, "active", false));
        ResponseEntity<JsonNode> missing = put("/api/products/999999",
                Map.of("name", "Box", "unitPrice", "20.50", "onHand", 7, "active", false));

        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(money(updated.getBody().get("unitPrice"))).isEqualByComparingTo("20.50");
        assertThat(updated.getBody().get("onHand").asInt()).isEqualTo(7);
        assertThat(updated.getBody().get("active").asBoolean()).isFalse();
        assertThat(missing.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
