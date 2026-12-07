# Pruebas de seguridad

Hay dos niveles:

| Prueba | Dónde | Cómo se corre |
|---|---|---|
| `SeguridadTest` | `src/test/java/.../SeguridadTest.java` | sola, con `./mvnw verify` |
| `seguridad/ataques.sh` | ataca el sistema **en marcha** por HTTP, como alguien de afuera | a mano, contra el entorno de pruebas |

## Correr los ataques

⚠️ **Solo contra el entorno de pruebas (puerto 8081), nunca contra el del cliente**: el script carga datos maliciosos a propósito y bloquea cuentas.

```bash
cd ~/Documentos/proyectos/padel
docker compose -f carga/compose.yaml -p padel-carga up --build -d
./seguridad/ataques.sh
```
Cada línea dice **✔ PASA** (el ataque no funcionó) o **✘ FALLA** (hay un agujero). Al final: `Resultado: N pasan, M fallan`.

Los bloqueos por contraseña quedan en memoria: para correrlo de nuevo, reiniciá la app de pruebas con `docker compose -f carga/compose.yaml -p padel-carga restart app`.

## Qué ataca (47 controles)

1. **Control de acceso:** un socio intenta entrar al panel, a los pases de otro o a la cancha; un profesor, a cobros o a las clases de otro profesor.
2. **IDOR** (cambiar un número en el pedido): Ana intenta cancelar la reserva de Juan, o reservar a nombre de otro mandando `idSocio`.
3. **CSRF:** formularios sin token, o con el token de otra sesión.
4. **XSS:** carga un socio con nombre `<script>alert(1)</script>` y teléfono `<img src=x onerror=…>`, y comprueba que se muestran como texto. También la búsqueda, y que la CSP esté activa.
5. **Inyección SQL:** búsquedas y login con `' OR '1'='1`, `'; DROP TABLE socio; --`, `UNION SELECT`.
6. **Sesión:** el id de sesión cambia al entrar (sin fijación de sesión), la cookie vieja no sirve después de salir, cookie `HttpOnly` y `SameSite`.
7. **Fuerza bruta:** a los 5 fallos, ni la clave correcta entra.
8. **Información expuesta:** `/.env`, `/actuator`, `/.git/config`, rutas con `../`, errores sin detalles internos, método `TRACE`.
9. **Cabeceras:** `X-Frame-Options`, `nosniff`, `Referrer-Policy`, sin anunciar el servidor.
10. **Contraseñas:** mínimo 8 caracteres y guardadas con BCrypt.

## Resultado (7/12/2026)

**47 de 47 pasan.**

Dos fallas de la primera corrida eran **errores del script, no del sistema**, y vale la pena entenderlas:
- *XSS:* el nombre malicioso tenía 61 caracteres y el sistema solo admite 50, así que **ni se guardó**. Por eso el chequeo "se muestra escapado" no lo encontraba. Ahora el script primero comprueba que el dato se guardó, y recién ahí mira cómo se muestra.
- *BCrypt:* un problema de comillas en el `grep`. La base sí guarda `$2a$10$…`.

**Lección:** una prueba de seguridad que "falla" o "pasa" sin que el ataque haya llegado de verdad no dice nada. Siempre verificá que el ataque efectivamente llegó.

## Lo que estas pruebas no cubren

- **HTTPS:** lo da el túnel de Cloudflare. Si algún día se publica de otra forma, hay que ponerlo.
- **Dependencias con fallas conocidas:** conviene revisar de vez en cuando con `./mvnw versions:display-dependency-updates`, o activar Dependabot en GitHub.
- **Bloqueo por IP:** el bloqueo es por email. Alguien que pruebe una clave contra muchos emails distintos no queda frenado.
