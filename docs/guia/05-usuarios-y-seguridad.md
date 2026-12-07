# 5. Módulo compartido, usuarios y seguridad

## 5.1 `package-info.java`: la ficha del módulo

Cada módulo tiene uno:

```java
/**
 * Módulo usuarios: cuentas para iniciar sesión, roles y seguridad (Spring Security).
 * API pública: UsuarioService y Rol.
 */
package com.clubpadel.padel.usuarios;
```
Es un archivo especial de Java que solo documenta el paquete. Sirve para que cualquiera que abra la carpeta sepa qué hace el módulo y qué ofrece a los demás. Spring Modulith lo incluye en la documentación que genera.

## 5.2 Módulo `compartido`

Piezas chicas que usan todos los módulos. **No depende de nadie**: si dependiera, habría ciclos.

### `ReglaNegocioException.java`
```java
public class ReglaNegocioException extends RuntimeException {   // excepción "no chequeada":
    public ReglaNegocioException(String mensaje) {               // no hace falta declararla con throws
        super(mensaje);                                          // el mensaje se le muestra a la persona
    }
}
```
**Idea central del proyecto:** cuando una regla del club no se cumple, el servicio lanza esta excepción con un mensaje en castellano pensado para el usuario ("La clase está completa."). El controlador la atrapa y la muestra. Así hay dos tipos de error:

| Tipo | Ejemplo | Qué ve la persona |
|---|---|---|
| Regla de negocio (`ReglaNegocioException`) | "No tenés un plan vigente" | El mensaje exacto, en rojo, en la misma pantalla |
| Error del programa (cualquier otra excepción) | Se cayó la base | "Ocurrió un error inesperado" (no se muestran detalles técnicos) |

### `TipoDni.java`
```java
public enum TipoDni { DNI, PASAPORTE, OTRO }
```
Un `enum` es una lista cerrada de valores posibles. Está en `compartido` porque lo usan socios y profesores. Los valores coinciden con el `CHECK` de la base.

### `ConfiguracionReloj.java`
```java
@Configuration                                     // clase que define beans
class ConfiguracionReloj {                         // sin "public": nadie la usa directamente
    @Bean                                          // lo que devuelve este método se vuelve un bean
    Clock reloj(@Value("${app.zona-horaria}") String zonaHoraria) {  // lee la propiedad
        return Clock.system(ZoneId.of(zonaHoraria));                  // reloj real en hora argentina
    }
}
```
Cualquier clase que pida un `Clock` en su constructor recibe este. El motivo está en el capítulo 2.8.

### `Formato.java`
```java
@Component("formato")      // bean con nombre "formato": en Thymeleaf se usa como @formato.plata(...)
public class Formato {
    private static final Locale ARGENTINA = Locale.forLanguageTag("es-AR");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    ...
    public String dia(DayOfWeek dia) {                               // MONDAY → "Lunes"
        String nombre = dia.getDisplayName(TextStyle.FULL, ARGENTINA); // "lunes"
        return nombre.substring(0, 1).toUpperCase(ARGENTINA) + nombre.substring(1);  // "Lunes"
    }
    public String hora(LocalTime hora) { ... }     // 18:00 → "18:00"
    public String plata(BigDecimal monto) { ... }  // 56000 → "$ 56.000"
```
Junta en un solo lugar cómo se muestran fechas, horas y plata.

Recibe el `Clock` en el constructor (`public Formato(Clock reloj)`), porque algunas ayudas dependen de qué día es hoy:

| Método | Ejemplo |
|---|---|
| `diaCorto(fecha)` | "Lun" |
| `fechaLarga(fecha)` | "Lunes 7 de diciembre" |
| `diaRelativo(fecha)` | "Hoy", "Mañana" o "Martes 8/12" |
| `diasHasta(fecha)` | 45 (días que faltan) |
| `porcentaje(parte, total)` | 3 de 4 → 75, para el ancho de las barras |
| `iniciales("Pérez, Ana")` | "AP", para el círculo de cada persona |
 ¿Por qué hace falta `hora()`? Cuando en Thymeleaf escribís `'a ' + horaFin`, Spring convierte la hora con el formato del idioma y sale "7:30 p. m.". Con `@formato.hora(horaFin)` sale siempre "19:30".

