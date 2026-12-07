# Cómo levantar y apagar el sistema, paso a paso

Esta guía explica cómo **prender**, **apagar** y **reiniciar** el sistema del club, y qué hacer si algo falla.

Hay dos formas de levantarlo:

| Forma | Cuándo usarla | Necesitás |
|---|---|---|
| **A. Todo con Docker** | Para usar el sistema o probarlo | Solo Docker |
| **B. Modo desarrollo** | Mientras programás y cambiás código | Docker y Java 25 |

Si no estás seguro, usá la **A**.

---

## 0. Antes de empezar (solo la primera vez)

### Paso 0.1 · Comprobar que Docker está instalado y prendido

Abrí una terminal y escribí:

```bash
docker compose version
```

- Si aparece algo como `Docker Compose version v2...`, está instalado.
- Si dice `command not found`, falta instalar Docker.

Después comprobá que el servicio de Docker esté funcionando:

```bash
docker ps
```

- Si muestra una tabla (aunque esté vacía), está funcionando.
- Si dice `Cannot connect to the Docker daemon`, prendelo con:

  ```bash
  sudo systemctl start docker     # lo prende ahora
  sudo systemctl enable docker    # (opcional) que se prenda solo al encender la compu
  ```

### Paso 0.2 · Ir a la carpeta del proyecto

**Todos los comandos de esta guía se escriben dentro de la carpeta del proyecto**, porque ahí está `compose.yaml`:

```bash
cd ~/Documentos/proyectos/padel
```

Si escribís un comando de Docker en otra carpeta, vas a ver un error como `no configuration file provided`.

### Paso 0.3 · Crear el archivo `.env` con las claves

```bash
cp .env.example .env     # copia la plantilla
nano .env                # la abre para editarla
```

Completá los valores. **Cada línea tiene que tener la forma `NOMBRE=valor`**, sin espacios alrededor del `=`:

```properties
DB_PASSWORD=una-clave-larga-para-la-base
ADMIN_EMAIL=admin@club.com
ADMIN_PASSWORD=otra-clave-larga-para-el-admin
DATOS_DEMO=true
```

- `DATOS_DEMO=true` carga los usuarios de prueba (ver el README).
- En `nano`, guardás con `Ctrl + O`, `Enter`, y salís con `Ctrl + X`.
- Este archivo **nunca** se sube a Git: tiene tus claves.

---

## A. Levantar todo con Docker (recomendado)

### Paso A.1 · Construir y prender

```bash
docker compose up --build -d
```

Qué significa cada parte:
- `up`: prende los servicios de `compose.yaml` (la base `db` y el sistema `app`).
- `--build`: construye la imagen del sistema con el código actual.
- `-d`: lo deja funcionando "de fondo" y te devuelve la terminal.

**La primera vez tarda varios minutos**, porque descarga Java, PostgreSQL y las librerías. Las siguientes veces tarda mucho menos.

Al terminar vas a ver:

```
 ✔ Container padel-db   Healthy
 ✔ Container padel-app  Started
```

### Paso A.2 · Esperar a que el sistema termine de arrancar

Que el contenedor diga `Started` no significa que el sistema ya esté listo: tarda unos segundos más. Miralo con:

```bash
docker compose logs -f app
```

Esperá hasta ver esta línea:

```
Started PadelApplication in 5.7 seconds
```

Después salí de los registros con `Ctrl + C`. **Esto no apaga el sistema**, solo deja de mostrar los mensajes.

### Paso A.3 · Comprobar que está todo prendido

```bash
docker compose ps
```

Tiene que mostrar:

```
NAME        STATUS
padel-app   Up 2 minutes
padel-db    Up 2 minutes (healthy)
```

### Paso A.4 · Abrir el sistema

Abrí el navegador en **<http://localhost:8080>** e ingresá:
- como administrador, con el `ADMIN_EMAIL` y la `ADMIN_PASSWORD` de tu `.env`;
- o con uno de los usuarios de prueba del README (clave `demo12345`).

Desde un celular en la misma red Wi-Fi, usá la IP de la computadora, por ejemplo `http://192.168.0.10:8080`. La IP la ves con `hostname -I`.

---

## Apagar el sistema

Elegí según lo que quieras hacer:

| Quiero… | Comando | ¿Se pierden los datos? |
|---|---|---|
| **Apagar** (lo normal, al terminar el día) | `docker compose stop` | No |
| Apagar y borrar los contenedores | `docker compose down` | No |
| **Borrar todo y empezar de cero** | `docker compose down -v` | **Sí, todos** |

### Paso a paso para apagar

```bash
cd ~/Documentos/proyectos/padel
docker compose stop
```

Vas a ver:

```
 ✔ Container padel-app  Stopped
 ✔ Container padel-db   Stopped
```

Comprobalo con `docker compose ps`: no tiene que aparecer ninguno.

