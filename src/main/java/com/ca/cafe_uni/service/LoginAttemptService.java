package com.ca.cafe_uni.service;

import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
public class LoginAttemptService {

    private static final int MAX_INTENTOS = 2;
    private static final Duration DURACION_BLOQUEO = Duration.ofSeconds(30);

    /** Estado inmutable por IP: número de intentos fallidos y, si aplica, cuándo empezó el bloqueo. */
    private record Estado(int intentos, Instant bloqueadoDesde) {}

    private final ConcurrentMap<String, Estado> estados = new ConcurrentHashMap<>();

    public boolean estaBloqueado(String ip) {
        return segundosRestantes(ip) > 0;
    }

    public void loginFallido(String ip) {
        estados.compute(ip, (k, actual) -> {
            Instant ahora = Instant.now();
            if (actual == null || bloqueoExpirado(actual, ahora)) {
                actual = new Estado(0, null);
            }
            int total = actual.intentos() + 1;
            Instant bloqueo = total >= MAX_INTENTOS ? ahora : null;
            return new Estado(total, bloqueo);
        });
    }

    public void loginExitoso(String ip) {
        estados.remove(ip);
    }

    public long segundosRestantes(String ip) {
        Estado estado = estados.get(ip);
        if (estado == null || estado.bloqueadoDesde() == null) return 0;

        Instant ahora = Instant.now();
        if (bloqueoExpirado(estado, ahora)) {
            estados.remove(ip, estado);
            return 0;
        }
        long restantes = Duration.between(ahora, estado.bloqueadoDesde().plus(DURACION_BLOQUEO)).toSeconds();
        return Math.max(restantes, 1);
    }

    private boolean bloqueoExpirado(Estado estado, Instant ahora) {
        return estado.bloqueadoDesde() != null
                && !ahora.isBefore(estado.bloqueadoDesde().plus(DURACION_BLOQUEO));
    }
}
