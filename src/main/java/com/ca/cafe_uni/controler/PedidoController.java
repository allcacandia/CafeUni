package com.ca.cafe_uni.controler;

import com.ca.cafe_uni.model.Pedido;
import com.ca.cafe_uni.service.Carrito;
import com.ca.cafe_uni.service.PedidoService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.Duration;
import java.util.*;
import java.util.regex.Pattern;

/** 04 · Mi pedido, 06 · Confirmar pedido, 07 · Seguimiento, y las acciones del carrito. */
@Controller
public class PedidoController {

    /** Cookie con los tokens de los pedidos hechos desde este navegador. */
    static final String COOKIE_PEDIDOS = "cafeuni_pedidos";
    private static final int MAX_PEDIDOS_COOKIE = 10;
    private static final Pattern TOKEN = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    private final PedidoService pedidoService;
    private final Carrito carrito;

    public PedidoController(PedidoService pedidoService, Carrito carrito) {
        this.pedidoService = pedidoService;
        this.carrito = carrito;
    }

    @GetMapping("/pedido")
    public String misPedidos(@CookieValue(name = COOKIE_PEDIDOS, required = false) String cookie, Model model) {
        List<Pedido> pedidos = pedidoService.buscarPorTokens(leerTokens(cookie));
        model.addAttribute("enCurso", pedidos.stream().filter(p -> p.getEstado().isEnCurso()).toList());
        model.addAttribute("anteriores", pedidos.stream().filter(p -> !p.getEstado().isEnCurso()).limit(5).toList());
        model.addAttribute("carrito", pedidoService.resolver(carrito));
        model.addAttribute("pestana", "pedido");
        return "mi-pedido";
    }

    @PostMapping("/carrito/agregar")
    public String agregarProducto(@RequestParam Integer idProducto,
                                  @RequestParam(defaultValue = "normal") String tamano,
                                  @RequestParam(required = false) String leche,
                                  @RequestParam(defaultValue = "1") int cantidad,
                                  RedirectAttributes flash) {
        if (!pedidoService.agregarProducto(carrito, idProducto, "grande".equals(tamano), leche, cantidad)) {
            flash.addFlashAttribute("aviso", avisoNoAgregado());
            return "redirect:/carta";
        }
        return "redirect:/pedido/confirmar";
    }

    @PostMapping("/carrito/menu")
    public String agregarMenu(@RequestParam Integer idDetalle, RedirectAttributes flash) {
        if (!pedidoService.agregarMenu(carrito, idDetalle)) {
            flash.addFlashAttribute("aviso", avisoNoAgregado());
            return "redirect:/menu";
        }
        return "redirect:/pedido/confirmar";
    }

    @PostMapping("/carrito/quitar")
    public String quitar(@RequestParam String idLinea) {
        carrito.quitar(idLinea);
        return "redirect:/pedido/confirmar";
    }

    @GetMapping("/pedido/confirmar")
    public String confirmar(Model model) {
        PedidoService.Resumen resumen = pedidoService.resolver(carrito);
        model.addAttribute("resumen", resumen);
        if (resumen.huboCambios()) {
            model.addAttribute("aviso", "Algunos productos ya no están disponibles y se quitaron de tu pedido.");
        }
        model.addAttribute("carritoCantidad", carrito.getCantidadTotal());
        return "confirmar-pedido";
    }

    @PostMapping("/pedido/confirmar")
    public String crearPedido(@CookieValue(name = COOKIE_PEDIDOS, required = false) String cookie,
                              HttpServletRequest request, HttpServletResponse response,
                              RedirectAttributes flash) {
        Optional<Pedido> pedido = pedidoService.confirmar(carrito);
        if (pedido.isEmpty()) {
            flash.addFlashAttribute("aviso", "Tu pedido está vacío.");
            return "redirect:/pedido/confirmar";
        }
        List<String> tokens = new ArrayList<>(leerTokens(cookie));
        tokens.add(0, pedido.get().getToken());
        guardarTokens(tokens, request, response);
        return "redirect:/pedido/" + pedido.get().getToken();
    }

    @GetMapping("/pedido/{token:[0-9a-f-]{36}}")
    public String seguimiento(@PathVariable String token, Model model) {
        Pedido pedido = pedidoService.buscarPorToken(token)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        model.addAttribute("pedido", pedido);
        model.addAttribute("pestana", "pedido");
        return "seguimiento";
    }

    private static String avisoNoAgregado() {
        return "No se pudo agregar: el producto ya no está disponible o tu pedido llegó al máximo de "
                + Carrito.MAX_LINEAS + " productos.";
    }

    static List<String> leerTokens(String cookie) {
        if (cookie == null || cookie.isBlank()) return List.of();
        return Arrays.stream(cookie.split("\\."))
                .filter(t -> TOKEN.matcher(t).matches())
                .distinct()
                .limit(MAX_PEDIDOS_COOKIE)
                .toList();
    }

    private static void guardarTokens(List<String> tokens, HttpServletRequest request, HttpServletResponse response) {
        String valor = String.join(".", tokens.stream().distinct().limit(MAX_PEDIDOS_COOKIE).toList());
        ResponseCookie cookie = ResponseCookie.from(COOKIE_PEDIDOS, valor)
                .path("/")
                .maxAge(Duration.ofDays(30))
                .httpOnly(true)
                // Render termina HTTPS en su proxy y reenvía por HTTP con X-Forwarded-Proto
                .secure(request.isSecure() || "https".equalsIgnoreCase(request.getHeader("X-Forwarded-Proto")))
                .sameSite("Lax")
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
