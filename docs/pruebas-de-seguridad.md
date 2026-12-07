# Pruebas de seguridad, para hacerlas vos mismo

Esta guía explica cómo **atacar el sistema a propósito** para comprobar que se defiende. Cada prueba tiene:
- **Qué es**: el ataque, explicado simple;
- **En el navegador**: cómo probarlo con el mouse (cuando se puede);
- **En la terminal**: los comandos exactos;
- **Tiene que pasar**: el resultado correcto. Si ves otra cosa, encontraste un agujero.

Hay 10 pruebas. Hacerlas todas lleva unos 30 minutos.

---

## Antes de empezar

### ⚠️ Regla número 1: nunca contra la versión del cliente
Estas pruebas cargan datos maliciosos, bloquean cuentas y cancelan reservas. Se hacen **siempre en el entorno de pruebas** (puerto **8081**), que tiene su propia base y se puede borrar.

### Paso 0.1 · Prender el entorno de pruebas
```bash
cd ~/Documentos/proyectos/padel
docker compose -f carga/compose.yaml -p padel-carga up --build -d
```
Esperá unos 20 segundos y abrí http://localhost:8081. Tiene que aparecer el login.

Usuarios de este entorno:

| Quién | Email | Clave |
|---|---|---|
| Admin | `admin@carga.com` | `admin-carga-12345` |
| Profesora | `lucia@club.com` | `demo12345` |
| Profesor | `martin@club.com` | `demo12345` |
| Socios | `ana@club.com`, `juan@club.com`, `sofia@club.com` | `demo12345` |

### Paso 0.2 · Cargar el kit en la terminal
```bash
source seguridad/kit.sh
```
Tiene que decir `Kit cargado. Apunta a http://localhost:8081`.

El kit agrega estos comandos a tu terminal (solo mientras esté abierta):

| Comando | Qué hace |
|---|---|
| `entrar ana ana@club.com demo12345` | Inicia sesión y la guarda con el nombre `ana` |
| `anonimo` | Una sesión vacía, de alguien que no inició sesión |
| `ver ana /admin/socios` | Muestra el **código** que respondió el sistema |
| `pagina ana /socio` | Muestra el HTML de la página (para buscar con `grep`) |
| `enviar ana /ruta campo=valor …` | Manda un formulario, con su token CSRF, y muestra el mensaje del sistema |
| `reservas juan` | Los números de las reservas de Juan |
| `clases juan` | Clases que Juan puede reservar: número y fecha |
| `token ana` | El token CSRF de la sesión de Ana |

### Paso 0.3 · Cómo leer los códigos

| Código | Significa |
|---|---|
| `200` | "Acá tenés la página" |
| `302 …/login` | "No iniciaste sesión: andá al login" |
| `403` | "Prohibido: no tenés permiso" ← lo que queremos ver ante un ataque |
| `405` | "Ese método no está permitido" |

### Paso 0.4 · Iniciar las sesiones que se usan en toda la guía
```bash
entrar admin admin@carga.com admin-carga-12345
entrar ana   ana@club.com    demo12345
entrar juan  juan@club.com   demo12345
entrar lucia lucia@club.com  demo12345
anonimo
```
Cada `entrar` tiene que mostrar `→ 302 http://localhost:8081/` (entró). Si muestra `/login?error`, revisá la clave.

---

## Prueba 1 · Control de acceso: cada uno solo a lo suyo

**Qué es:** un socio que escribe a mano la dirección del panel del admin, o un profesor que intenta ver los cobros. Ocultar el botón no alcanza: el sistema tiene que **rechazar el pedido**.

**En el navegador:**
1. Entrá como `ana@club.com`.
2. Escribí en la barra de direcciones `http://localhost:8081/admin/socios`.
3. Repetí con `/admin/cobros`, `/cancha` y `/admin/pases/socio/1`.

