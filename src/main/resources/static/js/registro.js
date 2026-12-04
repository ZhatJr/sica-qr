/* ===========================================================
   V04 · Registro de ingreso (AUXILIAR)
   API: POST /api/asistencias/qr · POST /api/asistencias/dni
   Cada lectura se envia con su hora de captura y un identificador unico.
   Sin conexion (RF-03), la lectura se guarda en una cola local y se
   reenvia automaticamente al recuperar la conexion.
   =========================================================== */

const CLAVE_COLA = 'sicaqr-cola-registros';
let lector = null;          // lector de QR con la camara (libreria html5-qrcode)
let ultimoTexto = '';
let ultimoMomento = 0;
let audio = null;           // sonido del resultado; el celular lo habilita al primer toque
let temporizadorAviso = null;

async function iniciar() {
  await iniciarPagina('registro');

  setInterval(actualizarReloj, 1000);
  actualizarReloj();

  document.querySelectorAll('.pestanas button').forEach(boton =>
    boton.addEventListener('click', () => cambiarPestana(boton.dataset.pestana)));

  // El navegador del celular solo permite sonido después de que el usuario toca la pantalla
  ['click', 'touchend'].forEach(evento => document.addEventListener(evento, prepararSonido));

  document.getElementById('boton-camara').addEventListener('click', activarCamara);
  document.getElementById('boton-detener').addEventListener('click', detenerCamara);
  document.getElementById('boton-token').addEventListener('click', registrarTokenEscrito);
  document.getElementById('token').addEventListener('keydown', e => { if (e.key === 'Enter') registrarTokenEscrito(); });
  document.getElementById('boton-dni').addEventListener('click', buscarDni);
  document.getElementById('dni').addEventListener('keydown', e => { if (e.key === 'Enter') buscarDni(); });
  document.getElementById('dni').addEventListener('input', ocultarVerificacionDni);
  document.getElementById('boton-confirmar-dni').addEventListener('click', confirmarDni);
  document.getElementById('boton-cancelar-dni').addEventListener('click', ocultarVerificacionDni);
  document.getElementById('dni-imagen').addEventListener('error', e => { e.target.hidden = true; });

  // Reenvio automatico de la cola
  window.addEventListener('online', sincronizarCola);
  setInterval(sincronizarCola, 30000);

  mostrarCola();
  await sincronizarCola();
  await cargarRegistradosHoy();
}

/* Contador del día: cuántos de los matriculados ya ingresaron */
async function actualizarContador() {
  try {
    const r = await api('/panel/resumen?fecha=' + hoyIso());
    const ingresaron = r.puntuales + r.tardanzas;
    document.getElementById('ingresaron').textContent = `${ingresaron} de ${r.matriculados}`;
    document.getElementById('progreso').style.width =
      (r.matriculados ? Math.round(ingresaron * 100 / r.matriculados) : 0) + '%';
  } catch (e) { /* sin conexión: se conserva el último valor */ }
}

function actualizarReloj() {
  const ahora = new Date();
  const hora = ahora.toTimeString().substring(0, 5);
  document.getElementById('reloj').textContent = `${fmtFechaLarga(fechaLocalIso(ahora))} · ${hora}`;
}

function cambiarPestana(nombre) {
  document.querySelectorAll('.pestanas button').forEach(b =>
    b.classList.toggle('activo', b.dataset.pestana === nombre));
  document.getElementById('pestana-qr').hidden = nombre !== 'qr';
  document.getElementById('pestana-dni').hidden = nombre !== 'dni';
  if (nombre === 'dni') {
    detenerCamara();
    document.getElementById('dni').focus();
  }
}

/* -----------------------------------------------------------
   Camara
   ----------------------------------------------------------- */
async function activarCamara() {
  if (typeof Html5Qrcode === 'undefined') {
    avisar('No se pudo cargar el lector de QR', 'error');
    return;
  }
  const contenedor = document.getElementById('lector');
  contenedor.textContent = '';
  lector = new Html5Qrcode('lector');
  try {
    await lector.start(
      { facingMode: 'environment' },               // camara trasera en celulares
      { fps: 10, qrbox: { width: 220, height: 220 } },
      alLeerCodigo,
      () => { /* cuadro sin QR: se ignora */ });
    document.getElementById('boton-camara').disabled = true;
    document.getElementById('boton-detener').disabled = false;
    // En el celular el menú queda arriba: se centra la cámara en la pantalla
    contenedor.scrollIntoView({ behavior: 'smooth', block: 'center' });
  } catch (error) {
    lector = null;
    contenedor.textContent = 'No se pudo acceder a la cámara';
    avisar('Permita el acceso a la cámara en el navegador o use el campo de código', 'error');
  }
}

