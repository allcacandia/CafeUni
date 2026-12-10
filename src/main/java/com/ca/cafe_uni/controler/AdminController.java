package com.ca.cafe_uni.controler;

import com.ca.cafe_uni.model.Pedido;
import com.ca.cafe_uni.model.TipoMenu;
import com.ca.cafe_uni.service.PedidoService;
import java.math.BigDecimal;
import java.util.Map;

import com.ca.cafe_uni.model.MenuDiario;
import com.ca.cafe_uni.model.Producto;
import com.ca.cafe_uni.service.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.ui.Model;
import org.springframework.web.multipart.MultipartFile;


import java.io.IOException;
import java.util.List;

@Controller
@RequestMapping("/gestion-interna")
public class AdminController {

    private final LoginAttemptService loginAttemptService;
    private final HttpServletRequest request;
    private final ProductoService productoService;
    private final MenuService menuService;
    private final ReporteService reporteService;
    private final ReporteExcelService reporteExcelService;
    private final ImagenService imagenService;
    private final PedidoService pedidoService;
    private static final Logger logger = LoggerFactory.getLogger(AdminController.class);


    public AdminController(LoginAttemptService loginAttemptService, HttpServletRequest request, ProductoService productoService, MenuService menuService, ReporteService reporteService, ReporteExcelService reporteExcelService, ImagenService imagenService, PedidoService pedidoService) {
        this.loginAttemptService = loginAttemptService;
        this.request = request;
        this.productoService = productoService;
        this.menuService = menuService;
        this.reporteService = reporteService;
        this.reporteExcelService = reporteExcelService;
        this.imagenService = imagenService;
        this.pedidoService = pedidoService;
    }

    @GetMapping("/login")
    public String login(@RequestParam(required = false) String error, Model model) {
        String ip = request.getRemoteAddr();

        if (loginAttemptService.estaBloqueado(ip)) {
            model.addAttribute("bloqueado", true);
            model.addAttribute("segundos", loginAttemptService.segundosRestantes(ip));
            return "admin/login";
        }

        if (error != null) {
            model.addAttribute("error", "Usuario o contraseña incorrectos.");
        }
        return "admin/login";
    }

    @GetMapping("/producto")
    public String producto(@RequestParam(required = false) Boolean guardado,
                           @RequestParam(required = false) String error, Model model) {
        model.addAttribute("producto", new Producto());
        cargarListasProducto(model);
        model.addAttribute("guardado", guardado);
        if ("precio".equals(error)) {
            model.addAttribute("errorEdicion", "Los productos de la carta necesitan un precio.");
        }
        return "admin/producto";
    }

    private void cargarListasProducto(Model model) {
        model.addAttribute("productos", productoService.listarTodos());
        model.addAttribute("categorias", Producto.CategoriaProducto.values());
    }

    /** Los productos de la carta (café, panadería, comida) se venden sueltos: necesitan precio. */
    private static boolean faltaPrecio(Producto producto) {
        return producto.getCategoria() != null && producto.getCategoria().isCarta() && producto.getPrecio() == null;
    }

    @PostMapping("/producto/guardar")
    public String guardarProducto(@Valid @ModelAttribute Producto producto,
                                  BindingResult result,
                                  @RequestParam("file") MultipartFile imagen,
                                  Model model) throws IOException {

        logger.info("Guardando nuevo producto: {}", producto.getNombre());

        if (imagen.isEmpty()) {
            result.rejectValue("imagen", "error.imagen", "La imagen es obligatoria");
        }
        if (faltaPrecio(producto)) {
            result.rejectValue("precio", "error.precio", "Los productos de la carta necesitan un precio");
        }

        if (result.hasErrors()) {
            cargarListasProducto(model);
            return "admin/producto";
        }

        String nombreArchivo;
        try {
            nombreArchivo = imagenService.guardar(imagen);
        } catch (Exception e) {
            logger.error("Error al procesar la imagen: {}", imagen.getOriginalFilename(), e);
            result.rejectValue("imagen", "error.imagen",
                    "El archivo de imagen no es válido. Asegúrate de que sea un JPG, PNG, GIF o WebP real.");
            cargarListasProducto(model);
            return "admin/producto";
        }

        producto.setImagen(nombreArchivo);
        productoService.guardar(producto);

        return "redirect:/gestion-interna/producto?guardado=true";
    }

    @GetMapping("/producto/editar/{id}")
    public String editarProductoForm(@PathVariable Integer id, Model model) {
        model.addAttribute("productoEditar", productoService.obtenerPorId(id));
        cargarListasProducto(model);
        model.addAttribute("producto", new Producto());
        return "admin/producto";
    }

    @PostMapping("/producto/actualizar/{id}")
    public String actualizarProducto(@PathVariable Integer id,
                                     @ModelAttribute Producto producto,
                                     @RequestParam(value = "file", required = false) MultipartFile imagen) throws IOException {
        if (faltaPrecio(producto) || producto.getNombre() == null || producto.getNombre().isBlank()) {
            return "redirect:/gestion-interna/producto?error=precio";
        }
        productoService.actualizar(id, producto, imagen);
        return "redirect:/gestion-interna/producto?actualizado=true";
    }