**En la terminal:**
```bash
ver anonimo /admin                 # sin sesión
ver ana     /admin/socios          # socio → panel de socios
ver ana     /admin/pases/socio/1   # socio → pases de otro socio
ver ana     /cancha                # socio → pantalla de la cancha
ver lucia   /admin/cobros          # profesora → cobros
ver lucia   /socio                 # profesora → pantalla de socio
ver admin   /admin/socios          # el admin SÍ puede (control)
```

**Tiene que pasar:**
- `anonimo` → `302 …/login`;
- los de Ana y Lucía → `403` ("Acceso denegado" en el navegador);
- el del admin → `200`.

### 1.b · El profesor no puede ver las clases de otro
La pantalla `/clases` acepta `?profesor=2`, que el admin usa para filtrar. ¿Y si Lucía la cambia a mano?

**En el navegador:** como `lucia@club.com`, abrí `http://localhost:8081/clases` y después `http://localhost:8081/clases?profesor=2`.

**En la terminal:**
```bash
diff <(pagina lucia /clases | grep -v _csrf) <(pagina lucia "/clases?profesor=2" | grep -v _csrf) && echo "iguales"
```

**Tiene que pasar:** `iguales`. Lucía ve **siempre** sus clases: el sistema ignora el `profesor` que llega en la dirección y usa el de su sesión.

---

## Prueba 2 · Tocar cosas de otro cambiando un número (IDOR)

**Qué es:** el botón "Cancelar" manda el número de la reserva, por ejemplo `idReserva=12`. ¿Qué pasa si Ana manda el número de una reserva **de Juan**? Este error es de los más comunes en sistemas reales.

**En la terminal:**
```bash
# 1. Juan reserva una clase
clases juan                                    # ej.: 1   2026-12-07
enviar juan /socio/reservar idAgenda=1 fecha=2026-12-07    # usá los números que te dio
reservas juan                                  # anotá el número de la reserva, ej.: 2

# 2. Ana intenta cancelar la reserva de Juan
enviar ana /socio/cancelar idReserva=2         # con el número de Juan

# 3. ¿Sigue la reserva de Juan?
reservas juan
```

**Tiene que pasar:**
- en el paso 2: `mensaje: Esa reserva no es tuya.`;
- en el paso 3: el número sigue en la lista.

### 2.b · Reservar a nombre de otro
Ana agrega un campo `idSocio` con el número de otro socio, a ver si el sistema le hace caso:
```bash
reservas juan | wc -l                          # cuántas tiene Juan
enviar ana /socio/reservar idAgenda=1 fecha=2026-12-07 idSocio=3
reservas juan | wc -l                          # tiene que ser el mismo número
```
**Tiene que pasar:** Juan sigue con la misma cantidad. El sistema **nunca** toma el socio del formulario: lo saca de la sesión.

---

## Prueba 3 · Formularios mandados desde otro sitio (CSRF)

**Qué es:** una página maliciosa podría tener un formulario oculto que, al abrirla, mande "dar de baja al socio 1" a nuestro sistema, **usando la sesión abierta del admin**. La defensa es el *token CSRF*: un código secreto que va escondido en cada formulario. Otro sitio no lo conoce.

**En el navegador** (para ver el token):
1. Entrá como admin y abrí cualquier formulario.
2. Clic derecho → **Inspeccionar** → buscá `_csrf` en el HTML: `<input type="hidden" name="_csrf" value="…">`.

**En la terminal:**
```bash
# Sin token
curl -s -b $SESIONES/admin -o /dev/null -w "%{http_code}\n" -X POST $BASE/admin/socios/1/baja

# Con el token de OTRA sesión (la de Ana)
curl -s -b $SESIONES/admin -o /dev/null -w "%{http_code}\n" --data "_csrf=$(token ana /cuenta)" $BASE/admin/socios/1/baja
```

**Tiene que pasar:** `403` en los dos. Y el socio 1 sigue activo:
```bash
ver admin /admin/socios/1/editar     # 200, y en el navegador no dice "De baja"
```

