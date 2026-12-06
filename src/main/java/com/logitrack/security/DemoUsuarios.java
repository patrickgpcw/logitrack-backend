package com.logitrack.security;

import java.util.UUID;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("demo")
public class DemoUsuarios implements ApplicationRunner {
    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;

    public DemoUsuarios(JdbcTemplate jdbc, PasswordEncoder encoder) {
        this.jdbc = jdbc;
        this.encoder = encoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        criar("operador.demo", "OperadorDemo!2026", "OPERADOR", null);
        criar("diretor.demo", "DiretorDemo!2026", "DIRETOR", null);
        criar("motorista.demo", "MotoristaDemo!2026", "MOTORISTA",
                UUID.fromString("00000000-0000-4000-8000-000000000001"));
        criar("motorista2.demo", "Motorista2Demo!2026", "MOTORISTA",
                UUID.fromString("00000000-0000-4000-8000-000000000002"));
    }

    private void criar(String username, String password, String perfil, UUID motoristaId) {
        if (motoristaId != null) {
            jdbc.update("INSERT INTO logitrack.motorista(id, nome) VALUES (?,?) ON CONFLICT (id) DO NOTHING",
                    motoristaId, "Motorista de demonstração " + username);
        }
        jdbc.update("""
                INSERT INTO logitrack.usuario(id, username, password_hash, perfil, motorista_id, demo)
                VALUES (?,?,?,?,?, TRUE) ON CONFLICT (username) DO NOTHING
                """, UUID.randomUUID(), username, encoder.encode(password), perfil, motoristaId);
    }
}
