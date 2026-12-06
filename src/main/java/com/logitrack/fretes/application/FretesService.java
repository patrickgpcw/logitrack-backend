package com.logitrack.fretes.application;

import com.logitrack.fretes.domain.*;
import com.logitrack.security.AcessoFretes;
import org.springframework.security.access.prepost.PreAuthorize;
import com.logitrack.fretes.infrastructure.FretesRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Service
@PreAuthorize("hasRole('OPERADOR')")
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class FretesService {
    private final FretesRepository repository;
    private final AcessoFretes acesso;
    public FretesService(FretesRepository repository, AcessoFretes acesso) {
        this.repository = repository;
        this.acesso = acesso;
    }

    @Transactional
    public Veiculo criarVeiculo(String placa, String modelo) { return repository.criarVeiculo(placa, modelo); }
    @Transactional
    public Motorista criarMotorista(String nome) { return repository.criarMotorista(nome); }
    public Veiculo veiculo(UUID id) { return repository.veiculo(id).orElseThrow(() -> new NaoEncontradoException("Veículo")); }
    public Motorista motorista(UUID id) { return repository.motorista(id).orElseThrow(() -> new NaoEncontradoException("Motorista")); }
    public Pagina<Veiculo> veiculos(int page, int size) { return repository.veiculos(page, size); }
    public Pagina<Motorista> motoristas(int page, int size) { return repository.motoristas(page, size); }
    @PreAuthorize("hasAnyRole('OPERADOR', 'MOTORISTA')")
    public Frete frete(UUID id) {
        var frete = repository.frete(id, false).orElseThrow(() -> new NaoEncontradoException("Frete"));
        acesso.verificarProprietario(frete.motoristaId());
        return frete;
    }
    @PreAuthorize("hasAnyRole('OPERADOR', 'MOTORISTA')")
    public Pagina<Frete> fretes(int page, int size, StatusFrete status, TipoCarga tipoCarga, UUID veiculoId, UUID motoristaId) {
        return repository.fretes(page, size, status, tipoCarga, veiculoId, acesso.restringirMotorista(motoristaId));
    }
    @Transactional
    public Frete criarFrete(UUID veiculoId, UUID motoristaId, String origem, String destino,
            TipoCarga tipoCarga, Instant prazo, BigDecimal custo) {
        veiculo(veiculoId);
        motorista(motoristaId);
        return repository.criarFrete(veiculoId, motoristaId, origem, destino, tipoCarga, prazo, custo);
    }
    @Transactional
    public Frete alterarStatus(UUID id, StatusFrete novoStatus) {
        // Serializa alterações do mesmo frete; o índice parcial serializa a disputa pelo veículo.
        var frete = repository.frete(id, true).orElseThrow(() -> new NaoEncontradoException("Frete"));
        frete.status().validarTransicao(novoStatus);
        return repository.alterarStatus(id, novoStatus);
    }
}
