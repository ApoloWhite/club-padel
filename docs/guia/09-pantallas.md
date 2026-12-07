# 9. Las pantallas (Thymeleaf y CSS)

## 9.1 Cómo funciona Thymeleaf

Las pantallas se arman **en el servidor**:
1. El controlador llena el `Model` y devuelve un nombre, por ejemplo `"socios/lista"`.
2. Thymeleaf abre `src/main/resources/templates/socios/lista.html`.
3. Reemplaza los atributos `th:...` con los datos.
4. Le envía al navegador **HTML común**. El navegador nunca ve `th:`.

Una ventaja: el archivo es HTML válido. El texto de ejemplo dentro de las etiquetas, como `<td th:text="${s.dni()}">30111222</td>`, se ve si abrís el archivo directamente, y Thymeleaf lo reemplaza con el dato real.

### Las expresiones

| Expresión | Significado | Ejemplo |
|---|---|---|
| `${...}` | Un dato del modelo | `${socio.nombre()}` |
| `*{...}` | Un campo del objeto del formulario (`th:object`) | `*{email}` |
| `@{...}` | Una dirección del sitio; agrega el contexto y arma parámetros | `@{/admin/socios/{id}/editar(id=${s.idSocio()})}` → `/admin/socios/7/editar` |
| `~{...}` | Un fragmento de otra plantilla | `~{fragmentos :: encabezado}` |
| `@bean` | Un bean de Spring | `${@formato.plata(p.precio())}` |
| `#...` | Utilidades de Thymeleaf | `${#numbers.sequence(1, 6)}`, `#fields.hasGlobalErrors()` |

Llamar métodos de records: `${s.nombre()}` con paréntesis. Los records no tienen `getNombre()`. En clases comunes con getters, como `MedioPago`, se puede escribir `${m.etiqueta}` y Thymeleaf llama a `getEtiqueta()`.

### Los atributos más usados

| Atributo | Qué hace |
|---|---|
| `th:text="${x}"` | Pone el texto, **escapado**. Si alguien carga `<script>` como nombre, se muestra como texto y no se ejecuta. Esto protege contra ataques **XSS** |
| `th:if` / `th:unless` | Muestra el elemento si se cumple (o si no se cumple) la condición |
| `th:each="s : ${socios}"` | Repite el elemento por cada ítem |
| `th:href`, `th:action`, `th:value` | Ponen ese atributo HTML con un valor calculado |
| `th:classappend` | Agrega una clase CSS a las que ya tiene |
| `th:field="*{nombre}"` | En formularios: pone `id`, `name` y `value` del campo, todo junto |
| `th:errors="*{nombre}"` | Muestra el error de validación de ese campo |
| `th:replace` | Reemplaza el elemento por un fragmento |
| `th:block` | Una etiqueta que agrupa y desaparece: sirve para `th:if` sobre varias cosas |

## 9.2 `fragmentos.html`: lo que se repite

```html
<head th:fragment="head(titulo)">                   <!-- fragmento con un parámetro -->
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">  <!-- clave para celulares -->
    <title th:text="${titulo} + ' · Club de pádel'">Club de pádel</title>
    <link rel="stylesheet" th:href="@{/css/app.css}">
</head>
```
Cada página lo usa así: `<head th:replace="~{fragmentos :: head('Socios')}"></head>`.

**Iconos.** Todos los iconos están en **un solo archivo**, `static/img/iconos.svg`. Cada uno es un `<symbol id="socios">`, y se dibuja así:
```html
<svg th:fragment="icono(nombre)" class="icono" aria-hidden="true">
    <use th:href="@{/img/iconos.svg} + '#' + ${nombre}"/>
</svg>
<!-- en cualquier página: -->
<svg th:replace="~{fragmentos :: icono('socios')}"></svg>
```
- `<use>` copia el símbolo del archivo. El navegador lo descarga una sola vez.
- Los iconos usan `stroke="currentColor"`: toman el color del texto que los rodea.
- `aria-hidden="true"`: el lector de pantalla los saltea, porque siempre van al lado de un texto que dice lo mismo.

