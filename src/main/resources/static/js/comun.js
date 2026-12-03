/* ===========================================================
   SICA-QR · Funciones comunes de las pantallas
   Llamadas a la API, sesion y menu por rol, escape de HTML y formatos.
   =========================================================== */

/* -----------------------------------------------------------
   Menu del sistema y roles que pueden ver cada pantalla
   (TABLA 25 del informe: mapeo de ventanas y usuarios)
   ----------------------------------------------------------- */
const TODOS = ['ADMINISTRADOR', 'AUXILIAR', 'DOCENTE', 'DIRECCION'];

const MENU = [
  { pagina: 'panel',           texto: 'Panel principal',        icono: 'inicio',     roles: TODOS },
  { pagina: 'registro',        texto: 'Registro de ingreso',    icono: 'qr',         roles: ['AUXILIAR'] },
  { pagina: 'consulta',        texto: 'Consulta de asistencia', icono: 'tabla',      roles: TODOS },
  { pagina: 'historial',       texto: 'Historial por alumno',   icono: 'reloj',      roles: TODOS },
  { pagina: 'notificaciones',  texto: 'Avisos por WhatsApp',    icono: 'mensaje',    roles: ['ADMINISTRADOR', 'AUXILIAR'] },
  { pagina: 'justificaciones', texto: 'Justificaciones',        icono: 'documento',  roles: TODOS },
  { pagina: 'alertas',         texto: 'Alertas',                icono: 'alerta',     roles: ['DOCENTE', 'DIRECCION'] },
  { grupo: 'Administración',                                                         roles: ['ADMINISTRADOR'] },
  { pagina: 'estudiantes',     texto: 'Estudiantes',            icono: 'estudiante', roles: ['ADMINISTRADOR'] },
  { pagina: 'credenciales',    texto: 'Credenciales QR',        icono: 'tarjeta',    roles: ['ADMINISTRADOR'] },
  { pagina: 'usuarios',        texto: 'Usuarios',               icono: 'usuarios',   roles: ['ADMINISTRADOR'] },
  { pagina: 'tutores',         texto: 'Secciones y tutores',    icono: 'pizarra',    roles: ['ADMINISTRADOR'] },
  { pagina: 'configuracion',   texto: 'Horario y calendario',   icono: 'ajustes',    roles: ['ADMINISTRADOR'] },
  { pagina: 'anio-escolar',    texto: 'Año escolar',            icono: 'calendario', roles: ['ADMINISTRADOR'] },
  { pagina: 'auditoria',       texto: 'Auditoría',              icono: 'escudo',     roles: ['ADMINISTRADOR', 'DIRECCION'] },
  { pagina: 'monitoreo',       texto: 'Monitoreo',              icono: 'pulso',      roles: ['ADMINISTRADOR', 'DIRECCION'] },
  { pagina: 'cuenta',          texto: 'Mi contraseña',          icono: 'llave',      roles: TODOS, oculto: true }
];

