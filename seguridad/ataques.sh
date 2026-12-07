#!/bin/bash
# =============================================================================
# Prueba de seguridad "de caja negra": ataca el sistema EN MARCHA por HTTP,
# como lo haría alguien de afuera, y dice PASA o FALLA en cada intento.
#
# ⚠️ Usalo SOLO contra el entorno de pruebas (carga/compose.yaml, puerto 8081):
#    carga datos maliciosos a propósito y bloquea cuentas.
#
#   docker compose -f carga/compose.yaml -p padel-carga up --build -d
#   ./seguridad/ataques.sh                       (por defecto, http://localhost:8081)
# =============================================================================
B=${BASE:-http://localhost:8081}
ADMIN=${ADMIN:-admin@carga.com}; CLAVE_ADMIN=${CLAVE_ADMIN:-admin-carga-12345}
pasa=0; falla=0
ok()  { echo "  ✔ PASA  $1"; pasa=$((pasa+1)); }
mal() { echo "  ✘ FALLA $1"; falla=$((falla+1)); }
si()  { if eval "$1"; then ok "$2"; else mal "$2"; fi; }

# --- ayudas: cada sesión es un archivo de cookies --------------------------------
nueva()  { mktemp; }
token()  { curl -s -b "$1" -c "$1" "$B${2:-/login}" | grep -o 'name="_csrf" value="[^"]*"' | head -1 | sed 's/.*value="//;s/"//'; }
entrar() { local t; t=$(token "$1"); curl -s -b "$1" -c "$1" -o /dev/null -w "%{redirect_url}" \
             --data-urlencode "email=$2" --data-urlencode "password=$3" --data-urlencode "_csrf=$t" "$B/login"; }
codigo() { curl -s -b "$1" -c "$1" -o /dev/null -w "%{http_code}" -H "Accept: text/html" "${@:3}" "$B$2"; }
pagina() { curl -s -b "$1" -c "$1" -H "Accept: text/html" "$B$2"; }

ADM=$(nueva); entrar $ADM $ADMIN $CLAVE_ADMIN >/dev/null
ANA=$(nueva); entrar $ANA ana@club.com demo12345 >/dev/null
JUAN=$(nueva); entrar $JUAN juan@club.com demo12345 >/dev/null
LUCIA=$(nueva); entrar $LUCIA lucia@club.com demo12345 >/dev/null
ANON=$(nueva)

echo "1. Control de acceso (cada uno solo a lo suyo)"
si '[ "$(codigo $ANON /admin)" = 302 ]'                       "sin sesión, /admin lleva al login"
si '[ "$(codigo $ANA /admin/socios)" = 403 ]'                 "un socio no entra a /admin/socios"
si '[ "$(codigo $ANA /admin/pases/socio/1)" = 403 ]'          "un socio no ve los pases de otro (/admin/pases)"
si '[ "$(codigo $ANA /cancha)" = 403 ]'                       "un socio no abre la cancha"
si '[ "$(codigo $LUCIA /admin/cobros)" = 403 ]'               "un profesor no ve los cobros"
si '[ "$(codigo $LUCIA /socio)" = 403 ]'                      "un profesor no entra a la pantalla de socio"
# El profesor pide las clases de OTRO profesor cambiando la dirección
otro=$(pagina $LUCIA "/clases?fecha=2026-12-07&profesor=2")
si '! echo "$otro" | grep -q "20:00 – 21:30"'                 "un profesor no ve las clases de otro (?profesor=2)"

echo "2. Reservas de otros (IDOR: cambiar un número en el pedido)"
t=$(token $JUAN /socio)
f=$(pagina $JUAN /socio | grep -A3 'action="/socio/reservar"' | head -4)
ag=$(echo "$f" | grep -o 'name="idAgenda" value="[0-9]*"' | grep -o '[0-9]*' | head -1)
fe=$(echo "$f" | grep -o 'name="fecha" value="[^"]*"' | sed 's/.*value="//;s/"//' | head -1)
curl -s -b $JUAN -c $JUAN -o /dev/null --data "idAgenda=$ag&fecha=$fe&_csrf=$t" $B/socio/reservar
rj=$(pagina $JUAN /socio | grep -A3 'action="/socio/cancelar"' | grep -o 'name="idReserva" value="[0-9]*"' | grep -o '[0-9]*' | head -1)
t=$(token $ANA /socio)
curl -s -b $ANA -c $ANA -o /dev/null --data "idReserva=$rj&_csrf=$t" $B/socio/cancelar
si 'pagina $ANA /socio | grep -q "no es tuya"'                "Ana no puede cancelar la reserva de Juan"
si 'pagina $JUAN /socio | grep -q "name=\"idReserva\" value=\"$rj\""' "la reserva de Juan sigue en pie"
# Intentar reservar a nombre de otro mandando idSocio: el sistema lo ignora (usa la sesión)
t=$(token $ANA /socio)
antes=$(pagina $JUAN /socio | grep -c 'name="idReserva"')
curl -s -b $ANA -c $ANA -o /dev/null --data "idAgenda=$ag&fecha=$fe&idSocio=3&_csrf=$t" $B/socio/reservar
si '[ "$(pagina $JUAN /socio | grep -c "name=\"idReserva\"")" = "$antes" ]' "mandar idSocio de otro no reserva a su nombre"

echo "3. CSRF (formularios enviados desde otro sitio)"
si '[ "$(codigo $ADM /admin/socios/1/baja -X POST)" = 403 ]'  "POST sin token: rechazado"
t=$(token $ANA /socio)
si '[ "$(codigo $ADM /admin/socios/1/baja -X POST --data _csrf=$t)" = 403 ]' "POST con el token de OTRA sesión: rechazado"

echo "4. Inyección de HTML/JavaScript (XSS)"
MALO='<script>alert(1)</script>'          # el nombre admite hasta 50 caracteres
IMG='<img src=x onerror=alert(2)>'          # el teléfono, hasta 30
t=$(token $ADM /admin/socios/nuevo)
curl -s -b $ADM -c $ADM -o /dev/null --data-urlencode "nombre=$MALO" --data-urlencode "apellido=Xss" --data-urlencode "telefono=$IMG" \
  --data "tipoDni=DNI&dni=77000001&idCategoria=1&email=xss@carga.com&contrasena=clave12345&_csrf=$t" $B/admin/socios/nuevo
si 'docker exec padel-carga-db-1 psql -U padel padel -tAc "select count(*) from socio where apellido = '"'"'Xss'"'"'" | grep -q 1' "el socio con el nombre malicioso se guardó (para poder probarlo)"
lista=$(pagina $ADM "/admin/socios?q=Xss&estado=todos")
ficha=$(pagina $ADM "/admin/socios/$(docker exec padel-carga-db-1 psql -U padel padel -tAc "select id_socio from socio where apellido = 'Xss'")/editar")
si 'echo "$lista" | grep -q "&lt;script&gt;alert(1)&lt;/script&gt;"' "el nombre malicioso se muestra como texto (escapado)"
si '! echo "$lista" | grep -q "<script>alert(1)"'             "no aparece un <script> real en la página"
si '! echo "$lista$ficha" | grep -q "<img src=x"'              "el teléfono <img onerror> no aparece como etiqueta real"
si 'echo "$ficha" | grep -q "&lt;img src=x"'                   "en la ficha, el teléfono malicioso se ve como texto"
busq=$(pagina $ADM "/admin/socios?q=%3Cscript%3Ealert(3)%3C/script%3E")
si '! echo "$busq" | grep -q "<script>alert(3)"'               "lo buscado se devuelve escapado (XSS reflejado)"
si 'curl -sI $B/login | grep -qi "content-security-policy: .*script-src .self."' "CSP activa: aunque se colara un script, no corre"

echo "5. Inyección SQL"
for q in "' OR '1'='1" "%' --" "'; DROP TABLE socio; --" "1 UNION SELECT contrasena FROM usuario"; do
  c=$(curl -s -b $ADM -o /dev/null -w "%{http_code}" -G --data-urlencode "q=$q" -H "Accept: text/html" $B/admin/socios)
  si '[ "$c" = 200 ]' "búsqueda con [$q] no rompe nada (200)"
done
n=$(curl -s -b $ADM -G --data-urlencode "q=' OR '1'='1" --data "estado=todos" -H "Accept: text/html" $B/admin/socios | grep -o '[0-9]* socios\? encontrados\?' )
si 'echo "$n" | grep -qE "^0 socios"'                           "' OR '1'='1 no devuelve todos los socios ($n)"
si '[ "$(pagina $ADM /admin/socios | grep -c "class=\"persona\"")" -gt 0 ]' "la tabla socio sigue existiendo"
r=$(entrar $(nueva) "' OR 1=1 --" "x")
si 'echo "$r" | grep -q "error"'                               "login con email ' OR 1=1 -- rechazado"

echo "6. Sesión"
S1=$(nueva); token $S1 >/dev/null; antes=$(grep JSESSIONID $S1 | awk '{print $7}')
entrar $S1 ana@club.com demo12345 >/dev/null; despues=$(grep JSESSIONID $S1 | awk '{print $7}')
si '[ -n "$antes" ] && [ "$antes" != "$despues" ]'             "el id de sesión cambia al iniciar sesión (sin fijación de sesión)"
cp $S1 /tmp/vieja.$$; t=$(token $S1 /socio); curl -s -b $S1 -c $S1 -o /dev/null --data "_csrf=$t" $B/logout
si '[ "$(codigo /tmp/vieja.$$ /socio)" = 302 ]'                 "después de salir, la cookie vieja ya no sirve"
rm -f /tmp/vieja.$$
si 'curl -sI $B/login | grep -i "set-cookie" | grep -qi "httponly"' "cookie de sesión HttpOnly"
si 'curl -sI $B/login | grep -i "set-cookie" | grep -qi "samesite=lax"' "cookie de sesión SameSite=Lax"

echo "7. Fuerza bruta"
for i in 1 2 3 4 5; do entrar $(nueva) sofia@club.com "mala$i" >/dev/null; done
si 'entrar $(nueva) sofia@club.com demo12345 | grep -q bloqueado' "tras 5 fallos, ni la clave correcta entra (bloqueado)"

echo "8. Información expuesta y archivos sensibles"
for r in /.env /application.properties /actuator /actuator/env /h2-console /.git/config /css/../application.properties "/css/..%2f..%2fapplication.properties"; do
  c=$(curl -s -o /tmp/r.$$ -w "%{http_code}" --path-as-is "$B$r")
  si '[ "$c" != 200 ] && ! grep -qi "DB_PASSWORD\|datasource\|repositoryformatversion" /tmp/r.$$' "no se expone $r ($c)"
done
rm -f /tmp/r.$$
e=$(pagina $ADM /admin/cobros/abc)
si '! echo "$e" | grep -qiE "Exception|at com\.clubpadel|at org\.spring"' "un error no muestra detalles internos (stack trace)"
si '[ "$(curl -s -o /dev/null -w %{http_code} -X TRACE $B/login)" != 200 ]' "método TRACE deshabilitado"

echo "9. Cabeceras de seguridad"
H=$(curl -sI $B/login)
si 'echo "$H" | grep -qi "x-frame-options: deny"'               "X-Frame-Options: DENY (anti clickjacking)"
si 'echo "$H" | grep -qi "x-content-type-options: nosniff"'     "X-Content-Type-Options: nosniff"
si 'echo "$H" | grep -qi "referrer-policy: same-origin"'        "Referrer-Policy"
si '! echo "$H" | grep -qi "^server:.*tomcat\|x-powered-by"'    "no anuncia el servidor ni la versión"

echo "10. Contraseñas"
t=$(token $ANA /cuenta)
curl -s -b $ANA -c $ANA -o /dev/null --data "actual=demo12345&nueva=corta&repetida=corta&_csrf=$t" $B/cuenta/contrasena
si 'pagina $ANA /cuenta | grep -qi "8 caracteres\|al menos"'      "no acepta una contraseña de menos de 8 caracteres"
si 'docker exec padel-carga-db-1 psql -U padel padel -tAc "select contrasena from usuario limit 1" | grep -qE "^.2[aby].[0-9]{2}."' "las contraseñas se guardan cifradas (BCrypt)"

rm -f $ADM $ANA $JUAN $LUCIA $ANON $S1
echo; echo "Resultado: $pasa pasan, $falla fallan"
[ $falla -eq 0 ]