**El menú resalta dónde estás.** `RutaActualAdvice` (en `compartido`) agrega a todas las pantallas la dirección actual:
```java
@ModelAttribute("rutaActual")
String rutaActual(HttpServletRequest pedido) { return pedido.getRequestURI(); }   // por ej. "/admin/socios"
```
y el menú la compara:
```html
<nav class="menu" th:with="ruta=${rutaActual ?: ''}">     <!-- ?: = "si es null, usá ''" -->
    <a th:href="@{/admin/socios}" th:classappend="${ruta.startsWith('/admin/socios')} ? 'activo'">Socios</a>
```
`th:classappend` **agrega** la clase `activo` sin borrar las que ya tiene. El CSS pinta de blanco el enlace activo.

Sin la línea `viewport`, el celular muestra la página como si fuera una pantalla de computadora achicada.

```html
<nav class="menu" th:if="${usuarioActual != null}">     <!-- el menú solo si hay sesión -->
    <th:block th:if="${usuarioActual.esAdmin()}">
        <a th:href="@{/admin/socios}">Socios</a> ...
    </th:block>
    ...
    <form th:action="@{/logout}" method="post"><button type="submit">Salir</button></form>
</nav>
```
El botón **Salir** está en el encabezado. **Salir es un formulario POST, no un enlace.** Spring Security exige POST con CSRF para cerrar sesión. Si fuera un enlace, otra página podría cerrarte la sesión sin que quieras.

```html
<div th:fragment="mensajes">
    <div class="mensaje" th:if="${mensaje}" th:text="${mensaje}" role="status"></div>
    <div class="error" th:if="${error}" th:text="${error}" role="alert"></div>
</div>
```
Aquí se muestran los *flash* `mensaje` y `error` de los controladores. `role="status"` y `role="alert"` hacen que los lectores de pantalla, que usan personas ciegas, anuncien el mensaje.

```html
<div th:fragment="errores-globales" class="error" th:if="${#fields.hasGlobalErrors()}">
    <p th:each="e : ${#fields.globalErrors()}" th:text="${e}"></p>
</div>
```
Muestra los errores de `errores.reject(...)`: las reglas de negocio que no son de un campo. Funciona porque se incluye **dentro** de un `<form th:object>`.

## 9.3 Una lista con buscador y filtros: `socios/lista.html`

Hay **dos formas de filtrar** en el sistema, y conviene saber cuándo usar cada una:

| | Filtro en el servidor | Filtro instantáneo (9.9) |
|---|---|---|
| Cómo | un formulario GET que recarga la página | JavaScript oculta lo que no coincide |
| Cuándo | listas que pueden ser largas: socios, cobros | lo que ya está en pantalla: clases de la semana, alumnos, agenda |
| Ventaja | no manda a la pantalla miles de filas | responde mientras escribís |

Socios usa el primero:
```html
<form class="barra-filtros" th:action="@{/admin/socios}" method="get" role="search">
    <input type="search" name="q" th:value="${q}" placeholder="Nombre, apellido o DNI">
    <select name="categoria" onchange="this.form.submit()"> ... </select>   <!-- al cambiar, busca -->
    <label class="chip"><input type="radio" name="estado" value="activos"
           th:checked="${estado == 'activos'}" onchange="this.form.submit()"><span>Activos</span></label>
```
- La búsqueda es GET porque no cambia datos. Así la dirección (`/admin/socios?q=ana&estado=todos`) se puede guardar o compartir.
- `th:value` y `th:checked` vuelven a poner lo que buscaste, para que no se borre al recargar.
- Los **chips** son radios disfrazados: el `<input>` es transparente y está encima del `<span>`; el CSS pinta el `<span>` que sigue a un radio marcado (`.chip input:checked + span`). Como por dentro siguen siendo radios, funcionan con el teclado y el lector de pantalla.