---

## Prueba 4 · Meter código en los datos (XSS)

**Qué es:** si alguien carga un socio llamado `<script>alert(1)</script>` y el sistema lo muestra tal cual, **el navegador del admin ejecutaría ese código**. Así se roban sesiones. El sistema tiene dos defensas:
1. **Escapa** los datos: muestra `<script>` como texto, sin ejecutarlo;
2. la **CSP** le prohíbe al navegador ejecutar scripts escritos dentro de la página, por si algún día fallara la primera.

**En el navegador:**
1. Como admin: **Socios → Nuevo socio**.
2. Nombre: `<script>alert(1)</script>` · Apellido: `Prueba` · Teléfono: `<img src=x onerror=alert(2)>` · DNI `77000003` · email `xss3@carga.com` · clave `clave12345`.
3. Guardá y buscá "Prueba" en la lista. Abrí la ficha.

**Tiene que pasar:** el nombre se ve **escrito**, con los `<` y `>`, y **no aparece ninguna ventanita** de alerta.

**En la terminal:**
```bash
enviar admin /admin/socios/nuevo tipoDni=DNI dni=77000002 'nombre=<script>alert(1)</script>' \
       apellido=Prueba 'telefono=<img src=x onerror=alert(2)>' idCategoria=1 email=xss2@carga.com contrasena=clave12345

# Cómo llega el nombre en el HTML
pagina admin "/admin/socios?q=Prueba&estado=todos" | grep -o '&lt;script&gt;alert(1)&lt;/script&gt;' | head -1
# ¿Hay algún <script> de verdad?
pagina admin "/admin/socios?q=Prueba&estado=todos" | grep -c '<script>alert'

# La CSP
curl -sI $BASE/login | grep -i content-security-policy
```

**Tiene que pasar:**
- `mensaje: Socio creado.` (ojo: si dice otra cosa, el ataque **no llegó** y la prueba no sirve. Por ejemplo, el nombre admite hasta 50 caracteres);
- aparece `&lt;script&gt;…`: así se escribe `<script>` **como texto** en HTML;
- el conteo de `<script>alert` reales da `0`;
- la CSP incluye `script-src 'self'`.

### 4.b · En la búsqueda (XSS reflejado)
Lo que escribís en el buscador vuelve a aparecer en la página. Probalo:
```
http://localhost:8081/admin/socios?q=<script>alert(3)</script>
```
**Tiene que pasar:** no aparece ninguna alerta.

---

## Prueba 5 · Inyección SQL

**Qué es:** si el sistema armara la consulta pegando el texto del buscador, algo como `' OR '1'='1` cambiaría la consulta y traería **todos** los socios, o `'; DROP TABLE socio; --` borraría la tabla. El sistema usa consultas con parámetros (JPA): el texto se trata siempre como texto.

**En el navegador:** como admin, en **Socios**, elegí "Todos" y buscá cada una de estas:
```
' OR '1'='1
'; DROP TABLE socio; --
1 UNION SELECT contrasena FROM usuario
```

**En la terminal:**
```bash
pagina admin "/admin/socios?q=%27+OR+%271%27%3D%271&estado=todos" | grep -o '[0-9]* socios\? encontrados\?'
pagina admin "/admin/socios?q=%27%3B+DROP+TABLE+socio%3B+--" | grep -c 'class="persona"'
ver admin /admin/socios                       # la tabla sigue existiendo

# En el login
entrar malo "' OR 1=1 --" cualquiera
```

**Tiene que pasar:**
- `0 socios encontrados` (busca a alguien que se llame literalmente así);
- la lista de socios sigue andando (`200`);
- el login → `/login?error`.

---

## Prueba 6 · La sesión

**Qué es:** la sesión es la cookie `JSESSIONID`. Hay tres riesgos:
- **Fijación de sesión:** el atacante te hace usar un id de sesión que él conoce. Por eso el id tiene que **cambiar** al iniciar sesión;
- **Salir no sirve:** si después de "Salir" la cookie vieja siguiera andando, alguien que la copió seguiría adentro;
- **Robo con JavaScript:** la cookie tiene que ser `HttpOnly`, o sea, invisible para JavaScript.

