package com.logitrack.fretes.infrastructure;

import com.logitrack.fretes.domain.*;
import com.logitrack.fretes.application.Pagina;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;

@Repository
public class FretesRepository {
    private final JdbcTemplate jdbc;
    public FretesRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    private static final RowMapper<Veiculo> VEICULO = (r, n) -> new Veiculo(
            r.getObject("id", UUID.class), r.getString("placa"), r.getString("modelo"));
    private static final RowMapper<Motorista> MOTORISTA = (r, n) -> new Motorista(
            r.getObject("id", UUID.class), r.getString("nome"));
    private static final RowMapper<Frete> FRETE = (r, n) -> new Frete(
            r.getObject("id", UUID.class), r.getObject("veiculo_id", UUID.class),
            r.getObject("motorista_id", UUID.class), r.getString("origem"), r.getString("destino"),
            TipoCarga.valueOf(r.getString("tipo_carga")), r.getTimestamp("prazo").toInstant(),
            r.getBigDecimal("custo_contratado"), StatusFrete.valueOf(r.getString("status")),
            r.getTimestamp("criado_em").toInstant());

    public Veiculo criarVeiculo(String placa, String modelo) {
        var v = new Veiculo(UUID.randomUUID(), placa, modelo);
        jdbc.update("INSERT INTO logitrack.veiculo(id, placa, modelo) VALUES (?,?,?)", v.id(), placa, modelo);
        return v;
    }
    public Motorista criarMotorista(String nome) {
        var m = new Motorista(UUID.randomUUID(), nome);
        jdbc.update("INSERT INTO logitrack.motorista(id, nome) VALUES (?,?)", m.id(), nome);
        return m;
    }
    public Optional<Veiculo> veiculo(UUID id) {
        return jdbc.query("SELECT * FROM logitrack.veiculo WHERE id=?", VEICULO, id).stream().findFirst();
    }
    public Optional<Motorista> motorista(UUID id) {
        return jdbc.query("SELECT * FROM logitrack.motorista WHERE id=?", MOTORISTA, id).stream().findFirst();
    }
    public Pagina<Veiculo> veiculos(int page, int size) {
        long total = jdbc.queryForObject("SELECT count(*) FROM logitrack.veiculo", Long.class);
        return Pagina.of(jdbc.query("SELECT * FROM logitrack.veiculo ORDER BY placa, id LIMIT ? OFFSET ?",
                VEICULO, size, (long) page * size), page, size, total);
    }
    public Pagina<Motorista> motoristas(int page, int size) {
        long total = jdbc.queryForObject("SELECT count(*) FROM logitrack.motorista", Long.class);
        return Pagina.of(jdbc.query("SELECT * FROM logitrack.motorista ORDER BY nome, id LIMIT ? OFFSET ?",
                MOTORISTA, size, (long) page * size), page, size, total);
    }
    public Frete criarFrete(UUID veiculoId, UUID motoristaId, String origem, String destino,
            TipoCarga tipoCarga, Instant prazo, BigDecimal custo) {
        UUID id = UUID.randomUUID();
        return jdbc.queryForObject("""
                INSERT INTO logitrack.frete(id, veiculo_id, motorista_id, origem, destino,
                    tipo_carga, prazo, custo_contratado, status)
                VALUES (?,?,?,?,?,?,?,?, 'PLANEJADO') RETURNING *
                """, FRETE, id, veiculoId, motoristaId, origem, destino, tipoCarga.name(), Timestamp.from(prazo), custo);
    }
    public Optional<Frete> frete(UUID id, boolean bloquear) {
        return jdbc.query("SELECT * FROM logitrack.frete WHERE id=?" + (bloquear ? " FOR UPDATE" : ""),
                FRETE, id).stream().findFirst();
    }
    public Frete alterarStatus(UUID id, StatusFrete status) {
        return jdbc.queryForObject("UPDATE logitrack.frete SET status=? WHERE id=? RETURNING *", FRETE, status.name(), id);
    }
    public Pagina<Frete> fretes(int page, int size, StatusFrete status, TipoCarga tipoCarga,
            UUID veiculoId, UUID motoristaId) {
        var where = new StringBuilder(" WHERE 1=1");
        var args = new ArrayList<Object>();
        if (status != null) { where.append(" AND status=?"); args.add(status.name()); }
        if (tipoCarga != null) { where.append(" AND tipo_carga=?"); args.add(tipoCarga.name()); }
        if (veiculoId != null) { where.append(" AND veiculo_id=?"); args.add(veiculoId); }
        if (motoristaId != null) { where.append(" AND motorista_id=?"); args.add(motoristaId); }
        long total = jdbc.queryForObject("SELECT count(*) FROM logitrack.frete" + where, Long.class, args.toArray());
        args.add(size); args.add((long) page * size);
        var items = jdbc.query("SELECT * FROM logitrack.frete" + where + " ORDER BY criado_em DESC, id DESC LIMIT ? OFFSET ?",
                FRETE, args.toArray());
        return Pagina.of(items, page, size, total);
    }
}
