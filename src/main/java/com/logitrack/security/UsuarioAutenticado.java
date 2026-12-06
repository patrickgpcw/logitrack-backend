package com.logitrack.security;

import java.util.List;
import java.util.UUID;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

public final class UsuarioAutenticado extends User {
    private final String perfil;
    private final UUID motoristaId;

    public UsuarioAutenticado(String username, String passwordHash, String perfil, UUID motoristaId, boolean enabled) {
        super(username, passwordHash, enabled, true, true, true,
                List.of(new SimpleGrantedAuthority("ROLE_" + perfil)));
        this.perfil = perfil;
        this.motoristaId = motoristaId;
    }

    public String perfil() { return perfil; }
    public UUID motoristaId() { return motoristaId; }
}
