# =============================================================================
# Kit para hacer las pruebas de seguridad A MANO desde la terminal.
# Cargalo en tu terminal con:     source seguridad/kit.sh
# Guía paso a paso: docs/pruebas-de-seguridad.md
#
# ⚠️ Por defecto apunta al entorno de pruebas (http://localhost:8081).
#    No lo uses contra la versión del cliente.
# =============================================================================
BASE=${BASE:-http://localhost:8081}
SESIONES=${TMPDIR:-/tmp}/padel-sesiones
mkdir -p "$SESIONES"

# entrar <nombre> <email> <clave>
#   Inicia sesión y guarda las cookies con ese nombre (ej.: ana, juan, admin).
#   Muestra a dónde lo mandó el sistema: "/" = entró, "/login?error" = no entró.
entrar() {
    local c="$SESIONES/$1"; rm -f "$c"
    local t; t=$(token "$1" /login)
    curl -s -b "$c" -c "$c" -o /dev/null -w "→ %{http_code} %{redirect_url}\n" \
        --data-urlencode "email=$2" --data-urlencode "password=$3" --data-urlencode "_csrf=$t" "$BASE/login"
}

# anonimo: una sesión vacía, sin iniciar sesión
anonimo() { rm -f "$SESIONES/anonimo"; touch "$SESIONES/anonimo"; echo "sesión 'anonimo' lista"; }

# ver <nombre> <ruta>    → código HTTP y a dónde redirige (200 = entró, 403 = prohibido, 302 = lo mandó a otro lado)
ver() { curl -s -b "$SESIONES/$1" -c "$SESIONES/$1" -o /dev/null -H "Accept: text/html" \
            -w "%{http_code} %{redirect_url}\n" "$BASE$2"; }

# pagina <nombre> <ruta> → el HTML de la página (combinalo con grep)
pagina() { curl -s -b "$SESIONES/$1" -c "$SESIONES/$1" -H "Accept: text/html" "$BASE$2"; }

# token <nombre> [ruta]  → el token CSRF de esa sesión
token() { pagina "$1" "${2:-/login}" | grep -o 'name="_csrf" value="[^"]*"' | head -1 | sed 's/.*value="//;s/"//'; }

# enviar <nombre> <ruta> campo=valor ...
#   Manda un formulario (POST) CON el token CSRF de la sesión, sigue la redirección
#   y muestra el mensaje que puso el sistema (verde u error).
enviar() {
    local n="$1" r="$2"; shift 2
    local t; t=$(token "$n" /cuenta)     # /cuenta tiene un formulario, sea cual sea el rol
    local args=(); for kv in "$@"; do args+=(--data-urlencode "$kv"); done
    curl -s -L -b "$SESIONES/$n" -c "$SESIONES/$n" -H "Accept: text/html" -w "\n@@%{http_code}" \
        "${args[@]}" --data-urlencode "_csrf=$t" "$BASE$r" > "$SESIONES/.ultima"
    echo "código: $(tail -c 4 "$SESIONES/.ultima" | tr -d @)"
    grep -oE '(mensaje|error|campo-error)"[^>]*>(<svg.*</svg>)?[^<]*<p>[^<]+|class="campo-error"[^>]*>[^<]+' "$SESIONES/.ultima" \
        | sed -E 's/.*(<p>|>)//' | sed 's/^/mensaje: /'
}

# reservas <nombre>  → los números (idReserva) de las reservas que esa persona puede cancelar
reservas() { pagina "$1" /socio | grep -o 'name="idReserva" value="[0-9]*"' | grep -o '[0-9]*'; }

# clases <nombre>    → clases que puede reservar: "idAgenda fecha"
clases() { pagina "$1" /socio | grep -A3 'action="/socio/reservar"' \
             | grep -oE 'name="(idAgenda|fecha)" value="[^"]*"' | sed 's/.*value="//;s/"//' | paste - - | head -${2:-5}; }

echo "Kit cargado. Apunta a $BASE"
