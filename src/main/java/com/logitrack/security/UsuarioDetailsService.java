package com.logitrack.security;

import java.util.UUID;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class UsuarioDetailsService implements UserDetailsService {
    private final JdbcTemplate jdbc;

    private final boolean demoEnabled;

    public UsuarioDetailsService(JdbcTemplate jdbc, Environment environment) {
        this.jdbc = jdbc;
        this.demoEnabled = environment.matchesProfiles("demo");
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        return jdbc.query("""
                SELECT username, password_hash, perfil, motorista_id, enabled
                FROM logitrack.usuario WHERE username = ? AND (demo = FALSE OR ? = TRUE)
                """, (rs, row) -> new UsuarioAutenticado(rs.getString("username"),
                rs.getString("password_hash"), rs.getString("perfil"),
                rs.getObject("motorista_id", UUID.class), rs.getBoolean("enabled")), username, demoEnabled)
                .stream().findFirst().orElseThrow(() -> new UsernameNotFoundException("Credenciais inválidas."));
    }
}
