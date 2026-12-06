package com.logitrack;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:tc:postgresql:17.6-alpine:///logitrack_test",
        "spring.datasource.driver-class-name=org.testcontainers.jdbc.ContainerDatabaseDriver",
        "spring.datasource.username=test", "spring.datasource.password=test"
})
class FretesApiTests {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    private HttpClient client;
    private String veiculo;
    private String motorista;

    @BeforeEach
    void setup() throws Exception {
        jdbc.execute("TRUNCATE logitrack.frete, logitrack.veiculo, logitrack.motorista");
        client = HttpClient.newHttpClient();
        var v = call("POST", "/api/veiculos", """
                {"placa":" abc1d23 ","modelo":" Caminhão "}
                """);
        assertThat(v.statusCode()).isEqualTo(201);
        veiculo = field(v, "id");
        var m = call("POST", "/api/motoristas", "{\"nome\":\"Motorista Demo\"}");
        assertThat(m.statusCode()).isEqualTo(201);
        motorista = field(m, "id");
    }
    @AfterEach void close() { client.close(); }

    @Test void createsReadsFiltersAndPaginates() throws Exception {
        var created = call("POST", "/api/fretes", body());
        assertThat(created.statusCode()).isEqualTo(201);
        String id = field(created, "id");
        assertThat(created.headers().firstValue("Location")).contains("/api/fretes/" + id);
        assertThat(field(created, "status")).isEqualTo("PLANEJADO");
        assertThat(field(created, "prazo")).isEqualTo("2026-11-01T15:00:00Z");
        assertThat(call("GET", "/api/fretes/" + id, null).body()).isEqualTo(created.body());
        assertThat(field(call("GET", "/api/veiculos/" + veiculo, null), "placa")).isEqualTo("ABC1D23");
        assertThat(call("GET", "/api/motoristas/" + motorista, null).statusCode()).isEqualTo(200);
        create();
        var page = call("GET", "/api/fretes?size=1&status=PLANEJADO&tipoCarga=CONGELADA&veiculoId=" + veiculo + "&motoristaId=" + motorista, null);
        assertThat(JsonPath.parse(page.body()).read("$.totalElements", Integer.class)).isEqualTo(2);
        assertThat(JsonPath.parse(page.body()).read("$.totalPages", Integer.class)).isEqualTo(2);
        var second = call("GET", "/api/fretes?size=1&page=1", null);
        assertThat(JsonPath.parse(page.body()).read("$.content[0].id", String.class))
                .isNotEqualTo(JsonPath.parse(second.body()).read("$.content[0].id", String.class));
        assertThat(JsonPath.parse(call("GET", "/api/fretes?status=ENTREGUE", null).body()).read("$.totalElements", Integer.class)).isZero();
        assertThat(JsonPath.parse(call("GET", "/api/fretes?page=99", null).body()).read("$.content.length()", Integer.class)).isZero();
        assertThat(call("GET", "/api/veiculos?size=1", null).statusCode()).isEqualTo(200);
        assertThat(call("GET", "/api/motoristas?size=1", null).statusCode()).isEqualTo(200);
    }
    @Test void enforcesTransitionsAndReleasesVehicleAfterDelivery() throws Exception {
        String first = create(), second = create();
        assertThat(change(first, "ENTREGUE").statusCode()).isEqualTo(409);
        assertThat(change(first, "EM_TRANSITO").statusCode()).isEqualTo(200);
        assertThat(change(first, "CANCELADO").statusCode()).isEqualTo(409);
        var conflict = change(second, "EM_TRANSITO");
        assertProblem(conflict, 409);
        assertThat(field(call("GET", "/api/fretes/" + second, null), "status")).isEqualTo("PLANEJADO");
        assertThat(change(first, "ENTREGUE").statusCode()).isEqualTo(200);
        assertThat(change(second, "EM_TRANSITO").statusCode()).isEqualTo(200);
        assertThat(change(first, "PLANEJADO").statusCode()).isEqualTo(409);
    }
    @Test void cancellationIsTerminal() throws Exception {
        String id = create();
        assertThat(change(id, "CANCELADO").statusCode()).isEqualTo(200);
        assertThat(change(id, "EM_TRANSITO").statusCode()).isEqualTo(409);
        assertThat(change(id, "CANCELADO").statusCode()).isEqualTo(409);
    }
    @Test void rejectsMissingReferencesAndUnknownResources() throws Exception {
        assertProblem(call("POST", "/api/fretes", body().replace(veiculo, UUID.randomUUID().toString())), 404);
        assertProblem(call("POST", "/api/fretes", body().replace(motorista, UUID.randomUUID().toString())), 404);
        assertProblem(call("GET", "/api/fretes/" + UUID.randomUUID(), null), 404);
        assertProblem(change(UUID.randomUUID().toString(), "EM_TRANSITO"), 404);
    }
    @Test void rejectsInvalidPayloadsParametersAndDuplicatePlates() throws Exception {
        assertProblem(call("POST", "/api/veiculos", "{\"placa\":\"ABC1D23\",\"modelo\":\"Outro\"}"), 409);
        assertProblem(call("POST", "/api/veiculos", "{\"placa\":\"invalid\",\"modelo\":\"Outro\"}"), 400);
        assertProblem(call("POST", "/api/motoristas", "{\"nome\":\"  \"}"), 400);
        assertProblem(call("POST", "/api/fretes", body().replace("1234.50", "-1")), 400);
        assertProblem(call("POST", "/api/fretes", body().replace("1234.50", "1.001")), 400);
        assertProblem(call("POST", "/api/fretes", body().replace("1234.50", "1000000000000")), 400);
        assertProblem(call("POST", "/api/fretes", body().replace("CONGELADA", "INVALIDO")), 400);
        assertProblem(call("POST", "/api/fretes", "{}"), 400);
        assertProblem(call("POST", "/api/fretes", "{invalid"), 400);
        for (String query : new String[]{"size=0", "size=101", "page=-1", "status=INVALIDO", "veiculoId=invalid"}) {
            assertProblem(call("GET", "/api/fretes?" + query, null), 400);
        }
        assertProblem(call("GET", "/api/fretes/invalid", null), 400);
        assertProblem(call("PATCH", "/api/fretes/" + create() + "/status", "{}"), 400);
    }
    @Test void concurrentFreightsCannotAllocateSameVehicle() throws Exception {
        String first = create(), second = create();
        var results = race(first, second);
        assertThat(results).containsExactlyInAnyOrder(200, 409);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM logitrack.frete WHERE status='EM_TRANSITO'", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM logitrack.frete WHERE status='PLANEJADO'", Integer.class)).isEqualTo(1);
    }
    @Test void concurrentTransitionsOfSameFreightAreSerialized() throws Exception {
        String id = create();
        assertThat(race(id, id)).containsExactlyInAnyOrder(200, 409);
    }
    private Integer[] race(String first, String second) throws Exception {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var ready = new CountDownLatch(2);
            var start = new CountDownLatch(1);
            var a = executor.submit(() -> { ready.countDown(); start.await(); return change(first, "EM_TRANSITO").statusCode(); });
            var b = executor.submit(() -> { ready.countDown(); start.await(); return change(second, "EM_TRANSITO").statusCode(); });
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            return new Integer[]{a.get(15, TimeUnit.SECONDS), b.get(15, TimeUnit.SECONDS)};
        }
    }
    private String create() throws Exception {
        var response = call("POST", "/api/fretes", body());
        assertThat(response.statusCode()).isEqualTo(201);
        return field(response, "id");
    }
    private String body() {
        return """
                {"veiculoId":"%s","motoristaId":"%s","origem":"São Paulo","destino":"Curitiba",
                 "tipoCarga":"CONGELADA","prazo":"2026-11-01T12:00:00-03:00","custoContratado":1234.50}
                """.formatted(veiculo, motorista);
    }
    private HttpResponse<String> change(String id, String status) throws Exception {
        return call("PATCH", "/api/fretes/" + id + "/status", "{\"status\":\"" + status + "\"}");
    }
    private HttpResponse<String> call(String method, String path, String body) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10)).header("Content-Type", "application/json")
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body))
                .build(), HttpResponse.BodyHandlers.ofString());
    }
    private String field(HttpResponse<String> r, String field) { return JsonPath.parse(r.body()).read("$." + field, String.class); }
    private void assertProblem(HttpResponse<String> r, int status) {
        assertThat(r.statusCode()).as(r.body()).isEqualTo(status);
        assertThat(r.headers().firstValue("Content-Type").orElse("")).contains("application/problem+json");
        assertThat(JsonPath.parse(r.body()).read("$.status", Integer.class)).isEqualTo(status);
        assertThat(r.body()).doesNotContain("jdbc:", "INSERT INTO", "UPDATE logitrack", "stackTrace");
    }
}
