# Mostrarle el sistema al cliente y seguir probando a la vez

La idea: **dos copias del sistema prendidas al mismo tiempo**, cada una con su base.

| | Versión del cliente | Versión de pruebas |
|---|---|---|
| Rama de Git | `main` (estable) | `pruebas` (lo nuevo) |
| Carpeta | `~/Documentos/proyectos/padel-cliente` | `~/Documentos/proyectos/padel` |
| Dirección | http://localhost:8080 (y el túnel) | http://localhost:8081 |
| Base de datos | la de siempre (con `cliente@club.com`) | una aparte, que se puede borrar |
| Admin | el de tu `.env` / `cliente@club.com` | `admin@carga.com` / `admin-carga-12345` |
| Usuarios de demo | `ana@club.com`… / `demo12345` | los mismos |

Así el cliente nunca ve algo a medio hacer, y vos podés romper lo que quieras en pruebas.

---

## Parte 1 · Preparar la carpeta del cliente (una sola vez)

### Paso 1.1 · Guardar lo que tengas en `pruebas`
```bash
cd ~/Documentos/proyectos/padel
git status            # si hay cambios: git add -A && git commit -m "..."
```

### Paso 1.2 · Crear una segunda carpeta con la rama `main`
```bash
git worktree add ../padel-cliente main
```
`git worktree` crea otra carpeta conectada al **mismo** repositorio, pero con otra rama. Es como tener dos escritorios: en uno está `main` y en el otro `pruebas`. No hace falta volver a clonar.

```bash
git worktree list     # muestra las dos carpetas y su rama
```

### Paso 1.3 · Copiar el `.env`
El `.env` no está en Git (bien hecho), así que la carpeta nueva no lo tiene:
```bash
cp .env ../padel-cliente/
```

---

## Parte 2 · Levantar la versión del cliente

```bash
cd ~/Documentos/proyectos/padel-cliente
docker compose -p padel up --build -d
```
- `-p padel` es **muy importante**: le dice a Docker que es el mismo "proyecto" de siempre, así usa **la misma base** (con el admin `cliente@club.com` y los datos de demo). Sin `-p padel`, crearía una base nueva vacía.
- Reemplaza el sistema que estaba en el puerto 8080 por la versión de `main`.

Después, el túnel como siempre (ver [levantar-y-apagar.md](levantar-y-apagar.md)):
```bash
cloudflared tunnel --url http://localhost:8080
```
El cliente ve **solo** esta versión.

---

## Parte 3 · Levantar la versión de pruebas

```bash
cd ~/Documentos/proyectos/padel
docker compose -f carga/compose.yaml -p padel-carga up --build -d
```
Abrí http://localhost:8081. Es otra base: lo que hagas acá no lo ve el cliente.

Cada vez que cambies código en `pruebas`, repetí ese comando para ver el cambio.

> ⚠️ **En la carpeta `padel` ya no uses `docker compose up` a secas.** Eso reconstruiría el sistema del puerto 8080 (el del cliente) con el código de pruebas. En esta carpeta, siempre con `-f carga/compose.yaml -p padel-carga`.

Para borrar la base de pruebas y empezar de cero:
```bash
docker compose -f carga/compose.yaml -p padel-carga down -v
```

---

## Parte 4 · Cuando algo de `pruebas` esté listo para el cliente

1. En GitHub, juntá `pruebas` con `main` con un **Pull Request** (ver [git.md](git.md), paso 4.5).
2. Traé ese cambio a la carpeta del cliente y reconstruí:
   ```bash
   cd ~/Documentos/proyectos/padel-cliente
   git pull
   docker compose -p padel up --build -d
   ```
   Las migraciones nuevas de la base (Flyway) se aplican solas al arrancar.
3. El túnel sigue andando: no hace falta reiniciarlo (la dirección no cambia mientras siga prendido).

---

## Resumen

| Quiero… | Carpeta | Comando |
|---|---|---|
| prender la del cliente | `padel-cliente` | `docker compose -p padel up --build -d` |
| prender la de pruebas | `padel` | `docker compose -f carga/compose.yaml -p padel-carga up --build -d` |
| apagar la del cliente | `padel-cliente` | `docker compose -p padel down` |
| apagar la de pruebas | `padel` | `docker compose -f carga/compose.yaml -p padel-carga down` |
| pasar lo nuevo al cliente | `padel-cliente` | Pull Request → `git pull` → `docker compose -p padel up --build -d` |

Nunca uses `down -v` en la del cliente: la `-v` **borra su base**.
