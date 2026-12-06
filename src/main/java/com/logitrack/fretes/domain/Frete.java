package com.logitrack.fretes.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record Frete(UUID id, UUID veiculoId, UUID motoristaId, String origem, String destino,
        TipoCarga tipoCarga, Instant prazo, BigDecimal custoContratado, StatusFrete status, Instant criadoEm) {}
