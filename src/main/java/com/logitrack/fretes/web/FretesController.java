package com.logitrack.fretes.web;

import com.logitrack.fretes.application.*;
import com.logitrack.fretes.domain.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class FretesController {
    private final FretesService service;
    public FretesController(FretesService service) { this.service = service; }

    @PostMapping("/veiculos")
    public ResponseEntity<Veiculo> criarVeiculo(@Valid @RequestBody Requests.CriarVeiculo r) {
        var v = service.criarVeiculo(r.placa(), r.modelo());
        return ResponseEntity.created(URI.create("/api/veiculos/" + v.id())).body(v);
    }
    @GetMapping("/veiculos/{id}")
    public Veiculo veiculo(@PathVariable UUID id) { return service.veiculo(id); }
    @GetMapping("/veiculos")
    public Pagina<Veiculo> veiculos(@RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) { return service.veiculos(page, size); }
    @PostMapping("/motoristas")
    public ResponseEntity<Motorista> criarMotorista(@Valid @RequestBody Requests.CriarMotorista r) {
        var m = service.criarMotorista(r.nome());
        return ResponseEntity.created(URI.create("/api/motoristas/" + m.id())).body(m);
    }
    @GetMapping("/motoristas/{id}")
    public Motorista motorista(@PathVariable UUID id) { return service.motorista(id); }
    @GetMapping("/motoristas")
    public Pagina<Motorista> motoristas(@RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) { return service.motoristas(page, size); }
    @PostMapping("/fretes")
    public ResponseEntity<Frete> criarFrete(@Valid @RequestBody Requests.CriarFrete r) {
        var f = service.criarFrete(r.veiculoId(), r.motoristaId(), r.origem(), r.destino(), r.tipoCarga(), r.prazo(), r.custoContratado());
        return ResponseEntity.created(URI.create("/api/fretes/" + f.id())).body(f);
    }
    @GetMapping("/fretes/{id}")
    public Frete frete(@PathVariable UUID id) { return service.frete(id); }
    @GetMapping("/fretes")
    public Pagina<Frete> fretes(@RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(required = false) StatusFrete status, @RequestParam(required = false) TipoCarga tipoCarga,
            @RequestParam(required = false) UUID veiculoId, @RequestParam(required = false) UUID motoristaId) {
        return service.fretes(page, size, status, tipoCarga, veiculoId, motoristaId);
    }
    @PatchMapping("/fretes/{id}/status")
    public Frete alterarStatus(@PathVariable UUID id, @Valid @RequestBody Requests.AlterarStatus r) {
        return service.alterarStatus(id, r.status());
    }
}
