package com.logitrack.fretes.application;

import com.logitrack.fretes.domain.*;
import com.logitrack.fretes.infrastructure.FretesRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class FretesService {
    private final FretesRepository repository;
    public FretesService(FretesRepository repository) { this.repository = repository; }

    @Transactional
    public Veiculo criarVeiculo(String placa, String modelo) { return repository.criarVeiculo(placa, modelo); }
    @Transactional
    public Motorista criarMotorista(String nome) { return repository.criarMotorista(nome); }
    public Veiculo veiculo(UUID id) { return repository.veiculo(id).orElseThrow(() -> new NaoEncontradoException("Veículo")); }
    public Motorista motorista(UUID id) { return repository.motorista(id).orElseThrow(() -> new NaoEncontradoException("Motorista")); }
    public Pagina<Veiculo> veiculos(int page, int size) { return repository.veiculos(page, size); }
    public Pagina<Motorista> motoristas(int page, int size) { return repository.motoristas(page, size); }
    public Frete frete(UUID id) { return repository.frete(id, false).orElseThrow(() -> new NaoEncontradoException("Frete")); }
    public Pagina<Frete> fretes(int page, int size, StatusFrete status, TipoCarga tipoCarga, UUID veiculoId, UUID motoristaId) {
        return repository.fretes(page, size, status, tipoCarga, veiculoId, motoristaId);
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