/* Íconos de línea (SVG propio, 24x24) */
const ICONOS = {
  inicio: '<path d="M3 11l9-7 9 7v9a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z"/>',
  qr: '<rect x="3" y="3" width="7" height="7" rx="1"/><rect x="14" y="3" width="7" height="7" rx="1"/><rect x="3" y="14" width="7" height="7" rx="1"/><path d="M14 14h3v3h-3zM20 14v3M14 20h7"/>',
  tabla: '<rect x="3" y="4" width="18" height="16" rx="2"/><path d="M3 9h18M3 14h18M9 9v11"/>',
  reloj: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
  mensaje: '<path d="M4 19l1.4-3.6A8 8 0 1 1 8.6 19z"/><path d="M9 10h6M9 13h4"/>',
  documento: '<path d="M6 3h8l4 4v14H6z"/><path d="M14 3v4h4M9 13l2 2 4-4"/>',
  alerta: '<path d="M12 3l9 16H3z"/><path d="M12 10v4M12 17h.01"/>',
  estudiante: '<path d="M2 9l10-5 10 5-10 5z"/><path d="M6 11v5c3 2 9 2 12 0v-5"/>',
  tarjeta: '<rect x="3" y="5" width="18" height="14" rx="2"/><circle cx="8.5" cy="11" r="2"/><path d="M5.5 16c.8-1.5 5.2-1.5 6 0M14 10h4M14 13h4"/>',
  usuarios: '<circle cx="9" cy="8" r="3"/><path d="M3 20c0-3.3 2.7-5 6-5s6 1.7 6 5"/><path d="M16 4.5a3 3 0 0 1 0 6M18 15c2 .6 3 2.2 3 5"/>',
  pizarra: '<rect x="3" y="4" width="18" height="12" rx="1"/><path d="M8 20l4-4 4 4M7 9h6M7 12h4"/>',
  ajustes: '<circle cx="12" cy="12" r="3"/><path d="M12 2v3M12 19v3M4.2 4.2l2.1 2.1M17.7 17.7l2.1 2.1M2 12h3M19 12h3M4.2 19.8l2.1-2.1M17.7 6.3l2.1-2.1"/>',
  calendario: '<rect x="3" y="5" width="18" height="16" rx="2"/><path d="M3 10h18M8 3v4M16 3v4M8 14h3v3H8z"/>',
  escudo: '<path d="M12 3l8 3v6c0 4.5-3.4 8-8 9-4.6-1-8-4.5-8-9V6z"/><path d="M9 12l2 2 4-4"/>',
  llave: '<circle cx="8" cy="15" r="4"/><path d="M11 12l9-9M16 7l3 3"/>',
  pulso: '<path d="M3 12h4l2.5-6 4 12 2.5-6H21"/>',
  salir: '<path d="M15 4h4a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1h-4M10 16l-4-4 4-4M6 12h10"/>'
};

function icono(nombre, clase = 'icono') {
  return `<svg class="${clase}" viewBox="0 0 24 24" aria-hidden="true">${ICONOS[nombre] || ''}</svg>`;
}

const NOMBRE_ROL = {
  ADMINISTRADOR: 'Administrador',
  AUXILIAR: 'Auxiliar de educación',
  DOCENTE: 'Docente / Tutor',
  DIRECCION: 'Dirección'
};

let usuarioActual = null;

/* -----------------------------------------------------------
   Llamada a la API REST
   ----------------------------------------------------------- */
async function api(ruta, metodo = 'GET', datos = null) {
  const opciones = { method: metodo, headers: {} };
  if (datos instanceof FormData) {
    opciones.body = datos;              // archivos: el navegador arma el multipart
  } else if (datos !== null) {
    opciones.headers['Content-Type'] = 'application/json';
    opciones.body = JSON.stringify(datos);
  }

  const respuesta = await fetch('/api' + ruta, opciones);

  // Sin sesion o sesion vencida: volver al inicio de sesion
  if (respuesta.status === 401) {
    window.location.href = 'index.html';
    throw new Error('Sesión vencida');
  }

  if (!respuesta.ok) {
    let mensaje = 'Error ' + respuesta.status;
    try {
      mensaje = (await respuesta.json()).mensaje;
    } catch (e) { /* la respuesta no era JSON */ }
    throw new Error(mensaje);
  }

  if (respuesta.status === 204) return null;
  return respuesta.json();
}

/* -----------------------------------------------------------
   Inicio de cada pantalla: verifica sesion, rol y arma el menu
   ----------------------------------------------------------- */
async function iniciarPagina(paginaActual) {
  usuarioActual = await api('/auth/sesion');

  // Cuenta nueva o clave restablecida: primero debe cambiar su contraseña
  if (usuarioActual.debeCambiarClave && paginaActual !== 'cuenta') {
    window.location.href = 'cuenta.html';
    throw new Error('Debe cambiar su contraseña');
  }

  const opcion = MENU.find(m => m.pagina === paginaActual);
  if (opcion && !opcion.roles.includes(usuarioActual.rol)) {
    // Pantalla no autorizada para el rol
    window.location.href = 'panel.html';
    throw new Error('Sin permiso');
  }

  armarMenu(paginaActual);
  vigilarConexion();
  return usuarioActual;
}

