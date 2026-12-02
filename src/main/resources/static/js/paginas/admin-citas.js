/**
 * Panel del día (admin): citas del día, cambio de estado de citas y pagos,
 * y validación de asegurados. Solo accesible con sesión de ADMIN.
 */
const ZONA_LIMA = 'America/Lima';

// Transiciones que se ofrecen en pantalla (el servidor las valida igual).
const ACCIONES_CITA = {
    PENDIENTE:  [['CONFIRMADA', 'Confirmar', 'bi-check-circle'], ['CANCELADA', 'Cancelar', 'bi-x-circle']],
    CONFIRMADA: [['COMPLETADA', 'Completar', 'bi-clipboard-check'], ['CANCELADA', 'Cancelar', 'bi-x-circle']]
};
const ESTADOS = ['PENDIENTE', 'CONFIRMADA', 'COMPLETADA', 'CANCELADA'];

let citasDelDia = [];
let pacientes = [];
let pacienteEditando = null;
let temporizadorBusqueda = null;

document.addEventListener('DOMContentLoaded', () => {
    const usuario = obtenerPacienteSesion();
    if (!usuario || usuario.rol !== 'ADMIN') {
        Swal.fire({
            icon: 'info',
            title: 'Acceso restringido',
            text: 'Esta página es solo para administradores.',
            confirmButtonText: 'Ir al inicio'
        }).then(() => { window.location.href = '/index.html'; });
        return;
    }

    document.getElementById('filtro-fecha').value = hoyLima();

    configurarEventos();
    cargarFiltros();
    cargarCitas();
    buscarPacientes();
});

// ─── Utilidades ──────────────────────────────────────────────────────────────

function hoyLima() {
    return new Date().toLocaleDateString('en-CA', { timeZone: ZONA_LIMA }); // AAAA-MM-DD
}

function sumarDias(fecha, dias) {
    const d = new Date(`${fecha}T12:00:00`);
    d.setDate(d.getDate() + dias);
    return d.toLocaleDateString('en-CA');
}

/** Llamada a la API con el JWT del admin. Maneja sesión vencida y permisos. */
async function api(ruta, opciones = {}) {
    const token = sessionStorage.getItem('botToken');
    const res = await fetch(`${CONFIG.API_URL}${ruta}`, {
        ...opciones,
        headers: {
            'Content-Type': 'application/json',
            ...(token ? { Authorization: `Bearer ${token}` } : {})
        }
    });

    if (res.status === 401) {
        await Notificacion.advertencia('Sesión vencida', 'Vuelve a iniciar sesión para continuar.');
        cerrarSesion();
        const error = new Error('Sesión vencida');
        error.silencioso = true;
        throw error;
    }
    if (!res.ok) {
        const porDefecto = res.status === 403
            ? 'No tienes permiso para realizar esta acción.'
            : 'No se pudo completar la operación.';
        throw new Error(await leerMensajeError(res, porDefecto));
    }
    return res.status === 204 ? null : res.json();
}

function avisarError(error, titulo = 'Error') {
    if (error.silencioso) return;
    Notificacion.error(titulo, mensajeDeError(error, 'No se pudo completar la operación.'));
}

function clase(estado) {
    return String(estado || '').toLowerCase();
}

function textoFechaLarga(fecha) {
    return new Date(`${fecha}T12:00:00`).toLocaleDateString('es-PE', {
        weekday: 'long', day: 'numeric', month: 'long', year: 'numeric'
    });
}

// ─── Eventos ─────────────────────────────────────────────────────────────────

function configurarEventos() {
    const fecha = document.getElementById('filtro-fecha');

    fecha.addEventListener('change', () => { if (fecha.value) cargarCitas(); });
    document.getElementById('btn-hoy').addEventListener('click', () => { fecha.value = hoyLima(); cargarCitas(); });
    document.getElementById('btn-dia-anterior').addEventListener('click', () => {
        fecha.value = sumarDias(fecha.value || hoyLima(), -1);
        cargarCitas();
    });
    document.getElementById('btn-dia-siguiente').addEventListener('click', () => {
        fecha.value = sumarDias(fecha.value || hoyLima(), 1);
        cargarCitas();
    });

    // El doctor se filtra en el servidor; especialidad y estado, en pantalla.
    document.getElementById('filtro-doctor').addEventListener('change', cargarCitas);
    document.getElementById('filtro-especialidad').addEventListener('change', dibujarCitas);
    document.getElementById('filtro-estado').addEventListener('change', dibujarCitas);

    document.getElementById('buscar-paciente').addEventListener('input', () => {
        clearTimeout(temporizadorBusqueda);
        temporizadorBusqueda = setTimeout(buscarPacientes, 300);
    });

    document.getElementById('asegurado-check').addEventListener('change', sincronizarCamposSeguro);
    document.getElementById('form-asegurado').addEventListener('submit', guardarAsegurado);
}

