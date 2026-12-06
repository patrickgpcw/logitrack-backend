package com.logitrack.fretes.domain;

public enum StatusFrete {
    PLANEJADO, EM_TRANSITO, ENTREGUE, CANCELADO;

    public void validarTransicao(StatusFrete destino) {
        boolean permitida = this == PLANEJADO && (destino == EM_TRANSITO || destino == CANCELADO)
                || this == EM_TRANSITO && destino == ENTREGUE;
        if (!permitida) {
            throw new RegraNegocioException("Transição de " + this + " para " + destino + " não permitida.");
        }
    }
}
