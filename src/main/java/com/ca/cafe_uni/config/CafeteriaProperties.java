package com.ca.cafe_uni.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Datos del local que se muestran en las pantallas. Se configuran en application.properties
 * o con variables de entorno (CAFETERIA_SEDE, CAFETERIA_UBICACION, ...).
 *
 * @param moneda            símbolo antes de los precios, p. ej. "S/"
 * @param sede              nombre corto de la sede, p. ej. "Campus Norte"
 * @param ubicacion         dónde está el mostrador, p. ej. "Edificio A, planta baja"
 * @param horarioAlmuerzo   horario del menú del día, p. ej. "12:00 a 15:00"
 * @param tiempoPreparacion tiempo estimado, p. ej. "10–15 min"
 */
@ConfigurationProperties(prefix = "cafeteria")
public record CafeteriaProperties(String moneda, String sede, String ubicacion,
                                  String horarioAlmuerzo, String tiempoPreparacion) {
}
