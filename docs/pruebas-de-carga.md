# Pruebas con muchos usuarios (carga) y de concurrencia

Hay dos tipos de prueba:

| Prueba | Qué responde | Cómo se corre |
|---|---|---|
| **De concurrencia** (`ConcurrenciaTest`) | ¿Si 20 socios reservan la misma clase *en el mismo instante*, entran exactamente los del cupo? | Sola, con `./mvnw verify` |
| **De carga** (k6) | ¿Aguanta 100 socios usando el sistema a la vez? ¿Qué tan rápido responde? | A mano, con los pasos de abajo |

---

## 1. La prueba de concurrencia

`src/test/java/.../reservas/ConcurrenciaTest.java`:
1. crea una clase de cupo 4 y 20 socios con plan;
2. arranca 20 hilos que esperan la misma "largada" (`CountDownLatch`) y reservan **todos a la vez**;
3. comprueba que reservaron **exactamente 4**, que la clase tiene 4 anotados y que **solo a esos 4** se les descontó un pase.

Si alguien sacara los bloqueos de PostgreSQL (`bloquearClase`) de `ReservaService`, esta prueba fallaría: entrarían 5, 6 o más.

---

## 2. La prueba de carga con k6

[k6](https://k6.io) simula muchos usuarios a la vez. Corre en Docker: no hay que instalar nada.

### Paso 1 · Levantar un entorno aparte

La prueba crea cientos de socios. Para **no llenar tu base de desarrollo**, se usa otro entorno, con su propia base y el sistema en el puerto **8081**:

```bash
cd ~/Documentos/proyectos/padel
CARGA_SOCIOS=300 docker compose -f carga/compose.yaml -p padel-carga up --build -d
```
- `CARGA_SOCIOS=300`: cuántos socios de prueba crear (sin esto, ninguno).
- `-f carga/compose.yaml`: usa ese archivo en lugar del `compose.yaml` de siempre.
- `-p padel-carga`: otro "proyecto": otros contenedores y otro volumen.

Con `CARGA_SOCIOS=300`, al arrancar se crean (lo hace `demo/CargaMasiva.java`):
- 300 socios: `carga1@club.com` … `carga300@club.com`, con la clave `carga12345` y un plan pagado;
- clases abiertas de cupo 20 todos los días a las 9, 13 y 19 h.

Esperá a que termine (tarda alrededor de 30 segundos):
```bash
docker compose -f carga/compose.yaml -p padel-carga logs -f app | grep "Carga masiva"
# ... Carga masiva lista: 300 socios nuevos      (Ctrl + C para salir)
```

### Paso 2 · Correr la prueba

```bash
docker run --rm -i --network host -e BASE=http://localhost:8081 grafana/k6 run - < carga/reservas.js
```

Qué hace `carga/reservas.js`:
- **100 socios** (sube de 0 a 100 en 30 segundos, se mantiene 1 minuto y baja). Cada uno inicia sesión, abre su pantalla, **reserva una clase al azar** y la **cancela**, una y otra vez;
- **3 administradores** que recorren el panel, socios, cobros, clases y agenda.

### Paso 3 · Leer el resultado

Al final, k6 muestra un resumen. Lo importante:

| Línea | Qué es | Criterio para aprobar |
|---|---|---|
| `checks_succeeded` | % de controles que salieron bien | más de 99% |
| `http_req_failed` | % de pedidos con error | menos de 1% |
| `http_req_duration{tipo:pagina}` `p(95)` | El 95% de las páginas tardó menos que esto | menos de 1 segundo |
| `http_reqs` | Pedidos por segundo | (informativo) |

Si un criterio no se cumple, k6 lo marca con ✗ y termina con error.

Después, comprobá en la base que ninguna clase se haya pasado del cupo (tiene que dar **0 filas**):
```bash
docker exec padel-carga-db-1 psql -U padel padel -c "
  select r.id_agenda, r.fecha_clase, count(*), a.cupo
  from reserva r join agenda a using (id_agenda)
  where r.estado <> 'CANCELADA'
  group by 1, 2, 4 having count(*) > a.cupo"
```

### Paso 4 · Borrar el entorno de carga

```bash
docker compose -f carga/compose.yaml -p padel-carga down -v
```
La `-v` borra también su base: acá no hay nada que conservar.

---

## Resultado de referencia (7/12/2026, en la computadora de desarrollo)

| Medida | Resultado |
|---|---|
| Usuarios a la vez | 100 socios + 3 administradores |
| Pedidos | 25.021 en 1 min 48 s (≈ 230 por segundo) |
| Reservas hechas y canceladas | 4.049 |
| Errores | 0 % |
| Páginas, 95% de las veces | menos de 18 ms |
| Clases con más anotados que el cupo | 0 |

Ojo: es en la misma computadora, sin internet de por medio. En un servidor real los tiempos van a ser más altos por la red, pero muestra que el sistema no es el cuello de botella para un club.

### Una trampa que apareció al armar la prueba
La primera vez, k6 decía "100% bien", pero en la base había solo 101 reservas en más de 4.000 vueltas. La causa: **k6 borra las cookies al empezar cada vuelta**, así que cada socio perdía la sesión y terminaba en la pantalla de login, que también responde "200 OK". Se arregló con:
- `noCookiesReset: true` en las opciones;
- controles más estrictos: no alcanza con "respondió 200", también se mira que la dirección final sea `/socio` y que diga "Reserva hecha" o "completa".

**Lección:** una prueba que no falla nunca puede estar probando otra cosa. Siempre conviene verificar el efecto real (en este caso, las filas en la base).
