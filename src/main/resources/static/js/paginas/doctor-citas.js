/**
 * Vista del doctor: ingreso, cambio obligatorio de contraseña y agenda del día.
 * El doctor solo ve sus citas (el servidor lo toma del token) y las marca como completadas.
 */
const ZONA_LIMA = 'America/Lima';
const VISTAS = ['panel-login', 'panel-cambio', 'vista-agenda'];

const REQUISITOS_PASSWORD = {
    longitud:  (p) => p.length >= 8 && p.length <= 50,
    mayuscula: (p) => /[A-ZÁÉÍÓÚÑ]/.test(p),
    minuscula: (p) => /[a-záéíóúñ]/.test(p),
    numero:    (p) => /\d/.test(p),
    simbolo:   (p) => /[^\p{L}\d\s]/u.test(p)
};

document.addEventListener('DOMContentLoaded', () => {
    document.getElementById('filtro-fecha').value = hoyLima();
    configurarEventos();
    iniciar();
});

// ─── Estado de la sesión ─────────────────────────────────────────────────────

function mostrarVista(id) {
    VISTAS.forEach(v => document.getElementById(v).classList.toggle('oculto', v !== id));
}

function iniciar() {
    const sesion = obtenerPacienteSesion();
    const token = sessionStorage.getItem('botToken');

    if (sesion && sesion.rol === 'DOCTOR' && token) {
        mostrarVistaDoctor(sesion);
        return;
    }

    if (sesion) {
        document.getElementById('aviso-otra-sesion').textContent =
            'Tienes otra sesión abierta. Al ingresar como doctor se reemplazará.';
    }
    mostrarVista('panel-login');
}

function mostrarVistaDoctor(sesion) {
    document.querySelectorAll('.nav-doctor').forEach(el => el.classList.remove('oculto'));
    if (sesion.debeCambiarPassword) {
        mostrarVista('panel-cambio');
    } else {
        mostrarVista('vista-agenda');
        cargarAgenda();
    }
}

// ─── Utilidades ──────────────────────────────────────────────────────────────

function hoyLima() {
    return new Date().toLocaleDateString('en-CA', { timeZone: ZONA_LIMA }); // AAAA-MM-DD
}

function sumarDias(fecha, dias) {
    const d = new Date(`${fecha}T12:00:00`);
    d.setDate(d.getDate() + dias);
    return d.toLocaleDateString('en-CA');
}

function textoFechaLarga(fecha) {
    return new Date(`${fecha}T12:00:00`).toLocaleDateString('es-PE', {
        weekday: 'long', day: 'numeric', month: 'long', year: 'numeric'
    });
}

/** Llamada a la API con el JWT del doctor. */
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

function avisarError(error, titulo) {
    if (error.silencioso) return;
    Notificacion.error(titulo, mensajeDeError(error, 'No se pudo completar la operación.'));
}

// ─── Eventos ─────────────────────────────────────────────────────────────────

function configurarEventos() {
    const fecha = document.getElementById('filtro-fecha');
    fecha.addEventListener('change', () => { if (fecha.value) cargarAgenda(); });
    document.getElementById('btn-hoy').addEventListener('click', () => { fecha.value = hoyLima(); cargarAgenda(); });
    document.getElementById('btn-dia-anterior').addEventListener('click', () => {
        fecha.value = sumarDias(fecha.value || hoyLima(), -1);
        cargarAgenda();
    });
    document.getElementById('btn-dia-siguiente').addEventListener('click', () => {
        fecha.value = sumarDias(fecha.value || hoyLima(), 1);
        cargarAgenda();
    });

    document.getElementById('form-login-doctor').addEventListener('submit', ingresar);
    document.getElementById('form-cambio').addEventListener('submit', cambiarPassword);
    document.getElementById('cambio-nueva').addEventListener('input', (e) => marcarRequisitos(e.target.value));
}

// ─── Ingreso ─────────────────────────────────────────────────────────────────

async function ingresar(evento) {
    evento.preventDefault();
    const boton = document.getElementById('btn-login');
    boton.disabled = true;

    try {
        const res = await fetch(`${CONFIG.API_URL}/doctores/login`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                correo: document.getElementById('login-correo').value.trim(),
                password: document.getElementById('login-password').value
            })
        });

        if (!res.ok) {
            Notificacion.error('Acceso denegado', await leerMensajeError(res, 'Credenciales incorrectas.'));
            return;
        }

        const doctor = await res.json();
        const token = doctor.token;
        delete doctor.token;
        if (!token) {
            Notificacion.error('No se pudo ingresar', 'El servidor no emitió la credencial de acceso.');
            return;
        }

        // Misma estructura de sesión que el paciente, con rol = DOCTOR e idDoctor.
        doctor.rol = doctor.rol || 'DOCTOR';
        sessionStorage.setItem('paciente', JSON.stringify(doctor));
        sessionStorage.setItem('botToken', token);

        document.getElementById('form-login-doctor').reset();
        renderizarHeaderSesion();
        mostrarVistaDoctor(doctor);
    } catch {
        Notificacion.error('Error de conexión', 'No se pudo contactar al servidor.');
    } finally {
        boton.disabled = false;
    }
}

