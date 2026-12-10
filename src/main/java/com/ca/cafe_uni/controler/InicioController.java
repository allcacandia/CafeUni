package com.ca.cafe_uni.controler;

import com.ca.cafe_uni.model.Producto;
import com.ca.cafe_uni.service.ProductoService;
import com.ca.cafe_uni.service.VisitaService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.Optional;

/** 01 · Inicio: combo del día y los favoritos. */
@Controller
public class InicioController {

    private final ProductoService productoService;
    private final VisitaService visitaService;

    public InicioController(ProductoService productoService, VisitaService visitaService) {
        this.productoService = productoService;
        this.visitaService = visitaService;
    }

    @GetMapping("/")
    public String inicio(Model model, HttpServletRequest request) {
        visitaService.registrar(request);
        Optional<Producto> combo = productoService.comboDelDia();
        model.addAttribute("combo", combo.orElse(null));
        model.addAttribute("favoritos", productoService.favoritos(3, combo.map(Producto::getIdProducto).orElse(null)));
        model.addAttribute("pestana", "inicio");
        return "inicio";
    }
}
