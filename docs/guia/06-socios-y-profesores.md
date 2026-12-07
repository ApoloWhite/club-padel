# 6. Socios y profesores

Estos dos módulos tienen la estructura más "de manual". Si entendés `socios` completo, entendés el esqueleto de todos los demás.

## 6.1 Las piezas de un módulo típico

```
socios/
├── DatosSocio.java        record de ENTRADA: lo que se carga en el alta o la edición
├── SocioDatos.java        record de SALIDA: lo que el módulo muestra a los demás
├── CategoriaDatos.java    record de salida para las categorías
├── SocioService.java      API pública
├── internal/
│   ├── Socio.java, Categoria.java                  entidades
│   └── SocioRepository.java, CategoriaRepository.java
└── web/
    ├── SocioForm.java               lo que viaja desde el formulario HTML
    └── SociosAdminController.java   las pantallas
```

¿Por qué tres objetos parecidos (`SocioForm`, `DatosSocio`, `Socio`)? Porque cada uno tiene un trabajo distinto:

| Objeto | Vive en | Trabajo |
|---|---|---|
| `SocioForm` | `web` | Recibir lo que escribió la persona. Es mutable (Spring llama a sus setters) y tiene las reglas de formato (`@Email`, `@NotBlank`) |
| `DatosSocio` | API | Llevar esos datos al servicio. Es inmutable (record) y no sabe nada de la web |
| `Socio` | `internal` | La fila de la base. Solo la toca el propio módulo |
| `SocioDatos` | API | Lo que ven los demás módulos y las pantallas. Inmutable, con datos ya combinados (incluye email y categoría) |

## 6.2 Los records

```java
public record DatosSocio(TipoDni tipoDni, String dni, String nombre, String apellido,
                         String telefono, Long idCategoria) { }
```
Un `record` declara en una línea una clase con:
- campos `private final`;
- un constructor con todos los campos;
- métodos de lectura con **el mismo nombre del campo, sin "get"**: `datos.dni()`, no `datos.getDni()`;
- `equals`, `hashCode` y `toString`.

Se pueden agregar métodos:

```java
public record SocioDatos(Long idSocio, ..., String categoria) {
    public String nombreCompleto() { return apellido + ", " + nombre; }   // "Pérez, Ana"
}
```

## 6.3 `internal/Socio.java`

```java
@Column(nullable = false, unique = true)
private Long idUsuario;                     // la cuenta: es de OTRO módulo → se guarda el número

@ManyToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "id_categoria")
private Categoria categoria;                // la categoría: es de ESTE módulo → relación JPA
```
Esta es la regla 2 del capítulo 2, aplicada:
- `@ManyToOne` significa que muchos socios tienen una categoría.
- `LAZY` significa que la categoría se carga de la base **recién cuando se usa**. Si listás socios y no mostrás la categoría, no se consulta.
- `@JoinColumn` indica la columna de la clave foránea.

```java
public Socio(TipoDni tipoDni, String dni, ..., Long idUsuario, Categoria categoria) {
    this.idUsuario = idUsuario;
    actualizar(tipoDni, dni, nombre, apellido, telefono, categoria);   // reutiliza el método de edición
}
```
El constructor reutiliza `actualizar(...)` para no repetir las mismas seis asignaciones.

`Categoria` no tiene constructor público ni setters: las categorías se cargan por migración y no se editan desde el programa.

## 6.4 `internal/SocioRepository.java`

```java
@EntityGraph(attributePaths = "categoria")
@Query("""
        select s from Socio s
        where lower(s.nombre) like lower(concat('%', :texto, '%'))
           or lower(s.apellido) like lower(concat('%', :texto, '%'))
           or s.dni like concat('%', :texto, '%')
        order by s.apellido, s.nombre
        """)
List<Socio> buscar(@Param("texto") String texto);
```
- `"""..."""` es un *text block* de Java: texto de varias líneas.
- `like '%texto%'` busca "contiene". `lower()` en los dos lados hace que no importen las mayúsculas.
- `:texto` es un parámetro con nombre. `@Param("texto")` lo conecta con el argumento del método. Los parámetros **nunca** se pegan con `+` dentro del texto de la consulta: eso permitiría **inyección SQL**.