function armarMenu(paginaActual) {
  const enlaces = MENU
    .filter(m => m.roles.includes(usuarioActual.rol) && !m.oculto)
    .map(m => m.grupo
      ? `<span class="menu-grupo">${m.grupo}</span>`
      : `<a href="${m.pagina}.html" class="${m.pagina === paginaActual ? 'activo' : ''}">${icono(m.icono)}<span>${m.texto}</span></a>`)
    .join('');

  document.getElementById('menu').innerHTML = `
    <div class="menu-marca">
      <img src="img/icono-192.png" alt="" class="menu-logo">
      <div><strong>SICA-QR</strong><small>I.E. N.° 14762</small></div>
    </div>
    <nav>${enlaces}</nav>
    <div class="menu-usuario">
      <span>${esc(usuarioActual.nombreCompleto)}</span>
      <small>${NOMBRE_ROL[usuarioActual.rol] || usuarioActual.rol}</small>
      <div class="menu-usuario-acciones">
        <a href="cuenta.html" class="${paginaActual === 'cuenta' ? 'activo' : ''}">${icono('llave')}Contraseña</a>
        <button type="button" id="boton-salir">${icono('salir')}Salir</button>
      </div>
    </div>`;

  document.getElementById('boton-salir').addEventListener('click', cerrarSesion);
}

async function cerrarSesion() {
  try { await api('/auth/logout', 'POST'); } catch (e) { /* igual se sale */ }
  window.location.href = 'index.html';
}

/* Pastilla "Conectado / Sin conexion" de la cabecera */
function vigilarConexion() {
  const pastilla = document.getElementById('conexion');
  if (!pastilla) return;
  const actualizar = () => {
    pastilla.textContent = navigator.onLine ? 'Conectado' : 'Sin conexión';
    pastilla.classList.toggle('sin-conexion', !navigator.onLine);
  };
  window.addEventListener('online', actualizar);
  window.addEventListener('offline', actualizar);
  actualizar();
}

