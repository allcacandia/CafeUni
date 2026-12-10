package com.ca.cafe_uni.service;

import com.ca.cafe_uni.model.Pedido;
import com.ca.cafe_uni.repository.PedidoItemRepository;
import com.ca.cafe_uni.repository.PedidoRepository;
import com.ca.cafe_uni.repository.VisitaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ReporteService {

    private static final ZoneId ZONA_PERU = ZoneId.of("America/Lima");
    private static final int TOP = 8;

    private final PedidoItemRepository pedidoItemRepository;
    private final PedidoRepository pedidoRepository;
    private final VisitaRepository visitaRepository;

    /** {producto: unidades} más pedidos hoy (sin cancelados). */
    public Map<String, Long> masPedidosHoy() {
        LocalDate hoy = LocalDate.now(ZONA_PERU);
        return masPedidos(hoy.atStartOfDay(), hoy.atTime(23, 59, 59));
    }

    /** {producto: unidades} más pedidos en los últimos 7 días (sin cancelados). */
    public Map<String, Long> masPedidosSemana() {
        LocalDate hoy = LocalDate.now(ZONA_PERU);
        return masPedidos(hoy.minusDays(6).atStartOfDay(), hoy.atTime(23, 59, 59));
    }

    private Map<String, Long> masPedidos(LocalDateTime inicio, LocalDateTime fin) {
        List<Object[]> filas = pedidoItemRepository.masPedidos(inicio, fin, Pedido.EstadoPedido.CANCELADO,
                PageRequest.of(0, TOP));
        Map<String, Long> mapa = new LinkedHashMap<>();
        for (Object[] fila : filas) {
            mapa.put((String) fila[0], ((Number) fila[1]).longValue());
        }
        return mapa;
    }

    /** Pedidos de hoy que no se cancelaron. */
    public long pedidosHoy() {
        LocalDate hoy = LocalDate.now(ZONA_PERU);
        return pedidoRepository.countByFechaCreacionBetweenAndEstadoNot(
                hoy.atStartOfDay(), hoy.atTime(23, 59, 59), Pedido.EstadoPedido.CANCELADO);
    }

    /** Devuelve un mapa {fecha: cantidadVisitas} de los últimos 7 días. */
    public Map<String, Long> visitasUltimos7Dias() {
        LocalDateTime desde = LocalDate.now().minusDays(6).atStartOfDay();
        List<Object[]> resultados = visitaRepository.contarVisitasPorDia(desde);

        Map<String, Long> mapa = new LinkedHashMap<>();
        for (Object[] fila : resultados) {
            String fecha = fila[0].toString();
            Long total = (Long) fila[1];
            mapa.put(fecha, total);
        }
        return mapa;
    }

    /** Devuelve un mapa {dispositivo: cantidad} con el total de visitas por tipo de dispositivo. */
    public Map<String, Long> visitasPorDispositivo() {
        List<Object[]> resultados = visitaRepository.contarPorDispositivo();
        Map<String, Long> mapa = new LinkedHashMap<>();
        for (Object[] fila : resultados) {
            String dispositivo = (String) fila[0];
            Long total = (Long) fila[1];
            mapa.put(dispositivo, total);
        }
        return mapa;
    }
}
