package com.logitrack.security;

import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    @GetMapping("/csrf")
    public Token csrf(CsrfToken csrf) { return new Token(csrf.getHeaderName(), csrf.getToken()); }

    @GetMapping("/me")
    public Sessao me(@AuthenticationPrincipal UsuarioAutenticado usuario) {
        return new Sessao(usuario.getUsername(), usuario.perfil(), usuario.motoristaId());
    }

    public record Token(String headerName, String token) {}
    public record Sessao(String username, String perfil, UUID motoristaId) {}
}
