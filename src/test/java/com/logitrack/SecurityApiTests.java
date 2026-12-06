package com.logitrack;

import com.jayway.jsonpath.JsonPath;
import com.logitrack.fretes.application.FretesService;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:tc:postgresql:17.6-alpine:///logitrack_test",
        "spring.datasource.driver-class-name=org.testcontainers.jdbc.ContainerDatabaseDriver",
        "spring.datasource.username=test", "spring.datasource.password=test"
})
class SecurityApiTests {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired FretesService service;
    private SessionClient client;
    private UUID driver1, driver2, vehicle1, freight1, freight2;

    @BeforeEach void setup() {
        SecurityFixtures.clear(jdbc);
        driver1 = UUID.randomUUID(); driver2 = UUID.randomUUID(); vehicle1 = UUID.randomUUID();
        jdbc.update("INSERT INTO logitrack.motorista(id,nome) VALUES (?,?), (?,?)", driver1, "A", driver2, "B");
        jdbc.update("INSERT INTO logitrack.veiculo(id,placa,modelo) VALUES (?,?,?)", vehicle1, "ABC1D23", "Teste");
        SecurityFixtures.user(jdbc, "operador", "OPERADOR", null);
        SecurityFixtures.user(jdbc, "diretor", "DIRETOR", null);
        SecurityFixtures.user(jdbc, "motorista", "MOTORISTA", driver1);
        SecurityFixtures.user(jdbc, "motorista2", "MOTORISTA", driver2);
        freight1 = freight(driver1); freight2 = freight(driver2);
        client = new SessionClient(port);
    }
    @AfterEach void close() { client.close(); SecurityContextHolder.clearContext(); }

