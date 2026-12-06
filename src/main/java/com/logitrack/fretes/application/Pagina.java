package com.logitrack.fretes.application;

import java.util.List;

public record Pagina<T>(List<T> content, int page, int size, long totalElements, long totalPages) {
    public static <T> Pagina<T> of(List<T> items, int page, int size, long total) {
        return new Pagina<>(List.copyOf(items), page, size, total, (total + size - 1) / size);
    }
}
