package com.logitrack.fretes.web;

import com.logitrack.fretes.domain.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

public final class Requests {
    private Requests() {}
    public record CriarVeiculo(
            @NotBlank @Pattern(regexp = "[A-Z]{3}[0-9][A-Z0-9][0-9]{2}") String placa,
            @NotBlank @Size(max = 100) String modelo) {
        public CriarVeiculo {
            placa = placa == null ? null : placa.strip().toUpperCase(Locale.ROOT);
            modelo = modelo == null ? null : modelo.strip();
        }
    }
    public record CriarMotorista(@NotBlank @Size(max = 120) String nome) {
        public CriarMotorista { nome = nome == null ? null : nome.strip(); }
    }
    public record CriarFrete(@NotNull UUID veiculoId, @NotNull UUID motoristaId,
            @NotBlank @Size(max = 200) String origem, @NotBlank @Size(max = 200) String destino,
            @NotNull TipoCarga tipoCarga, @NotNull Instant prazo,
            @NotNull @DecimalMin("0.00") @Digits(integer = 12, fraction = 2) BigDecimal custoContratado) {
        public CriarFrete {
            origem = origem == null ? null : origem.strip();
            destino = destino == null ? null : destino.strip();
        }
    }
    public record AlterarStatus(@NotNull StatusFrete status) {}
}
