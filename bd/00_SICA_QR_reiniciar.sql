-- =====================================================
-- SICA-QR · Reiniciar la base de datos
-- ¡CUIDADO! Borra TODAS las tablas y TODOS los datos de
-- la base sica_qr: asistencias, avisos, estudiantes,
-- usuarios y configuración.
--
-- Uso (pgAdmin, Query Tool sobre la base sica_qr, con la
-- aplicación detenida):
--   1. Ejecutar este script.
--   2. Ejecutar 01_SICA_QR_estructura.sql.
--   3. Ejecutar 02_SICA_QR_datos_prueba.sql.
-- La base queda como recién instalada, con los datos de
-- prueba. Las contraseñas vuelven a ser las de prueba.
-- =====================================================

DROP SCHEMA IF EXISTS public CASCADE;
CREATE SCHEMA public;
