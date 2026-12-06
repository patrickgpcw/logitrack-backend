package com.logitrack.security;

import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class AcessoFretes {
    public UUID restringirMotorista(UUID filtroSolicitado) {
        var usuario = atual();
        if ("OPERADOR".equals(usuario.perfil())) return filtroSolicitado;
        if (!"MOTORISTA".equals(usuario.perfil()) || usuario.motoristaId() == null
                || filtroSolicitado != null && !usuario.motoristaId().equals(filtroSolicitado)) {
            throw new AccessDeniedException("Acesso ao motorista não permitido.");
        }
        return usuario.motoristaId();
    }

    public void verificarProprietario(UUID motoristaId) { restringirMotorista(motoristaId); }

    private UsuarioAutenticado atual() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof UsuarioAutenticado usuario)) {
            throw new AccessDeniedException("Usuário não autenticado.");
        }
        return usuario;
    }
}