    @PostMapping("/producto/eliminar/{id}")
    public String eliminarProducto(@PathVariable Integer id) {
        productoService.eliminar(id);
        return "redirect:/gestion-interna/producto?eliminado=true";
    }

    @GetMapping("/publicarMenu")
    public String menu(@RequestParam(required = false) Boolean publicado, Model model) {
        MenuDiario menuHoy = menuService.obtenerMenuHoyConDetalles();
        model.addAttribute("menuExiste", menuHoy != null);
        model.addAttribute("menuHoy", menuHoy);

        if (menuHoy != null) {
            model.addAttribute("detallesHoy", menuService.obtenerDetallesDisponibles(menuHoy.getIdMenu()));
        }

        model.addAttribute("tiposMenu", menuService.listarTiposMenu());
        model.addAttribute("platos", productoService.listarPorCategoria("plato"));
        model.addAttribute("entradas", productoService.listarPorCategoria("entrada"));
        model.addAttribute("postres", productoService.listarPorCategoria("postre"));
        model.addAttribute("publicado", publicado);
        return "admin/publicarMenu";
    }

    @PostMapping("/publicarMenu/publicar")
    public String publicarMenu(@RequestParam List<Integer> ejecutivo,
                               @RequestParam List<Integer> estudiantil,
                               @RequestParam(required = false) List<Integer> entrada,
                               @RequestParam(required = false) List<Integer> postre) {

        logger.info("Admin publicando menú del día");

        menuService.publicarMenu(ejecutivo, estudiantil, entrada, postre);
        return "redirect:/gestion-interna/publicarMenu?publicado=true";
    }

    @PostMapping("/publicarMenu/eliminar")
    public String eliminarMenu() {
        menuService.eliminarMenuHoy();
        return "redirect:/gestion-interna/publicarMenu";
    }

    @PostMapping("/publicarMenu/editarDetalle")
    public String editarDetalle(@RequestParam Integer idDetalle,
                                @RequestParam Integer idProducto) {
        menuService.actualizarDetalle(idDetalle, idProducto);
        return "redirect:/gestion-interna/publicarMenu";
    }

    /** Precio de cada tipo de menú. Llegan como precio_{idTipoMenu}; vacío = sin precio (no se puede pedir). */
    @PostMapping("/publicarMenu/precios")
    public String guardarPreciosMenu(@RequestParam Map<String, String> params) {
        for (TipoMenu tipo : menuService.listarTiposMenu()) {
            String valor = params.get("precio_" + tipo.getIdTipoMenu());
            if (valor == null) continue;
            BigDecimal precio;
            try {
                precio = valor.isBlank() ? null : new BigDecimal(valor.trim().replace(',', '.'));
            } catch (NumberFormatException e) {
                return "redirect:/gestion-interna/publicarMenu?errorPrecio=true";
            }
            if (precio != null && precio.signum() < 0) {
                return "redirect:/gestion-interna/publicarMenu?errorPrecio=true";
            }
            menuService.actualizarPrecioTipo(tipo.getIdTipoMenu(), precio);
        }
        return "redirect:/gestion-interna/publicarMenu?precios=true";
    }

    @GetMapping("/pedidos")
    public String pedidos(Model model) {
        model.addAttribute("pendientes", pedidoService.pendientes());
        model.addAttribute("cerrados", pedidoService.cerradosHoy());
        return "admin/pedidos";
    }

    @PostMapping("/pedidos/{id}/estado")
    public String cambiarEstadoPedido(@PathVariable Integer id, @RequestParam Pedido.EstadoPedido estado) {
        try {
            pedidoService.cambiarEstado(id, estado);
        } catch (IllegalArgumentException e) {
            logger.warn("Cambio de estado rechazado: {}", e.getMessage());
        }
        return "redirect:/gestion-interna/pedidos";
    }

    @GetMapping("/reportes")
    public String reportes(Model model) {
        return "redirect:/gestion-interna/dashboard";
    }

    @GetMapping("/reportes/excel")
    public ResponseEntity<byte[]> descargarReporteExcel() throws IOException {
        byte[] excelBytes = reporteExcelService.generarReporteCompleto();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", "reporte-cafeteria.xlsx");

        return ResponseEntity.ok()
                .headers(headers)
                .body(excelBytes);
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        model.addAttribute("masPedidosHoy", reporteService.masPedidosHoy());
        model.addAttribute("masPedidosSemana", reporteService.masPedidosSemana());
        model.addAttribute("pedidosHoy", reporteService.pedidosHoy());
        model.addAttribute("pedidosPendientes", pedidoService.pendientes().size());
        model.addAttribute("visitasSemana", reporteService.visitasUltimos7Dias());
        model.addAttribute("visitasPorDispositivo", reporteService.visitasPorDispositivo());
        return "admin/dashboard";
    }
}