## 6.5 `SocioService.java`

```java
public Long crear(DatosSocio datos, String email, String contrasena) {
    validar(datos);                                                   // 1. reglas mínimas
    if (socios.existsByTipoDniAndDni(datos.tipoDni(), datos.dni())) { // 2. documento repetido
        throw new ReglaNegocioException("Ya existe un socio con " + ...);
    }
    Long idUsuario = usuarioService.crear(email, contrasena, Rol.SOCIO); // 3. cuenta (otro módulo)
    Socio socio = new Socio(..., idUsuario, categoria(datos.idCategoria()));
    return socios.save(socio).getIdSocio();                            // 4. guardar
}
```
Como el servicio es `@Transactional`, **todo** pasa en una transacción. Si `socios.save` fallara después de crear la cuenta, la cuenta también se deshace. No quedan cuentas huérfanas.

¿Por qué se revisa el DNI repetido si la base ya tiene `UNIQUE`? Para dar un **mensaje claro**. La base igual protege si dos personas cargan el mismo DNI exactamente a la vez.

```java
public void darDeBaja(Long idSocio) {
    usuarioService.darDeBaja(buscar(idSocio).getIdUsuario());   // la baja es de la cuenta
}
```

```java
@Transactional(readOnly = true)
public List<SocioDatos> porDni(String dni) { ... }   // devuelve LISTA: puede haber DNI 123 y PASAPORTE 123
```

```java
public Map<Long, String> nombres(Collection<Long> idsSocio) {
    return socios.findAllById(idsSocio).stream()
            .collect(Collectors.toMap(Socio::getIdSocio, s -> s.getApellido() + ", " + s.getNombre()));
}
```
Este método existe por la regla 2: `cobros` y `reservas` solo tienen el `idSocio`. Cuando necesitan mostrar nombres, piden **todos juntos en una consulta**, en lugar de uno por uno.

**Lectura de streams**, que se usan mucho en el proyecto:

```java
socios.findAllById(ids)                  // List<Socio>
      .stream()                          // abre el "flujo" de elementos
      .filter(s -> s.activo())           // se queda con los que cumplen
      .map(this::aDatos)                 // transforma cada uno (Socio → SocioDatos)
      .toList();                         // junta el resultado en una lista
```
`s -> s.activo()` es una **lambda**: una función corta, "dado s, devolvé s.activo()". `this::aDatos` es una **referencia a método**, otra forma de escribir `s -> this.aDatos(s)`.

```java
private SocioDatos aDatos(Socio s) { ... usuarioService.emailDe(s.getIdUsuario()) ... }
```
Convierte la entidad en el record de salida, y agrega datos de otro módulo: el email y si está activo.

## 6.6 `web/SocioForm.java`

```java
@NotNull(message = "Elegí el tipo de documento.")
private TipoDni tipoDni = TipoDni.DNI;                // valor inicial: el formulario arranca con DNI

@NotBlank(message = "El documento es obligatorio.")  // no null, no vacío, no solo espacios
@Pattern(regexp = "[A-Za-z0-9]{5,20}", message = "Solo letras y números, entre 5 y 20.")
private String dni;

@Email(message = "El email no es válido.")
private String email;
```
- Las anotaciones de **Jakarta Validation** son reglas de **formato**. Se revisan antes de llamar al servicio, cuando el controlador usa `@Valid`.
- `message` es lo que ve la persona debajo del campo.
- `@Pattern` usa una **expresión regular**: `[A-Za-z0-9]` es una letra o un número, y `{5,20}` significa entre 5 y 20 de esos caracteres.

