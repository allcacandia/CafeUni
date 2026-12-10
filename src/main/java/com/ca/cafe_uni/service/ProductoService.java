package com.ca.cafe_uni.service;

import com.ca.cafe_uni.model.DetalleMenu;
import com.ca.cafe_uni.model.Pedido;
import com.ca.cafe_uni.model.Producto;
import com.ca.cafe_uni.model.Producto.CategoriaProducto;
import com.ca.cafe_uni.repository.DetalleMenuRepository;
import com.ca.cafe_uni.repository.PedidoItemRepository;
import com.ca.cafe_uni.repository.ProductoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ProductoService {

    private static final ZoneId ZONA_PERU = ZoneId.of("America/Lima");

    private final ProductoRepository productoRepository;
    private final DetalleMenuRepository detalleMenuRepository;
    private final PedidoItemRepository pedidoItemRepository;
    private final ImagenService imagenService;

    public Producto obtenerPorId(Integer id) {
        return productoRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Producto no encontrado"));
    }

    /**
     * Datos de la portada: combo del día y favoritos, con dos consultas.
     * Sin transacción a propósito: son solo lecturas y así no se paga el viaje del COMMIT.
     */
    public record Portada(Producto combo, List<Producto> favoritos) {}

    public Portada portada(int cantidadFavoritos) {
        // La carta ya trae el combo: se busca ahí en vez de hacer otra consulta
        List<Producto> carta = listarCarta(null, null);
        Producto combo = carta.stream()
                .filter(Producto::isDestacado)
                .max(Comparator.comparing(Producto::getIdProducto))
                .orElse(null);
        return new Portada(combo, favoritos(carta, cantidadFavoritos, combo == null ? null : combo.getIdProducto()));
    }

    /** Varios productos vendibles en una consulta, por id. */
    public Map<Integer, Producto> obtenerVendibles(Collection<Integer> ids) {
        if (ids.isEmpty()) return Map.of();
        Map<Integer, Producto> resultado = new HashMap<>();
        for (Producto p : productoRepository.findByIdProductoIn(ids)) {
            if (p.isVendible()) resultado.put(p.getIdProducto(), p);
        }
        return resultado;
    }

    /** Referencia para asociar un producto a un pedido sin consultarlo de nuevo. */
    public Producto referencia(Integer id) {
        return productoRepository.getReferenceById(id);
    }

    /** Producto que se puede pedir suelto desde la carta (categoría de carta y con precio). */
    public Optional<Producto> obtenerVendible(Integer id) {
        return productoRepository.findByIdProducto(id).filter(Producto::isVendible);
    }

    @Transactional
    public void actualizar(Integer id, Producto datosNuevos, MultipartFile imagen) throws IOException {
        Producto producto = obtenerPorId(id);
        producto.setNombre(datosNuevos.getNombre());
        producto.setCategoria(datosNuevos.getCategoria());
        producto.setDescripcion(limpiar(datosNuevos.getDescripcion()));
        producto.setPrecio(datosNuevos.getPrecio());
        producto.setRecargoGrande(datosNuevos.getRecargoGrande());
        producto.setConLeche(datosNuevos.isConLeche());
        producto.setDestacado(datosNuevos.isDestacado());

        if (imagen != null && !imagen.isEmpty()) {
            producto.setImagen(imagenService.guardar(imagen));
        }

        guardar(producto);
    }

    @Transactional
    public void eliminar(Integer id) {
        // Cascada manual: detalles de menú -> producto. Los pedidos conservan su copia del producto.
        List<DetalleMenu> detalles = detalleMenuRepository.findByProducto_IdProducto(id);
        detalleMenuRepository.deleteAll(detalles);
        pedidoItemRepository.desvincularProducto(id);
        productoRepository.deleteById(id);
    }

    public List<Producto> listarTodos() {
        return productoRepository.findAllByOrderByCategoriaAscNombreAsc();
    }

    /** Guarda el producto. Solo puede haber un combo del día: marcar uno desmarca los demás. */
    @Transactional
    public void guardar(Producto producto) {
        producto.setDescripcion(limpiar(producto.getDescripcion()));
        if (producto.getCategoria() != null && !producto.getCategoria().isCarta()) {
            // Tamaños, leche y combo del día solo aplican a la carta
            producto.setRecargoGrande(null);
            producto.setConLeche(false);
            producto.setDestacado(false);
        }
        if (producto.isDestacado()) {
            for (Producto otro : productoRepository.findByDestacadoTrue()) {
                if (!otro.getIdProducto().equals(producto.getIdProducto())) {
                    otro.setDestacado(false);
                    productoRepository.save(otro);
                }
            }
        }
        productoRepository.save(producto);
    }

    public List<Producto> listarPorCategoria(String categoria) {
        return productoRepository.findByCategoria(CategoriaProducto.valueOf(categoria));
    }

    /** Productos de la carta con precio, filtrados por categoría (null = todas) y texto de búsqueda. */
    public List<Producto> listarCarta(CategoriaProducto categoria, String busqueda) {
        Collection<CategoriaProducto> categorias =
                (categoria != null && categoria.isCarta()) ? List.of(categoria) : CategoriaProducto.CARTA;
        List<Producto> productos = productoRepository.findByCategoriaInAndPrecioIsNotNullOrderByNombreAsc(categorias);
        String q = normalizar(busqueda);
        if (q.isEmpty()) return productos;
        return productos.stream()
                .filter(p -> normalizar(p.getNombre()).contains(q) || normalizar(p.getDescripcion()).contains(q))
                .toList();
    }

    /**
     * "Los favoritos": los productos de la carta más pedidos en los últimos 30 días.
     * Si aún hay pocos pedidos, se completa con el resto de la carta.
     */
    public List<Producto> favoritos(int cantidad, Integer excluirId) {
        return favoritos(listarCarta(null, null), cantidad, excluirId);
    }

    private List<Producto> favoritos(List<Producto> cartaCompleta, int cantidad, Integer excluirId) {
        LocalDateTime desde = LocalDateTime.now(ZONA_PERU).minusDays(30);
        List<Integer> ids = pedidoItemRepository.idsMasPedidos(CategoriaProducto.CARTA, desde,
                Pedido.EstadoPedido.CANCELADO, PageRequest.of(0, cantidad + 1));

        Map<Integer, Producto> carta = new LinkedHashMap<>();
        for (Producto p : cartaCompleta) carta.put(p.getIdProducto(), p);

        List<Producto> resultado = new ArrayList<>();
        for (Integer id : ids) {
            Producto p = carta.get(id);
            if (p != null && !p.getIdProducto().equals(excluirId)) resultado.add(p);
        }
        for (Producto p : carta.values()) {
            if (resultado.size() >= cantidad) break;
            if (!resultado.contains(p) && !p.getIdProducto().equals(excluirId)) resultado.add(p);
        }
        return resultado.size() > cantidad ? resultado.subList(0, cantidad) : resultado;
    }

    private static String limpiar(String texto) {
        return (texto == null || texto.isBlank()) ? null : texto.trim();
    }

    /** Minúsculas y sin tildes, para que "cafe" encuentre "Café". */
    static String normalizar(String texto) {
        if (texto == null) return "";
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }
}