async function cargarFiltros() {
    try {
        const [doctores, especialidades] = await Promise.all([
            fetch(`${CONFIG.API_URL}/doctores/activos`).then(r => r.ok ? r.json() : []),
            fetch(`${CONFIG.API_URL}/especialidades/activas`).then(r => r.ok ? r.json() : [])
        ]);
        const selDoctor = document.getElementById('filtro-doctor');
        doctores.forEach(d => selDoctor.appendChild(new Option(`${d.nombres} ${d.apellidos}`, d.idDoctor)));
        const selEsp = document.getElementById('filtro-especialidad');
        especialidades.forEach(e => selEsp.appendChild(new Option(e.nombre, e.nombre)));
    } catch {
        // Los filtros son opcionales: sin ellos el panel sigue funcionando.
    }
}

// ─── Citas del día ───────────────────────────────────────────────────────────

async function cargarCitas() {
    const fecha = document.getElementById('filtro-fecha').value || hoyLima();
    const doctor = document.getElementById('filtro-doctor').value;
    const params = new URLSearchParams({ fecha });
    if (doctor) params.set('doctor', doctor);

    document.getElementById('texto-fecha').textContent = textoFechaLarga(fecha);
    const tbody = document.getElementById('tbody-citas-dia');
    mensajeFila(tbody, 9, 'Cargando citas...');

    try {
        citasDelDia = await api(`/admin/citas?${params}`);
        dibujarCitas();
    } catch (error) {
        mensajeFila(tbody, 9, 'No se pudieron cargar las citas.', true);
        avisarError(error, 'No se pudieron cargar las citas');
    }
}

function mensajeFila(tbody, columnas, texto, esError = false) {
    const fila = document.createElement('tr');
    const celda = document.createElement('td');
    celda.colSpan = columnas;
    celda.className = esError ? 'celda-error' : 'celda-estado';
    celda.textContent = texto;
    fila.appendChild(celda);
    tbody.replaceChildren(fila);
}

function dibujarCitas() {
    const especialidad = document.getElementById('filtro-especialidad').value;
    const estado = document.getElementById('filtro-estado').value;

    // Los contadores no dependen del filtro de estado, para ver siempre el panorama del día.
    const delDia = citasDelDia.filter(c => !especialidad || c.especialidad === especialidad);
    document.getElementById('cnt-total').textContent = delDia.length;
    ESTADOS.forEach(e => {
        document.getElementById(`cnt-${e}`).textContent = delDia.filter(c => c.estado === e).length;
    });

    const visibles = delDia.filter(c => !estado || c.estado === estado);
    const tbody = document.getElementById('tbody-citas-dia');
    if (visibles.length === 0) {
        mensajeFila(tbody, 9, 'No hay citas para los filtros elegidos.');
        return;
    }

    const plantilla = document.getElementById('tpl-fila-cita');
    tbody.replaceChildren(...visibles.map(c => filaCita(plantilla, c)));
}

function filaCita(plantilla, c) {
    const fila = plantilla.content.firstElementChild.cloneNode(true);
    const q = (s) => fila.querySelector(s);

    q('.c-hora').textContent = Formato.horaAmPm(c.hora);
    q('.c-paciente').textContent = c.paciente;
    q('.c-dni').textContent = `DNI ${c.dni}${c.asegurado ? ' · Asegurado' : ''}`;
    q('.c-doctor').textContent = c.doctor;
    q('.c-esp').textContent = c.especialidad;
    q('.c-motivo').textContent = c.motivo || '—';

    const estado = q('.c-estado');
    estado.textContent = c.estado;
    estado.classList.add(clase(c.estado));

    q('.c-monto').textContent = Formato.moneda(c.monto);
    q('.c-gratuita').classList.toggle('oculto', !c.gratuita);

    const pago = q('.c-pago');
    pago.textContent = c.estadoPago || (c.gratuita ? 'No aplica' : 'Sin pago');
    pago.classList.add(c.estadoPago ? clase(c.estadoPago) : 'sin-pago');

    const acciones = q('.c-acciones');
    (ACCIONES_CITA[c.estado] || []).forEach(([nuevo, texto, icono]) => {
        acciones.appendChild(botonAccion(texto, icono, nuevo === 'CANCELADA',
            () => cambiarEstadoCita(c, nuevo, texto)));
    });
    if (c.idPago && c.estadoPago === 'PENDIENTE') {
        acciones.appendChild(botonAccion('Pago recibido', 'bi-cash-coin', false,
            () => cambiarEstadoPago(c, 'COMPLETADO', 'Pago recibido')));
        acciones.appendChild(botonAccion('Rechazar pago', 'bi-slash-circle', true,
            () => cambiarEstadoPago(c, 'RECHAZADO', 'Rechazar pago')));
    }
    if (!acciones.hasChildNodes()) acciones.textContent = '—';

    return fila;
}