```java
public static SocioForm desde(SocioDatos s) { ... }   // para EDITAR: llena el formulario con lo guardado
public DatosSocio aDatos() { ... }                    // para GUARDAR: convierte a lo que pide el servicio
```
Los getters y setters del final son obligatorios: Spring los usa para llenar el objeto con lo que llega del navegador. Thymeleaf los usa para mostrar los valores.

## 6.7 `web/SociosAdminController.java`: el esqueleto de todos los controladores

```java
@Controller                         // controlador que devuelve pantallas HTML
@RequestMapping("/admin/socios")    // prefijo de todas sus rutas
class SociosAdminController {       // sin "public": nadie más lo usa
```

```java
@ModelAttribute                     // se ejecuta ANTES de cada método de este controlador
void datosComunes(Model model) {
    model.addAttribute("tiposDni", TipoDni.values());        // para el <select> de tipo de documento
    model.addAttribute("categorias", socioService.categorias());
}
```
El **Model** es la "mochila" de datos que el controlador le pasa a la plantilla. Lo que se agrega con `addAttribute("nombre", valor)` se usa en el HTML como `${nombre}`.

```java
@GetMapping                                   // GET /admin/socios  (y /admin/socios?q=ana)
String lista(@RequestParam(required = false) String q, Model model) {
    model.addAttribute("q", q);
    model.addAttribute("socios", socioService.buscar(q));
    return "socios/lista";                    // templates/socios/lista.html
}
```

**El alta, en dos pasos: GET muestra el formulario vacío y POST lo procesa.**

```java
@GetMapping("/nuevo")
String nuevo(Model model) {
    model.addAttribute("form", new SocioForm());
    return "socios/form";
}

@PostMapping("/nuevo")
String crear(@Valid @ModelAttribute("form") SocioForm form, BindingResult errores, RedirectAttributes flash) {
```
- `@ModelAttribute("form") SocioForm form`: Spring crea un `SocioForm` y lo llena con los campos del formulario (`nombre=Ana&dni=...`).
- `@Valid` revisa las anotaciones de `SocioForm`.
- `BindingResult errores` recibe los errores encontrados. **Tiene que ir justo después** del parámetro validado. Si no está, Spring lanza una excepción en vez de dejarte manejar los errores.

```java
    if (form.getContrasena() == null || form.getContrasena().length() < 8) {
        errores.rejectValue("contrasena", "corta", "La contraseña inicial tiene que tener al menos 8 caracteres.");
    }                                     // error de UN campo, agregado a mano
    if (errores.hasErrors()) {
        return "socios/form";             // vuelve a mostrar el formulario CON lo que escribió y los errores
    }
    try {
        socioService.crear(form.aDatos(), form.getEmail(), form.getContrasena());
    } catch (ReglaNegocioException e) {
        errores.reject("regla", e.getMessage());   // error GENERAL (no de un campo): "Ya existe un socio..."
        return "socios/form";
    }
    flash.addFlashAttribute("mensaje", "Socio creado.");
    return "redirect:/admin/socios";      // POST-Redirect-GET
}
```
Hay dos niveles de validación, y conviene distinguirlos:

| Dónde | Qué valida | Ejemplo |
|---|---|---|
| Formulario (`@Valid`) | Formato de cada campo | "El email no es válido." |
| Servicio (`ReglaNegocioException`) | Reglas que necesitan la base o varios datos | "Ya existe un socio con DNI 30111222." |

Cuando hay errores, **no** se redirige: se devuelve la vista directamente para conservar lo que la persona escribió. Cuando sale bien, sí se redirige.

```java
@GetMapping("/{id}/editar")                 // /admin/socios/7/editar
String editar(@PathVariable Long id, Model model) {   // @PathVariable toma el {id} de la ruta
```

## 6.8 Módulo `profesores`: lo que tiene de distinto

Es casi idéntico a `socios`. Tiene `ProfesorForm`, `ProfesorService` y `ProfesoresAdminController`, con el mismo patrón. Lo nuevo es la **disponibilidad**.

