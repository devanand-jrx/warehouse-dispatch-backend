package in.tdb.warehouse.product;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import in.tdb.warehouse.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class ProductListTest extends IntegrationTest {

    @Test
    void walkingPagesByIdReturnsEveryProductOnceInIdOrder() {
        List<Long> created = createProducts(5, true);
        long beforeFirst = created.get(0) - 1;

        List<Long> seen = new ArrayList<>();
        String path = "/api/products?size=2&afterId=" + beforeFirst;
        int pages = 0;
        while (path != null) {
            JsonNode page = get(path).getBody();
            page.get("items").forEach(item -> seen.add(item.get("id").asLong()));
            JsonNode next = page.get("nextAfterId");
            path = next.isNull() ? null : "/api/products?size=2&afterId=" + next.asLong();
            pages++;
        }

        assertThat(seen).containsExactlyElementsOf(created);
        assertThat(pages).isEqualTo(3);
    }

    @Test
    void activeFilterReturnsOnlyProductsWithThatFlag() {
        List<Long> active = createProducts(2, true);
        List<Long> inactive = createProducts(2, false);
        long beforeFirst = active.get(0) - 1;

        JsonNode onlyActive = get("/api/products?active=true&afterId=" + beforeFirst).getBody();
        JsonNode onlyInactive = get("/api/products?active=false&afterId=" + beforeFirst).getBody();

        assertThat(ids(onlyActive)).containsExactlyElementsOf(active);
        assertThat(ids(onlyInactive)).containsExactlyElementsOf(inactive);
        assertThat(onlyActive.get("items").get(0).get("available").asInt()).isEqualTo(10);
    }

    @Test
    void pageSizeOutsideOneToHundredIsRejected() {
        ResponseEntity<JsonNode> zero = get("/api/products?size=0");
        ResponseEntity<JsonNode> tooBig = get("/api/products?size=101");
        ResponseEntity<JsonNode> notABoolean = get("/api/products?active=maybe");

        assertThat(zero.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(zero.getBody().get("code").asText()).isEqualTo("VALIDATION_FAILED");
        assertThat(tooBig.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(notABoolean.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(notABoolean.getBody().get("code").asText()).isEqualTo("MALFORMED_REQUEST");
    }

    private List<Long> createProducts(int count, boolean active) {
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            ids.add(post("/api/products", productBody(uniqueSku(), "10.00", 10, active)).getBody().get("id").asLong());
        }
        return ids;
    }

    private static List<Long> ids(JsonNode page) {
        List<Long> ids = new ArrayList<>();
        page.get("items").forEach(item -> ids.add(item.get("id").asLong()));
        return ids;
    }
}
