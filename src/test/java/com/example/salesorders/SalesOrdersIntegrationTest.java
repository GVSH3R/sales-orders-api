package com.example.salesorders;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMetrics
@ActiveProfiles("test")
class SalesOrdersIntegrationTest {

  private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

  @LocalServerPort private int port;
  @Autowired private Clock clock;

  private String fullAccessToken;

  @BeforeEach
  void setUp() {
    fullAccessToken =
        requestToken(
            """
            { "username": "test-user" }
            """);
  }

  @Test
  void shouldExposeHealthProbesAndPrometheusMetrics() {
    api().when().get("/actuator/health/liveness").then().statusCode(200);
    api().when().get("/actuator/health/readiness").then().statusCode(200);
    api().when().get("/actuator/prometheus").then().statusCode(200);
  }

  @Test
  void shouldCapPageSizeAtConfiguredMaximum() {
    authenticatedApi()
        .queryParam("size", 5000)
        .when()
        .get("/api/items")
        .then()
        .statusCode(200)
        .body("size", equalTo(100));
  }

  @Test
  void shouldReturnSameOrderWhenIdempotencyKeyIsRetried() {
    String body =
        """
        {
          "customerName": "Retry Customer",
          "items": [
            { "name": "Mouse inalambrico", "price": 250.00, "quantity": 2 }
          ]
        }
        """;

    Number firstId =
        authenticatedApi()
            .header("Idempotency-Key", "order-retry-test-1")
            .contentType(ContentType.JSON)
            .body(body)
            .when()
            .post("/api/orders")
            .then()
            .statusCode(201)
            .extract()
            .path("id");

    authenticatedApi()
        .header("Idempotency-Key", "order-retry-test-1")
        .contentType(ContentType.JSON)
        .body(body)
        .when()
        .post("/api/orders")
        .then()
        .statusCode(201)
        .body("id", equalTo(firstId.intValue()));
  }