### `ManejadorDeErrores.java`
```java
@ControllerAdvice                                   // aplica a TODOS los controladores
class ManejadorDeErrores {
    @ExceptionHandler(ReglaNegocioException.class)  // si un controlador deja escapar esta excepción...
    ModelAndView reglaNoCumplida(ReglaNegocioException e) {
        ModelAndView vista = new ModelAndView("error");   // ...muestra templates/error.html
        vista.addObject("mensaje", e.getMessage());       // con el mensaje
        vista.setStatus(HttpStatus.BAD_REQUEST);          // código HTTP 400
        return vista;
    }
}
```
Es la red de seguridad. Por ejemplo, si alguien abre `/admin/socios/999/editar` y ese socio no existe, ve "No existe el socio." en vez de una página técnica.

## 5.3 Módulo `usuarios`: las cuentas

### `Rol.java`
`enum Rol { ADMIN, PROFESOR, SOCIO }`. Es público porque otros módulos lo usan al crear cuentas.

### `internal/Usuario.java`
Explicado línea por línea en el capítulo 4.5. Lo propio de esta entidad:

```java
public boolean isActivo() { return fechaBaja == null; }   // activo = sin fecha de baja
public void darDeBaja(LocalDateTime cuando) { this.fechaBaja = cuando; }
public void reactivar() { this.fechaBaja = null; }
```
**Baja lógica:** las cuentas nunca se borran. Si se borrara un socio, se perderían sus cobros y su historial, y la base no lo permitiría, por las claves foráneas. Por eso se le pone fecha de baja.

### `UsuarioService.java`: la API del módulo

```java
@Service                // bean de tipo servicio
@Transactional          // cada método público corre en una transacción: todo o nada
public class UsuarioService {

    public static final int LARGO_MINIMO_CONTRASENA = 8;   // constante: un solo lugar para cambiarlo

    private final UsuarioRepository usuarios;       // final = se asigna una vez en el constructor
    private final PasswordEncoder passwordEncoder;
    private final Clock reloj;

    public UsuarioService(UsuarioRepository usuarios, PasswordEncoder passwordEncoder, Clock reloj) {
        ...                 // INYECCIÓN POR CONSTRUCTOR: Spring ve qué pide y se lo pasa
    }
```
**Inyección por constructor.** Este es el patrón que usan **todas** las clases del proyecto. No hay `@Autowired` en los campos. Ventajas:
- los campos son `final`;
- se ve de un vistazo qué necesita la clase;
- en una prueba podés crearla con `new` pasándole lo que quieras.

```java
public Long crear(String email, String contrasena, Rol rol) {
    String normalizado = normalizar(email);                  // " Ana@Club.com " → "ana@club.com"
    if (usuarios.existsByEmail(normalizado)) {
        throw new ReglaNegocioException("Ya existe una cuenta con el email " + normalizado + ".");
    }
    validarContrasena(contrasena);                           // 8 o más caracteres
    Usuario usuario = new Usuario(normalizado, passwordEncoder.encode(contrasena), rol, LocalDateTime.now(reloj));
    return usuarios.save(usuario).getIdUsuario();            // save devuelve la entidad con su id ya generado
}
```
- **`passwordEncoder.encode(contrasena)`**: la clave se cifra con **BCrypt** antes de guardarla. BCrypt es un *hash* de una sola vía: con el resultado no se puede obtener la clave original. Además usa una *sal* aleatoria, así que dos personas con la misma clave tienen hashes distintos. Si alguien roba la base, no obtiene las claves.
- El email se normaliza a minúsculas. Si no, `Ana@club.com` y `ana@club.com` serían dos cuentas.

```java
public void cambiarContrasenaPropia(String email, String actual, String nueva) {
    ...
    if (!passwordEncoder.matches(actual, usuario.getContrasena())) {   // compara la clave escrita
        throw new ReglaNegocioException("La contraseña actual no es correcta.");  // con el hash guardado
    }
```
Para cambiar tu propia clave tenés que saber la actual. Así, si alguien encuentra tu sesión abierta, no puede cambiártela.

```java
@Transactional(readOnly = true)      // solo lectura: PostgreSQL y Hibernate lo optimizan
public Optional<Long> idPorEmail(String email) { ... }
```
Los métodos que solo consultan llevan `readOnly = true`.