// ─── Cambio de contraseña inicial ────────────────────────────────────────────

function marcarRequisitos(password) {
    document.querySelectorAll('#requisitos-cambio [data-req]').forEach(li => {
        li.classList.toggle('cumple', REQUISITOS_PASSWORD[li.dataset.req](password));
    });
}

async function cambiarPassword(evento) {
    evento.preventDefault();
    const actual = document.getElementById('cambio-actual').value;
    const nueva = document.getElementById('cambio-nueva').value;
    const repetir = document.getElementById('cambio-repetir').value;

    if (!Object.values(REQUISITOS_PASSWORD).every(cumple => cumple(nueva))) {
        Notificacion.advertencia('Contraseña débil', 'La nueva contraseña debe cumplir todos los requisitos.');
        return;
    }
    if (nueva !== repetir) {
        Notificacion.advertencia('No coinciden', 'Las contraseñas nuevas no son iguales.');
        return;
    }

    const boton = document.getElementById('btn-cambio');
    boton.disabled = true;
    try {
        await api('/doctor/password', { method: 'POST', body: JSON.stringify({ actual, nueva }) });

        const sesion = obtenerPacienteSesion();
        sesion.debeCambiarPassword = false;
        sessionStorage.setItem('paciente', JSON.stringify(sesion));

        document.getElementById('form-cambio').reset();
        marcarRequisitos('');
        await Notificacion.exito('Contraseña actualizada', 'Ya puedes ver tus citas.');
        mostrarVistaDoctor(sesion);
    } catch (error) {
        avisarError(error, 'No se pudo cambiar la contraseña');
    } finally {
        boton.disabled = false;
    }
}

// ─── Agenda del día ──────────────────────────────────────────────────────────

async function cargarAgenda() {
    const fecha = document.getElementById('filtro-fecha').value || hoyLima();
    document.getElementById('texto-fecha').textContent = textoFechaLarga(fecha);
    const lista = document.getElementById('lista-citas');
    mensajeLista(lista, 'Cargando citas...');

    try {
        const citas = await api(`/doctor/citas?fecha=${fecha}`);
        dibujarAgenda(citas, fecha);
    } catch (error) {
        mensajeLista(lista, 'No se pudieron cargar las citas.');
        avisarError(error, 'No se pudieron cargar las citas');
    }
}

function mensajeLista(lista, texto) {
    const li = document.createElement('li');
    li.className = 'panel mensaje-lista';
    li.textContent = texto;
    lista.replaceChildren(li);
}

function dibujarAgenda(citas, fecha) {
    document.getElementById('res-total').textContent = citas.length;
    document.getElementById('res-atendidas').textContent = citas.filter(c => c.estado === 'COMPLETADA').length;
    document.getElementById('res-pendientes').textContent = citas.filter(c => c.estado === 'CONFIRMADA').length;

    const lista = document.getElementById('lista-citas');
    if (citas.length === 0) {
        mensajeLista(lista, 'No tienes citas para este día.');
        return;
    }

    const plantilla = document.getElementById('tpl-cita-doctor');
    // Una cita futura no se puede completar (el servidor también lo rechaza).
    const esFutura = fecha > hoyLima();
    lista.replaceChildren(...citas.map(c => tarjetaCita(plantilla, c, esFutura)));
}

function tarjetaCita(plantilla, c, esFutura) {
    const tarjeta = plantilla.content.firstElementChild.cloneNode(true);
    const q = (s) => tarjeta.querySelector(s);

    q('.t-hora').textContent = Formato.horaAmPm(c.hora);
    q('.t-paciente').textContent = c.paciente;
    q('.t-asegurado').classList.toggle('oculto', !c.asegurado);
    q('.t-estado').textContent = c.estado;
    q('.t-estado').classList.add(String(c.estado).toLowerCase());
    q('.t-datos').textContent = `${c.edad != null ? `${c.edad} años · ` : ''}DNI ${c.dni}`;
    q('.t-motivo').textContent = c.motivo || 'Sin motivo indicado';

    // Solo las CONFIRMADA se pueden completar; las demás se ven pero no se editan.
    const boton = q('.t-completar');
    if (c.estado === 'CONFIRMADA' && !esFutura) {
        boton.classList.remove('oculto');
        boton.addEventListener('click', () => completarCita(c, boton));
    }
    return tarjeta;
}

async function completarCita(cita, boton) {
    const ok = await Notificacion.confirmar(
        'Marcar como completada',
        `${cita.paciente} · ${Formato.horaAmPm(cita.hora)}. Esta acción no se puede deshacer.`,
        'Sí, completar');
    if (!ok) return;

    boton.disabled = true; // evita doble toque mientras responde el servidor
    try {
        await api(`/doctor/citas/${cita.idCita}/completar`, { method: 'PATCH' });
        await cargarAgenda();
    } catch (error) {
        avisarError(error, 'No se pudo completar la cita');
        boton.disabled = false;
    }
}