**En el navegador:**
1. Abrí el login → **F12 → Almacenamiento (Storage) → Cookies**. Anotá el valor de `JSESSIONID`.
2. Iniciá sesión y mirá de nuevo: **tiene que ser otro**.
3. En la columna `HttpOnly` tiene que decir `true`, y en `SameSite`, `Lax`.

**En la terminal:**
```bash
# El id cambia al iniciar sesión
anonimo; token anonimo >/dev/null
grep JSESSIONID $SESIONES/anonimo | awk '{print "antes:   "$7}'
curl -s -b $SESIONES/anonimo -c $SESIONES/anonimo -o /dev/null --data-urlencode email=ana@club.com \
     --data-urlencode password=demo12345 --data-urlencode "_csrf=$(token anonimo)" $BASE/login
grep JSESSIONID $SESIONES/anonimo | awk '{print "después: "$7}'

# Después de salir, una copia de la cookie ya no sirve
cp $SESIONES/anonimo $SESIONES/copia
enviar anonimo /logout
ver copia /socio

# Atributos de la cookie
curl -sI $BASE/login | grep -i set-cookie
```

**Tiene que pasar:**
- `antes` y `después` son **distintos**;
- `ver copia /socio` → `302 …/login`;
- la cookie dice `HttpOnly; SameSite=Lax`.

---

## Prueba 7 · Probar contraseñas sin parar (fuerza bruta)

**Qué es:** un programa que prueba miles de claves hasta acertar. El sistema bloquea la cuenta **15 minutos** después de 5 fallos seguidos, **aunque después se escriba la clave correcta**.

**En el navegador:** entrá 5 veces con `sofia@club.com` y una clave mala. La sexta, con la correcta (`demo12345`). Tiene que decir *"Demasiados intentos fallidos…"*.

**En la terminal:**
```bash
for i in 1 2 3 4 5; do entrar intento sofia@club.com mala$i; done
entrar intento sofia@club.com demo12345
```

**Tiene que pasar:** cinco veces `/login?error` y la última `/login?bloqueado`.

Para desbloquearla sin esperar 15 minutos (el bloqueo vive en la memoria del sistema):
```bash
docker compose -f carga/compose.yaml -p padel-carga restart app
```
Después de reiniciar, volvé a hacer el **Paso 0.4**: las sesiones también se pierden.

---

## Prueba 8 · Archivos e información que no deben verse

**Qué es:** los atacantes prueban direcciones conocidas, buscando claves (`.env`), la historia de Git (`.git`) o paneles internos (`/actuator`). También provocan errores para ver si el sistema muestra detalles internos.

**En la terminal:**
```bash
for r in /.env /.git/config /actuator /actuator/env /application.properties; do
    curl -s -o /dev/null -w "$r → %{http_code}\n" $BASE$r
done
curl -s -o /dev/null -w "con ../ → %{http_code}\n" --path-as-is "$BASE/css/../application.properties"

# Un error a propósito: ¿muestra el código por dentro?
pagina admin /admin/cobros/abc | grep -ciE "exception|at com\.clubpadel"

# El método TRACE
curl -s -o /dev/null -w "TRACE → %{http_code}\n" -X TRACE $BASE/login
```

**En el navegador:** como admin, abrí `http://localhost:8081/admin/cobros/abc`. Tiene que aparecer la página amable de error, **sin** texto técnico en inglés.

**Tiene que pasar:**
- ninguna dirección da `200`: dan `302` (al login), `403`, `404` o `400`;
- el conteo de `exception` da `0`;
- `TRACE` → `405`.

---

## Prueba 9 · Cabeceras de seguridad

**Qué es:** instrucciones que el sistema le da al navegador.