**¿Por qué los datos no se pierden?** Viven en un *volumen* de Docker (`padel-datos`), que es aparte del contenedor. Solo se borra con la `-v` de `down -v`. **Usá `down -v` solo si de verdad querés borrar la base completa**; antes, hacé un respaldo (ver el manual de uso).

---

## Volver a prenderlo otro día

Si **no cambiaste el código**:

```bash
cd ~/Documentos/proyectos/padel
docker compose up -d
```

Si **cambiaste el código** (Java, HTML o CSS), agregá `--build` para que tome los cambios:

```bash
docker compose up --build -d
```

Si te olvidás del `--build`, el sistema arranca con la versión anterior y tus cambios no aparecen.

### Reiniciar solo el sistema (sin tocar la base)

```bash
docker compose restart app
```

---

## B. Modo desarrollo (mientras programás)

En este modo, la base corre en Docker y el sistema corre directo con Java. Es más rápido para probar cambios.

### Paso B.1 · Prender solo la base

```bash
cd ~/Documentos/proyectos/padel
docker compose stop app      # si el sistema de Docker estaba prendido, apagalo:
                             # los dos usan el puerto 8080 y chocarían
docker compose up -d db      # prende solo la base
```

### Paso B.2 · Comprobar que usás Java 25

```bash
java -version
```

Tiene que decir `25`. Si dice otra versión, indicale cuál usar:

```bash
export JAVA_HOME=/usr/lib/jvm/java-25-openjdk
```

(Esto vale solo para esa terminal. Para que quede fijo, agregá esa línea al final de `~/.bashrc`.)

### Paso B.3 · Arrancar el sistema

```bash
./mvnw spring-boot:run
```

Esperá a ver `Started PadelApplication`. Esta vez la terminal **queda ocupada** mostrando los registros: eso es normal.

Abrí <http://localhost:8080>.

### Paso B.4 · Apagar en modo desarrollo

1. En la terminal donde corre el sistema, apretá **`Ctrl + C`**. Eso apaga el sistema.
2. Apagá la base:

   ```bash
   docker compose stop
   ```

Si cambiás código Java, apagá con `Ctrl + C` y volvé a correr `./mvnw spring-boot:run`.

---

## Mostrárselo a alguien por internet (túnel de Cloudflare)

Sirve para que un cliente use el sistema desde su casa **mientras tu computadora esté prendida**. Es para demos, no para producción.

Hay dos formas de correr el túnel. Hacen lo mismo; elegí una.

| | Forma 1 · `cloudflared` instalado | Forma 2 · `cloudflared` en Docker |
|---|---|---|
| Instalar | Una vez, con `sudo` | Nada |
| La terminal | Queda ocupada mientras dura el túnel | Queda libre |
| Si reiniciás la PC | Hay que volver a correrlo | Vuelve solo (si Docker arranca solo) |

En las dos, **primero prendé el sistema** y comprobá que anda en tu PC:

```bash
cd ~/Documentos/proyectos/padel
docker compose up -d
```
Abrí <http://localhost:8080>: si ves el login, seguí.

### Forma 1 · Con `cloudflared` instalado

**Paso 1 · Instalarlo (solo la primera vez).** Cloudflare publica un instalador para Fedora:

```bash
sudo dnf install https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-linux-x86_64.rpm
```
Comprobá que quedó instalado:
```bash
cloudflared --version        # muestra algo como "cloudflared version 2026.x.x"
```

**Paso 2 · Prender el túnel:**
```bash
cloudflared tunnel --url http://localhost:8080
```
- `tunnel`: crea un túnel desde tu PC hasta los servidores de Cloudflare.
- `--url http://localhost:8080`: lo que va a mostrar ese túnel es tu sistema.
- Es un "túnel rápido": no pide cuenta de Cloudflare.

**Paso 3 · Copiar la dirección.** A los pocos segundos aparece un recuadro así:
```
+--------------------------------------------------------------------------------------------+
|  Your quick Tunnel has been created! Visit it at (it may take some time to be reachable):  |
|  https://palabras-al-azar.trycloudflare.com                                                |
+--------------------------------------------------------------------------------------------+
```
Esa dirección es la que le pasás al cliente. Probala vos primero en el celular, **con los datos móviles** (sin Wi-Fi), para estar seguro de que se ve desde afuera. Puede tardar unos 30 segundos en empezar a responder.

**Paso 4 · Dejá la terminal abierta.** Mientras el túnel está activo, esa terminal muestra mensajes y no la podés usar. Si necesitás escribir otros comandos, abrí otra pestaña.

**Paso 5 · Apagar el túnel:** en esa terminal, `Ctrl + C`. El cliente deja de poder entrar al instante; el sistema sigue andando en tu PC.

### Forma 2 · Con `cloudflared` en Docker

