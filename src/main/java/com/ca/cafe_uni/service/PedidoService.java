package com.ca.cafe_uni.service;

import com.ca.cafe_uni.model.DetalleMenu;
import com.ca.cafe_uni.model.Pedido;
import com.ca.cafe_uni.model.Pedido.EstadoPedido;
import com.ca.cafe_uni.model.PedidoItem;
import com.ca.cafe_uni.model.Producto;
import com.ca.cafe_uni.repository.PedidoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

@Service
public class PedidoService {

    private static final Logger logger = LoggerFactory.getLogger(PedidoService.class);
    private static final ZoneId ZONA_PERU = ZoneId.of("America/Lima");

    private final PedidoRepository pedidoRepository;
    private final ProductoService productoService;
    private final MenuService menuService;

    public PedidoService(PedidoRepository pedidoRepository, ProductoService productoService, MenuService menuService) {
        this.pedidoRepository = pedidoRepository;
        this.productoService = productoService;
        this.menuService = menuService;
    }

    /** Línea del carrito lista para mostrar, con nombre y precio actuales. */
    public record LineaVista(String id, Integer idProducto, String nombre, String detalle, String imagenUrl,
                             int cantidad, BigDecimal precioUnitario) {
        // Getters estilo JavaBean para las plantillas Thymeleaf
        public String getId() { return id; }
        public String getNombre() { return nombre; }
        public String getDetalle() { return detalle; }
        public String getImagenUrl() { return imagenUrl; }
        public int getCantidad() { return cantidad; }
        public BigDecimal getPrecioUnitario() { return precioUnitario; }

        public BigDecimal getSubtotal() {
            return precioUnitario.multiply(BigDecimal.valueOf(cantidad));
        }
    }

    public record Resumen(List<LineaVista> lineas, BigDecimal total, boolean huboCambios) {
        public List<LineaVista> getLineas() { return lineas; }
        public BigDecimal getTotal() { return total; }

        public boolean isVacio() {
            return lineas.isEmpty();
        }
    }