async function detenerCamara() {
  if (!lector) return;
  try { await lector.stop(); } catch (e) { /* ya estaba detenida */ }
  lector = null;
  document.getElementById('lector').textContent = 'La cámara está apagada';
  document.getElementById('boton-camara').disabled = false;
  document.getElementById('boton-detener').disabled = true;
}

function alLeerCodigo(texto) {
  // Ignora lecturas repetidas del mismo codigo durante 5 segundos
  const ahora = Date.now();
  if (texto === ultimoTexto && ahora - ultimoMomento < 5000) return;
  ultimoTexto = texto;
  ultimoMomento = ahora;
  registrarToken(texto);
}

function registrarTokenEscrito() {
  const campo = document.getElementById('token');
  const texto = campo.value.trim();
  if (!texto) return;
  campo.value = '';
  registrarToken(texto);
}

/* -----------------------------------------------------------
   Registro por QR
   ----------------------------------------------------------- */
function registrarToken(token) {
  const peticion = {
    token: token,
    capturadoEn: fechaHoraLocalIso(new Date()),   // hora REAL de lectura
    uuidSincronizacion: nuevoUuid()                // identificador unico del envio
  };
  enviarRegistro(peticion);
}

async function enviarRegistro(peticion) {
  try {
    // Hora del envío según este equipo: el servidor la usa para medir el desfase del reloj
    peticion.enviadoEn = fechaHoraLocalIso(new Date());
    const resultado = await api('/asistencias/qr', 'POST', peticion);
    mostrarResultado(resultado);
    cargarRegistradosHoy();
  } catch (error) {
    if (error instanceof TypeError) {
      // TypeError: sin respuesta del servidor
      guardarEnCola(peticion);
      mostrarPendiente(peticion);
    } else {
      mostrarError(error.message);
    }
  }
}

/* -----------------------------------------------------------
   Registro manual por DNI (RF-10)
   Paso 1: buscar y mostrar los datos y la foto. Paso 2: el auxiliar confirma.
   ----------------------------------------------------------- */
let dniVerificado = null;

async function buscarDni() {
  const dni = document.getElementById('dni').value.trim();
  ocultarVerificacionDni();
  if (!/^\d{8}$/.test(dni)) {
    mostrarError('El DNI debe tener 8 dígitos');
    return;
  }
  try {
    const e = await api(`/asistencias/dni/${dni}`);
    dniVerificado = e.dni;
    document.getElementById('dni-nombre').textContent = e.nombreCompleto;
    document.getElementById('dni-datos').textContent = `${e.codigo} · ${e.seccion}`;
    const partes = e.nombreCompleto.split(',');
    document.getElementById('dni-iniciales').textContent =
      ((partes[1] || '').trim().charAt(0) + partes[0].trim().charAt(0)).toUpperCase();
    const imagen = document.getElementById('dni-imagen');
    imagen.hidden = !e.fotoUrl;
    if (e.fotoUrl) imagen.src = `${e.fotoUrl}?v=${Date.now()}`; else imagen.removeAttribute('src');
    const aviso = document.getElementById('dni-aviso');
    aviso.hidden = !e.registroHoy;
    aviso.textContent = e.registroHoy || '';
    document.getElementById('boton-confirmar-dni').disabled = Boolean(e.registroHoy);
    document.getElementById('verificacion-dni').hidden = false;
    document.getElementById('boton-confirmar-dni').focus();
  } catch (error) {
    mostrarError(error instanceof TypeError ? 'Sin conexión con el servidor. Intente de nuevo.' : error.message);
  }
}

function ocultarVerificacionDni() {
  dniVerificado = null;
  document.getElementById('verificacion-dni').hidden = true;
}

async function confirmarDni() {
  if (!dniVerificado) return;
  const observacion = document.getElementById('observacion').value.trim();
  const boton = document.getElementById('boton-confirmar-dni');
  boton.disabled = true;
  try {
    const resultado = await api('/asistencias/dni', 'POST', { dni: dniVerificado, observacion: observacion || null });
    mostrarResultado(resultado);
    ocultarVerificacionDni();
    document.getElementById('dni').value = '';
    document.getElementById('observacion').value = '';
    cargarRegistradosHoy();
  } catch (error) {
    mostrarError(error instanceof TypeError ? 'Sin conexión con el servidor. Intente de nuevo.' : error.message);
  } finally {
    boton.disabled = false;
  }
}

/* -----------------------------------------------------------
   Resultado en pantalla
   ----------------------------------------------------------- */
