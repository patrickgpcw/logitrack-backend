CREATE TABLE logitrack.usuario (
    id UUID PRIMARY KEY,
    username VARCHAR(64) NOT NULL UNIQUE CHECK (username ~ '^[a-z0-9._-]+$'),
    password_hash VARCHAR(100) NOT NULL,
    perfil VARCHAR(20) NOT NULL CHECK (perfil IN ('OPERADOR', 'MOTORISTA', 'DIRETOR')),
    motorista_id UUID UNIQUE REFERENCES logitrack.motorista(id),
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    demo BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT ck_usuario_motorista CHECK (
        (perfil = 'MOTORISTA' AND motorista_id IS NOT NULL)
        OR (perfil <> 'MOTORISTA' AND motorista_id IS NULL)
    )
);
