package com.clubpadel.padel.cobros.web;

import com.clubpadel.padel.cobros.CobroDatos;
import com.clubpadel.padel.cobros.CobroService;
import com.clubpadel.padel.cobros.CuotaDatos;
import com.clubpadel.padel.cobros.MedioPago;
import com.clubpadel.padel.compartido.ReglaNegocioException;
import com.clubpadel.padel.planes.PlanService;
import com.clubpadel.padel.socios.SocioService;
import com.clubpadel.padel.usuarios.UsuarioService;
import java.security.Principal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** La caja: vender planes, cobrar cuotas y anular cobros. */
@Controller
@RequestMapping("/admin/cobros")
class CobrosAdminController {

    private final CobroService cobroService;
    private final SocioService socioService;
    private final PlanService planService;
    private final UsuarioService usuarioService;

    CobrosAdminController(CobroService cobroService, SocioService socioService, PlanService planService,
                          UsuarioService usuarioService) {
        this.cobroService = cobroService;
        this.socioService = socioService;
        this.planService = planService;
        this.usuarioService = usuarioService;
    }

    @ModelAttribute("mediosPago")
    MedioPago[] mediosPago() {
        return MedioPago.values();
    }

    /**
     * Últimos cobros con buscador por socio o descripción y filtro por estado:
     * /admin/cobros?q=ana&estado=saldo
     */
    @GetMapping
    String lista(@RequestParam(required = false) String q,
                 @RequestParam(defaultValue = "todos") String estado, Model model) {
        List<CobroDatos> ultimos = cobroService.ultimos(300);
        Map<Long, String> nombres = socioService.nombres(ultimos.stream().map(CobroDatos::idSocio).toList());
        String buscado = (q == null) ? "" : q.trim().toLowerCase(Locale.ROOT);
        List<CobroDatos> filtrados = ultimos.stream()
                .filter(c -> buscado.isEmpty()
                        || nombres.getOrDefault(c.idSocio(), "").toLowerCase(Locale.ROOT).contains(buscado)
                        || c.descripcion().toLowerCase(Locale.ROOT).contains(buscado)
                        || String.valueOf(c.codigoCobro()).equals(buscado))
                .filter(c -> switch (estado) {
                    case "saldo" -> !c.anulado() && c.saldo().signum() > 0;      // deben algo
                    case "vencidas" -> !c.anulado() && c.cuotas().stream().anyMatch(CuotaDatos::vencida);
                    case "pagados" -> !c.anulado() && c.saldo().signum() == 0;
                    case "anulados" -> c.anulado();
                    default -> true;
                })
                .toList();
        model.addAttribute("q", q);
        model.addAttribute("estado", estado);
        model.addAttribute("cobros", filtrados);
        model.addAttribute("nombres", nombres);
        model.addAttribute("cobradoMes", cobroService.cobradoEsteMes());
        model.addAttribute("cuotasVencidas", cobroService.cuotasVencidas().size());
        return "cobros/lista";
    }

    @GetMapping("/nuevo")
    String nuevo(@RequestParam(required = false) Long idSocio, Model model) {
        model.addAttribute("socios", socioService.buscar(null).stream().filter(s -> s.activo()).toList());
        model.addAttribute("planes", planService.activos());
        model.addAttribute("idSocio", idSocio);
        return "cobros/nuevo";
    }

    @PostMapping("/nuevo")
    String registrar(@RequestParam Long idSocio, @RequestParam Long codigoPlan,
                     @RequestParam(defaultValue = "1") int cantidadCuotas, @RequestParam MedioPago medioPago,
                     Principal principal, RedirectAttributes flash) {
        try {
            Long codigo = cobroService.registrarCompra(idSocio, codigoPlan, cantidadCuotas, medioPago,
                    idUsuario(principal));
            flash.addFlashAttribute("mensaje", "Cobro registrado. El socio ya tiene su plan con pases.");
            return "redirect:/admin/cobros/" + codigo;
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/cobros/nuevo?idSocio=" + idSocio;
        }
    }

    @GetMapping("/{codigo}")
    String detalle(@PathVariable Long codigo, Model model) {
        CobroDatos cobro = cobroService.porCodigo(codigo)
                .orElseThrow(() -> new ReglaNegocioException("No existe el cobro."));
        model.addAttribute("cobro", cobro);
        model.addAttribute("socio", socioService.porId(cobro.idSocio()).orElseThrow());
        return "cobros/detalle";
    }

    @PostMapping("/{codigo}/pagos/{idPago}")
    String pagarCuota(@PathVariable Long codigo, @PathVariable Long idPago, @RequestParam MedioPago medioPago,
                      Principal principal, RedirectAttributes flash) {
        try {
            cobroService.registrarPago(idPago, medioPago, idUsuario(principal));
            flash.addFlashAttribute("mensaje", "Cuota cobrada.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/cobros/" + codigo;
    }

    @PostMapping("/{codigo}/anular")
    String anular(@PathVariable Long codigo, RedirectAttributes flash) {
        try {
            cobroService.anular(codigo);
            flash.addFlashAttribute("mensaje",
                    "Cobro anulado. Se anuló su plan y se cancelaron las reservas pendientes.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/cobros/" + codigo;
    }

    private Long idUsuario(Principal principal) {
        return usuarioService.idPorEmail(principal.getName()).orElseThrow();
    }
}
