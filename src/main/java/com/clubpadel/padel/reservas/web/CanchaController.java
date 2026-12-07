package com.clubpadel.padel.reservas.web;

import com.clubpadel.padel.reservas.ReservaService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * La pantalla que queda abierta en la cancha (tablet o celular del profesor).
 * El socio escribe su DNI antes de que empiece la clase y queda PRESENTE.
 */
@Controller
@RequestMapping("/cancha")
class CanchaController {

    private final ReservaService reservaService;

    CanchaController(ReservaService reservaService) {
        this.reservaService = reservaService;
    }

    @GetMapping
    String pantalla() {
        return "reservas/cancha";
    }

    @PostMapping
    String ingresar(@RequestParam(required = false) String dni, Model model) {
        model.addAttribute("resultado", reservaService.registrarIngreso(dni));
        return "reservas/cancha";
    }
}
