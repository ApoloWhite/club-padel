/*
 * Prueba de carga con k6: muchos socios usando el sistema al mismo tiempo.
 *
 * Cada usuario virtual (VU) es un socio distinto (carga1@club.com, carga2@…):
 *   1. inicia sesión (una sola vez);
 *   2. abre su pantalla (/socio);
 *   3. reserva una clase al azar que tenga lugar;
 *   4. vuelve a su pantalla y cancela esa reserva (así no se queda sin pases).
 * Además, 3 administradores recorren el panel, socios y cobros.
 *
 * Correr:  docker run --rm -i --network host -e BASE=http://localhost:8081 grafana/k6 run - < carga/reservas.js
 */
import http from 'k6/http';
import { check, sleep } from 'k6';
import exec from 'k6/execution';

const BASE = __ENV.BASE || 'http://localhost:8081';

export const options = {
    // k6 borra las cookies en cada vuelta: sin esto, cada socio perdería la sesión
    noCookiesReset: true,
    scenarios: {
        socios: {
            executor: 'ramping-vus', exec: 'socio',
            stages: [
                { duration: '30s', target: 100 },   // sube de 0 a 100 socios conectados
                { duration: '1m', target: 100 },    // se mantiene 1 minuto con 100
                { duration: '15s', target: 0 },     // baja
            ],
        },
        admins: { executor: 'constant-vus', exec: 'admin', vus: 3, duration: '1m45s' },
    },
    // Criterios para aprobar: menos de 1% de errores y el 95% de las páginas en menos de 1 segundo
    thresholds: {
        http_req_failed: ['rate<0.01'],
        'http_req_duration{tipo:pagina}': ['p(95)<1000'],
        checks: ['rate>0.99'],
    },
};

function token(res) {
    return res.html().find('input[name="_csrf"]').first().attr('value');
}

function entrar(email, clave) {
    const login = http.get(`${BASE}/login`);
    const res = http.post(`${BASE}/login`, { email, password: clave, _csrf: token(login) });
    check(res, { 'entró': r => r.status === 200 && !r.url.includes('/login') });
}

let conSesion = false;

export function socio() {
    const numero = (exec.vu.idInTest % 300) + 1;               // cada VU es un socio distinto
    if (!conSesion) {
        entrar(`carga${numero}@club.com`, 'carga12345');
        conSesion = true;
    }
    let pagina = http.get(`${BASE}/socio`, { tags: { tipo: 'pagina' } });
    check(pagina, { 'pantalla del socio': r => r.status === 200 && r.url.endsWith('/socio') && !r.body.includes('Algo no salió bien') });

    // Elegir al azar una clase con botón "Reservar"
    const formularios = pagina.html().find('form[action="/socio/reservar"]');
    if (formularios.size() > 0) {
        const f = formularios.eq(Math.floor(Math.random() * formularios.size()));
        const res = http.post(`${BASE}/socio/reservar`, {
            idAgenda: f.find('input[name="idAgenda"]').attr('value'),
            fecha: f.find('input[name="fecha"]').attr('value'),
            _csrf: token(pagina),
        }, { tags: { tipo: 'accion' } });
        // "completa" también es una respuesta válida: otro socio ganó el lugar justo antes
        check(res, {
            'reservar respondió': r => r.status === 200 && r.url.endsWith('/socio'),
            'reservó o estaba completa': r => r.body.includes('Reserva hecha') || r.body.includes('completa'),
        });

        // Cancelar las reservas que se puedan cancelar, para no gastar los pases
        pagina = http.get(`${BASE}/socio`, { tags: { tipo: 'pagina' } });
        const cancelables = pagina.html().find('form[action="/socio/cancelar"]');
        for (let i = 0; i < cancelables.size(); i++) {
            http.post(`${BASE}/socio/cancelar`, {
                idReserva: cancelables.eq(i).find('input[name="idReserva"]').attr('value'),
                _csrf: token(pagina),
            }, { tags: { tipo: 'accion' } });
        }
    }
    sleep(1 + Math.random() * 2);                               // una persona tarda en leer
}

export function admin() {
    if (!conSesion) {
        entrar('admin@carga.com', 'admin-carga-12345');
        conSesion = true;
    }
    for (const ruta of ['/admin', '/admin/socios?estado=todos', '/admin/cobros', '/clases', '/admin/agenda']) {
        const r = http.get(`${BASE}${ruta}`, { tags: { tipo: 'pagina' } });
        check(r, { [`admin ${ruta.split('?')[0]}`]: x => x.status === 200 && !x.url.includes('/login') && !x.body.includes('Algo no salió bien') });
        sleep(1);
    }
}
