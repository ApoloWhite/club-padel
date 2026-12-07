/*
 * Comportamientos comunes a todas las pantallas. Se usan con atributos en el HTML,
 * así no hay JavaScript escrito dentro de las plantillas (lo exige la política de
 * seguridad de contenido, CSP, que solo deja correr scripts de archivos del sistema).
 *
 *   <form data-confirmar="¿Seguro?">     pide confirmación antes de enviarse
 *   <select data-autoenviar>             al cambiar, envía su formulario
 */
document.addEventListener('submit', evento => {
    const form = evento.target;
    if (form.dataset.confirmar && !confirm(form.dataset.confirmar)) {
        evento.preventDefault();
    }
});

document.addEventListener('change', evento => {
    const control = evento.target;
    if (control.matches('[data-autoenviar]') && control.form) {
        control.form.requestSubmit();
    }
});