El controlador recibe los filtros, todos opcionales:
```java
@GetMapping
String lista(@RequestParam(required = false) String q,
             @RequestParam(defaultValue = "activos") String estado,    // si no viene, "activos"
             @RequestParam(required = false) Long categoria, Model model) {
    List<SocioDatos> todos = socioService.buscar(q);
    List<SocioDatos> filtrados = todos.stream()
            .filter(s -> switch (estado) {          // switch que devuelve un valor (Java 14+)
                case "activos" -> s.activo();
                case "baja" -> !s.activo();
                default -> true;
            })
            .filter(s -> categoria == null || categoria.equals(s.idCategoria()))
            .toList();
```
`cobros/lista.html` funciona igual, con los filtros "Con saldo", "Vencidas", "Pagados" y "Anulados".

```html
<tr th:each="s : ${socios}">
    <td th:text="${s.nombreCompleto()}">Pérez, Ana</td>
    <td><span class="estado" th:classappend="${s.activo()} ? 'activo' : 'inactivo'"
              th:text="${s.activo()} ? 'Activo' : 'De baja'">Activo</span></td>
    <td class="acciones">
        <a th:href="@{/admin/socios/{id}/editar(id=${s.idSocio()})}">Editar</a>
```
`@{/admin/socios/{id}/editar(id=${s.idSocio()})}` reemplaza `{id}` por el valor que va entre paréntesis.

## 9.4 Un formulario: `socios/form.html`

La misma plantilla sirve para **crear y editar**:

```html
<form class="formulario tarjeta" method="post" th:object="${form}"
      th:action="${socio == null} ? @{/admin/socios/nuevo} : @{/admin/socios/{id}/editar(id=${socio.idSocio()})}">
```
- Si no hay `socio` en el modelo, es un alta; si hay, es una edición.
- `th:object="${form}"` une el formulario con el `SocioForm` del modelo.

```html
<input id="nombre" th:field="*{nombre}" required>
<div class="error-campo" th:errors="*{nombre}"></div>
```
- `th:field="*{nombre}"` genera `id="nombre" name="nombre" value="Ana"`. Por el `name`, Spring sabe a qué setter llamar al recibirlo. Por el `value`, si hubo un error, el campo conserva lo que escribió la persona.
- `required` es una validación **del navegador**: avisa antes de enviar. Es una comodidad, no seguridad, porque se puede saltear. La validación real es la del servidor.

```html
<select id="idCategoria" th:field="*{idCategoria}" required>
    <option value="">Elegí…</option>
    <option th:each="c : ${categorias}" th:value="${c.idCategoria()}" th:text="${c.nombre()}">Cuarta</option>
</select>
```
Con `th:field` en el `<select>`, Thymeleaf marca solo la opción que coincide con el valor guardado.

```html
<form onsubmit="return confirm('¿Dar de baja a este socio?')" th:if="${socio.activo()}" method="post" ...>
```
Las acciones peligrosas piden confirmación. Si `confirm` devuelve `false`, el formulario no se envía.

## 9.5 La pantalla del socio: `reservas/socio.html`

Está pensada **primero para celular**, en cuatro bloques:
1. **Su plan**, en una tarjeta verde: número grande de pases, una barra, cuántos días faltan para el vencimiento y hasta cuántas horas antes puede cancelar. Si no tiene plan, la tarjeta es gris; si debe cuotas, aparece un aviso rojo.
   ```html
   <section class="hero" th:if="${plan != null}" th:with="dias=${@formato.diasHasta(plan.fechaVencimiento())}">
       <strong th:text="${plan.pasesRestantes()}">6</strong>
       <div class="barra" role="img" th:attr="aria-label=${plan.pasesRestantes() + ' de ' + plan.pasesTotales() + ' pases'}">
           <span th:style="${'width:' + @formato.porcentaje(plan.pasesRestantes(), plan.pasesTotales()) + '%'}"></span>
   ```
   - `th:with` crea una variable que vale solo dentro de esa etiqueta.
   - La barra es un `<div>` de fondo claro con un `<span>` adentro, cuyo ancho es el porcentaje. `Formato.porcentaje` lo limita entre 0 y 100.
   - El número también está escrito en texto: la barra ayuda a ver, pero no es la única forma de enterarse.