### `internal/Disponibilidad.java`: un `@Embeddable`
```java
@Embeddable                       // no es una entidad: no tiene id propio, vive "dentro" del profesor
public class Disponibilidad {
    private DayOfWeek diaSemana;
    private LocalTime horaDesde;
    private LocalTime horaHasta;

    public boolean cubre(DayOfWeek dia, LocalTime desde, LocalTime hasta) {
        return diaSemana == dia && !desde.isBefore(horaDesde) && !hasta.isAfter(horaHasta);
    }
```
`cubre` responde "¿este bloque contiene entero el horario pedido?". Para el bloque lunes 08:00–12:00:

| Pedido | ¿Cubre? | Por qué |
|---|---|---|
| lunes 09:00–10:30 | Sí | Empieza después de las 08:00 y termina antes de las 12:00 |
| lunes 11:00–12:30 | No | Termina después de las 12:00 |
| martes 09:00–10:00 | No | Otro día |

`!desde.isBefore(horaDesde)` se lee "desde **no** es antes que horaDesde", o sea, `desde >= horaDesde`. Java no tiene `>=` para horas; se arma así.

```java
    public boolean seSuperponeCon(Disponibilidad otra) {
        return diaSemana == otra.diaSemana
                && horaDesde.isBefore(otra.horaHasta) && otra.horaDesde.isBefore(horaHasta);
    }
```
Es la **fórmula clásica de superposición de intervalos**: A y B se pisan si A empieza antes de que termine B **y** B empieza antes de que termine A. Se usa también en `Agenda`. Vale la pena aprenderla.

```java
    @Override
    public boolean equals(Object o) {
        return o instanceof Disponibilidad d && diaSemana == d.diaSemana && horaDesde.equals(d.horaDesde);
    }
    @Override
    public int hashCode() { return Objects.hash(diaSemana, horaDesde); }
```
Dos bloques son "el mismo" si coinciden día y hora de inicio, igual que la clave primaria de la tabla. Hace falta porque se guardan en un `Set`, que usa `equals` y `hashCode` para no repetir. `o instanceof Disponibilidad d` comprueba el tipo y, si coincide, lo guarda en la variable `d`.

### `internal/Profesor.java`
```java
@ElementCollection                                    // una colección de @Embeddable
@CollectionTable(name = "disponibilidad_profesor",    // guardada en esta tabla
                 joinColumns = @JoinColumn(name = "id_profesor"))
private Set<Disponibilidad> disponibilidad = new HashSet<>();
```
JPA se encarga de la tabla: si agregás un elemento al `Set`, hace `INSERT`; si lo sacás, hace `DELETE`. Por eso `ProfesorService.quitarDisponibilidad` solo hace `removeIf(...)`.

### `ProfesorService.trabajaEn(...)`
```java
public boolean trabajaEn(Long idProfesor, DayOfWeek dia, LocalTime desde, LocalTime hasta) {
    return buscar(idProfesor).getDisponibilidad().stream().anyMatch(d -> d.cubre(dia, desde, hasta));
}
```
Lo usa el módulo `agenda` para no permitir clases fuera del horario del profesor. Fijate que `agenda` **pregunta** y nunca ve la entidad `Profesor`.

### `ProfesoresAdminController`: horas desde el formulario
```java
@PostMapping("/{id}/disponibilidad")
String agregarDisponibilidad(@PathVariable Long id, @RequestParam(required = false) DayOfWeek dia,
        @RequestParam(required = false) @DateTimeFormat(pattern = "HH:mm") LocalTime desde, ...
```
- Un `<input type="time">` envía texto como `"17:00"`. `@DateTimeFormat(pattern = "HH:mm")` le dice a Spring cómo convertirlo a `LocalTime`.
- Un enum (`DayOfWeek`) se convierte solo desde su nombre (`"MONDAY"`).
- `required = false` deja que el servicio dé el mensaje "Completá el día y las dos horas." en vez de un error técnico 400.

Al crear un profesor se redirige a **editar**, para que el admin cargue enseguida sus horarios.
