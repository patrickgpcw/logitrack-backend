package com.logitrack.fretes.web;

import com.logitrack.fretes.application.NaoEncontradoException;
import com.logitrack.fretes.domain.RegraNegocioException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import java.util.Map;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {
    @ExceptionHandler(NaoEncontradoException.class)
    public ProblemDetail notFound(NaoEncontradoException ex) { return problem(404, ex.getMessage()); }
    @ExceptionHandler(RegraNegocioException.class)
    public ProblemDetail conflict(RegraNegocioException ex) { return problem(409, ex.getMessage()); }
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail integrity(DataIntegrityViolationException ex) {
        return problem(409, "Conflito de dados: placa já cadastrada ou veículo já possui frete em trânsito.");
    }
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        var p = problem(status.value(), status.is4xxClientError()
                ? "Requisição inválida. Confira o corpo, os parâmetros e os formatos enviados."
                : "Não foi possível processar a requisição.");
        if (ex instanceof MethodArgumentNotValidException validation) {
            p.setProperty("errors", validation.getBindingResult().getFieldErrors().stream()
                    .map(e -> Map.of("field", e.getField(), "message", String.valueOf(e.getDefaultMessage()))).toList());
        }
        return super.handleExceptionInternal(ex, p, headers, status, request);
    }
    private static ProblemDetail problem(int status, String detail) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.valueOf(status), detail);
    }
}