    @Test void anonymousAccessIs401ButHealthAndCsrfArePublic() throws Exception {
        assertThat(client.call("GET", "/api/health", null).statusCode()).isEqualTo(200);
        assertThat(client.refreshCsrf().statusCode()).isEqualTo(200);
        for (String path : new String[]{"/api/auth/me", "/api/fretes", "/api/fretes/" + freight1, "/api/veiculos", "/api/motoristas"}) {
            problem(client.call("GET", path, null), 401);
        }
        problem(client.withoutCsrf("POST", "/api/veiculos", "{}"), 401);
    }
    @Test void loginRotatesSessionAndExposesOnlySafeIdentity() throws Exception {
        client.refreshCsrf();
        String previous = client.sessionId();
        String oldToken = client.csrf();
        assertThat(client.login("operador", SecurityFixtures.PASSWORD).statusCode()).isEqualTo(204);
        assertThat(client.sessionId()).isNotBlank().isNotEqualTo(previous);
        var me = client.call("GET", "/api/auth/me", null);
        assertThat(me.statusCode()).isEqualTo(200);
        assertThat(value(me, "perfil")).isEqualTo("OPERADOR");
        assertThat(me.body()).doesNotContain("password", "hash", SecurityFixtures.PASSWORD);
        problem(client.withCsrf(oldToken, "POST", "/api/motoristas", "{\"nome\":\"Novo\"}"), 403);
        assertThat(client.call("POST", "/api/motoristas", "{\"nome\":\"Novo\"}").statusCode()).isEqualTo(201);
        assertThat(jdbc.queryForObject("SELECT password_hash FROM logitrack.usuario WHERE username='operador'", String.class))
                .isNotEqualTo(SecurityFixtures.PASSWORD).startsWith("$2");
    }
    @Test void wrongUnknownAndDisabledCredentialsAre401() throws Exception {
        problem(client.login("operador", "wrong"), 401);
        problem(client.login("unknown", SecurityFixtures.PASSWORD), 401);
        jdbc.update("UPDATE logitrack.usuario SET enabled=false WHERE username='operador'");
        problem(client.login("operador", SecurityFixtures.PASSWORD), 401);
        problem(client.call("GET", "/api/auth/me", null), 401);
    }
    @Test void motoristaSeesOnlyOwnFreightsIncludingFilteredTotals() throws Exception {
        login("motorista");
        assertThat(value(client.call("GET", "/api/auth/me", null), "motoristaId")).isEqualTo(driver1.toString());
        assertThat(client.call("GET", "/api/fretes/" + freight1, null).statusCode()).isEqualTo(200);
        problem(client.call("GET", "/api/fretes/" + freight2, null), 403);
        var page = client.call("GET", "/api/fretes?size=1", null);
        assertThat(JsonPath.parse(page.body()).read("$.totalElements", Integer.class)).isEqualTo(1);
        assertThat(JsonPath.parse(page.body()).read("$.content[0].id", String.class)).isEqualTo(freight1.toString());
        var own = client.call("GET", "/api/fretes?motoristaId=" + driver1 + "&status=PLANEJADO", null);
        assertThat(JsonPath.parse(own.body()).read("$.totalElements", Integer.class)).isEqualTo(1);
        problem(client.call("GET", "/api/fretes?motoristaId=" + driver2, null), 403);
        for (String path : new String[]{"/api/veiculos", "/api/veiculos/" + vehicle1, "/api/motoristas", "/api/motoristas/" + driver2}) {
            problem(client.call("GET", path, null), 403);
        }
        // Outro login recebe outro vínculo, sem reutilizar a identidade anterior.
        login("motorista2");
        assertThat(client.call("GET", "/api/fretes/" + freight2, null).statusCode()).isEqualTo(200);
        problem(client.call("GET", "/api/fretes/" + freight1, null), 403);
    }
    @Test void driverAndDirectorCannotWriteEvenWithValidCsrf() throws Exception {
        for (String username : new String[]{"motorista", "diretor"}) {
            login(username);
            for (String path : new String[]{"/api/veiculos", "/api/motoristas", "/api/fretes"}) {
                problem(client.call("POST", path, "{}"), 403);
            }
            problem(client.call("PATCH", "/api/fretes/" + freight1 + "/status", "{\"status\":\"EM_TRANSITO\"}"), 403);
            problem(client.call("DELETE", "/api/fretes/" + freight1, null), 403);
        }
        for (String path : new String[]{"/api/fretes", "/api/fretes/" + freight1, "/api/veiculos", "/api/motoristas"}) {
            problem(client.call("GET", path, null), 403);
        }
        assertThat(value(client.call("GET", "/api/auth/me", null), "perfil")).isEqualTo("DIRETOR");
    }
    @Test void operatorCanReadAllAndChangeStatus() throws Exception {
        login("operador");
        var all = client.call("GET", "/api/fretes", null);
        assertThat(JsonPath.parse(all.body()).read("$.totalElements", Integer.class)).isEqualTo(2);
        assertThat(client.call("GET", "/api/fretes/" + freight2, null).statusCode()).isEqualTo(200);
        assertThat(client.call("PATCH", "/api/fretes/" + freight1 + "/status", "{\"status\":\"EM_TRANSITO\"}").statusCode()).isEqualTo(200);
    }
    @Test void csrfProtectsWritesAndLogout() throws Exception {
        login("operador");
        problem(client.withoutCsrf("POST", "/api/motoristas", "{\"nome\":\"Novo\"}"), 403);
        problem(client.withCsrf("invalid", "POST", "/api/motoristas", "{\"nome\":\"Novo\"}"), 403);
        problem(client.withoutCsrf("POST", "/api/auth/logout", null), 403);
        assertThat(client.call("GET", "/api/auth/me", null).statusCode()).isEqualTo(200);
    }
    @Test void logoutInvalidatesSessionAndOldCookieCannotBeReused() throws Exception {
        login("operador");
        String id = client.sessionId();
        assertThat(client.call("POST", "/api/auth/logout", null).statusCode()).isEqualTo(204);
        problem(client.call("GET", "/api/auth/me", null), 401);
        try (var http = HttpClient.newHttpClient()) {
            var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/auth/me"))
                    .timeout(Duration.ofSeconds(10)).header("Cookie", "JSESSIONID=" + id).GET().build();
            problem(http.send(request, HttpResponse.BodyHandlers.ofString()), 401);
        }
    }
    @Test void cookieFlagsAndUnapprovedOriginAreNotPermissive() throws Exception {
        var csrf = client.refreshCsrf();
        var cookie = csrf.headers().firstValue("Set-Cookie").orElseThrow();
        assertThat(cookie).contains("HttpOnly", "SameSite=Lax");
        try (var http = HttpClient.newHttpClient()) {
            var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/auth/csrf"))
                    .timeout(Duration.ofSeconds(10)).header("Origin", "https://untrusted.example").GET().build();
            var response = http.send(request, HttpResponse.BodyHandlers.ofString());
            assertThat(response.headers().firstValue("Access-Control-Allow-Origin")).isEmpty();
        }
    }
    @Test void demoAccountsAreRejectedOutsideDemoProfile() throws Exception {
        jdbc.update("UPDATE logitrack.usuario SET demo=true WHERE username='operador'");
        problem(client.login("operador", SecurityFixtures.PASSWORD), 401);
    }
    @Test void loginWithoutCsrfDoesNotAuthenticate() throws Exception {
        try (var http = HttpClient.newHttpClient()) {
            var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/auth/login"))
                    .timeout(Duration.ofSeconds(10)).header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString("username=operador&password=" + SecurityFixtures.PASSWORD)).build();
            problem(http.send(request, HttpResponse.BodyHandlers.ofString()), 401);
        }
    }
    @Test void serviceMethodsAlsoRequireAuthentication() {
        SecurityContextHolder.clearContext();
        assertThatThrownBy(() -> service.criarMotorista("Bypass"))
                .isInstanceOf(AuthenticationException.class);
    }
    private UUID freight(UUID driver) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO logitrack.frete(id,veiculo_id,motorista_id,origem,destino,tipo_carga,prazo,custo_contratado,status)
                VALUES (?,?,?,'Origem','Destino','GERAL',CURRENT_TIMESTAMP,100,'PLANEJADO')
                """, id, vehicle1, driver);
        return id;
    }
    private void login(String name) throws Exception {
        assertThat(client.login(name, SecurityFixtures.PASSWORD).statusCode()).isEqualTo(204);
    }
    private String value(HttpResponse<String> r, String field) { return JsonPath.parse(r.body()).read("$." + field, String.class); }
    private void problem(HttpResponse<String> r, int status) {
        assertThat(r.statusCode()).as(r.body()).isEqualTo(status);
        assertThat(r.headers().firstValue("Content-Type").orElse("")).contains("application/problem+json");
        assertThat(JsonPath.parse(r.body()).read("$.status", Integer.class)).isEqualTo(status);
        assertThat(r.body()).doesNotContain("password_hash", "jdbc:", "stackTrace");
    }
}