1. Prendé el túnel en un contenedor:

   ```bash
   docker run -d --name padel-tunel --network host --restart unless-stopped \
     cloudflare/cloudflared:latest tunnel --no-autoupdate --url http://localhost:8080
   ```
   - `--network host`: el contenedor usa la red de tu computadora, así llega a `localhost:8080`.
   - `--restart unless-stopped`: si se corta, Docker lo vuelve a prender.
2. Buscá la dirección pública en sus registros (si hay varias, la última es la actual):

   ```bash
   docker logs padel-tunel 2>&1 | grep trycloudflare.com
   ```
3. Para apagarlo:

   ```bash
   docker rm -f padel-tunel      # corta el acceso desde internet; el sistema sigue andando en tu PC
   ```

### Tené en cuenta
- **La dirección cambia cada vez que el túnel arranca**: si lo borrás y lo creás de nuevo, si se reinicia el contenedor y también **si reiniciás o apagás la computadora**. Cada vez, copiá la nueva (Forma 1: en la terminal; Forma 2: con `docker logs`) y mandásela al cliente.
- **Si apagás la computadora, el cliente se queda sin sistema.** Al prenderla, todo vuelve solo (`restart: unless-stopped`) **siempre que Docker arranque con la computadora**. Para eso, una sola vez: `sudo systemctl enable docker`. Si no, después de prenderla corré `sudo systemctl start docker`.
- Que la computadora **no se suspenda** mientras el cliente lo usa.
- Mostrá solo **datos de prueba**. Pasale al cliente los usuarios de prueba del README, no la clave del admin de tu `.env`.
- El sistema tiene `server.forward-headers-strategy=framework` en `application.properties`. Sin esa línea, después de iniciar sesión redirige a `http://localhost` y el cliente ve un error.

### Un administrador de prueba para el cliente

El sistema no tiene pantalla para crear administradores (el primero sale del `.env`). Para crear otro, se cifra la clave con BCrypt y se inserta en la base:

```bash
CLAVE="una-clave-para-el-cliente"
HASH=$(htpasswd -nbBC 10 x "$CLAVE" | cut -d: -f2)     # cifra la clave igual que Spring (BCrypt, costo 10)
docker exec -i padel-db psql -U padel padel -v h="$HASH" <<'SQL'
INSERT INTO usuario (email, contrasena, rol, fecha_creacion)
VALUES ('cliente@club.com', :'h', 'ADMIN', now());
SQL
```

Para quitarle el acceso cuando termine la demo (no puede volver a entrar, pero queda registrado):

```bash
docker exec padel-db psql -U padel padel -c "UPDATE usuario SET fecha_baja = now() WHERE email = 'cliente@club.com'"
```

## Si algo falla

| Mensaje o síntoma | Causa | Solución |
|---|---|---|
| `Cannot connect to the Docker daemon` | Docker está apagado | `sudo systemctl start docker` |
| `no configuration file provided` | No estás en la carpeta del proyecto | `cd ~/Documentos/proyectos/padel` |
| `failed to read .env: line 5: unexpected character` | Una línea del `.env` no tiene la forma `NOMBRE=valor` | Abrí el `.env` en esa línea y corregila o borrala |
| `port is already allocated` o `Port 8080 was already in use` | Algo ya usa el puerto 8080, por ejemplo el sistema de Docker mientras querés usar el modo desarrollo | `docker compose stop app`. Si no es eso, `ss -ltnp \| grep 8080` te muestra qué programa lo usa |
| El navegador dice "no se puede conectar" | El sistema todavía está arrancando, o se cayó | Esperá unos segundos y mirá `docker compose logs app` |
| `password authentication failed for user "padel"` | Cambiaste `DB_PASSWORD` en el `.env` después de crear la base: la base sigue con la clave vieja | Volvé a poner la clave anterior. Si es una base de prueba, `docker compose down -v` la borra y se crea de nuevo con la clave nueva |
| Los usuarios de prueba no existen | Se cargan solo si `DATOS_DEMO=true` **y** la base no tiene socios | Poné `DATOS_DEMO=true`. Si la base ya tenía datos, `docker compose down -v` y `docker compose up -d` (**borra todo**) |
| No aparecen mis cambios de código | Arrancaste sin `--build` | `docker compose up --build -d` |
| `release version 25 not supported` | Maven usa otro Java | `export JAVA_HOME=/usr/lib/jvm/java-25-openjdk` |

Para ver qué está pasando, siempre empezá por los registros:

```bash
docker compose logs app          # todo lo que pasó
docker compose logs -f app       # en vivo (salís con Ctrl + C)
docker compose logs db           # los de la base
```

---

## Resumen: los comandos de todos los días

```bash
cd ~/Documentos/proyectos/padel   # siempre primero

docker compose up -d              # prender
docker compose up --build -d      # prender después de cambiar código
docker compose ps                 # ¿está prendido?
docker compose logs -f app        # ver qué pasa (Ctrl + C para salir)
docker compose stop               # apagar sin perder datos
```
