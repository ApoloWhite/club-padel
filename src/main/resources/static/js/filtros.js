/*
 * Filtro instantáneo, sin recargar la página.
 *
 * Uso en el HTML:
 *   <div data-filtrable>                          zona que se filtra
 *     <input data-filtro="texto">                 busca dentro de data-texto de cada ítem
 *     <select data-filtro="profesor">             compara con data-profesor
 *     <input type="radio" name="d" data-filtro="dia" value="2026-12-07">   compara con data-dia
 *     <input type="checkbox" data-filtro="libre"> muestra solo los ítems con data-libre="true"
 *     <div data-grupo> ... <div data-item data-texto="..." data-dia="..."> ... </div>
 *     <p data-sin-resultados hidden>No hay resultados</p>
 *   </div>
 * Un valor vacío ("") en un filtro significa "todos".
 */
(function () {
    // Saca las tildes y pasa a minúsculas: "Pérez" → "perez"
    const normalizar = t => (t || '').normalize('NFD').replace(/\p{M}/gu, '').toLowerCase().trim();

    document.querySelectorAll('[data-filtrable]').forEach(zona => {
        const controles = [...zona.querySelectorAll('[data-filtro]')];
        const items = [...zona.querySelectorAll('[data-item]')];
        const grupos = [...zona.querySelectorAll('[data-grupo]')];
        const sinResultados = zona.querySelector('[data-sin-resultados]');
        const contador = zona.querySelector('[data-contador]');

        function criterios() {
            const lista = [];
            for (const c of controles) {
                if (c.type === 'radio' && !c.checked) continue;       // de un grupo de radios, solo el elegido
                if (c.type === 'checkbox') {
                    if (c.checked) lista.push({ campo: c.dataset.filtro, valor: 'true' });
                    continue;
                }
                const valor = c.dataset.filtro === 'texto' ? normalizar(c.value) : c.value;
                if (valor !== '') lista.push({ campo: c.dataset.filtro, valor });
            }
            return lista;
        }

        function aplicar() {
            const lista = criterios();
            let visibles = 0;
            for (const item of items) {
                const coincide = lista.every(({ campo, valor }) => campo === 'texto'
                    ? normalizar(item.dataset.texto).includes(valor)
                    : item.dataset[campo] === valor);
                item.hidden = !coincide;
                if (coincide) visibles++;
            }
            // Un día (grupo) sin clases visibles también se oculta
            // (si no hay ningún filtro puesto, se muestran todos los grupos, aunque estén vacíos)
            grupos.forEach(g => { g.hidden = lista.length > 0 && !g.querySelector('[data-item]:not([hidden])'); });
            if (sinResultados) sinResultados.hidden = visibles > 0;
            if (contador) contador.textContent = visibles;
        }

        controles.forEach(c => c.addEventListener(c.type === 'text' || c.type === 'search' ? 'input' : 'change', aplicar));
        aplicar();
    });
})();

/* Formularios con data-confirmar="texto": piden confirmación antes de enviarse. */
document.querySelectorAll('form[data-confirmar]').forEach(form => {
    form.addEventListener('submit', evento => {
        if (!confirm(form.dataset.confirmar)) evento.preventDefault();
    });
});