**Cambiar algo sin llamar a `save()`.** En `cambiarEmail` se hace `usuario.setEmail(normalizado)` y no hay `save()`. Una entidad leída dentro de una transacción está "administrada" por JPA: al terminar la transacción, Hibernate detecta qué cambió y hace el `UPDATE` solo. Esto se llama *dirty checking*, y se usa en todo el proyecto.

### `internal/AdministradorInicial.java`
```java
@Component
@Order(1)                                     // corre antes que DatosDemo (@Order(2))
class AdministradorInicial implements ApplicationRunner {   // ApplicationRunner = corre una vez al arrancar
    ...
    AdministradorInicial(..., @Value("${app.admin.email}") String email, @Value("${app.admin.password}") String contrasena)

    @Override
    public void run(ApplicationArguments args) {
        if (usuarios.existsByRol(Rol.ADMIN)) { return; }          // ya hay admin: no hace nada
        if (email.isBlank() || contrasena.isBlank()) {            // no configuraron el .env
            log.warn("No hay administrador. Definí ADMIN_EMAIL y ADMIN_PASSWORD en el .env y reiniciá.");
            return;
        }
        usuarioService.crear(email, contrasena, Rol.ADMIN);
```
Resuelve el problema del huevo y la gallina: para crear usuarios hay que ser admin, pero al principio no existe ninguno.

## 5.4 La seguridad, línea por línea

### `internal/ConfiguracionSeguridad.java`
```java
@Configuration
class ConfiguracionSeguridad {

    @Bean
    SecurityFilterChain filtroDeSeguridad(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(reglas -> reglas
                .requestMatchers("/login", "/css/**", "/error").permitAll()   // sin iniciar sesión
                .requestMatchers("/admin/**").hasRole("ADMIN")                // solo admin
                .requestMatchers("/socio/**").hasRole("SOCIO")                // solo socios
                .requestMatchers("/clases/**", "/cancha/**").hasAnyRole("ADMIN", "PROFESOR")
                .anyRequest().authenticated())                                // el resto: cualquiera logueado
```
**Un filtro** es código que se ejecuta **antes** de llegar a cualquier controlador. Spring Security revisa cada pedido contra estas reglas, **en orden**, y aplica la primera que coincida:
- `/**` significa "esta ruta y todo lo que cuelga de ella".
- Si no iniciaste sesión, te manda al login.
- Si iniciaste sesión pero tu rol no alcanza, responde **403 (prohibido)**.

Esta es la **primera línea de defensa**. Aunque un socio adivine la dirección `/admin/cobros`, no entra.

```java
            .formLogin(login -> login
                .loginPage("/login")              // nuestra pantalla de login (no la de Spring)
                .usernameParameter("email")       // el campo del formulario se llama "email", no "username"
                .defaultSuccessUrl("/", true)     // al entrar, siempre ir a "/" (que redirige según el rol)
                .permitAll())
            .logout(salir -> salir
                .logoutSuccessUrl("/login?salio") // al salir, al login con un aviso
                .permitAll());
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();      // el cifrado que usa UsuarioService
    }
}
```

**Protección CSRF (activada por defecto).** CSRF (*Cross-Site Request Forgery*) es un ataque en el que una página maliciosa hace que tu navegador envíe un formulario a nuestro sitio, aprovechando que tenés la sesión abierta. Por ejemplo, "anular cobro 5".

La defensa es que cada formulario lleva un **token secreto** que solo nuestras páginas conocen, y todo POST sin ese token se rechaza con 403. Thymeleaf lo agrega solo en todo `<form th:action="...">`, como un campo oculto `_csrf`. Por eso **todos los formularios usan `th:action` y no `action`**, y todas las acciones que cambian datos son POST, nunca GET.

### `internal/UsuarioDetailsService.java`
```java
@Service
class UsuarioDetailsService implements UserDetailsService {   // la interfaz que Spring Security espera
    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {     // Spring la llama al iniciar sesión
        Usuario usuario = usuarios.findByEmail(email.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new UsernameNotFoundException("No existe " + email));
        return User.withUsername(usuario.getEmail())
                .password(usuario.getContrasena())        // el hash: Spring lo compara con BCrypt
                .roles(usuario.getRol().name())           // "ADMIN" → autoridad "ROLE_ADMIN"
                .disabled(!usuario.isActivo())            // dado de baja = no puede entrar
                .build();
    }
}
```
Así se conecta Spring Security con **nuestra** tabla de usuarios. Hay un detalle: `.roles("ADMIN")` guarda la autoridad como `ROLE_ADMIN`. Por eso, en otras partes del código, se compara contra `"ROLE_ADMIN"`.

