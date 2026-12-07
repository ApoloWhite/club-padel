/*
 * Formulario de nuevo horario: arma el resumen ("Lun, Mié · 18:00 a 19:30"),
 * muestra la semana del profesor elegido, dibuja ahí la clase nueva y avisa
 * si no entra en sus horarios. Es solo una ayuda: el servidor vuelve a controlar todo.
 */
(function () {
    const form = document.getElementById('form-agenda');
    if (!form) return;
    const NOMBRES = { MONDAY: 'lunes', TUESDAY: 'martes', WEDNESDAY: 'miércoles', THURSDAY: 'jueves',
                      FRIDAY: 'viernes', SATURDAY: 'sábado', SUNDAY: 'domingo' };
    const PRIMERA = 7 * 60, ULTIMA = 23 * 60;                         // la grilla va de 07:00 a 23:00
    const resumen = document.getElementById('resumen');
    const aviso = document.getElementById('aviso-profesor');
    const ok = document.getElementById('ok-profesor');
    const ayudaSin = document.getElementById('ayuda-sin-profesor');

    const elegido = nombre => form.querySelector(`input[name="${nombre}"]:checked`)?.value ?? '';
    const dias = () => [...form.querySelectorAll('input[name="dias"]:checked')].map(c => c.value);
    const hhmm = m => String(Math.floor(m / 60)).padStart(2, '0') + ':' + String(m % 60).padStart(2, '0');
    const pct = m => Math.max(0, Math.min(100, (m - PRIMERA) * 100 / (ULTIMA - PRIMERA)));

    function horario() {
        const hora = elegido('hora');
        if (hora === '') return null;
        const inicio = Number(hora) * 60 + Number(elegido('minutos') || 0);
        return { inicio, fin: inicio + Number(elegido('duracion') || 90) };
    }

    function actualizar() {
        const d = dias(), h = horario();
        const cortos = d.map(x => NOMBRES[x].slice(0, 3)).map(x => x[0].toUpperCase() + x.slice(1));
        resumen.textContent = d.length && h
            ? `${cortos.join(', ')} · ${hhmm(h.inicio)} a ${hhmm(h.fin)}` + (h.fin >= 24 * 60 ? ' (pasa la medianoche)' : '')
            : 'Elegí los días y la hora.';

        // Mostrar solo la semana del profesor elegido
        const id = elegido('idProfesor');
        let semana = null;
        form.querySelectorAll('[data-semana-de]').forEach(s => {
            s.hidden = s.dataset.semanaDe !== id;
            if (!s.hidden) semana = s;
        });
        form.querySelectorAll('.bloque-nuevo').forEach(b => b.remove());
        ayudaSin.hidden = id !== '';
        aviso.hidden = ok.hidden = true;
        if (!semana || !h || !d.length) return;

        // Dibujar la clase nueva en cada día elegido y ver si entra
        const problemas = [];
        for (const dia of d) {
            const col = semana.querySelector(`.semana-dia[data-dia="${dia}"] .semana-cuerpo`);
            const trabaja = [...col.querySelectorAll('.bloque-disponible')]
                .some(b => Number(b.dataset.desde) <= h.inicio && h.fin <= Number(b.dataset.hasta));
            const choca = [...col.querySelectorAll('.bloque-clase')]
                .some(b => h.inicio < Number(b.dataset.hasta) && Number(b.dataset.desde) < h.fin);
            if (!trabaja) problemas.push(`no trabaja el ${NOMBRES[dia]} de ${hhmm(h.inicio)} a ${hhmm(h.fin)}`);
            else if (choca) problemas.push(`ya tiene otra clase el ${NOMBRES[dia]} a esa hora`);
            const nuevo = document.createElement('div');
            nuevo.className = 'bloque-nuevo' + (!trabaja || choca ? ' mal' : '');
            nuevo.style.top = pct(h.inicio) + '%';
            nuevo.style.height = (pct(h.fin) - pct(h.inicio)) + '%';
            nuevo.textContent = form.dataset.etiqueta || 'Nueva';
            col.appendChild(nuevo);
        }
        const nombre = semana.dataset.nombre;
        if (problemas.length) {
            aviso.querySelector('p').textContent = `${nombre} ${problemas.join('; ')}. Cambiá el horario, elegí otro profesor o dejalo sin profesor.`;
            aviso.hidden = false;
        } else {
            ok.querySelector('p').textContent = `${nombre} está libre en ese horario.`;
            ok.hidden = false;
        }
    }

    form.addEventListener('change', actualizar);
    actualizar();
})();