2. **Mis clases, en tres grupos** (hoy, próximas y canceladas). El controlador separa la lista de `reservaService.proximas(...)` con tres filtros:
   ```java
   model.addAttribute("deHoy", desdeHoy.stream()
           .filter(r -> r.fechaClase().equals(hoy) && r.estado() != EstadoReserva.CANCELADA).toList());
   ```
   Las tres usan el mismo fragmento `fila-reserva(r)` de `fragmentos.html`. Así la fila se escribe una sola vez, y si cambia, cambia en los tres lugares. Las canceladas van en un `<details>`: queda cerrado hasta que el socio lo toca.

   Cada fila tiene el botón de cancelar:
   ```html
   <button th:text="${r.devuelvePaseSiCancela()} ? 'Cancelar' : 'Cancelar (pierde el pase)'">
   ```
   El socio sabe **antes** de tocar si va a perder el pase.
3. **Reservar una clase**, agrupado por día:
   ```html
   <section class="dia-clases" th:each="dia : ${clasesPorDia}" data-grupo>   <!-- recorre el Map -->
       <h3 th:text="${@formato.diaRelativo(dia.key)}">Hoy</h3>                  <!-- la clave: la fecha -->
       <div class="clase" th:each="c : ${dia.value}">                 <!-- el valor: la lista de clases -->
       ...
       <form th:if="${!c.yaReservada() and c.libres() > 0 and plan != null and !cuotaVencida}" ...>
           <input type="hidden" name="idAgenda" th:value="${c.clase().idAgenda()}">
           <input type="hidden" name="fecha" th:value="${c.clase().fecha()}">
           <button class="boton chico" type="submit">Reservar</button>
   ```
   El botón solo aparece si se puede reservar. **Pero el servidor vuelve a controlar todo**: alguien podría enviar el formulario igual.

   Arriba de las clases hay **filtros instantáneos** (9.9): día, turno (mañana, tarde o noche), profesor y "solo con lugar". Cada clase lleva sus datos en atributos `data-*` para que el filtro los compare:
   ```html
   <div class="clase" data-item
        th:data-dia="${c.clase().fecha()}"
        th:data-turno="${c.clase().horaInicio().hour < 13 ? 'manana' : (c.clase().horaInicio().hour < 19 ? 'tarde' : 'noche')}"
        th:data-profesor="${c.clase().idProfesor()}"
        th:data-libre="${c.libres() > 0 or c.yaReservada()}">
   ```
   **Atención:** desde Thymeleaf 3.1, dentro de un atributo `data-*` (o `on*`) **no se puede llamar a un bean** como `@formato`. Es una protección contra inyección de código, y si lo hacés la página falla con *"Instantiation of new objects and access to static classes or parameters is forbidden in this context"*. Por eso el turno se calcula con una expresión simple sobre la hora.
4. **Clases anteriores**, dentro de un `<details>`: aparece cerrado y se abre al tocarlo, sin JavaScript.

Las horas se muestran con `@formato.hora(...)`, por lo explicado en el capítulo 5.

## 9.6 La cancha: `reservas/cancha.html`

```html
<div th:if="${resultado != null}" class="resultado" th:classappend="${resultado.ok()} ? 'ok' : 'mal'" role="status">
    <h2 th:text="${resultado.titulo()}">¡Hola, Ana!</h2>
    <p th:text="${resultado.detalle()}">Clase de las 18:00.</p>
</div>
<form method="post" th:action="@{/cancha}" id="form-dni">
    <input id="dni" name="dni" inputmode="numeric" autocomplete="off" maxlength="20" required autofocus>
    <div class="teclado" aria-hidden="true">
        <button type="button" data-tecla="1">1</button> ...
```
- `inputmode="numeric"`: en una tablet, aparece el teclado numérico.
- `autocomplete="off"`: el navegador no sugiere el DNI del socio anterior.
- `autofocus`: el cursor ya está en el campo.
- `type="button"`: estos botones **no** envían el formulario, solo escriben.
- `data-tecla="1"`: un dato propio guardado en el botón, que JavaScript lee con `boton.dataset.tecla`.