function botonAccion(texto, icono, peligro, onClick) {
    const boton = document.createElement('button');
    boton.type = 'button';
    boton.className = 'boton-suave' + (peligro ? ' boton-suave-peligro' : '');
    const i = document.createElement('i');
    i.className = `bi ${icono}`;
    boton.append(i, ` ${texto}`);
    boton.addEventListener('click', async () => {
        boton.disabled = true; // evita doble clic mientras responde el servidor
        try { await onClick(); } finally { boton.disabled = false; }
    });
    return boton;
}

async function cambiarEstadoCita(cita, nuevo, texto) {
    const ok = await Notificacion.confirmar(
        `${texto} cita`,
        `${cita.paciente} · ${Formato.horaAmPm(cita.hora)}. ¿Continuar?`,
        `Sí, ${texto.toLowerCase()}`);
    if (!ok) return;

    try {
        await api(`/admin/citas/${cita.idCita}/estado`, {
            method: 'PATCH',
            body: JSON.stringify({ estado: nuevo })
        });
        await cargarCitas();
    } catch (error) {
        avisarError(error, 'No se pudo cambiar el estado');
    }
}

async function cambiarEstadoPago(cita, nuevo, texto) {
    const ok = await Notificacion.confirmar(
        texto,
        `${cita.paciente} · ${Formato.moneda(cita.monto)}. ¿Continuar?`,
        'Sí, continuar');
    if (!ok) return;

    try {
        await api(`/pagos/${cita.idPago}/estado`, {
            method: 'PATCH',
            body: JSON.stringify({ estado: nuevo })
        });
        await cargarCitas(); // marcar COMPLETADO confirma la cita en el servidor
    } catch (error) {
        avisarError(error, 'No se pudo cambiar el estado del pago');
    }
}

// ─── Validación de asegurados ────────────────────────────────────────────────

async function buscarPacientes() {
    const texto = document.getElementById('buscar-paciente').value.trim();
    const tbody = document.getElementById('tbody-pacientes');
    try {
        pacientes = await api(`/admin/pacientes?q=${encodeURIComponent(texto)}`);
        if (pacientes.length === 0) {
            mensajeFila(tbody, 6, 'No se encontraron pacientes.');
            return;
        }
        tbody.replaceChildren(...pacientes.map(filaPaciente));
    } catch (error) {
        mensajeFila(tbody, 6, 'No se pudieron cargar los pacientes.', true);
        avisarError(error, 'No se pudieron cargar los pacientes');
    }
}

function celda(etiqueta, contenido) {
    const td = document.createElement('td');
    td.dataset.label = etiqueta;
    if (contenido instanceof Node) td.appendChild(contenido); else td.textContent = contenido;
    return td;
}

function filaPaciente(p) {
    const fila = document.createElement('tr');

    const badge = document.createElement('span');
    badge.className = p.asegurado ? 'badge-asegurado-si' : 'badge-asegurado-no';
    badge.textContent = p.asegurado ? 'Asegurado' : 'No asegurado';

    const editar = document.createElement('button');
    editar.type = 'button';
    editar.className = 'boton-suave';
    editar.textContent = 'Editar';
    editar.addEventListener('click', () => abrirModalAsegurado(p));

    fila.append(
        celda('Paciente', `${p.nombres} ${p.apellidos}`),
        celda('DNI', p.dni),
        celda('Asegurado', badge),
        celda('Tipo de seguro', p.tipoSeguro || '—'),
        celda('N.º de seguro', p.nroSeguro || '—'),
        celda('Acciones', editar)
    );
    return fila;
}

function abrirModalAsegurado(p) {
    pacienteEditando = p;
    document.getElementById('asegurado-paciente').textContent = `${p.nombres} ${p.apellidos} · DNI ${p.dni}`;
    document.getElementById('asegurado-check').checked = !!p.asegurado;
    document.getElementById('asegurado-tipo').value = p.tipoSeguro || '';
    document.getElementById('asegurado-nro').value = p.nroSeguro || '';
    sincronizarCamposSeguro();
    toggleModal('modal-asegurado');
}

function sincronizarCamposSeguro() {
    const activo = document.getElementById('asegurado-check').checked;
    document.getElementById('asegurado-tipo').disabled = !activo;
    document.getElementById('asegurado-nro').disabled = !activo;
}

async function guardarAsegurado(evento) {
    evento.preventDefault();
    if (!pacienteEditando) return;

    const boton = document.getElementById('asegurado-guardar');
    boton.disabled = true;
    try {
        await api(`/admin/pacientes/${pacienteEditando.idPaciente}/asegurado`, {
            method: 'PATCH',
            body: JSON.stringify({
                asegurado: document.getElementById('asegurado-check').checked,
                tipoSeguro: document.getElementById('asegurado-tipo').value.trim(),
                nroSeguro: document.getElementById('asegurado-nro').value.trim()
            })
        });
        toggleModal('modal-asegurado');
        pacienteEditando = null;
        await buscarPacientes();
        Notificacion.exito('Guardado', 'Se aplicará a las citas nuevas del paciente.');
    } catch (error) {
        avisarError(error, 'No se pudo guardar');
    } finally {
        boton.disabled = false;
    }
}