    /**
     * Resuelve el carrito contra la base. Las líneas cuyo producto ya no se vende
     * (borrado, sin precio, menú retirado) se quitan del carrito.
     */
    public Resumen resolver(Carrito carrito) {
        List<Carrito.Linea> lineas = carrito.getLineas();

        // Una consulta de productos y dos del menú como máximo, sin importar cuántas líneas haya
        Map<Integer, Producto> productos = productoService.obtenerVendibles(lineas.stream()
                .filter(l -> l.tipo() == Carrito.Tipo.PRODUCTO).map(Carrito.Linea::refId).distinct().toList());
        Map<Integer, DetalleMenu> platos = lineas.stream().anyMatch(l -> l.tipo() == Carrito.Tipo.MENU)
                ? platosPedibles()
                : Map.of();

        List<LineaVista> vistas = new ArrayList<>();
        boolean cambios = false;
        for (Carrito.Linea linea : lineas) {
            Optional<LineaVista> vista = linea.tipo() == Carrito.Tipo.PRODUCTO
                    ? Optional.ofNullable(productos.get(linea.refId())).map(p -> vistaProducto(linea, p))
                    : Optional.ofNullable(platos.get(linea.refId())).map(d -> vistaMenu(linea, d));
            if (vista.isPresent()) {
                vistas.add(vista.get());
            } else {
                carrito.quitar(linea.id());
                cambios = true;
            }
        }
        BigDecimal total = vistas.stream().map(LineaVista::getSubtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Resumen(vistas, total, cambios);
    }

    /** Platos de hoy que se pueden pedir (su tipo de menú tiene precio), por id de detalle. */
    private Map<Integer, DetalleMenu> platosPedibles() {
        Map<Integer, DetalleMenu> mapa = new HashMap<>();
        for (DetalleMenu d : menuService.platosDeHoy()) {
            if (d.getTipoMenu().getPrecio() != null) mapa.put(d.getIdDetalle(), d);
        }
        return mapa;
    }

    private LineaVista vistaProducto(Carrito.Linea l, Producto p) {
        boolean grande = l.grande() && p.isConTamanos();
        BigDecimal precio = grande ? p.getPrecio().add(p.getRecargoGrande()) : p.getPrecio();
        List<String> opciones = new ArrayList<>();
        if (p.isConTamanos()) opciones.add(grande ? "16 oz" : "12 oz");
        if (p.isConLeche() && l.leche() != null) opciones.add("Leche " + l.leche().toLowerCase(Locale.ROOT));
        if (opciones.isEmpty() && p.getDescripcion() != null) opciones.add(p.getDescripcion());
        String detalle = opciones.isEmpty()
                ? l.cantidad() + (l.cantidad() == 1 ? " unidad" : " unidades")
                : l.cantidad() + " × " + String.join(" · ", opciones);
        return new LineaVista(l.id(), p.getIdProducto(), p.getNombre(), detalle, p.getImagenUrl(),
                l.cantidad(), precio);
    }

    private LineaVista vistaMenu(Carrito.Linea l, DetalleMenu d) {
        return new LineaVista(l.id(), d.getProducto().getIdProducto(), d.getProducto().getNombre(),
                l.cantidad() + " × " + d.getTipoMenu().getEtiqueta(), d.getProducto().getImagenUrl(),
                l.cantidad(), d.getTipoMenu().getPrecio());
    }

    /** Agrega un producto de la carta. Devuelve false si no se vende o el carrito está lleno. */
    public boolean agregarProducto(Carrito carrito, Integer idProducto, boolean grande, String leche, int cantidad) {
        Optional<Producto> producto = productoService.obtenerVendible(idProducto);
        if (producto.isEmpty()) return false;
        Producto p = producto.get();
        String lecheValida = null;
        if (p.isConLeche()) {
            lecheValida = (leche != null && Producto.TIPOS_LECHE.contains(leche)) ? leche : Producto.TIPOS_LECHE.get(0);
        }
        return carrito.agregar(Carrito.Tipo.PRODUCTO, idProducto, grande && p.isConTamanos(), lecheValida, cantidad);
    }

    /** Agrega un plato del menú de hoy. Devuelve false si no está disponible o no tiene precio. */
    public boolean agregarMenu(Carrito carrito, Integer idDetalle) {
        Optional<DetalleMenu> detalle = menuService.platoPedibleDeHoy(idDetalle);
        return detalle.isPresent() && carrito.agregar(Carrito.Tipo.MENU, idDetalle, false, null, 1);
    }

    /** Crea el pedido con los precios actuales y vacía el carrito. Vacío si no había nada válido. */
    @Transactional
    public Optional<Pedido> confirmar(Carrito carrito) {
        Resumen resumen = resolver(carrito);
        if (resumen.isVacio()) return Optional.empty();

        Pedido pedido = new Pedido();
        pedido.setToken(UUID.randomUUID().toString());
        pedido.setFechaCreacion(LocalDateTime.now(ZONA_PERU));
        pedido.setEstado(EstadoPedido.CONFIRMADO);
        pedido.setTotal(resumen.total());
        for (LineaVista l : resumen.lineas()) {
            PedidoItem item = new PedidoItem();
            item.setProducto(l.idProducto() == null ? null : productoService.referencia(l.idProducto()));
            item.setNombre(l.nombre());
            item.setDetalle(quitarCantidad(l.detalle()));
            item.setImagenUrl(l.imagenUrl().isBlank() ? null : l.imagenUrl());
            item.setCantidad(l.cantidad());
            item.setPrecioUnitario(l.precioUnitario());
            pedido.agregarItem(item);
        }
        pedidoRepository.save(pedido);
        pedido.setCodigo(String.format("P-%03d", pedido.getIdPedido() % 1000));
        pedidoRepository.save(pedido);
        carrito.vaciar();

        logger.info("Pedido {} creado: {} productos, total {}", pedido.getCodigo(),
                pedido.getItems().size(), pedido.getTotal());
        return Optional.of(pedido);
    }

    /** "2 × 16 oz · Leche entera" → "16 oz · Leche entera" ("2 unidades" → null); la cantidad va aparte. */
    private static String quitarCantidad(String detalle) {
        int i = detalle.indexOf(" × ");
        return i >= 0 ? detalle.substring(i + 3) : null;
    }

    public Optional<Pedido> buscarPorToken(String token) {
        return pedidoRepository.findByToken(token);
    }

    public List<Pedido> buscarPorTokens(Collection<String> tokens) {
        if (tokens.isEmpty()) return List.of();
        return pedidoRepository.findByTokenInOrderByFechaCreacionDesc(tokens);
    }

    /** Pedidos que el mostrador tiene que atender, del más antiguo al más nuevo. */
    public List<Pedido> pendientes() {
        return pedidoRepository.findByEstadoInOrderByFechaCreacionAsc(
                List.of(EstadoPedido.CONFIRMADO, EstadoPedido.EN_PREPARACION, EstadoPedido.LISTO));
    }

    /** Entregados o cancelados de hoy, el más reciente primero. */
    public List<Pedido> cerradosHoy() {
        LocalDateTime inicio = LocalDateTime.now(ZONA_PERU).toLocalDate().atStartOfDay();
        return pedidoRepository.findByEstadoInAndFechaCreacionAfterOrderByFechaCreacionDesc(
                List.of(EstadoPedido.ENTREGADO, EstadoPedido.CANCELADO), inicio);
    }

    /** Cambia el estado desde el panel. Solo se permite avanzar un paso o cancelar un pedido en curso. */
    @Transactional
    public void cambiarEstado(Integer idPedido, EstadoPedido nuevo) {
        Pedido pedido = pedidoRepository.findById(idPedido)
                .orElseThrow(() -> new IllegalArgumentException("Pedido no encontrado"));
        EstadoPedido actual = pedido.getEstado();
        boolean valido = nuevo == actual.getSiguiente() || (nuevo == EstadoPedido.CANCELADO && actual.isEnCurso());
        if (!valido) {
            throw new IllegalArgumentException("No se puede pasar de " + actual + " a " + nuevo);
        }
        pedido.setEstado(nuevo);
        pedidoRepository.save(pedido);
        logger.info("Pedido {}: {} -> {}", pedido.getCodigo(), actual, nuevo);
    }
}
