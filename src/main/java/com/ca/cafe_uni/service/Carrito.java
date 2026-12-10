package com.ca.cafe_uni.service;

import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.SessionScope;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Carrito del visitante, guardado en su sesión HTTP. Solo guarda qué eligió (ids y opciones);
 * los nombres y precios se leen siempre de la base al mostrarlo o confirmarlo, así un precio
 * cambiado por el administrador se respeta y nadie puede alterar el precio desde el navegador.
 */
@Component
@SessionScope
public class Carrito implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final int MAX_LINEAS = 20;
    public static final int MAX_CANTIDAD = 10;

    public enum Tipo { PRODUCTO, MENU }

    /** Una línea: un producto de la carta (con opciones) o un plato del menú del día. */
    public record Linea(String id, Tipo tipo, Integer refId, boolean grande, String leche, int cantidad)
            implements Serializable {

        boolean mismaEleccion(Tipo tipo, Integer refId, boolean grande, String leche) {
            return this.tipo == tipo && this.refId.equals(refId) && this.grande == grande
                    && Objects.equals(this.leche, leche);
        }
    }

    private final List<Linea> lineas = new ArrayList<>();

    public synchronized List<Linea> getLineas() {
        return Collections.unmodifiableList(new ArrayList<>(lineas));
    }

    public synchronized int getCantidadTotal() {
        return lineas.stream().mapToInt(Linea::cantidad).sum();
    }

    public synchronized boolean isVacio() {
        return lineas.isEmpty();
    }

    /** Agrega o suma a una línea igual. Devuelve false si el carrito está lleno. */
    public synchronized boolean agregar(Tipo tipo, Integer refId, boolean grande, String leche, int cantidad) {
        int cant = Math.max(1, Math.min(cantidad, MAX_CANTIDAD));
        for (int i = 0; i < lineas.size(); i++) {
            Linea l = lineas.get(i);
            if (l.mismaEleccion(tipo, refId, grande, leche)) {
                lineas.set(i, new Linea(l.id(), tipo, refId, grande, leche,
                        Math.min(l.cantidad() + cant, MAX_CANTIDAD)));
                return true;
            }
        }
        if (lineas.size() >= MAX_LINEAS) return false;
        lineas.add(new Linea(UUID.randomUUID().toString(), tipo, refId, grande, leche, cant));
        return true;
    }

    public synchronized void quitar(String idLinea) {
        lineas.removeIf(l -> l.id().equals(idLinea));
    }

    public synchronized void vaciar() {
        lineas.clear();
    }
}