```html
<script th:if="${resultado != null}" th:inline="javascript">
    setTimeout(() => { window.location.href = /*[[@{/cancha}]]*/ '/cancha'; }, 8000);
</script>
```
A los 8 segundos vuelve a la pantalla limpia, lista para el siguiente socio.
- `th:inline="javascript"` permite usar expresiones Thymeleaf dentro del script.
- `/*[[...]]*/ '/cancha'` es la forma de escribirlas: Thymeleaf reemplaza todo por el valor calculado, y si abrís el archivo sin servidor queda `'/cancha'`.

```javascript
const campo = document.getElementById('dni');
document.querySelectorAll('.teclado button').forEach(boton => {
    boton.addEventListener('click', () => {
        const tecla = boton.dataset.tecla;
        if (tecla === 'borrar') campo.value = campo.value.slice(0, -1);      // borra el último
        else if (tecla === 'ok') document.getElementById('form-dni').requestSubmit();  // envía
        else campo.value += tecla;                                            // agrega el número
        campo.focus();
    });
});
```
`requestSubmit()` envía el formulario respetando las validaciones (`required`). El `submit()` común las saltea.

## 9.7 `error.html`

```html
<div class="error" th:text="${mensaje != null ? mensaje : (status == 404 ? 'La página no existe.' :
     (status == 403 ? 'No tenés permiso para entrar acá.' : 'Ocurrió un error inesperado.'))}">
```
Spring Boot usa automáticamente `templates/error.html` para cualquier error y le pasa `status` (404, 403, 500…). Si el error vino de `ManejadorDeErrores`, también llega `mensaje`.

## 9.8 El CSS: `static/css/app.css`

Todo lo que está en `src/main/resources/static/` se sirve tal cual. `app.css` se pide como `/css/app.css`, y la seguridad lo deja pasar con `permitAll`.

**Variables CSS.** Cambiás un color en un lugar y cambia en todo el sitio:
```css
:root {
    --cancha: #0b6e4f;        /* verde de cancha: color principal */
    --error: #b3261e;
    --radio: 10px;
}
.boton { background: var(--cancha); }
```

**Grillas que se acomodan solas** al ancho de la pantalla, sin `@media`:
```css
.grilla { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 240px), 1fr)); }
```
Se lee: "poné tantas columnas como entren, de al menos 240 px cada una; en pantallas angostas, una sola columna de ancho completo".

**Tablas en celular:** `.tabla-scroll { overflow-x: auto; }` permite deslizar la tabla de costado en lugar de romper la página.

**Inputs de 16 px:** `input { font-size: 16px; }`. Con menos, el iPhone hace zoom solo al tocar el campo.

**Estados con color:** `.estado.RESERVADA`, `.estado.PRESENTE`… La plantilla agrega la clase con el nombre del enum (`th:classappend="${r.estado()}"`) y el CSS le pone el color.

**Botones grandes** (`min-height: 40px`; 64 px en el teclado de la cancha): son fáciles de tocar con el dedo.

**Foco visible:** `input:focus { outline: 3px solid #9fd6c2; }` hace que quien navega con el teclado vea dónde está parado.

**Diseño.** Las demás piezas del CSS siguen la misma idea: variables al principio (`--verde-700`, `--error`, `--radio`…) y bloques numerados por tema (encabezado, tarjetas, filtros, tablas, botones, estados, socio, clases, cancha, login). Para cambiar el aspecto de todo el sistema, empezá por las variables.

- **Barras** (`.barra`): el fondo es un tono claro del **mismo** color que el relleno. Cuando quedan pocos lugares, la clase `poco` las vuelve ámbar, y `lleno` las vuelve rojas. Siempre van acompañadas del número escrito ("2 lugares libres").
- **Indicadores** (`.indicador`): etiqueta arriba, número grande y un detalle en texto abajo.
- `[hidden] { display: none !important; }`: garantiza que el filtro pueda ocultar cualquier elemento, aunque su clase le ponga `display: flex`.

