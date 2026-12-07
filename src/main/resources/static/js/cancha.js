/* Pantalla de la cancha: teclado en pantalla y limpieza automática después de cada ingreso. */
(function () {
    const campo = document.getElementById('dni');
    const form = document.getElementById('form-dni');
    document.querySelectorAll('.teclado button').forEach(boton => {
        boton.addEventListener('click', () => {
            const tecla = boton.dataset.tecla;
            if (tecla === 'borrar') campo.value = campo.value.slice(0, -1);
            else if (tecla === 'ok') form.requestSubmit();
            else campo.value += tecla;
            campo.focus();
        });
    });
    // Si se mostró un resultado, a los 8 segundos la pantalla queda limpia para el siguiente socio.
    const resultado = document.querySelector('[data-reiniciar]');
    if (resultado) {
        setTimeout(() => { window.location.href = resultado.dataset.reiniciar; }, 8000);
    }
})();
