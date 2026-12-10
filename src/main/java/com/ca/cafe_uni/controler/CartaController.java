package com.ca.cafe_uni.controler;

import com.ca.cafe_uni.model.Producto;
import com.ca.cafe_uni.model.Producto.CategoriaProducto;
import com.ca.cafe_uni.service.ProductoService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.List;

/** 02 · Carta y 05 · Detalle de producto. */
@Controller
public class CartaController {

    private final ProductoService productoService;

    public CartaController(ProductoService productoService) {
        this.productoService = productoService;
    }

    @GetMapping("/carta")
    public String carta(@RequestParam(required = false) String cat,
                        @RequestParam(required = false) String q,
                        Model model) {
        CategoriaProducto categoria = Arrays.stream(CategoriaProducto.values())
                .filter(c -> c.isCarta() && c.name().equals(cat))
                .findFirst().orElse(null);
        String busqueda = (q == null) ? "" : q.strip();
        if (busqueda.length() > 60) busqueda = busqueda.substring(0, 60);

        List<Producto> productos = productoService.listarCarta(categoria, busqueda);
        model.addAttribute("productos", productos);
        model.addAttribute("categorias", List.of(CategoriaProducto.cafe, CategoriaProducto.panaderia,
                CategoriaProducto.comida));
        model.addAttribute("categoriaActual", categoria);
        model.addAttribute("q", busqueda);
        model.addAttribute("pestana", "carta");
        return "carta";
    }

    @GetMapping("/producto/{id}")
    public String detalle(@PathVariable Integer id, Model model) {
        Producto producto = productoService.obtenerVendible(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        model.addAttribute("producto", producto);
        model.addAttribute("tiposLeche", Producto.TIPOS_LECHE);
        return "detalle-producto";
    }
}
