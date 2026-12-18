package com.ca.cafe_uni.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

/**
 * Carga los platos del menú del día cuyas fotos vienen en el repositorio
 * ({@code static/images/platos}): 10 platos de fondo, 5 entradas y 3 postres.
 *
 * <p>Se aplica una sola vez por base de datos: queda registrada en {@code migracion_datos}, así que si
 * luego se elimina un plato desde el panel no vuelve a aparecer al reiniciar. Tampoco duplica un plato
 * que ya exista con el mismo nombre (sin importar mayúsculas).
 */
@Component
@Order(2) // después de MigracionEsquema, que quita el CHECK antiguo de categorías
public class PlatosIniciales implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(PlatosIniciales.class);
    private static final String CLAVE = "platos-menu-figma-2026-12";

    record Plato(String nombre, String categoria, String imagen, String descripcion) {}

    static final List<Plato> PLATOS = List.of(
            new Plato("Pollo a la plancha", "plato", "platos/pollo-a-la-plancha.webp", "Pechuga a la plancha con arroz blanco y ensalada fresca."),
            new Plato("Pasta al tomate", "plato", "platos/pasta-al-tomate.webp", "Penne en salsa de tomate con albahaca y pan de ajo."),
            new Plato("Enchiladas verdes", "plato", "platos/enchiladas-verdes.webp", "Tortillas rellenas de pollo en salsa verde con crema y queso."),
            new Plato("Milanesa de pollo", "plato", "platos/milanesa-de-pollo.webp", "Milanesa de pollo empanizada con papas fritas y limón."),
            new Plato("Tacos de bistec", "plato", "platos/tacos-de-bistec.webp", "Tres tacos de bistec con cebolla, cilantro y limón."),
            new Plato("Chilaquiles rojos con huevo", "plato", "platos/chilaquiles-rojos-con-huevo.webp", "Totopos en salsa roja con huevo estrellado, crema y queso."),
            new Plato("Picadillo con arroz", "plato", "platos/picadillo-con-arroz.webp", "Carne molida guisada con verduras y arroz rojo."),
            new Plato("Fajitas de pollo", "plato", "platos/fajitas-de-pollo.webp", "Tiras de pollo salteadas con pimientos y cebolla, con tortillas."),
            new Plato("Bowl de frijoles y verduras", "plato", "platos/bowl-de-frijoles-y-verduras.webp", "Frijoles, arroz, maíz, camote y palta. Opción vegetariana."),
            new Plato("Quesadillas de champiñones", "plato", "platos/quesadillas-de-champinones.webp", "Quesadillas de champiñones con queso fundido y pico de gallo."),
            new Plato("Ensalada fresca", "entrada", "platos/ensalada-fresca.webp", "Lechuga, tomate, pepino y zanahoria rallada."),
            new Plato("Sopa de verduras", "entrada", "platos/sopa-de-verduras.webp", "Caldo casero con verduras de estación."),
            new Plato("Crema de elote", "entrada", "platos/crema-de-elote.webp", "Crema suave de maíz con granos de elote."),
            new Plato("Tostadas de guacamole", "entrada", "platos/tostadas-de-guacamole.webp", "Tostadas crujientes con guacamole y pico de gallo."),
            new Plato("Esquites", "entrada", "platos/esquites.webp", "Granos de elote con mayonesa, queso y ají."),
            new Plato("Gelatina", "postre", "platos/gelatina.webp", "Gelatina de fresa."),
            new Plato("Flan de caramelo", "postre", "platos/flan-de-caramelo.webp", "Flan casero bañado en caramelo."),
            new Plato("Arroz con leche", "postre", "platos/arroz-con-leche.webp", "Arroz con leche con canela."));

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;

    public PlatosIniciales(JdbcTemplate jdbc, TransactionTemplate tx) {
        this.jdbc = jdbc;
        this.tx = tx;
    }

    @Override
    public void run(ApplicationArguments args) {
        jdbc.execute("CREATE TABLE IF NOT EXISTS migracion_datos ("
                + "clave VARCHAR(100) PRIMARY KEY, aplicada TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP)");
        Integer hechas = jdbc.queryForObject(
                "SELECT COUNT(*) FROM migracion_datos WHERE clave = ?", Integer.class, CLAVE);
        if (hechas != null && hechas > 0) return;

        Integer agregados = tx.execute(estado -> {
            int total = 0;
            for (Plato p : PLATOS) {
                total += jdbc.update("""
                        INSERT INTO producto (nombre, categoria, imagen, descripcion, con_leche, destacado)
                        SELECT ?, ?, ?, ?, false, false
                        WHERE NOT EXISTS (SELECT 1 FROM producto WHERE LOWER(nombre) = LOWER(?))
                        """, p.nombre(), p.categoria(), p.imagen(), p.descripcion(), p.nombre());
            }
            jdbc.update("INSERT INTO migracion_datos (clave) VALUES (?)", CLAVE);
            return total;
        });
        logger.info("Platos del menú con foto: {} agregados ({} ya existían)", agregados, PLATOS.size() - agregados);
    }
}
