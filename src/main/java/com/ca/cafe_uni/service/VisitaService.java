package com.ca.cafe_uni.service;

import com.ca.cafe_uni.model.Visita;
import com.ca.cafe_uni.repository.VisitaRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.concurrent.Executor;

@Service
public class VisitaService {

    private final VisitaRepository visitaRepository;
    private final Executor executor;
    private static final Logger logger = LoggerFactory.getLogger(VisitaService.class);

    /**
     * @param executor hilo donde se guarda la visita. Guardarla es un INSERT con su propia transacción
     *                 (varios viajes a la base): hacerlo aparte evita que la página espere por él.
     */
    public VisitaService(VisitaRepository visitaRepository,
                         @Qualifier("applicationTaskExecutor") Executor executor) {
        this.visitaRepository = visitaRepository;
        this.executor = executor;
    }

    public void registrar(HttpServletRequest request) {
        // Los datos se leen aquí: el request no se puede usar desde otro hilo
        String ip = obtenerIp(request);
        String dispositivo = resolverDispositivo(request.getHeader("User-Agent"));

        Visita visita = new Visita();
        visita.setIpUsuario(ip);
        visita.setDispositivo(dispositivo);
        visita.setFechaHora(LocalDateTime.now());

        executor.execute(() -> {
            try {
                visitaRepository.save(visita);
                logger.debug("Visita registrada - IP: {}, Dispositivo: {}", ip, dispositivo);
            } catch (RuntimeException e) {
                logger.warn("No se pudo registrar la visita: {}", e.getMessage());
            }
        });
    }

    public long contarVisitas() {
        return visitaRepository.count();
    }

    private String obtenerIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private String resolverDispositivo(String userAgent) {
        if (userAgent == null) return "Desconocido";
        String ua = userAgent.toLowerCase();
        if (ua.contains("android")) return "Movil-Android";
        if (ua.contains("iphone")) return "Movil-iPhone";
        if (ua.contains("tablet") || ua.contains("ipad")) return "Tablet";
        return "Escritorio";
    }
}