## 9.9 El filtro instantáneo: `static/js/filtros.js`

Es el **único** JavaScript del sistema, junto con el de la cancha, y es **genérico**: no sabe nada de pádel. Lo usan la pantalla del socio, la de clases y la agenda. Se marca la zona con atributos:

```html
<div data-filtrable>                                         <!-- la zona que se filtra -->
    <input type="search" data-filtro="texto">                <!-- busca dentro de data-texto -->
    <select data-filtro="profesor">...</select>               <!-- compara con data-profesor -->
    <input type="radio" name="dia" data-filtro="dia" value="2026-12-07">   <!-- compara con data-dia -->
    <input type="checkbox" data-filtro="libre">              <!-- marcado = solo data-libre="true" -->

    <section data-grupo>                                      <!-- un grupo (un día) -->
        <div data-item data-dia="2026-12-07" data-profesor="1" data-libre="true">...</div>
    </section>
    <p data-sin-resultados hidden>No hay resultados</p>
</div>
```

Lo que hace, paso a paso:
```js
const normalizar = t => (t || '').normalize('NFD').replace(/\p{M}/gu, '').toLowerCase().trim();
```
Saca las tildes y pasa a minúsculas: `normalize('NFD')` separa la "é" en "e" + tilde, y `\p{M}` borra las tildes. Así "perez" encuentra a "Pérez".

```js
function criterios() { ... }   // arma la lista de filtros puestos: [{campo:'dia', valor:'2026-12-07'}, ...]
                               // un valor vacío ("Todos") no filtra
function aplicar() {
    for (const item of items) {
        const coincide = lista.every(({ campo, valor }) => campo === 'texto'
            ? normalizar(item.dataset.texto).includes(valor)   // el texto: "contiene"
            : item.dataset[campo] === valor);                  // lo demás: "igual a"
        item.hidden = !coincide;
    }
    // un día sin clases visibles se oculta entero
    grupos.forEach(g => { g.hidden = lista.length > 0 && !g.querySelector('[data-item]:not([hidden])'); });
    if (sinResultados) sinResultados.hidden = visibles > 0;
}
controles.forEach(c => c.addEventListener(c.type === 'search' ? 'input' : 'change', aplicar));
```
- `item.dataset.profesor` lee el atributo `data-profesor`.
- `every` = "cumple **todos** los filtros".
- `input` se dispara con cada tecla; `change`, al elegir una opción.

Al final del archivo hay una segunda ayuda: los formularios con `data-confirmar="¿Seguro?"` piden confirmación antes de enviarse. Se usa en lugar de `onsubmit="return confirm(...)"` porque, como vimos en 9.5, Thymeleaf 3.1 restringe las expresiones dentro de atributos `on*`.

**Importante:** el filtro solo **oculta** lo que ya llegó a la pantalla. No es seguridad: el servidor sigue decidiendo qué clases mostrar y qué reservas aceptar.

## 9.10 El panel del administrador: `panel/inicio.html`

`PanelController` (módulo `panel`) junta datos de varios módulos:
```java
@GetMapping("/admin")
String inicio(Model model) {
    LocalDate hoy = agendaService.hoy();
    List<ClaseConAnotados> clasesHoy = reservaService.clasesConAnotados(hoy, null);   // null = todos los profes
    List<CuotaDatos> vencidas = cobroService.cuotasVencidas();
    long anotados = clasesHoy.stream().mapToLong(ClaseConAnotados::ocupados).sum();
    ...
    model.addAttribute("cobradoMes", cobroService.cobradoEsteMes());
    model.addAttribute("nombres", socioService.nombres(vencidas.stream().map(CuotaDatos::idSocio).toList()));
    return "panel/inicio";
}
```
- **Socios activos**, **clases de hoy** (con anotados y presentes), **cobrado este mes** y **cuotas vencidas**. Cuando hay cuotas vencidas, el indicador se pone rojo.
- Abajo, las clases de hoy con su ocupación y la lista de cuotas vencidas, cada una con un botón **Cobrar** que lleva al cobro.
- Un buscador de socios que manda a `/admin/socios?q=...`.

