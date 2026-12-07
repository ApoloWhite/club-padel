package com.clubpadel.padel.socios;

import com.clubpadel.padel.compartido.ReglaNegocioException;
import com.clubpadel.padel.socios.internal.Categoria;
import com.clubpadel.padel.socios.internal.CategoriaRepository;
import com.clubpadel.padel.socios.internal.Socio;
import com.clubpadel.padel.socios.internal.SocioRepository;
import com.clubpadel.padel.usuarios.Rol;
import com.clubpadel.padel.usuarios.UsuarioService;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** API pública del módulo socios. */
@Service
@Transactional
public class SocioService {

    private final SocioRepository socios;
    private final CategoriaRepository categorias;
    private final UsuarioService usuarioService;

    public SocioService(SocioRepository socios, CategoriaRepository categorias, UsuarioService usuarioService) {
        this.socios = socios;
        this.categorias = categorias;
        this.usuarioService = usuarioService;
    }

    /** Da de alta un socio con su cuenta para iniciar sesión. Devuelve el idSocio. */
    public Long crear(DatosSocio datos, String email, String contrasena) {
        validar(datos);
        if (socios.existsByTipoDniAndDni(datos.tipoDni(), datos.dni())) {
            throw new ReglaNegocioException("Ya existe un socio con " + datos.tipoDni() + " " + datos.dni() + ".");
        }
        Long idUsuario = usuarioService.crear(email, contrasena, Rol.SOCIO);
        Socio socio = new Socio(datos.tipoDni(), datos.dni().trim(), datos.nombre().trim(),
                datos.apellido().trim(), datos.telefono(), idUsuario, categoria(datos.idCategoria()));
        return socios.save(socio).getIdSocio();
    }

    public void actualizar(Long idSocio, DatosSocio datos, String email) {
        validar(datos);
        Socio socio = buscar(idSocio);
        if (socios.existsByTipoDniAndDniAndIdSocioNot(datos.tipoDni(), datos.dni(), idSocio)) {
            throw new ReglaNegocioException("Ya existe otro socio con " + datos.tipoDni() + " " + datos.dni() + ".");
        }
        socio.actualizar(datos.tipoDni(), datos.dni().trim(), datos.nombre().trim(), datos.apellido().trim(),
                datos.telefono(), categoria(datos.idCategoria()));
        usuarioService.cambiarEmail(socio.getIdUsuario(), email);
    }

    public void cambiarContrasena(Long idSocio, String nueva) {
        usuarioService.cambiarContrasena(buscar(idSocio).getIdUsuario(), nueva);
    }

    /** La baja no borra al socio: desactiva su cuenta (fechaBaja) y ya no puede entrar. */
    public void darDeBaja(Long idSocio) {
        usuarioService.darDeBaja(buscar(idSocio).getIdUsuario());
    }

    public void reactivar(Long idSocio) {
        usuarioService.reactivar(buscar(idSocio).getIdUsuario());
    }

    @Transactional(readOnly = true)
    public List<SocioDatos> buscar(String texto) {
        List<Socio> encontrados = (texto == null || texto.isBlank())
                ? socios.findAllByOrderByApellidoAscNombreAsc()
                : socios.buscar(texto.trim());
        return encontrados.stream().map(this::aDatos).toList();
    }

    @Transactional(readOnly = true)
    public Optional<SocioDatos> porId(Long idSocio) {
        return socios.findById(idSocio).map(this::aDatos);
    }

    @Transactional(readOnly = true)
    public Optional<SocioDatos> porUsuario(Long idUsuario) {
        return socios.findByIdUsuario(idUsuario).map(this::aDatos);
    }

    /** Puede haber dos socios con el mismo número y distinto tipo de documento. */
    @Transactional(readOnly = true)
    public List<SocioDatos> porDni(String dni) {
        return socios.findByDni(dni.trim()).stream().map(this::aDatos).toList();
    }

    /** "Apellido, Nombre" de varios socios a la vez, para mostrar en listas de otros módulos. */
    @Transactional(readOnly = true)
    public Map<Long, String> nombres(Collection<Long> idsSocio) {
        return socios.findAllById(idsSocio).stream()
                .collect(Collectors.toMap(Socio::getIdSocio, s -> s.getApellido() + ", " + s.getNombre()));
    }

    @Transactional(readOnly = true)
    public long cantidad() {
        return socios.count();
    }

    @Transactional(readOnly = true)
    public List<CategoriaDatos> categorias() {
        return categorias.findAllByOrderByOrdenAsc().stream()
                .map(c -> new CategoriaDatos(c.getIdCategoria(), c.getNombre(), c.getOrden()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<Long, CategoriaDatos> categoriasPorId() {
        return categorias().stream().collect(Collectors.toMap(CategoriaDatos::idCategoria, Function.identity()));
    }

    private SocioDatos aDatos(Socio s) {
        return new SocioDatos(s.getIdSocio(), s.getTipoDni(), s.getDni(), s.getNombre(), s.getApellido(),
                s.getTelefono(), s.getIdUsuario(), usuarioService.emailDe(s.getIdUsuario()),
                usuarioService.estaActivo(s.getIdUsuario()),
                s.getCategoria().getIdCategoria(), s.getCategoria().getNombre());
    }

    private Socio buscar(Long idSocio) {
        return socios.findById(idSocio)
                .orElseThrow(() -> new ReglaNegocioException("No existe el socio " + idSocio + "."));
    }

    private Categoria categoria(Long idCategoria) {
        if (idCategoria == null) {
            throw new ReglaNegocioException("Elegí una categoría.");
        }
        return categorias.findById(idCategoria)
                .orElseThrow(() -> new ReglaNegocioException("No existe la categoría " + idCategoria + "."));
    }

    private static void validar(DatosSocio d) {
        if (d.tipoDni() == null || d.dni() == null || d.dni().isBlank()) {
            throw new ReglaNegocioException("El tipo y el número de documento son obligatorios.");
        }
        if (d.nombre() == null || d.nombre().isBlank() || d.apellido() == null || d.apellido().isBlank()) {
            throw new ReglaNegocioException("El nombre y el apellido son obligatorios.");
        }
    }
}
