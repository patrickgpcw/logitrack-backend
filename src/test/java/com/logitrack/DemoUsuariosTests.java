package com.logitrack;

import com.logitrack.security.DemoUsuarios;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:tc:postgresql:17.6-alpine:///logitrack_demo_test",
        "spring.datasource.driver-class-name=org.testcontainers.jdbc.ContainerDatabaseDriver",
        "spring.datasource.username=test", "spring.datasource.password=test"
})
@ActiveProfiles("demo")
class DemoUsuariosTests {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired DemoUsuarios seed;

    @Test void seedsHashedDemoUsersIdempotentlyAndAllowsLogin() throws Exception {
        String hash = jdbc.queryForObject("SELECT password_hash FROM logitrack.usuario WHERE username='operador.demo'", String.class);
        assertThat(encoder.matches("OperadorDemo!2026", hash)).isTrue();
        seed.run(new DefaultApplicationArguments());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM logitrack.usuario", Integer.class)).isEqualTo(4);
        assertThat(jdbc.queryForObject("SELECT password_hash FROM logitrack.usuario WHERE username='operador.demo'", String.class)).isEqualTo(hash);
        try (var client = new SessionClient(port)) {
            assertThat(client.login("motorista.demo", "MotoristaDemo!2026").statusCode()).isEqualTo(204);
            assertThat(client.call("GET", "/api/auth/me", null).body()).contains("MOTORISTA", "00000000-0000-4000-8000-000000000001");
        }
    }
}
