-- =====================================================
-- SICA-QR · Avisos automáticos por WhatsApp (RF-09)
-- Ejecutar una sola vez sobre la base sica_qr que ya
-- existe (en pgAdmin: Query Tool → pegar → Ejecutar).
-- Permite el aviso del ingreso puntual (tipo PUNTUAL),
-- que se envía solo cuando el envío automático está activo.
-- No borra ni cambia ningún dato.
-- =====================================================

ALTER TABLE notificacion DROP CONSTRAINT IF EXISTS ck_notificacion_tipo;

ALTER TABLE notificacion ADD CONSTRAINT ck_notificacion_tipo
    CHECK (tipo IN ('PUNTUAL', 'TARDANZA', 'INASISTENCIA', 'ALERTA'));