Para esto se agregaron dos consultas en `cobros`:
```java
@Query("""
        select p from Pago p join fetch p.cobro c
        where c.anulado = false and p.fechaPago is null and p.fechaVencimientoCuota < :hoy
        order by p.fechaVencimientoCuota
        """)
List<Pago> vencidas(@Param("hoy") LocalDate hoy);

@Query("""
        select coalesce(sum(p.monto), 0) from Pago p
        where p.cobro.anulado = false and p.fechaPago >= :desde and p.fechaPago < :hasta
        """)
BigDecimal cobradoEntre(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta);
```
- `join fetch` trae el cobro en la misma consulta. Sin él, habría una consulta extra por cada cuota (el problema "N+1").
- `coalesce(x, 0)`: si no hubo pagos, `sum` da `null`, y así devuelve 0.
- Se usa el rango `>= desde` y `< hasta` (el día siguiente a hoy a las 0:00), no `between`, para no perder los pagos de las últimas horas del día.
- `CuotaDatos` ahora incluye `idSocio`, para poder buscar el nombre.

## 9.11 Clases del día: `reservas/clases.html` (profesor y admin)

- Arriba se navega por días: flechas, **Hoy** y un calendario (`<input type="date" onchange="this.form.submit()">`).
- El admin además tiene un desplegable para elegir profesor (`?profesor=1`). **El profesor no**: el controlador ignora ese parámetro y siempre usa el suyo, así que no puede ver las clases de otro aunque cambie la dirección a mano:
  ```java
  Long idProfesor = profesor;                       // lo que pidió el admin (o null = todos)
  if (esProfesor) {
      idProfesor = profesorService.porUsuario(idUsuario).map(ProfesorDatos::idProfesor).orElseThrow();
  }
  ```
- Tres indicadores: clases, anotados (de cuántos lugares) y presentes. Los totales se calculan en el **controlador**, no en la plantilla: así la plantilla solo muestra.
- Cada clase es una tarjeta con su barra de ocupación y sus alumnos, con un círculo de iniciales (`@formato.iniciales("Pérez, Ana")` → `"AP"`) y su estado.
- Un buscador filtra los alumnos al instante (9.9).

## 9.12 La semana de un profesor: el fragmento `semana`

Se usa en la ficha del profesor y en el formulario de nuevo horario:
```html
<div th:replace="~{fragmentos :: semana(${dias}, ${profesor.disponibilidad()}, null)}"></div>
```
Recibe los días, los bloques de trabajo y, opcionalmente, las clases ya asignadas. Dibuja una columna por día, de 07:00 a 23:00:
```html
<div class="semana-cuerpo">                                   <!-- position: relative; height: 320px -->
    <div class="bloque-disponible" th:each="b : ${bloques.?[diaSemana() == #root.d]}"
         th:style="${'top:' + @formato.arriba(b.horaDesde()) + '%;height:' + @formato.alto(b.horaDesde(), b.horaHasta()) + '%'}"
         th:text="${@formato.horaCorta(b.horaDesde()) + '–' + @formato.horaCorta(b.horaHasta())}">8–12</div>
```
- `bloques.?[condición]` es una **selección**: se queda con los bloques de ese día. `#root.d` es la variable `d` del `th:each` de afuera.
- Cada bloque se ubica con `position: absolute`: `@formato.arriba(08:00)` da 6.25 (%), porque 08:00 está a 1 hora de 16 desde las 07:00. `@formato.alto(...)` da el alto en %.
- La grilla es solo visual (`aria-hidden`). Para los lectores de pantalla, la misma información va en un texto oculto con la clase `solo-lector`.

**Otra restricción de Thymeleaf 3.1:** tampoco se pueden llamar beans (`@formato`) dentro de `th:attr`. Por eso los textos que usan `@formato` van con `th:text`, por ejemplo en un `<span class="solo-lector">`.
