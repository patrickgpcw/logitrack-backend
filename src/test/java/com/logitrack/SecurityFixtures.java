package com.logitrack;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

final class SecurityFixtures {
    static final String PASSWORD = "TestOnly!2026";
    private static final String HASH = new BCryptPasswordEncoder(12).encode(PASSWORD);

    static void clear(JdbcTemplate jdbc) {
        jdbc.execute("TRUNCATE logitrack.usuario, logitrack.frete, logitrack.veiculo, logitrack.motorista");
    }
    static void user(JdbcTemplate jdbc, String username, String role, UUID driver) {
        jdbc.update("INSERT INTO logitrack.usuario(id,username,password_hash,perfil,motorista_id) VALUES (?,?,?,?,?)",
                UUID.randomUUID(), username, HASH, role, driver);
    }
}
