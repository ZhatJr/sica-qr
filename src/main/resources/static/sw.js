/* ===========================================================
   SICA-QR · Service worker (PWA)
   Guarda las pantallas, estilos y scripts para que el sistema abra sin
   conexión; el registro de ingreso guarda las lecturas en el celular y las
   envía al volver la red. Las respuestas de la API nunca se guardan aquí.
   =========================================================== */

const VERSION = 'sica-qr-v2';

const ARCHIVOS = [
  'index.html', 'panel.html', 'registro.html', 'consulta.html', 'historial.html',
  'credenciales.html', 'justificaciones.html', 'alertas.html', 'notificaciones.html',
  'estudiantes.html', 'usuarios.html', 'tutores.html', 'configuracion.html',
  'anio-escolar.html', 'auditoria.html', 'monitoreo.html', 'cuenta.html', 'privacidad.html',
  'css/estilos.css',
  'js/comun.js', 'js/login.js', 'js/panel.js', 'js/registro.js', 'js/consulta.js', 'js/historial.js',
  'js/credenciales.js', 'js/justificaciones.js', 'js/alertas.js', 'js/notificaciones.js',
  'js/estudiantes.js', 'js/usuarios.js', 'js/tutores.js', 'js/configuracion.js',
  'js/anio-escolar.js', 'js/auditoria.js', 'js/monitoreo.js', 'js/cuenta.js',
  'js/vendor/html5-qrcode.min.js', 'js/vendor/chart.umd.min.js',
  'img/icono-192.png', 'img/icono-512.png', 'img/favicon.png', 'manifest.json'
];

self.addEventListener('install', evento => {
  evento.waitUntil(caches.open(VERSION).then(cache => cache.addAll(ARCHIVOS)));
  self.skipWaiting();
});

self.addEventListener('activate', evento => {
  evento.waitUntil(
    caches.keys().then(claves => Promise.all(
      claves.filter(c => c !== VERSION).map(c => caches.delete(c))))
  );
  self.clients.claim();
});

self.addEventListener('fetch', evento => {
  const url = new URL(evento.request.url);

  // Solo archivos propios de la aplicación; la API siempre va al servidor
  if (evento.request.method !== 'GET' || url.origin !== location.origin || url.pathname.startsWith('/api/')) {
    return;
  }

  // Primero la red (versión más reciente); sin conexión, la copia guardada
  evento.respondWith(
    fetch(evento.request)
      .then(respuesta => {
        const copia = respuesta.clone();
        caches.open(VERSION).then(cache => cache.put(evento.request, copia));
        return respuesta;
      })
      .catch(() => caches.match(evento.request, { ignoreSearch: true }))
  );
});
