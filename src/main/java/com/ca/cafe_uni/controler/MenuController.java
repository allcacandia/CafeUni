package com.ca.cafe_uni.controler;

import com.ca.cafe_uni.service.MenuService;
import com.ca.cafe_uni.service.VisitaService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;
import java.util.Locale;

/** 03 · Menú del día. */
@Controller
public class MenuController {

    private final MenuService menuService;
    private final VisitaService visitaService;

    public MenuController(MenuService menuService, VisitaService visitaService) {
        this.menuService = menuService;
        this.visitaService = visitaService;
    }

    @GetMapping("/menu")
    public String menu(Model model, HttpServletRequest request) {
        visitaService.registrar(request);
        MenuService.MenuDeHoy menu = menuService.menuDeHoy();
        model.addAttribute("platos", menu.platos());
        List<String> acompanamientos = menu.acompanamientos().stream()
                .map(d -> d.getProducto().getNombre().toLowerCase(Locale.ROOT))
                .distinct().toList();
        model.addAttribute("acompanamientos", acompanamientos.isEmpty() ? null
                : "Con " + unir(acompanamientos) + ".");
        model.addAttribute("pestana", "menu");
        return "menu";
    }

    /** ["sopa", "gelatina", "fruta"] → "sopa, gelatina y fruta". */
    static String unir(List<String> textos) {
        if (textos.size() == 1) return textos.get(0);
        return String.join(", ", textos.subList(0, textos.size() - 1)) + " y " + textos.get(textos.size() - 1);
    }
}
