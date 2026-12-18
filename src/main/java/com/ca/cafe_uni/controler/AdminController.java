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
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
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
        model.addAttribute("fechaHoy", LocalDate.now(ZONA_PERU)
                .format(java.time.format.DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", java.util.Locale.forLanguageTag("es-PE"))));
        model.addAttribute("pedidosHoy", reporteService.pedidosHoy());
        model.addAttribute("pedidosPendientes", pedidoService.pendientes().size());
        model.addAttribute("barrasHoy", barrasRelativas(reporteService.masPedidosHoy()));
        model.addAttribute("barrasSemana", barrasRelativas(reporteService.masPedidosSemana()));

        List<Barra> visitas = visitasPorDia(reporteService.visitasUltimos7Dias());
        model.addAttribute("visitasDias", visitas);
        model.addAttribute("totalVisitasSemana", visitas.stream().mapToLong(Barra::getValor).sum());

        List<Barra> dispositivos = partesDelTotal(reporteService.visitasPorDispositivo());
        model.addAttribute("dispositivos", dispositivos);
        model.addAttribute("totalVisitas", dispositivos.stream().mapToLong(Barra::getValor).sum());
        model.addAttribute("dispositivoPrincipal", dispositivos.isEmpty() ? null : dispositivos.get(0));
        model.addAttribute("donaGradiente", gradienteDona(dispositivos));
        return "admin/dashboard";
    }

    // ── Datos de los gráficos del dashboard ─────────────────────────────────

    private static final ZoneId ZONA_PERU = ZoneId.of("America/Lima");
    private static final String[] DIAS = {"Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom"};
    /** Colores de las porciones de la dona, en el mismo orden que la leyenda (ver admin.css). */
    private static final String[] COLORES_DONA = {"var(--verde)", "var(--tinta)", "var(--info)", "var(--aviso)", "var(--tenue)"};

    /** Barras con el tamaño relativo al mayor valor (el primero, porque vienen ordenadas de mayor a menor). */
    private static List<Barra> barrasRelativas(Map<String, Long> datos) {
        long max = datos.values().stream().mapToLong(Long::longValue).max().orElse(1);
        List<Barra> barras = new ArrayList<>();
        boolean primera = true;
        for (Map.Entry<String, Long> e : datos.entrySet()) {
            barras.add(new Barra(e.getKey(), null, e.getValue(), porcentaje(e.getValue(), max), primera));
            primera = false;
        }
        return barras;
    }

    /** Siete columnas, de hace 6 días a hoy; los días sin visitas valen 0. */
    private static List<Barra> visitasPorDia(Map<String, Long> porFecha) {
        LocalDate hoy = LocalDate.now(ZONA_PERU);
        Map<LocalDate, Long> valores = new HashMap<>();
        for (Map.Entry<String, Long> e : porFecha.entrySet()) {
            try {
                valores.put(LocalDate.parse(e.getKey().substring(0, 10)), e.getValue());
            } catch (RuntimeException ignorada) {
                // fecha con otro formato: se omite del gráfico
            }
        }
        long max = Math.max(1, valores.values().stream().mapToLong(Long::longValue).max().orElse(1));
        List<Barra> dias = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate dia = hoy.minusDays(i);
            long valor = valores.getOrDefault(dia, 0L);
            String etiqueta = i == 0 ? "Hoy" : DIAS[dia.getDayOfWeek().getValue() - 1];
            dias.add(new Barra(etiqueta, String.valueOf(dia.getDayOfMonth()), valor, porcentaje(valor, max), i == 0));
        }
        return dias;
    }

    /** Porciones de un total (para la dona), de mayor a menor. */
    private static List<Barra> partesDelTotal(Map<String, Long> datos) {
        long total = Math.max(1, datos.values().stream().mapToLong(Long::longValue).sum());
        List<Barra> partes = new ArrayList<>();
        datos.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .forEach(e -> partes.add(new Barra(nombreDispositivo(e.getKey()), null, e.getValue(),
                        porcentaje(e.getValue(), total), partes.isEmpty())));
        return partes;
    }

    private static String nombreDispositivo(String clave) {
        if (clave == null) return "Desconocido";
        return switch (clave) {
            case "Movil-Android" -> "Android";
            case "Movil-iPhone" -> "iPhone";
            case "Escritorio" -> "Computadora";
            default -> clave;
        };
    }

    /** conic-gradient de la dona: cada dispositivo ocupa su parte del círculo. */
    private static String gradienteDona(List<Barra> partes) {
        long total = partes.stream().mapToLong(Barra::getValor).sum();
        if (total == 0) return "conic-gradient(var(--suave) 0 100%)";
        StringBuilder sb = new StringBuilder("conic-gradient(");
        double acumulado = 0;
        for (int i = 0; i < partes.size(); i++) {
            double inicio = acumulado;
            acumulado += partes.get(i).getValor() * 100.0 / total;
            if (i > 0) sb.append(", ");
            sb.append(COLORES_DONA[Math.min(i, COLORES_DONA.length - 1)])
              .append(String.format(java.util.Locale.ROOT, " %.2f%% %.2f%%", inicio, acumulado));
        }
        return sb.append(")").toString();
    }

    private static int porcentaje(long valor, long base) {
        if (base <= 0) return 0;
        return (int) Math.round(valor * 100.0 / base);
    }
}