  @Test
  void shouldRejectUnauthenticatedAndInsufficientScopeRequests() {
    api().when().get("/api/orders").then().statusCode(401);

    String readOnlyToken =
        requestToken(
            """
            {
              "username": "readonly-user",
              "scopes": ["items.read", "orders.read"]
            }
            """);

    api()
        .auth()
        .oauth2(readOnlyToken)
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "name": "Unauthorized Item",
              "price": 100.00
            }
            """)
        .when()
        .post("/api/items")
        .then()
        .statusCode(403);
  }

  @Test
  void shouldPreserveOriginalPriceOnExistingOrderWhenCatalogPriceChanges() {
    String today = LocalDate.now(clock).format(DATE_FORMAT);

    Number itemId =
        authenticatedApi()
            .contentType(ContentType.JSON)
            .body(
                """
                {
                  "name": "Audifonos Studio",
                  "price": 1000.00
                }
                """)
            .when()
            .post("/api/items")
            .then()
            .statusCode(201)
            .body("price", equalTo(1000.0f))
            .extract()
            .path("id");

    String orderBeforePromoBody =
        "{\"customerName\":\"Ana Lopez\","
            + "\"items\":[{\"itemId\":"
            + itemId
            + ",\"quantity\":2}]}";

    Number orderBeforePromoId =
        authenticatedApi()
            .contentType(ContentType.JSON)
            .body(orderBeforePromoBody)
            .when()
            .post("/api/orders")
            .then()
            .statusCode(201)
            .body("createdAt", equalTo(today))
            .body("cancelledAt", nullValue())
            .body("customerName", equalTo("Ana Lopez"))
            .body("items[0].name", equalTo("Audifonos Studio"))
            .body("items[0].price", equalTo(1000.0f))
            .body("items[0].quantity", equalTo(2))
            .body("subtotal", equalTo(2000.0f))
            .body("iva", equalTo(320.0f))
            .body("total", equalTo(2320.0f))
            .extract()
            .path("id");

    authenticatedApi()
        .contentType(ContentType.JSON)
        .body(
            """
            { "price": 750.00 }
            """)
        .when()
        .patch("/api/items/{id}", itemId)
        .then()
        .statusCode(200)
        .body("price", equalTo(750.0f));

    authenticatedApi()
        .when()
        .get("/api/orders/{id}", orderBeforePromoId)
        .then()
        .statusCode(200)
        .body("items[0].price", equalTo(1000.0f))
        .body("subtotal", equalTo(2000.0f))
        .body("iva", equalTo(320.0f))
        .body("total", equalTo(2320.0f));

    String orderAfterPromoBody =
        "{\"customerName\":\"Carlos Perez\","
            + "\"items\":[{\"itemId\":"
            + itemId
            + ",\"quantity\":1}]}";

    authenticatedApi()
        .contentType(ContentType.JSON)
        .body(orderAfterPromoBody)
        .when()
        .post("/api/orders")
        .then()
        .statusCode(201)
        .body("items[0].price", equalTo(750.0f))
        .body("subtotal", equalTo(750.0f))
        .body("iva", equalTo(120.0f))
        .body("total", equalTo(870.0f));
  }

  @Test
  void shouldCancelOrderAndFilterByDateRangesWithPagination() {
    String today = LocalDate.now(clock).format(DATE_FORMAT);

    Number orderId =
        authenticatedApi()
            .contentType(ContentType.JSON)
            .body(
                """
                {
                  "customerName": "Maria Gomez",
                  "items": [
                    { "name": "Silla Ergonomica", "price": 5000.00, "quantity": 1 }
                  ]
                }
                """)
            .when()
            .post("/api/orders")
            .then()
            .statusCode(201)
            .extract()
            .path("id");

    authenticatedApi()
        .when()
        .post("/api/orders/{id}/cancel", orderId)
        .then()
        .statusCode(200)
        .body("id", equalTo(orderId.intValue()))
        .body("cancelledAt", equalTo(today));

    authenticatedApi()
        .when()
        .post("/api/orders/{id}/cancel", orderId)
        .then()
        .statusCode(409)
        .body("title", notNullValue());

    authenticatedApi()
        .queryParam("createdFrom", today)
        .queryParam("createdTo", today)
        .queryParam("cancelledFrom", today)
        .queryParam("cancelledTo", today)
        .queryParam("page", 0)
        .queryParam("size", 20)
        .when()
        .get("/api/orders")
        .then()
        .statusCode(200)
        .body("page", equalTo(0))
        .body("size", equalTo(20))
        .body("totalElements", greaterThanOrEqualTo(1))
        .body("content.id", hasItem(orderId.intValue()));
  }

  @Test
  void shouldRejectInvalidInputsPriceTamperingAndTypeMismatches() {
    authenticatedApi()
        .when()
        .get("/api/orders/999999")
        .then()
        .statusCode(404)
        .body("title", equalTo("Resource not found"));

    authenticatedApi()
        .when()
        .get("/api/orders/abc")
        .then()
        .statusCode(400)
        .body("title", equalTo("Invalid parameter"))
        .body("detail", not(containsString("dd/MM/yyyy")));

    authenticatedApi()
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "customerName": "",
              "items": []
            }
            """)
        .when()
        .post("/api/orders")
        .then()
        .statusCode(400)
        .body("title", equalTo("Validation error"));

    authenticatedApi()
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "customerName": "Intento Tampering",
              "items": [
                { "itemId": 1, "price": 0.01, "quantity": 1 }
              ]
            }
            """)
        .when()
        .post("/api/orders")
        .then()
        .statusCode(400)
        .body("title", equalTo("Invalid request"));

    authenticatedApi()
        .contentType(ContentType.JSON)
        .body(
            """
            { "name": "   " }
            """)
        .when()
        .patch("/api/items/1")
        .then()
        .statusCode(400)
        .body("title", equalTo("Validation error"));

    authenticatedApi()
        .queryParam("createdFrom", "31/12/2026")
        .queryParam("createdTo", "01/01/2026")
        .when()
        .get("/api/orders")
        .then()
        .statusCode(400)
        .body("title", equalTo("Invalid request"));

    authenticatedApi()
        .contentType(ContentType.JSON)
        .body("{ invalid json")
        .when()
        .post("/api/orders")
        .then()
        .statusCode(400)
        .body("title", equalTo("Invalid JSON"));
  }

  private RequestSpecification api() {
    return given().port(port);
  }

  private RequestSpecification authenticatedApi() {
    return api().auth().oauth2(fullAccessToken);
  }

  private String requestToken(String payload) {
    return api()
        .contentType(ContentType.JSON)
        .body(payload)
        .when()
        .post("/api/auth/token")
        .then()
        .statusCode(200)
        .extract()
        .path("accessToken");
  }
}
