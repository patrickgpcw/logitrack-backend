CREATE TABLE logitrack.veiculo (
    id UUID PRIMARY KEY,
    placa VARCHAR(7) NOT NULL UNIQUE CHECK (placa ~ '^[A-Z]{3}[0-9][A-Z0-9][0-9]{2}$'),
    modelo VARCHAR(100) NOT NULL CHECK (length(trim(modelo)) > 0)
);
CREATE TABLE logitrack.motorista (
    id UUID PRIMARY KEY,
    nome VARCHAR(120) NOT NULL CHECK (length(trim(nome)) > 0)
);
CREATE TABLE logitrack.frete (
    id UUID PRIMARY KEY,
    veiculo_id UUID NOT NULL REFERENCES logitrack.veiculo(id),
    motorista_id UUID NOT NULL REFERENCES logitrack.motorista(id),
    origem VARCHAR(200) NOT NULL CHECK (length(trim(origem)) > 0),
    destino VARCHAR(200) NOT NULL CHECK (length(trim(destino)) > 0),
    tipo_carga VARCHAR(20) NOT NULL CHECK (tipo_carga IN ('GERAL','REFRIGERADA','CONGELADA')),
    prazo TIMESTAMPTZ NOT NULL,
    custo_contratado NUMERIC(14,2) NOT NULL CHECK (custo_contratado >= 0),
    status VARCHAR(20) NOT NULL CHECK (status IN ('PLANEJADO','EM_TRANSITO','ENTREGUE','CANCELADO')),
    criado_em TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
-- A unicidade parcial protege inclusive requisições concorrentes em instâncias diferentes.
CREATE UNIQUE INDEX uq_frete_veiculo_em_transito ON logitrack.frete(veiculo_id)
    WHERE status = 'EM_TRANSITO';
CREATE INDEX ix_frete_status_criado ON logitrack.frete(status, criado_em DESC, id DESC);
CREATE INDEX ix_frete_motorista ON logitrack.frete(motorista_id);
CREATE INDEX ix_frete_veiculo ON logitrack.frete(veiculo_id);