function mostrarResultado(r) {
  const caja = document.getElementById('resultado');
  caja.className = 'escaneo ' + r.estado;
  mostrarFoto(r);
  caja.querySelector('.verificacion-datos').innerHTML = `
    <p class="nombre">${esc(r.nombreCompleto)}</p>
    <p class="seccion">${esc(r.seccion)} · ${esc(r.codigo)}</p>
    <p class="estado-grande">${esc(TEXTO_ESTADO[r.estado] || r.estado)} · ${esc(r.hora)}</p>
    <p class="detalle-msg">${esc(r.mensaje)}${r.metodo === 'MANUAL' ? ' · registro manual' : ''}</p>`;
  const foto = r.fotoUrl
    ? `<img class="foto-aviso" src="${esc(r.fotoUrl)}" alt="">`
    : `<div class="foto-aviso">${esc(document.getElementById('foto-resultado').textContent)}</div>`;
  mostrarAvisoLectura(r.estado, foto, `${TEXTO_ESTADO[r.estado] || r.estado} · ${r.hora}`,
    `${r.nombreCompleto} · ${r.seccion}`);
  senal(r.estado === 'PUNTUAL' ? 'ok' : 'atencion');
  actualizarContador();
}

/* Aviso fijo sobre la pantalla: se ve sin bajar la página mientras se escanea */
function mostrarAvisoLectura(clase, foto, titulo, detalle) {
  const aviso = document.getElementById('aviso-lectura');
  aviso.className = 'aviso-lectura ' + clase;
  aviso.innerHTML = `${foto}<div><strong>${esc(titulo)}</strong><span>${esc(detalle)}</span></div>`;
  aviso.hidden = false;
  const camara = document.getElementById('lector');
  const quitarDestello = () => [...camara.classList].filter(c => c.startsWith('destello-'))
    .forEach(c => camara.classList.remove(c));
  quitarDestello();
  camara.classList.add('destello-' + clase);
  clearTimeout(temporizadorAviso);
  temporizadorAviso = setTimeout(() => {
    aviso.hidden = true;
    quitarDestello();
  }, 4000);
}

/* Foto del estudiante (si tiene) o sus iniciales */
function mostrarFoto(r) {
  const contenedor = document.getElementById('foto-resultado');
  const iniciales = (r.nombreCompleto || '?').split(',').reverse().join(' ').trim()
    .split(/\s+/).slice(0, 2).map(p => p[0]).join('').toUpperCase();
  if (r.fotoUrl) {
    contenedor.outerHTML = `<img class="foto-grande" id="foto-resultado" src="${esc(r.fotoUrl)}" alt="Foto de ${esc(r.nombreCompleto)}">`;
  } else {
    contenedor.outerHTML = `<div class="foto-grande" id="foto-resultado" aria-hidden="true">${esc(iniciales)}</div>`;
  }
}

/* Habilita el sonido con el primer toque del usuario (requisito del navegador) */
function prepararSonido() {
  try {
    if (!audio) audio = new (window.AudioContext || window.webkitAudioContext)();
    if (audio.state === 'suspended') audio.resume();
  } catch (e) { /* sin audio disponible */ }
}

/* Sonido y vibración: el auxiliar sabe el resultado sin mirar la pantalla.
   ok: un pitido agudo · atencion: dos pitidos · error: un tono grave y largo */
const SENALES = {
  ok:       { tonos: [[1000, 0, 0.12]],                  vibracion: 120 },
  atencion: { tonos: [[700, 0, 0.12], [700, 0.18, 0.12]], vibracion: [150, 80, 150] },
  error:    { tonos: [[280, 0, 0.45]],                   vibracion: [300, 100, 300] }
};

function senal(tipo) {
  const s = SENALES[tipo];
  try {
    if (navigator.vibrate) navigator.vibrate(s.vibracion);
  } catch (e) { /* sin vibración (por ejemplo, iPhone) */ }
  try {
    prepararSonido();
    if (!audio) return;
    const inicio = audio.currentTime + 0.02;
    s.tonos.forEach(([frecuencia, desde, duracion]) => {
      const tono = audio.createOscillator();
      const volumen = audio.createGain();
      tono.type = 'square';
      tono.frequency.value = frecuencia;
      volumen.gain.setValueAtTime(0.18, inicio + desde);
      volumen.gain.setValueAtTime(0, inicio + desde + duracion);
      tono.connect(volumen).connect(audio.destination);
      tono.start(inicio + desde);
      tono.stop(inicio + desde + duracion + 0.02);
    });
  } catch (e) { /* sin audio disponible */ }
}