### `web/LoginController.java`
```java
@GetMapping("/login")
String login() { return "usuarios/login"; }    // devuelve el NOMBRE de la plantilla:
                                               // templates/usuarios/login.html

@GetMapping("/")
String inicio(Authentication autenticacion) {  // Spring pasa quién está logueado
    if (tieneRol(autenticacion, "ROLE_ADMIN")) { return "redirect:/admin"; }
    if (tieneRol(autenticacion, "ROLE_PROFESOR")) { return "redirect:/clases"; }
    return "redirect:/socio";
}
```
- Un método de controlador que devuelve `String` está indicando **qué plantilla mostrar**.
- Si el texto empieza con `redirect:`, el navegador va a esa otra dirección.
- La página `/admin` (el panel con los números del día) **no** está en este controlador: está en el módulo `panel` (capítulos 2 y 9), para que `usuarios` no dependa de `cobros` ni de `reservas`.
- La seguridad deja pasar sin sesión `/login`, `/css/**`, `/js/**`, `/img/**` y `/error`: los estilos, el JavaScript y los iconos tienen que cargarse también en la pantalla de login.

### `web/CuentaController.java`
```java
@PostMapping("/cuenta/contrasena")
String cambiarContrasena(@RequestParam String actual, @RequestParam String nueva,
                         @RequestParam String repetida, Principal principal,
                         RedirectAttributes flash) {
    try {
        if (!nueva.equals(repetida)) { throw new ReglaNegocioException("Las dos contraseñas nuevas no coinciden."); }
        usuarioService.cambiarContrasenaPropia(principal.getName(), actual, nueva);
        flash.addFlashAttribute("mensaje", "Contraseña cambiada.");
    } catch (ReglaNegocioException e) {
        flash.addFlashAttribute("error", e.getMessage());
    }
    return "redirect:/cuenta";
}
```
Este es el **patrón de todas las acciones POST** del proyecto. Conviene entenderlo bien:

1. `@RequestParam String actual` toma el campo `name="actual"` del formulario.
2. `Principal principal` es quien está logueado. `getName()` devuelve su email. **Nunca** se toma el usuario de un campo del formulario: se podría falsificar.
3. `try` → llama al servicio → `catch (ReglaNegocioException e)` guarda el mensaje.
4. `RedirectAttributes flash`: un atributo *flash* sobrevive **una** redirección y después desaparece.
5. Siempre termina en `redirect:`. Este patrón se llama **POST-Redirect-GET**: después de un POST se redirige a un GET. Así, si la persona aprieta F5, no se reenvía el formulario. Imaginá reservar dos veces o cobrar dos veces.

### `web/UsuarioActualAdvice.java`
```java
@ControllerAdvice                          // se aplica a todos los controladores
class UsuarioActualAdvice {
    public record UsuarioActual(String email, String rol) {
        public boolean esAdmin() { return "ADMIN".equals(rol); }   // "ADMIN".equals(...) y no al revés:
        ...                                                        // así no falla si rol es null
    }

    @ModelAttribute("usuarioActual")       // agrega "usuarioActual" al modelo de TODAS las pantallas
    UsuarioActual usuarioActual(Authentication autenticacion) {
        if (autenticacion == null || !autenticacion.isAuthenticated()) { return null; }
        String rol = autenticacion.getAuthorities().stream()   // las autoridades: ["ROLE_SOCIO"]
                .map(a -> a.getAuthority())
                .filter(a -> a.startsWith("ROLE_"))
                .map(a -> a.substring("ROLE_".length()))       // "ROLE_SOCIO" → "SOCIO"
                .findFirst()
                .orElse("");
        return new UsuarioActual(autenticacion.getName(), rol);
    }
}
```
El menú de `fragmentos.html` usa `usuarioActual.esAdmin()` para mostrar solo las opciones de cada rol.

**Mostrar u ocultar un enlace no es seguridad.** Es comodidad. La seguridad real está en `ConfiguracionSeguridad` y en los controles de cada servicio.

