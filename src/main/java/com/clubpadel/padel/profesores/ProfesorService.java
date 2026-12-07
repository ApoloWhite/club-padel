package com.clubpadel.padel.profesores;

import com.clubpadel.padel.compartido.ReglaNegocioException;
import com.clubpadel.padel.profesores.internal.Disponibilidad;
import com.clubpadel.padel.profesores.internal.Profesor;
import com.clubpadel.padel.profesores.internal.ProfesorRepository;
import com.clubpadel.padel.usuarios.Rol;
import com.clubpadel.padel.usuarios.UsuarioService;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** API pública del módulo profesores. */
@Service
@Transactional
public class ProfesorService {

    private final ProfesorRepository profesores;
    private final UsuarioService usuarioService;

    public ProfesorService(ProfesorRepository profesores, UsuarioService usuarioService) {
        this.profesores = profesores;
        this.usuarioService = usuarioService;
    }

    public Long crear(DatosProfesor datos, String email, String contrasena) {
        validar(datos);
        if (profesores.existsByTipoDniAndDni(datos.tipoDni(), datos.dni())) {
            throw new ReglaNegocioException("Ya existe un profesor con " + datos.tipoDni() + " " + datos.dni() + ".");
        }
        Long idUsuario = usuarioService.crear(email, contrasena, Rol.PROFESOR);
        Profesor profesor = new Profesor(datos.tipoDni(), datos.dni().trim(), datos.nombre().trim(),
                datos.apellido().trim(), datos.direccion(), datos.telefono(), idUsuario);
        return profesores.save(profesor).getIdProfesor();
    }

    public void actualizar(Long idProfesor, DatosProfesor datos, String email) {
        validar(datos);
        Profesor profesor = buscar(idProfesor);
        if (profesores.existsByTipoDniAndDniAndIdProfesorNot(datos.tipoDni(), datos.dni(), idProfesor)) {
            throw new ReglaNegocioException("Ya existe otro profesor con " + datos.tipoDni() + " " + datos.dni() + ".");
        }
        profesor.actualizar(datos.tipoDni(), datos.dni().trim(), datos.nombre().trim(), datos.apellido().trim(),
                datos.direccion(), datos.telefono());
        usuarioService.cambiarEmail(profesor.getIdUsuario(), email);
    }

    public void cambiarContrasena(Long idProfesor, String nueva) {
        usuarioService.cambiarContrasena(buscar(idProfesor).getIdUsuario(), nueva);
    }

    public void darDeBaja(Long idProfesor) {
        usuarioService.darDeBaja(buscar(idProfesor).getIdUsuario());
    }

    public void reactivar(Long idProfesor) {
        usuarioService.reactivar(buscar(idProfesor).getIdUsuario());
    }

    /** Agrega un bloque de trabajo. No puede pisarse con otro bloque del mismo día. */
    public void agregarDisponibilidad(Long idProfesor, DayOfWeek dia, LocalTime desde, LocalTime hasta) {
        if (dia == null || desde == null || hasta == null) {
            throw new ReglaNegocioException("Completá el día y las dos horas.");
        }
        if (!hasta.isAfter(desde)) {
            throw new ReglaNegocioException("La hora de fin tiene que ser posterior a la de inicio.");
        }
        Profesor profesor = buscar(idProfesor);
        Disponibilidad nueva = new Disponibilidad(dia, desde, hasta);
        if (profesor.getDisponibilidad().stream().anyMatch(d -> d.seSuperponeCon(nueva))) {
            throw new ReglaNegocioException("Ese horario se superpone con otro bloque del mismo día.");
        }
        profesor.getDisponibilidad().add(nueva);
    }

    /** El mismo bloque en varios días ("lunes a viernes de 8 a 12"). Si un día falla, no se guarda ninguno. */
    public void agregarDisponibilidad(Long idProfesor, Collection<DayOfWeek> dias, LocalTime desde, LocalTime hasta) {
        if (dias == null || dias.isEmpty()) {
            throw new ReglaNegocioException("Elegí al menos un día.");
        }
        for (DayOfWeek dia : dias) {
            agregarDisponibilidad(idProfesor, dia, desde, hasta);
        }
    }

    public void quitarDisponibilidad(Long idProfesor, DayOfWeek dia, LocalTime desde) {
        buscar(idProfesor).getDisponibilidad()
                .removeIf(d -> d.getDiaSemana() == dia && d.getHoraDesde().equals(desde));
    }

    /** ¿El profesor trabaja ese día durante todo ese horario? Lo usa el módulo agenda. */
    @Transactional(readOnly = true)
    public boolean trabajaEn(Long idProfesor, DayOfWeek dia, LocalTime desde, LocalTime hasta) {
        return buscar(idProfesor).getDisponibilidad().stream().anyMatch(d -> d.cubre(dia, desde, hasta));
    }

    @Transactional(readOnly = true)
    public List<ProfesorDatos> listar() {
        return profesores.findAllByOrderByApellidoAscNombreAsc().stream().map(this::aDatos).toList();
    }

    @Transactional(readOnly = true)
    public Optional<ProfesorDatos> porId(Long idProfesor) {
        return profesores.findById(idProfesor).map(this::aDatos);
    }

    @Transactional(readOnly = true)
    public Optional<ProfesorDatos> porUsuario(Long idUsuario) {
        return profesores.findByIdUsuario(idUsuario).map(this::aDatos);
    }

    @Transactional(readOnly = true)
    public Map<Long, String> nombres(Collection<Long> idsProfesor) {
        return profesores.findAllById(idsProfesor).stream()
                .collect(Collectors.toMap(Profesor::getIdProfesor, p -> p.getNombre() + " " + p.getApellido()));
    }

    private ProfesorDatos aDatos(Profesor p) {
        List<BloqueDisponibilidad> bloques = p.getDisponibilidad().stream()
                .sorted(Comparator.comparing(Disponibilidad::getDiaSemana).thenComparing(Disponibilidad::getHoraDesde))
                .map(d -> new BloqueDisponibilidad(d.getDiaSemana(), d.getHoraDesde(), d.getHoraHasta()))
                .toList();
        return new ProfesorDatos(p.getIdProfesor(), p.getTipoDni(), p.getDni(), p.getNombre(), p.getApellido(),
                p.getDireccion(), p.getTelefono(), p.getIdUsuario(), usuarioService.emailDe(p.getIdUsuario()),
                usuarioService.estaActivo(p.getIdUsuario()), bloques);
    }

    private Profesor buscar(Long idProfesor) {
        return profesores.findById(idProfesor)
                .orElseThrow(() -> new ReglaNegocioException("No existe el profesor " + idProfesor + "."));
    }

    private static void validar(DatosProfesor d) {
        if (d.tipoDni() == null || d.dni() == null || d.dni().isBlank()) {
            throw new ReglaNegocioException("El tipo y el número de documento son obligatorios.");
        }
        if (d.nombre() == null || d.nombre().isBlank() || d.apellido() == null || d.apellido().isBlank()) {
            throw new ReglaNegocioException("El nombre y el apellido son obligatorios.");
        }
    }
}
