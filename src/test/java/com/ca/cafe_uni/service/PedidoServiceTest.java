package com.ca.cafe_uni.service;

import com.ca.cafe_uni.model.*;
import com.ca.cafe_uni.repository.PedidoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PedidoServiceTest {

    @Mock private PedidoRepository pedidoRepository;
    @Mock private ProductoService productoService;
    @Mock private MenuService menuService;
    @InjectMocks private PedidoService pedidoService;

    private Carrito carrito;
    private Producto latte;

    @BeforeEach
    void setUp() {
        carrito = new Carrito();
        latte = new Producto();
        latte.setIdProducto(1);
        latte.setNombre("Latte de la casa");
        latte.setCategoria(Producto.CategoriaProducto.cafe);
        latte.setPrecio(new BigDecimal("9.00"));
        latte.setRecargoGrande(new BigDecimal("2.50"));
        latte.setConLeche(true);
    }

    @Test
    void agregarProducto_sumaLineasIgualesYRespetaElMaximo() {
        when(productoService.obtenerVendible(1)).thenReturn(Optional.of(latte));

        assertTrue(pedidoService.agregarProducto(carrito, 1, true, "Avena", 2));
        assertTrue(pedidoService.agregarProducto(carrito, 1, true, "Avena", 20));

        assertEquals(1, carrito.getLineas().size());
        assertEquals(Carrito.MAX_CANTIDAD, carrito.getCantidadTotal());
    }

    @Test
    void agregarProducto_lecheDesconocidaUsaLaPrimera() {
        when(productoService.obtenerVendible(1)).thenReturn(Optional.of(latte));

        pedidoService.agregarProducto(carrito, 1, false, "<script>", 1);

        assertEquals("Entera", carrito.getLineas().get(0).leche());
    }

    @Test
    void agregarProducto_noVendibleNoSeAgrega() {
        when(productoService.obtenerVendible(99)).thenReturn(Optional.empty());

        assertFalse(pedidoService.agregarProducto(carrito, 99, false, null, 1));
        assertTrue(carrito.isVacio());
    }

    @Test
    void resolver_calculaPrecioConRecargoDesdeLaBase() {
        when(productoService.obtenerVendible(1)).thenReturn(Optional.of(latte));
        when(productoService.obtenerVendibles(any())).thenReturn(Map.of(1, latte));
        pedidoService.agregarProducto(carrito, 1, true, "Entera", 2);

        PedidoService.Resumen resumen = pedidoService.resolver(carrito);

        assertEquals(new BigDecimal("11.50"), resumen.lineas().get(0).precioUnitario());
        assertEquals(new BigDecimal("23.00"), resumen.total());
        assertEquals("2 × 16 oz · Leche entera", resumen.lineas().get(0).detalle());
    }

    @Test
    void resolver_quitaLineasQueYaNoSeVenden() {
        when(productoService.obtenerVendible(1)).thenReturn(Optional.of(latte));
        when(productoService.obtenerVendibles(any())).thenReturn(Map.of());   // ya no se vende
        pedidoService.agregarProducto(carrito, 1, false, null, 1);

        PedidoService.Resumen resumen = pedidoService.resolver(carrito);

        assertTrue(resumen.isVacio());
        assertTrue(resumen.huboCambios());
        assertTrue(carrito.isVacio());
    }

    @Test
    void agregarMenu_sinPrecioOFueraDeHoyNoSeAgrega() {
        when(menuService.platoPedibleDeHoy(5)).thenReturn(Optional.empty());

        assertFalse(pedidoService.agregarMenu(carrito, 5));
    }

    @Test
    void confirmar_creaPedidoConCodigoYVaciaElCarrito() {
        when(productoService.obtenerVendible(1)).thenReturn(Optional.of(latte));
        when(productoService.obtenerVendibles(any())).thenReturn(Map.of(1, latte));
        when(productoService.referencia(1)).thenReturn(latte);
        when(pedidoRepository.save(any())).thenAnswer(inv -> {
            Pedido p = inv.getArgument(0);
            p.setIdPedido(1024);
            return p;
        });
        pedidoService.agregarProducto(carrito, 1, false, "Avena", 1);

        Pedido pedido = pedidoService.confirmar(carrito).orElseThrow();

        assertEquals("P-024", pedido.getCodigo());
        assertEquals("P–024", pedido.getCodigoVisible());
        assertEquals(new BigDecimal("9.00"), pedido.getTotal());
        assertEquals("12 oz · Leche avena", pedido.getItems().get(0).getDetalle());
        assertEquals(36, pedido.getToken().length());
        assertTrue(carrito.isVacio());
    }

    @Test
    void resolver_variasLineasConsultaLosProductosUnaSolaVez() {
        Producto croissant = new Producto();
        croissant.setIdProducto(2);
        croissant.setNombre("Croissant");
        croissant.setCategoria(Producto.CategoriaProducto.panaderia);
        croissant.setPrecio(new BigDecimal("6.50"));
        when(productoService.obtenerVendible(1)).thenReturn(Optional.of(latte));
        when(productoService.obtenerVendible(2)).thenReturn(Optional.of(croissant));
        when(productoService.obtenerVendibles(any())).thenReturn(Map.of(1, latte, 2, croissant));
        pedidoService.agregarProducto(carrito, 1, false, "Entera", 1);
        pedidoService.agregarProducto(carrito, 1, true, "Avena", 1);
        pedidoService.agregarProducto(carrito, 2, false, null, 3);

        PedidoService.Resumen resumen = pedidoService.resolver(carrito);

        assertEquals(3, resumen.lineas().size());
        assertEquals(new BigDecimal("40.00"), resumen.total());   // 9 + (9 + 2.50) + 3 × 6.50
        verify(productoService, times(1)).obtenerVendibles(any());
        verify(menuService, never()).platosDeHoy();               // sin líneas de menú, no se consulta el menú
    }

    @Test
    void confirmar_carritoVacioNoCreaNada() {
        assertTrue(pedidoService.confirmar(carrito).isEmpty());
        verify(pedidoRepository, never()).save(any());
    }

    @Test
    void cambiarEstado_soloAvanzaUnPasoOCancela() {
        Pedido pedido = new Pedido();
        pedido.setEstado(Pedido.EstadoPedido.CONFIRMADO);
        when(pedidoRepository.findById(7)).thenReturn(Optional.of(pedido));

        assertThrows(IllegalArgumentException.class,
                () -> pedidoService.cambiarEstado(7, Pedido.EstadoPedido.ENTREGADO));

        pedidoService.cambiarEstado(7, Pedido.EstadoPedido.EN_PREPARACION);
        assertEquals(Pedido.EstadoPedido.EN_PREPARACION, pedido.getEstado());

        pedido.setEstado(Pedido.EstadoPedido.ENTREGADO);
        assertThrows(IllegalArgumentException.class,
                () -> pedidoService.cambiarEstado(7, Pedido.EstadoPedido.CANCELADO));
    }
}
