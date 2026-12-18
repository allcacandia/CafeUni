package com.ca.cafe_uni.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Ajustes de esquema que {@code ddl-auto=update} no hace por sí solo. Cada sentencia es idempotente,
 * así que puede correr en cada arranque, tanto en local como en producción.
 */
@Component
@Order(1)
public class MigracionEsquema implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(MigracionEsquema.class);

    private final JdbcTemplate jdbc;

    public MigracionEsquema(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        // Hibernate creó un CHECK con las categorías antiguas (plato, entrada, postre) y no lo
        // actualiza al agregar café, panadería y comida. El enum de Java ya valida los valores.
        jdbc.execute("ALTER TABLE producto DROP CONSTRAINT IF EXISTS producto_categoria_check");
        // Las reseñas se retiraron de la aplicación.
        jdbc.execute("DROP TABLE IF EXISTS resena");
        logger.info("Esquema verificado");
    }
}