/* Escapa caracteres HTML de los datos antes de mostrarlos (prevencion de XSS) */
function esc(texto) {
  if (texto === null || texto === undefined) return '';
  return String(texto)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

/* -----------------------------------------------------------
   Formatos
   ----------------------------------------------------------- */
const DIAS = ['domingo', 'lunes', 'martes', 'miércoles', 'jueves', 'viernes', 'sábado'];
const MESES = ['enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio', 'julio',
               'agosto', 'setiembre', 'octubre', 'noviembre', 'diciembre'];

/** "2026-10-23" -> "23/10/2026" */
function fmtFecha(iso) {
  if (!iso) return '—';
  const [a, m, d] = iso.substring(0, 10).split('-');
  return `${d}/${m}/${a}`;
}

/** "2026-10-23T07:35:00" -> "23/10/2026 07:35" */
function fmtFechaHora(iso) {
  if (!iso) return '—';
  return fmtFecha(iso) + ' ' + iso.substring(11, 16);
}

/** "2026-10-23" -> "viernes 23 de octubre de 2026" */
function fmtFechaLarga(iso) {
  const [a, m, d] = iso.split('-').map(Number);
  const fecha = new Date(a, m - 1, d);
  return `${DIAS[fecha.getDay()]} ${d} de ${MESES[m - 1]} de ${a}`;
}

/** Fecha de hoy en formato ISO (yyyy-mm-dd), con la hora local */
function hoyIso() {
  return fechaLocalIso(new Date());
}

function fechaLocalIso(fecha) {
  const p = n => String(n).padStart(2, '0');
  return `${fecha.getFullYear()}-${p(fecha.getMonth() + 1)}-${p(fecha.getDate())}`;
}

/** Fecha y hora local sin zona horaria: "2026-10-27T07:35:12" */
function fechaHoraLocalIso(fecha) {
  const p = n => String(n).padStart(2, '0');
  return `${fechaLocalIso(fecha)}T${p(fecha.getHours())}:${p(fecha.getMinutes())}:${p(fecha.getSeconds())}`;
}

/* Etiqueta de color para cada estado */
const CLASE_ESTADO = {
  PUNTUAL: 'puntual', TARDANZA: 'tardanza', INASISTENCIA: 'falta',
  ACTIVA: 'puntual', REVOCADA: 'falta', VENCIDA: 'falta',
  PENDIENTE: 'pendiente-chip', APROBADA: 'aprobado', RECHAZADA: 'falta',
  ENVIADA: 'puntual', FALLIDA: 'falta', ANULADA: 'pendiente-chip',
  EN_ATENCION: 'tardanza', ATENDIDA: 'aprobado',
  PLANIFICADO: 'tardanza', ACTIVO: 'puntual', CERRADO: 'pendiente-chip',
  RETIRADA: 'falta', TRASLADADA: 'tardanza', FINALIZADA: 'pendiente-chip'
};

const TEXTO_ESTADO = {
  PUNTUAL: 'Puntual', TARDANZA: 'Tardanza', INASISTENCIA: 'Inasistencia',
  ACTIVA: 'Activa', REVOCADA: 'Revocada', VENCIDA: 'Vencida',
  PENDIENTE: 'Pendiente', APROBADA: 'Aprobada', RECHAZADA: 'Rechazada',
  ENVIADA: 'Enviada', FALLIDA: 'Fallida', ANULADA: 'Anulada',
  EN_ATENCION: 'En atención', ATENDIDA: 'Atendida',
  PLANIFICADO: 'Planificado', ACTIVO: 'Activo', CERRADO: 'Cerrado',
  RETIRADA: 'Retirada', TRASLADADA: 'Trasladada', FINALIZADA: 'Finalizada'
};

function chipEstado(estado, textoExtra = '') {
  const clase = CLASE_ESTADO[estado] || 'pendiente-chip';
  const texto = (TEXTO_ESTADO[estado] || estado) + (textoExtra ? ' · ' + textoExtra : '');
  return `<span class="estado ${clase}">${esc(texto)}</span>`;
}

/* Llena un <select> de secciones */
async function cargarSecciones(idSelect, textoTodas = 'Todas las secciones') {
  const secciones = await api('/secciones');
  const select = document.getElementById(idSelect);
  select.innerHTML = `<option value="">${textoTodas}</option>` +
    secciones.map(s => `<option value="${s.idSeccion}">${esc(s.etiqueta)}</option>`).join('');
  return secciones;
}

/* Aviso que aparece unos segundos en la esquina */
function avisar(texto, tipo = '') {
  let aviso = document.getElementById('aviso-flotante');
  if (!aviso) {
    aviso = document.createElement('div');
    aviso.id = 'aviso-flotante';
    document.body.appendChild(aviso);
  }
  aviso.className = 'aviso-flotante ' + tipo;
  aviso.textContent = texto;
  aviso.style.display = 'block';
  clearTimeout(aviso.temporizador);
  aviso.temporizador = setTimeout(() => { aviso.style.display = 'none'; }, 4000);
}

/* Fila de "no hay datos" para las tablas */
function filaVacia(columnas, texto = 'No hay registros para los filtros seleccionados.') {
  return `<tr><td colspan="${columnas}" class="vacio">${texto}</td></tr>`;
}

/* Estado de un registro de asistencia, con sus marcas: justificada, llegó después del corte,
   hora del celular por revisar */
function chipAsistencia(fila) {
  let html = chipEstado(fila.estado, fila.justificado ? 'justificada' : '');
  if (fila.ingresoTardio) html += ` <span class="marca" title="Llegó después de la hora de corte">vino ${esc(fila.ingresoTardio)}</span>`;
  if (fila.revisionReloj) html += ` <span class="marca marca-alerta" title="La hora del celular difería de la del servidor">revisar hora</span>`;
  return html;
}

/* -----------------------------------------------------------
   Ventana modal (elemento <dialog>)
   ----------------------------------------------------------- */
function abrirModal(id) {
  const modal = document.getElementById(id);
  modal.querySelectorAll('.mensaje-error').forEach(m => { m.textContent = ''; });
  modal.showModal();
}

function cerrarModal(id) {
  document.getElementById(id).close();
}

/* Confirmación en una ventana del sistema, en lugar del confirm() del navegador.
   Uso: if (!(await confirmar('¿Quitar?', { titulo: 'Quitar asignación', peligro: true }))) return; */
function confirmar(mensaje, { titulo = 'Confirmar', aceptar = 'Aceptar', peligro = false } = {}) {
  let modal = document.getElementById('modal-confirmar');
  if (!modal) {
    modal = document.createElement('dialog');
    modal.className = 'modal modal-confirmar';
    modal.id = 'modal-confirmar';
    modal.innerHTML = `<form method="dialog">
        <div class="modal-cabecera"><h2></h2></div>
        <div class="modal-cuerpo"><span class="confirmar-icono"></span><p class="confirmar-mensaje"></p></div>
        <div class="modal-pie">
          <button value="no" class="boton-secundario">Cancelar</button>
          <button value="si"></button>
        </div>
      </form>`;
    document.body.appendChild(modal);
    modal.addEventListener('click', e => { if (e.target === modal) modal.close(); });
  }
  modal.querySelector('h2').textContent = titulo;
  modal.querySelector('.confirmar-mensaje').textContent = mensaje;
  modal.classList.toggle('peligro', peligro);
  const aceptarBoton = modal.querySelector('button[value="si"]');
  aceptarBoton.textContent = aceptar;
  aceptarBoton.className = peligro ? 'boton-peligro' : 'boton-principal';
  modal.returnValue = '';
  return new Promise(resolver => {
    // Cancelar, Escape o clic en el fondo cuentan como "no"
    modal.addEventListener('close', () => resolver(modal.returnValue === 'si'), { once: true });
    modal.showModal();
    aceptarBoton.focus();
  });
}

/* Cierra el modal con los botones marcados con data-cerrar */
document.addEventListener('click', e => {
  const boton = e.target.closest('[data-cerrar]');
  if (boton) boton.closest('dialog').close();
});

/* Lee un formulario como objeto { nombre: valor } */
function leerFormulario(formulario) {
  const datos = {};
  new FormData(formulario).forEach((valor, nombre) => { datos[nombre] = String(valor).trim(); });
  formulario.querySelectorAll('input[type=checkbox]').forEach(c => { datos[c.name] = c.checked; });
  return datos;
}

/* Colores de los estados para los gráficos. Se revisó que se distingan también con
   daltonismo; el texto de los gráficos usa los colores de texto, no estos */
const COLOR = {
  puntual: '#1f8a4c',
  tardanza: '#d08a12',
  falta: '#c0392b',
  marca: '#0a6c62',
  suave: '#b9c6c1'
};

/* Estilo común de los gráficos (Chart.js solo se carga en las pantallas que los usan) */
if (window.Chart) {
  Chart.defaults.font.family = '"Segoe UI", system-ui, -apple-system, Roboto, Arial, sans-serif';
  Chart.defaults.font.size = 12;
  Chart.defaults.color = '#5b6f77';
  Chart.defaults.borderColor = '#e6ecea';
  Chart.defaults.plugins.legend.labels.boxWidth = 10;
  Chart.defaults.plugins.legend.labels.boxHeight = 10;
  Chart.defaults.plugins.tooltip.backgroundColor = '#17262b';
  Chart.defaults.plugins.tooltip.padding = 10;
  Chart.defaults.plugins.tooltip.boxPadding = 4;
}

/* Barras: delgadas, punta redondeada y 2 px de separación entre tramos apilados */
const ESTILO_BARRA = { maxBarThickness: 24, borderRadius: 4, borderColor: '#ffffff', borderWidth: { top: 2 } };

/* -----------------------------------------------------------
   PWA: el sistema se puede instalar en el celular y abre sin conexión
   ----------------------------------------------------------- */
if ('serviceWorker' in navigator) {
  window.addEventListener('load', () => {
    navigator.serviceWorker.register('sw.js').catch(() => { /* sin PWA: funciona igual */ });
  });
}