## 5.5 Las tres capas de seguridad del proyecto

| Capa | Qué protege | Ejemplo |
|---|---|---|
| 1. Filtro por URL | Quién entra a cada sección | Un socio no abre `/admin/**` |
| 2. Pertenencia en el servicio | Que cada uno toque solo lo suyo | `ReservaService.cancelar` verifica que la reserva sea del socio logueado: "Esa reserva no es tuya." |
| 3. Restricciones en la base | Que nunca queden datos inválidos | `CHECK (pases_usados BETWEEN 0 AND pases_totales)` |

Además:
- las claves se guardan con BCrypt;
- los formularios tienen CSRF;
- los secretos están fuera del código;
- la base solo acepta conexiones desde la propia computadora (`127.0.0.1`).


## 5.6 Endurecimiento de la seguridad

### Freno a quien prueba contraseñas: `IntentosDeIngreso`
Sin límite, un programa puede probar miles de contraseñas por minuto ("fuerza bruta"). `usuarios/internal/IntentosDeIngreso.java` cuenta los fallos **por email**:
- 5 fallos seguidos → la cuenta queda bloqueada 15 minutos;
- entrar bien borra los fallos;
- se guarda en memoria (`ConcurrentHashMap`) y usa el `Clock`, así las pruebas pueden "adelantar el reloj".

```java
registros.compute(clave(email), (k, r) -> {          // compute es atómico: dos intentos a la vez no se pisan
    int fallos = (r == null || vencido(r, ahora)) ? 1 : r.fallos() + 1;
    return new Registro(fallos, fallos >= MAXIMO_FALLOS ? ahora.plus(BLOQUEO) : null);
});
```

Cómo se conecta con Spring Security:
1. `UsuarioDetailsService` marca la cuenta con `.accountLocked(intentos.estaBloqueado(email))`. Spring rechaza una cuenta bloqueada **antes** de mirar la contraseña, así que ni la correcta sirve.
2. En `ConfiguracionSeguridad`, el `failureHandler` cuenta el fallo si fue `BadCredentialsException` (contraseña mala o email inexistente: Spring no distingue, para no revelar qué emails existen). Si fue `LockedException`, manda a `/login?bloqueado`.
3. El `successHandler` borra los fallos y manda a `/`.

Contra: alguien podría bloquear a propósito la cuenta de otro, probando 5 veces con su email. Por eso el bloqueo es corto (15 minutos) y se libera solo.

### Política de seguridad de contenido (CSP)
```java
.contentSecurityPolicy(csp -> csp.policyDirectives(
        "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; "
        + "img-src 'self' data:; form-action 'self'; frame-ancestors 'none'; base-uri 'self'; object-src 'none'"))
```
Le dice al navegador: "solo ejecutá scripts que vengan de archivos de este sitio". Si alguien lograra meter `<script>robar()</script>` en un nombre de socio, el navegador **no lo ejecutaría**. Para que esto funcione, **no puede haber JavaScript escrito dentro del HTML**:
- `onchange="this.form.submit()"` pasó a ser `data-autoenviar`;
- `onsubmit="return confirm('…')"` pasó a ser `data-confirmar="…"`;
- los dos manejan `static/js/app.js`, que se carga en todas las páginas;
- el script de la cancha pasó a `static/js/cancha.js`.

`frame-ancestors 'none'` impide que otro sitio muestre el nuestro dentro de un marco invisible para engañar al usuario (*clickjacking*).

### Cookie de sesión
En `application.properties`:
- `http-only=true`: JavaScript no puede leer la cookie. Si hubiera un script malicioso, no podría robar la sesión;
- `same-site=lax`: la cookie no viaja en formularios enviados desde otros sitios (refuerza el CSRF);
- `timeout=30m`: la sesión se cierra sola si no se usa.

### Las pruebas: `SeguridadTest`
Prueba por HTTP, con `MockMvc`, lo que intentaría un atacante:
- sin sesión, todo lleva al login;
- cada rol solo entra a lo suyo (un socio en `/admin/socios` recibe 403);
- un POST sin token CSRF se rechaza;
- las cabeceras de seguridad están;
- 5 fallos bloquean, incluso con la clave correcta, y a los 16 minutos se desbloquea.