function mostrarError(texto) {
  const caja = document.getElementById('resultado');
  caja.className = 'escaneo error';
  document.getElementById('foto-resultado').outerHTML =
    '<div class="foto-grande" id="foto-resultado" aria-hidden="true">!</div>';
  caja.querySelector('.verificacion-datos').innerHTML = `
    <p class="nombre">No se registró</p>
    <p class="detalle-msg" style="color:var(--falta)">${esc(texto)}</p>`;
  mostrarAvisoLectura('error', '<div class="foto-aviso">!</div>', 'No se registró', texto);
  senal('error');
}

function mostrarPendiente(peticion) {
  const caja = document.getElementById('resultado');
  caja.className = 'escaneo';
  caja.querySelector('.verificacion-datos').innerHTML = `
    <p class="nombre">Lectura guardada en este equipo</p>
    <p class="seccion">Leído a las ${peticion.capturadoEn.substring(11, 16)}</p>
    <span class="estado pendiente-chip">Pendiente de envío</span>
    <p class="detalle-msg">Se enviará solo cuando vuelva la conexión, con esta misma hora.</p>`;
  mostrarAvisoLectura('pendiente', '<div class="foto-aviso">⏳</div>', 'Guardado sin conexión',
    `Leído a las ${peticion.capturadoEn.substring(11, 16)} · se enviará solo`);
  senal('atencion');
}

async function cargarRegistradosHoy() {
  actualizarContador();
  try {
    const hoy = hoyIso();
    const registros = await api(`/asistencias?desde=${hoy}&hasta=${hoy}`);
    document.getElementById('total-hoy').textContent = `${registros.length} registros`;
    document.getElementById('filas-hoy').innerHTML = registros.length
      ? registros.slice(0, 10).map(r => `
          <tr>
            <td>${esc(r.hora)}</td>
            <td>${esc(r.estudiante)}</td>
            <td class="nw">${esc(r.seccion)}</td>
            <td>${chipAsistencia(r)}</td>
            <td>${esc(r.metodo)}${r.origen === 'SIN_CONEXION' ? ' · sin conexión' : ''}</td>
          </tr>`).join('')
      : filaVacia(5, 'Todavía no hay ingresos registrados hoy.');
  } catch (e) { /* sin conexion: se conserva la ultima lista */ }
}

/* -----------------------------------------------------------
   Cola de registros sin conexion (se guarda en el navegador)
   ----------------------------------------------------------- */
function leerCola() {
  try { return JSON.parse(localStorage.getItem(CLAVE_COLA)) || []; }
  catch (e) { return []; }
}

function escribirCola(cola) {
  try { localStorage.setItem(CLAVE_COLA, JSON.stringify(cola)); }
  catch (e) { /* almacenamiento no disponible */ }
  mostrarCola();
}

function guardarEnCola(peticion) {
  const cola = leerCola();
  cola.push(peticion);
  escribirCola(cola);
}

function mostrarCola() {
  const cantidad = leerCola().length;
  const aviso = document.getElementById('cola');
  aviso.hidden = cantidad === 0;
  aviso.textContent = `${cantidad} ${cantidad === 1 ? 'registro guardado' : 'registros guardados'} en este equipo. ` +
                      'Se enviarán solos cuando vuelva la conexión.';
}

let sincronizando = false;

async function sincronizarCola() {
  if (sincronizando) return;
  let cola = leerCola();
  if (!cola.length) return;

  sincronizando = true;
  let enviados = 0;
  while (cola.length) {
    try {
      cola[0].enviadoEn = fechaHoraLocalIso(new Date());
      await api('/asistencias/qr', 'POST', cola[0]);
      enviados++;
    } catch (error) {
      // Sin conexion o sesion vencida: se reintenta despues
      if (error instanceof TypeError || error.message === 'Sesión vencida') break;
      // Rechazado por una regla de negocio: se descarta de la cola
      avisar('Un registro pendiente no se pudo guardar: ' + error.message, 'error');
    }
    cola.shift();
    escribirCola(cola);
  }
  sincronizando = false;

  if (enviados) {
    avisar(enviados === 1
      ? '1 registro pendiente enviado con su hora de lectura'
      : `${enviados} registros pendientes enviados con su hora de lectura`, 'ok');
    cargarRegistradosHoy();
  }
}

/* Identificador unico para cada lectura (idempotencia, RNF-05) */
function nuevoUuid() {
  if (window.crypto && crypto.randomUUID) return crypto.randomUUID();
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, c => {
    const r = Math.random() * 16 | 0;
    return (c === 'x' ? r : (r & 0x3 | 0x8)).toString(16);
  });
}

iniciar();