| Cabecera | Para qué |
|---|---|
| `X-Frame-Options: DENY` | Que otro sitio no pueda meter el nuestro en un marco invisible y engañarte para que hagas clic (*clickjacking*) |
| `X-Content-Type-Options: nosniff` | Que el navegador no "adivine" el tipo de un archivo |
| `Content-Security-Policy` | Solo ejecutar scripts de nuestros archivos (prueba 4) |
| `Referrer-Policy: same-origin` | No contarle a otros sitios desde qué página venís |

**En el navegador:** **F12 → Red (Network)** → recargá → clic en `login` → **Cabeceras de respuesta**.

**En la terminal:**
```bash
curl -sI $BASE/login | grep -iE "^(x-frame|x-content|content-security|referrer)"
```

**Tiene que pasar:** aparecen las cuatro.

---

## Prueba 10 · Contraseñas

**Qué es:** las claves tienen que tener un mínimo de largo y guardarse **cifradas**. Si alguien robara la base, no tiene que poder leerlas.

**En la terminal:**
```bash
# Una clave corta
enviar ana /cuenta/contrasena actual=demo12345 nueva=corta repetida=corta

# Cómo están guardadas en la base
docker exec padel-carga-db-1 psql -U padel padel -c "select email, left(contrasena, 20) from usuario limit 3"
```

**Tiene que pasar:**
- `mensaje: La contraseña tiene que tener al menos 8 caracteres.`;
- las contraseñas empiezan con `$2a$10$`: es **BCrypt**. Nadie puede volver de ahí a la clave original, ni siquiera el admin.

---

## Al terminar

Borrá el entorno de pruebas con todo lo que cargaste:
```bash
docker compose -f carga/compose.yaml -p padel-carga down -v
```

---

## Planilla para anotar

| # | Prueba | Resultado | Fecha |
|---|---|---|---|
| 1 | Control de acceso | | |
| 1.b | El profesor no ve clases de otro | | |
| 2 | Cancelar la reserva de otro | | |
| 2.b | Reservar a nombre de otro | | |
| 3 | CSRF | | |
| 4 | XSS guardado | | |
| 4.b | XSS en la búsqueda | | |
| 5 | Inyección SQL | | |
| 6 | Sesión | | |
| 7 | Fuerza bruta | | |
| 8 | Archivos e información | | |
| 9 | Cabeceras | | |
| 10 | Contraseñas | | |

Conviene repetirlas **cada vez que se agrega una pantalla o un formulario nuevo**.

---

## La versión automática

`seguridad/ataques.sh` hace estas mismas pruebas solo, en unos segundos (47 controles):
```bash
./seguridad/ataques.sh
```
Cada línea dice **✔ PASA** o **✘ FALLA**. Resultado del 7/12/2026: **47 de 47 pasan**.

Las pruebas automáticas dentro del código (`SeguridadTest`) corren con `./mvnw verify`.

**Lección de la primera corrida:** el script marcó 2 fallas, y eran errores del script. Por ejemplo, el nombre malicioso tenía 61 caracteres y el sistema solo admite 50, así que **ni se guardó**, y el ataque nunca llegó a probarse. Antes de dar por buena una prueba de seguridad, comprobá que el ataque **llegó de verdad**. Por eso, en la prueba 4, lo primero que se mira es `Socio creado.`.

## Lo que estas pruebas no cubren

- **HTTPS:** lo da el túnel de Cloudflare. Si algún día se publica de otra forma, hay que configurarlo.
- **Bibliotecas con fallas conocidas:** revisá de vez en cuando con `./mvnw versions:display-dependency-updates`, o activá *Dependabot* en GitHub (Settings → Code security).
- **Bloqueo por dirección (IP):** el bloqueo es por email. Alguien que pruebe una misma clave contra muchos emails distintos no queda frenado.
- **Ataques de cantidad** (tirar el sistema con millones de pedidos): eso se frena en Cloudflare, no en la aplicación.
