package com.logitrack;

import com.logitrack.fretes.domain.RegraNegocioException;
import com.logitrack.fretes.domain.StatusFrete;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StatusFreteTests {
    @ParameterizedTest(name = "{0} → {1}: permitida={2}")
    @CsvSource({
            "PLANEJADO, PLANEJADO, false",
            "PLANEJADO, EM_TRANSITO, true",
            "PLANEJADO, ENTREGUE, false",
            "PLANEJADO, CANCELADO, true",
            "EM_TRANSITO, PLANEJADO, false",
            "EM_TRANSITO, EM_TRANSITO, false",
            "EM_TRANSITO, ENTREGUE, true",
            "EM_TRANSITO, CANCELADO, false",
            "ENTREGUE, PLANEJADO, false",
            "ENTREGUE, EM_TRANSITO, false",
            "ENTREGUE, ENTREGUE, false",
            "ENTREGUE, CANCELADO, false",
            "CANCELADO, PLANEJADO, false",
            "CANCELADO, EM_TRANSITO, false",
            "CANCELADO, ENTREGUE, false",
            "CANCELADO, CANCELADO, false"
    })
    void validatesTransitionMatrix(StatusFrete origem, StatusFrete destino, boolean permitida) {
        if (permitida) {
            assertThatCode(() -> origem.validarTransicao(destino)).doesNotThrowAnyException();
        } else {
            assertThatThrownBy(() -> origem.validarTransicao(destino))
                    .isInstanceOf(RegraNegocioException.class);
        }
    }
}
