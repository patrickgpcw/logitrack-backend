package com.logitrack.fretes.application;

public class NaoEncontradoException extends RuntimeException {
    public NaoEncontradoException(String recurso) { super(recurso + " não encontrado."); }
}
