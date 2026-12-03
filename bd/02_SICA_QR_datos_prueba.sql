-- =====================================================
-- SICA-QR · Datos de prueba
-- Motor: PostgreSQL 14 o superior
-- Requiere: 01_SICA_QR_estructura.sql
--
-- Datos ficticios para las 18 tablas. Ningún nombre ni
-- DNI corresponde a una persona real.
--
-- Usuarios (usuario / contraseña / rol):
--   admin      / admin123      / Administrador
--   auxiliar   / auxiliar123   / Auxiliar de educación
--   docente    / docente123    / Docente (Primaria 5.° A y 6.° A)
--   docente2   / docente123    / Docente (Secundaria 3.° B y 5.° B)
--   direccion  / direccion123  / Dirección
--
-- Contraseñas almacenadas con BCrypt (función crypt de la
-- extensión pgcrypto, compatible con UtilClave.java).
-- =====================================================

BEGIN;

-- Fechas y horas en hora de Perú, aunque el servidor de base de datos
-- esté en otra zona (por ejemplo, en la nube)
SET TIME ZONE 'America/Lima';

-- =====================================================
-- 1. ROLES Y USUARIOS
-- =====================================================

INSERT INTO rol (nombre, descripcion) VALUES
('ADMINISTRADOR', 'Mantiene cuentas, datos académicos, reglas de horario y credenciales'),
('AUXILIAR',      'Registra el ingreso y resuelve la contingencia por falta de credencial'),
('DOCENTE',       'Consulta la asistencia de sus secciones y tramita justificaciones'),
('DIRECCION',     'Supervisa indicadores, evalúa alertas y resuelve justificaciones');

INSERT INTO usuario (id_rol, nombre_usuario, clave_hash, nombres, apellidos, correo) VALUES
((SELECT id_rol FROM rol WHERE nombre = 'ADMINISTRADOR'), 'admin',
 crypt('admin123', gen_salt('bf', 10)),
 'Rosa Elena', 'Purizaca Vite', 'admin@sicaqr.edu.pe'),
((SELECT id_rol FROM rol WHERE nombre = 'AUXILIAR'), 'auxiliar',
 crypt('auxiliar123', gen_salt('bf', 10)),
 'Jorge Luis', 'Sernaqué Ramos', 'auxiliar@sicaqr.edu.pe'),
((SELECT id_rol FROM rol WHERE nombre = 'DOCENTE'), 'docente',
 crypt('docente123', gen_salt('bf', 10)),
 'Carmen Rosa', 'Yarlequé Ñunura', 'docente@sicaqr.edu.pe'),
((SELECT id_rol FROM rol WHERE nombre = 'DIRECCION'), 'direccion',
 crypt('direccion123', gen_salt('bf', 10)),
 'Manuel Antonio', 'Chunga Flores', 'direccion@sicaqr.edu.pe'),
((SELECT id_rol FROM rol WHERE nombre = 'DOCENTE'), 'docente2',
 crypt('docente123', gen_salt('bf', 10)),
 'Luis Fernando', 'Ipanaqué Correa', 'docente2@sicaqr.edu.pe');

-- =====================================================
-- 2. ORGANIZACIÓN ACADÉMICA
-- =====================================================

INSERT INTO grado (nombre, nivel_educativo) VALUES
('3 años', 'INICIAL'), ('4 años', 'INICIAL'), ('5 años', 'INICIAL'),
('1.°', 'PRIMARIA'), ('2.°', 'PRIMARIA'), ('3.°', 'PRIMARIA'),
('4.°', 'PRIMARIA'), ('5.°', 'PRIMARIA'), ('6.°', 'PRIMARIA'),
('1.°', 'SECUNDARIA'), ('2.°', 'SECUNDARIA'), ('3.°', 'SECUNDARIA'),
('4.°', 'SECUNDARIA'), ('5.°', 'SECUNDARIA');

-- Secciones A y B para todos los grados
INSERT INTO seccion (id_grado, nombre)
SELECT g.id_grado, s.nombre
FROM grado g
CROSS JOIN (VALUES ('A'), ('B')) AS s(nombre)
ORDER BY g.id_grado, s.nombre;

INSERT INTO periodo_academico (anio, fecha_inicio, fecha_fin, estado)
VALUES (2026, DATE '2026-03-09', DATE '2026-12-18', 'ACTIVO');

-- =====================================================
-- 3. CONFIGURACIÓN INSTITUCIONAL (RF-02)
--    Entrada 07:30, tolerancia 10 min, corte 09:00
--    -> hasta 07:40 PUNTUAL, hasta 08:59 TARDANZA
--    Sin nivel educativo: rige para Inicial, Primaria y
--    Secundaria. Desfase de reloj aceptado: 10 minutos
-- =====================================================

INSERT INTO configuracion (
    id_periodo, id_usuario_creador, hora_entrada, tolerancia_minutos,
    hora_corte, plazo_justificacion_dias, umbral_tardanzas,
    umbral_inasistencias, vigente_desde
) VALUES (
    (SELECT id_periodo FROM periodo_academico WHERE anio = 2026),
    (SELECT id_usuario FROM usuario WHERE nombre_usuario = 'admin'),
    TIME '07:30', 10, TIME '09:00', 3, 3, 3, DATE '2026-03-09'
);

-- =====================================================
-- 4. CALENDARIO ESCOLAR
--    Lunes a viernes laborables, salvo feriados
-- =====================================================

INSERT INTO calendario_escolar (id_periodo, fecha, es_laborable, descripcion)
SELECT
    p.id_periodo,
    d::DATE,
    CASE
        WHEN EXTRACT(ISODOW FROM d) IN (6, 7) THEN FALSE
        WHEN f.fecha IS NOT NULL THEN FALSE
        ELSE TRUE
    END,
    CASE
        WHEN f.fecha IS NOT NULL THEN f.motivo
        WHEN EXTRACT(ISODOW FROM d) IN (6, 7) THEN 'Fin de semana'
        ELSE 'Día de clases'
    END
FROM periodo_academico p
CROSS JOIN generate_series(p.fecha_inicio, p.fecha_fin, INTERVAL '1 day') AS d
LEFT JOIN (VALUES
    (DATE '2026-04-02', 'Jueves Santo'),
    (DATE '2026-04-03', 'Viernes Santo'),
    (DATE '2026-05-01', 'Día del Trabajo'),
    (DATE '2026-06-29', 'San Pedro y San Pablo'),
    (DATE '2026-07-23', 'Día de la Fuerza Aérea'),
    (DATE '2026-07-28', 'Fiestas Patrias'),
    (DATE '2026-07-29', 'Fiestas Patrias'),
    (DATE '2026-08-06', 'Batalla de Junín'),
    (DATE '2026-10-08', 'Combate de Angamos'),
    (DATE '2026-12-08', 'Inmaculada Concepción')
) AS f(fecha, motivo) ON f.fecha = d::DATE
WHERE p.anio = 2026;

-- =====================================================
-- 5. ESTUDIANTES
-- =====================================================

INSERT INTO estudiante (codigo, dni, nombres, apellidos, fecha_nacimiento) VALUES
('EST-2026-0001', '81234501', 'Luciana Valeria', 'Alvarado Sosa',     DATE '2015-04-12'),
('EST-2026-0002', '81234502', 'Mateo André',     'Benites Panta',     DATE '2015-08-03'),
('EST-2026-0003', '81234503', 'Camila Fernanda', 'Castillo Ruiz',     DATE '2015-01-27'),
('EST-2026-0004', '81234504', 'Thiago Alonso',   'Eche Zapata',       DATE '2015-11-15'),
('EST-2026-0005', '81234505', 'Valentina Sofía', 'García Temoche',    DATE '2015-06-09'),
('EST-2026-0006', '81234506', 'Sebastián José',  'Huamán Ipanaqué',   DATE '2014-03-21'),
('EST-2026-0007', '81234507', 'Ariana Nicole',   'Juárez Morales',    DATE '2014-09-30'),
('EST-2026-0008', '81234508', 'Diego Alejandro', 'López Chiroque',    DATE '2014-12-05'),
('EST-2026-0009', '81234509', 'Fernanda Lucía',  'Mendoza Querevalú', DATE '2014-07-18'),
('EST-2026-0010', '81234510', 'Joaquín Elías',   'Nole Silupú',       DATE '2014-02-11'),
('EST-2026-0011', '81234511', 'Ximena Paola',    'Ordinola Vilela',   DATE '2011-05-24'),
('EST-2026-0012', '81234512', 'Adrián Fabricio', 'Paico Sandoval',    DATE '2011-10-02'),
('EST-2026-0013', '81234513', 'Antonella Belén', 'Querevalú Ramos',   DATE '2011-08-14'),
('EST-2026-0014', '81234514', 'Gael Matías',     'Ramírez Saavedra',  DATE '2011-01-07'),
('EST-2026-0015', '81234515', 'Mía Alessandra',  'Sernaqué Talledo',  DATE '2011-12-19'),
('EST-2026-0016', '81234516', 'Bruno Sebastián', 'Talledo Urbina',    DATE '2009-06-26'),
('EST-2026-0017', '81234517', 'Danna Isabel',    'Urbina Vite',       DATE '2009-03-13'),
('EST-2026-0018', '81234518', 'Leonardo Daniel', 'Vílchez Yovera',    DATE '2009-09-08'),
('EST-2026-0019', '81234519', 'Renata Milagros', 'Yovera Zeta',       DATE '2009-04-29'),
('EST-2026-0020', '81234520', 'Ian Gabriel',     'Zapata Alvarado',   DATE '2009-11-22');

-- Estudiantes 21 a 140: cinco por cada una de las otras 24 secciones,
-- de Inicial 3 años a Secundaria 5.°, cada uno con su apoderado principal.
-- Se cargan en una tabla temporal que se borra al terminar el script.
CREATE TEMP TABLE alumno_nuevo (
    codigo VARCHAR(20), dni CHAR(8), nombres VARCHAR(80), apellidos VARCHAR(100),
    fecha_nacimiento DATE, nivel VARCHAR(15), grado VARCHAR(20), seccion VARCHAR(2),
    apoderado_dni CHAR(8), apoderado_nombres VARCHAR(80), apoderado_apellidos VARCHAR(100),
    telefono VARCHAR(15), parentesco VARCHAR(30)
) ON COMMIT DROP;

INSERT INTO alumno_nuevo VALUES
('EST-2026-0021', '87000021', 'Alessia'               , 'Juárez Rivas'        , DATE '2023-03-15', 'INICIAL', '3 años', 'A', '46000021', 'Yolanda', 'Rivas Machare', '961000021', 'Madre'),
('EST-2026-0022', '87000022', 'Thalía'                , 'Farfán Panta'        , DATE '2023-03-18', 'INICIAL', '3 años', 'A', '46000022', 'Yesenia', 'Panta Ipanaqué', '961000022', 'Madre'),
('EST-2026-0023', '87000023', 'Thiago'                , 'Dioses Juárez'       , DATE '2022-06-19', 'INICIAL', '3 años', 'A', '46000023', 'Elena', 'Juárez Temoche', '961000023', 'Madre'),
('EST-2026-0024', '87000024', 'Gonzalo'               , 'Albán Yarlequé'      , DATE '2022-07-26', 'INICIAL', '3 años', 'A', '46000024', 'Alberto', 'Albán Cherre', '961000024', 'Padre'),
('EST-2026-0025', '87000025', 'Flor'                  , 'Ruiz Morán'          , DATE '2022-08-23', 'INICIAL', '3 años', 'A', '46000025', 'Pilar', 'Morán Saavedra', '961000025', 'Madre'),
('EST-2026-0026', '87000026', 'Brayan'                , 'Nima Ancajima'       , DATE '2022-04-27', 'INICIAL', '3 años', 'B', '46000026', 'Norma', 'Ancajima Fiestas', '961000026', 'Madre'),
('EST-2026-0027', '87000027', 'Liam'                  , 'Nunura Cherre'       , DATE '2023-01-20', 'INICIAL', '3 años', 'B', '46000027', 'Javier', 'Nunura Pingo', '961000027', 'Padre'),
('EST-2026-0028', '87000028', 'Gael'                  , 'Castro Cherre'       , DATE '2022-09-20', 'INICIAL', '3 años', 'B', '46000028', 'Martha', 'Cherre Chumacero', '961000028', 'Madre'),
('EST-2026-0029', '87000029', 'Thalía'                , 'Temoche Alama'       , DATE '2022-10-10', 'INICIAL', '3 años', 'B', '46000029', 'Luz Marina', 'Alama Rivas', '961000029', 'Madre'),
('EST-2026-0030', '87000030', 'Carlos'                , 'Guerrero Yamunaqué'  , DATE '2022-10-02', 'INICIAL', '3 años', 'B', '46000030', 'Norma', 'Yamunaqué Pazo', '961000030', 'Madre'),
('EST-2026-0031', '87000031', 'Itzel'                 , 'Olaya Vite'          , DATE '2021-08-05', 'INICIAL', '4 años', 'A', '46000031', 'Edwin', 'Olaya Purizaca', '961000031', 'Padre'),
('EST-2026-0032', '87000032', 'Allison'               , 'Silva Temoche'       , DATE '2022-02-25', 'INICIAL', '4 años', 'A', '46000032', 'Ana María', 'Temoche Ruiz', '961000032', 'Madre'),
('EST-2026-0033', '87000033', 'Mateo'                 , 'Fiestas Nima'        , DATE '2021-11-08', 'INICIAL', '4 años', 'A', '46000033', 'Juana', 'Nima Atoche', '961000033', 'Madre'),
('EST-2026-0034', '87000034', 'Gael'                  , 'Juárez Timaná'       , DATE '2021-10-03', 'INICIAL', '4 años', 'A', '46000034', 'Roberto', 'Juárez Panta', '961000034', 'Padre'),
('EST-2026-0035', '87000035', 'Jimena'                , 'Yarlequé Pazo'       , DATE '2021-04-02', 'INICIAL', '4 años', 'A', '46000035', 'Sandra', 'Pazo Atoche', '961000035', 'Madre'),
('EST-2026-0036', '87000036', 'Matías'                , 'Zapata Lalupú'       , DATE '2022-02-27', 'INICIAL', '4 años', 'B', '46000036', 'Marleni', 'Lalupú Ayala', '961000036', 'Madre'),
('EST-2026-0037', '87000037', 'Aarón'                 , 'Castro Silupú'       , DATE '2022-01-08', 'INICIAL', '4 años', 'B', '46000037', 'Doris', 'Silupú Guerrero', '961000037', 'Madre'),
('EST-2026-0038', '87000038', 'Kevin'                 , 'Fiestas Guerrero'    , DATE '2021-05-07', 'INICIAL', '4 años', 'B', '46000038', 'Ana María', 'Guerrero Zeta', '961000038', 'Madre'),
('EST-2026-0039', '87000039', 'Enzo'                  , 'Nima Ancajima'       , DATE '2021-04-09', 'INICIAL', '4 años', 'B', '46000039', 'Yesenia', 'Ancajima Rivas', '961000039', 'Madre'),
('EST-2026-0040', '87000040', 'Jhon'                  , 'Saavedra Timaná'     , DATE '2021-10-25', 'INICIAL', '4 años', 'B', '46000040', 'Nancy', 'Timaná Yamunaqué', '961000040', 'Madre'),
('EST-2026-0041', '87000041', 'Angie'                 , 'Calle Silupú'        , DATE '2020-06-01', 'INICIAL', '5 años', 'A', '46000041', 'Sandra', 'Silupú Rivas', '961000041', 'Madre'),
('EST-2026-0042', '87000042', 'Anthony'               , 'Dioses Peña'         , DATE '2020-04-07', 'INICIAL', '5 años', 'A', '46000042', 'Walter', 'Dioses Talledo', '961000042', 'Padre'),
('EST-2026-0043', '87000043', 'Julieta'               , 'Dioses Yamunaqué'    , DATE '2020-05-19', 'INICIAL', '5 años', 'A', '46000043', 'Norma', 'Yamunaqué Temoche', '961000043', 'Madre'),
('EST-2026-0044', '87000044', 'Mariana'               , 'Temoche Sernaqué'    , DATE '2020-04-17', 'INICIAL', '5 años', 'A', '46000044', 'Nancy', 'Sernaqué Farfán', '961000044', 'Madre'),
('EST-2026-0045', '87000045', 'Mariana'               , 'Zeta Fiestas'        , DATE '2020-10-08', 'INICIAL', '5 años', 'A', '46000045', 'Elena', 'Fiestas Alama', '961000045', 'Madre'),
('EST-2026-0046', '87000046', 'Jimena'                , 'Nunura Lizana'       , DATE '2020-05-12', 'INICIAL', '5 años', 'B', '46000046', 'Segundo', 'Nunura Cruz', '961000046', 'Padre'),
('EST-2026-0047', '87000047', 'Yamile'                , 'Guerrero Sernaqué'   , DATE '2021-03-07', 'INICIAL', '5 años', 'B', '46000047', 'Martha', 'Sernaqué Vite', '961000047', 'Madre'),
('EST-2026-0048', '87000048', 'Ariana'                , 'Rivas Sosa'          , DATE '2020-10-09', 'INICIAL', '5 años', 'B', '46000048', 'Edwin', 'Rivas Zeta', '961000048', 'Padre'),
('EST-2026-0049', '87000049', 'Jairo'                 , 'Peña Silva'          , DATE '2020-06-02', 'INICIAL', '5 años', 'B', '46000049', 'Yesenia', 'Silva Peña', '961000049', 'Madre'),
('EST-2026-0050', '87000050', 'Anthony'               , 'Peña Querevalú'      , DATE '2020-08-25', 'INICIAL', '5 años', 'B', '46000050', 'Yolanda', 'Querevalú Temoche', '961000050', 'Madre'),
('EST-2026-0051', '87000051', 'Fabricio Fernando'     , 'Vite Pazo'           , DATE '2019-08-27', 'PRIMARIA', '1.°', 'A', '46000051', 'Martha', 'Pazo Yamunaqué', '961000051', 'Madre'),
('EST-2026-0052', '87000052', 'Hugo Martín'           , 'Cienfuegos Zeta'     , DATE '2020-01-14', 'PRIMARIA', '1.°', 'A', '46000052', 'Edwin', 'Cienfuegos Ruiz', '961000052', 'Padre'),
('EST-2026-0053', '87000053', 'Bruno Alberto'         , 'Chira Castro'        , DATE '2020-01-22', 'PRIMARIA', '1.°', 'A', '46000053', 'Yesenia', 'Castro Flores', '961000053', 'Madre'),
('EST-2026-0054', '87000054', 'José Ignacio'          , 'Chávez Machare'      , DATE '2020-03-07', 'PRIMARIA', '1.°', 'A', '46000054', 'Norma', 'Machare Yarlequé', '961000054', 'Madre'),
('EST-2026-0055', '87000055', 'Lucero'                , 'Panta Pazo'          , DATE '2019-07-02', 'PRIMARIA', '1.°', 'A', '46000055', 'Liliana', 'Pazo Farfán', '961000055', 'Madre'),
('EST-2026-0056', '87000056', 'Aarón Martín'          , 'Lizana Pingo'        , DATE '2020-03-10', 'PRIMARIA', '1.°', 'B', '46000056', 'Jaime', 'Lizana Chira', '961000056', 'Padre'),
('EST-2026-0057', '87000057', 'Alessandro Tadeo'      , 'Mogollón Juárez'     , DATE '2019-05-14', 'PRIMARIA', '1.°', 'B', '46000057', 'Carmen Rosa', 'Juárez Flores', '961000057', 'Madre'),
('EST-2026-0058', '87000058', 'Mayra'                 , 'Zapata Atoche'       , DATE '2019-08-21', 'PRIMARIA', '1.°', 'B', '46000058', 'Percy', 'Zapata Cruz', '961000058', 'Padre'),
('EST-2026-0059', '87000059', 'Camila'                , 'Lizana Calle'        , DATE '2019-06-05', 'PRIMARIA', '1.°', 'B', '46000059', 'Marco Antonio', 'Lizana Garcés', '961000059', 'Padre'),
('EST-2026-0060', '87000060', 'Daniela Celeste'       , 'Chumacero Alama'     , DATE '2020-03-21', 'PRIMARIA', '1.°', 'B', '46000060', 'Elena', 'Alama Farfán', '961000060', 'Madre'),
('EST-2026-0061', '87000061', 'Camila Alejandra'      , 'Ipanaqué Chávez'     , DATE '2018-10-22', 'PRIMARIA', '2.°', 'A', '46000061', 'Sonia', 'Chávez Lalupú', '961000061', 'Madre'),
('EST-2026-0062', '87000062', 'Marcelo Gabriel'       , 'Atoche Panta'        , DATE '2019-02-19', 'PRIMARIA', '2.°', 'A', '46000062', 'Marleni', 'Panta Olaya', '961000062', 'Madre'),
('EST-2026-0063', '87000063', 'Nicolás Jesús'         , 'Chávez Juárez'       , DATE '2018-04-24', 'PRIMARIA', '2.°', 'A', '46000063', 'Wilmer', 'Chávez Cienfuegos', '961000063', 'Padre'),
('EST-2026-0064', '87000064', 'Hugo'                  , 'Peña Cruz'           , DATE '2019-01-27', 'PRIMARIA', '2.°', 'A', '46000064', 'Elena', 'Cruz Inga', '961000064', 'Madre'),
('EST-2026-0065', '87000065', 'Miguel'                , 'Saavedra Panta'      , DATE '2018-10-19', 'PRIMARIA', '2.°', 'A', '46000065', 'Carmen Rosa', 'Panta Dioses', '961000065', 'Madre'),
('EST-2026-0066', '87000066', 'Mateo'                 , 'Chávez Jacinto'      , DATE '2018-07-28', 'PRIMARIA', '2.°', 'B', '46000066', 'Doris', 'Jacinto Panta', '961000066', 'Madre'),
('EST-2026-0067', '87000067', 'Brianna Marisol'       , 'Chumacero Ipanaqué'  , DATE '2018-07-19', 'PRIMARIA', '2.°', 'B', '46000067', 'Karina', 'Ipanaqué Ayala', '961000067', 'Madre'),
('EST-2026-0068', '87000068', 'Emiliano Tadeo'        , 'Sandoval Calle'      , DATE '2018-04-03', 'PRIMARIA', '2.°', 'B', '46000068', 'Alberto', 'Sandoval Nunura', '961000068', 'Padre'),
('EST-2026-0069', '87000069', 'Angie Marisol'         , 'Chira Garcés'        , DATE '2019-01-16', 'PRIMARIA', '2.°', 'B', '46000069', 'Luz Marina', 'Garcés Sosa', '961000069', 'Madre'),
('EST-2026-0070', '87000070', 'Valeria Patricia'      , 'Cherre Lalupú'       , DATE '2018-08-04', 'PRIMARIA', '2.°', 'B', '46000070', 'Elena', 'Lalupú Calle', '961000070', 'Madre'),
('EST-2026-0071', '87000071', 'Luana Esther'          , 'Timaná Flores'       , DATE '2017-05-02', 'PRIMARIA', '3.°', 'A', '46000071', 'Martha', 'Flores Silva', '961000071', 'Madre'),
('EST-2026-0072', '87000072', 'Miguel'                , 'Cienfuegos Ipanaqué' , DATE '2017-05-04', 'PRIMARIA', '3.°', 'A', '46000072', 'Yolanda', 'Ipanaqué Inga', '961000072', 'Madre'),
('EST-2026-0073', '87000073', 'Ximena Celeste'        , 'Ruiz Saavedra'       , DATE '2017-07-21', 'PRIMARIA', '3.°', 'A', '46000073', 'Rocío', 'Saavedra Castro', '961000073', 'Madre'),
('EST-2026-0074', '87000074', 'Rafaela'               , 'Ruiz Olaya'          , DATE '2018-01-28', 'PRIMARIA', '3.°', 'A', '46000074', 'Rocío', 'Olaya Chunga', '961000074', 'Madre'),
('EST-2026-0075', '87000075', 'Franco Daniel'         , 'Inga Nunura'         , DATE '2017-07-28', 'PRIMARIA', '3.°', 'A', '46000075', 'Gladys', 'Nunura Querevalú', '961000075', 'Madre'),
('EST-2026-0076', '87000076', 'Luis Samuel'           , 'Ayala Querevalú'     , DATE '2018-03-06', 'PRIMARIA', '3.°', 'B', '46000076', 'Carmen Rosa', 'Querevalú Garcés', '961000076', 'Madre'),
('EST-2026-0077', '87000077', 'Adriana Nicole'        , 'Ruiz Yarlequé'       , DATE '2017-12-28', 'PRIMARIA', '3.°', 'B', '46000077', 'Marleni', 'Yarlequé Olaya', '961000077', 'Madre'),
('EST-2026-0078', '87000078', 'Angie Isabel'          , 'Panta Fiestas'       , DATE '2017-09-03', 'PRIMARIA', '3.°', 'B', '46000078', 'Sandra', 'Fiestas Zapata', '961000078', 'Madre'),
('EST-2026-0079', '87000079', 'Sebastián'             , 'Mogollón Ipanaqué'   , DATE '2017-11-11', 'PRIMARIA', '3.°', 'B', '46000079', 'Norma', 'Ipanaqué Pazo', '961000079', 'Madre'),
('EST-2026-0080', '87000080', 'Carlos'                , 'Yamunaqué Nima'      , DATE '2017-07-18', 'PRIMARIA', '3.°', 'B', '46000080', 'Javier', 'Yamunaqué Nima', '961000080', 'Padre'),
('EST-2026-0081', '87000081', 'Jorge'                 , 'Saavedra Yarlequé'   , DATE '2017-02-20', 'PRIMARIA', '4.°', 'A', '46000081', 'Juana', 'Yarlequé Chira', '961000081', 'Madre'),
('EST-2026-0082', '87000082', 'Lucero'                , 'Machare Chumacero'   , DATE '2016-10-14', 'PRIMARIA', '4.°', 'A', '46000082', 'Wilmer', 'Machare Jacinto', '961000082', 'Padre'),
('EST-2026-0083', '87000083', 'Rosa Celeste'          , 'Timaná Nima'         , DATE '2016-11-08', 'PRIMARIA', '4.°', 'A', '46000083', 'Ana María', 'Nima Timaná', '961000083', 'Madre'),
('EST-2026-0084', '87000084', 'Camila Celeste'        , 'Cruz Chávez'         , DATE '2017-02-21', 'PRIMARIA', '4.°', 'A', '46000084', 'Wilmer', 'Cruz Ruiz', '961000084', 'Padre'),
('EST-2026-0085', '87000085', 'Fabricio Ignacio'      , 'Silva Zapata'        , DATE '2017-03-23', 'PRIMARIA', '4.°', 'A', '46000085', 'Juana', 'Zapata Vite', '961000085', 'Madre'),
('EST-2026-0086', '87000086', 'Mayra Alejandra'       , 'Jacinto Temoche'     , DATE '2016-04-13', 'PRIMARIA', '4.°', 'B', '46000086', 'Rocío', 'Temoche Pingo', '961000086', 'Madre'),
('EST-2026-0087', '87000087', 'Emiliano Alberto'      , 'Inga Panta'          , DATE '2017-02-25', 'PRIMARIA', '4.°', 'B', '46000087', 'Gladys', 'Panta Sosa', '961000087', 'Madre'),
('EST-2026-0088', '87000088', 'Daniela'               , 'Flores Purizaca'     , DATE '2016-12-08', 'PRIMARIA', '4.°', 'B', '46000088', 'Yolanda', 'Purizaca Garcés', '961000088', 'Madre'),
('EST-2026-0089', '87000089', 'Andrea Esther'         , 'Cienfuegos Alama'    , DATE '2017-01-13', 'PRIMARIA', '4.°', 'B', '46000089', 'Sandra', 'Alama Farfán', '961000089', 'Madre'),
('EST-2026-0090', '87000090', 'Naomi Alejandra'       , 'Mogollón Castro'     , DATE '2016-12-24', 'PRIMARIA', '4.°', 'B', '46000090', 'Carmen Rosa', 'Castro Mogollón', '961000090', 'Madre'),
('EST-2026-0091', '87000091', 'Luis Jesús'            , 'Jacinto Talledo'     , DATE '2015-11-04', 'PRIMARIA', '5.°', 'B', '46000091', 'Rocío', 'Talledo Cruz', '961000091', 'Madre'),
('EST-2026-0092', '87000092', 'Ariana Sarai'          , 'Chávez Fiestas'      , DATE '2015-08-05', 'PRIMARIA', '5.°', 'B', '46000092', 'Karina', 'Fiestas Purizaca', '961000092', 'Madre'),
('EST-2026-0093', '87000093', 'Dayana'                , 'Dioses Yamunaqué'    , DATE '2015-07-25', 'PRIMARIA', '5.°', 'B', '46000093', 'Javier', 'Dioses Flores', '961000093', 'Padre'),
('EST-2026-0094', '87000094', 'Aarón Fernando'        , 'Ayala Cienfuegos'    , DATE '2015-09-27', 'PRIMARIA', '5.°', 'B', '46000094', 'Luz Marina', 'Cienfuegos Chumacero', '961000094', 'Madre'),
('EST-2026-0095', '87000095', 'Christopher Fernando'  , 'Mogollón Chávez'     , DATE '2015-07-20', 'PRIMARIA', '5.°', 'B', '46000095', 'Manuel', 'Mogollón Sosa', '961000095', 'Padre'),
('EST-2026-0096', '87000096', 'Rafaela Celeste'       , 'Farfán Olaya'        , DATE '2015-02-23', 'PRIMARIA', '6.°', 'B', '46000096', 'Percy', 'Farfán Yarlequé', '961000096', 'Padre'),
('EST-2026-0097', '87000097', 'Mayra'                 , 'Lizana Calle'        , DATE '2014-12-24', 'PRIMARIA', '6.°', 'B', '46000097', 'Javier', 'Lizana Cruz', '961000097', 'Padre'),
('EST-2026-0098', '87000098', 'Thalía'                , 'Pingo Cienfuegos'    , DATE '2014-05-21', 'PRIMARIA', '6.°', 'B', '46000098', 'Norma', 'Cienfuegos Cherre', '961000098', 'Madre'),
('EST-2026-0099', '87000099', 'Fátima Sarai'          , 'Flores Machare'      , DATE '2014-05-24', 'PRIMARIA', '6.°', 'B', '46000099', 'Martha', 'Machare Panta', '961000099', 'Madre'),
('EST-2026-0100', '87000100', 'Angie'                 , 'Inga Alama'          , DATE '2014-04-05', 'PRIMARIA', '6.°', 'B', '46000100', 'Sandra', 'Alama Vite', '961000100', 'Madre'),
('EST-2026-0101', '87000101', 'Aarón'                 , 'Cienfuegos Chunga'   , DATE '2013-10-12', 'SECUNDARIA', '1.°', 'A', '46000101', 'Marco Antonio', 'Cienfuegos Nunura', '961000101', 'Padre'),
('EST-2026-0102', '87000102', 'Santiago Alejandro'    , 'Cruz Fiestas'        , DATE '2013-10-15', 'SECUNDARIA', '1.°', 'A', '46000102', 'Óscar', 'Cruz Chira', '961000102', 'Padre'),
('EST-2026-0103', '87000103', 'Daniela Isabel'        , 'Olaya Sosa'          , DATE '2013-09-11', 'SECUNDARIA', '1.°', 'A', '46000103', 'Doris', 'Sosa Olaya', '961000103', 'Madre'),
('EST-2026-0104', '87000104', 'Kiara'                 , 'Lizana Pazo'         , DATE '2013-04-09', 'SECUNDARIA', '1.°', 'A', '46000104', 'Hernán', 'Lizana Querevalú', '961000104', 'Padre'),
('EST-2026-0105', '87000105', 'Luana Marisol'         , 'Sosa Panta'          , DATE '2013-09-18', 'SECUNDARIA', '1.°', 'A', '46000105', 'Gladys', 'Panta Correa', '961000105', 'Madre'),
('EST-2026-0106', '87000106', 'Benjamín'              , 'Yamunaqué Talledo'   , DATE '2014-03-08', 'SECUNDARIA', '1.°', 'B', '46000106', 'Sonia', 'Talledo Garcés', '961000106', 'Madre'),
('EST-2026-0107', '87000107', 'Bruno Gabriel'         , 'Cherre Yamunaqué'    , DATE '2013-06-22', 'SECUNDARIA', '1.°', 'B', '46000107', 'Ana María', 'Yamunaqué Zapata', '961000107', 'Madre'),
('EST-2026-0108', '87000108', 'Alessandro Ignacio'    , 'Peña Cherre'         , DATE '2014-02-10', 'SECUNDARIA', '1.°', 'B', '46000108', 'Yesenia', 'Cherre Vite', '961000108', 'Madre'),
('EST-2026-0109', '87000109', 'Bruno Rafael'          , 'Ayala Cruz'          , DATE '2014-03-16', 'SECUNDARIA', '1.°', 'B', '46000109', 'Juana', 'Cruz Cienfuegos', '961000109', 'Madre'),
('EST-2026-0110', '87000110', 'Yerson'                , 'Sernaqué Yarlequé'   , DATE '2013-11-24', 'SECUNDARIA', '1.°', 'B', '46000110', 'Carmen Rosa', 'Yarlequé Temoche', '961000110', 'Madre'),
('EST-2026-0111', '87000111', 'Rodrigo'               , 'Querevalú Cherre'    , DATE '2012-05-10', 'SECUNDARIA', '2.°', 'A', '46000111', 'Manuel', 'Querevalú Pingo', '961000111', 'Padre'),
('EST-2026-0112', '87000112', 'Mayra Sarai'           , 'Morán Albán'         , DATE '2013-02-18', 'SECUNDARIA', '2.°', 'A', '46000112', 'César', 'Morán Alama', '961000112', 'Padre'),
('EST-2026-0113', '87000113', 'Camila Esther'         , 'Temoche Ancajima'    , DATE '2012-12-02', 'SECUNDARIA', '2.°', 'A', '46000113', 'Karina', 'Ancajima Ruiz', '961000113', 'Madre'),
('EST-2026-0114', '87000114', 'Andrea Isabel'         , 'Chávez Albán'        , DATE '2012-07-24', 'SECUNDARIA', '2.°', 'A', '46000114', 'Yolanda', 'Albán Atoche', '961000114', 'Madre'),
('EST-2026-0115', '87000115', 'Leslie'                , 'Rivas Temoche'       , DATE '2013-02-28', 'SECUNDARIA', '2.°', 'A', '46000115', 'Walter', 'Rivas Ancajima', '961000115', 'Padre'),
('EST-2026-0116', '87000116', 'Alonso Martín'         , 'Ancajima Yarlequé'   , DATE '2012-12-09', 'SECUNDARIA', '2.°', 'B', '46000116', 'Marleni', 'Yarlequé Farfán', '961000116', 'Madre'),
('EST-2026-0117', '87000117', 'Milagros Celeste'      , 'Purizaca Garcés'     , DATE '2012-05-07', 'SECUNDARIA', '2.°', 'B', '46000117', 'Yolanda', 'Garcés Yarlequé', '961000117', 'Madre'),
('EST-2026-0118', '87000118', 'Aarón Alejandro'       , 'Pazo Morán'          , DATE '2012-08-10', 'SECUNDARIA', '2.°', 'B', '46000118', 'César', 'Pazo Silupú', '961000118', 'Padre'),
('EST-2026-0119', '87000119', 'Angie Isabel'          , 'Farfán Lizana'       , DATE '2012-09-27', 'SECUNDARIA', '2.°', 'B', '46000119', 'Julio César', 'Farfán Silva', '961000119', 'Padre'),
('EST-2026-0120', '87000120', 'Antonella'             , 'Panta Calle'         , DATE '2012-05-14', 'SECUNDARIA', '2.°', 'B', '46000120', 'Manuel', 'Panta Juárez', '961000120', 'Padre'),
('EST-2026-0121', '87000121', 'Victoria'              , 'Ayala Correa'        , DATE '2011-12-19', 'SECUNDARIA', '3.°', 'A', '46000121', 'Marleni', 'Correa Flores', '961000121', 'Madre'),
('EST-2026-0122', '87000122', 'Julieta Patricia'      , 'Panta Castro'        , DATE '2012-03-18', 'SECUNDARIA', '3.°', 'A', '46000122', 'Nancy', 'Castro Nima', '961000122', 'Madre'),
('EST-2026-0123', '87000123', 'Leslie Sarai'          , 'Yarlequé Sosa'       , DATE '2011-04-20', 'SECUNDARIA', '3.°', 'A', '46000123', 'Wilmer', 'Yarlequé Morán', '961000123', 'Padre'),
('EST-2026-0124', '87000124', 'Jorge'                 , 'Yamunaqué Castro'    , DATE '2012-01-19', 'SECUNDARIA', '3.°', 'A', '46000124', 'Sandra', 'Castro Panta', '961000124', 'Madre'),
('EST-2026-0125', '87000125', 'Jorge'                 , 'Machare Farfán'      , DATE '2011-06-28', 'SECUNDARIA', '3.°', 'A', '46000125', 'Yesenia', 'Farfán Yamunaqué', '961000125', 'Madre'),
('EST-2026-0126', '87000126', 'Yamile Sofía'          , 'Zeta Peña'           , DATE '2010-07-20', 'SECUNDARIA', '4.°', 'A', '46000126', 'Sandra', 'Peña Vilela', '961000126', 'Madre'),
('EST-2026-0127', '87000127', 'Zoe Valentina'         , 'Lizana Cruz'         , DATE '2011-03-23', 'SECUNDARIA', '4.°', 'A', '46000127', 'Alberto', 'Lizana Castro', '961000127', 'Padre'),
('EST-2026-0128', '87000128', 'Amanda'                , 'Nima Sosa'           , DATE '2011-02-22', 'SECUNDARIA', '4.°', 'A', '46000128', 'Luz Marina', 'Sosa Ayala', '961000128', 'Madre'),
('EST-2026-0129', '87000129', 'Dylan Tadeo'           , 'Machare Nima'        , DATE '2010-08-03', 'SECUNDARIA', '4.°', 'A', '46000129', 'Roberto', 'Machare Silupú', '961000129', 'Padre'),
('EST-2026-0130', '87000130', 'Kiara Paola'           , 'Ancajima Peña'       , DATE '2010-08-17', 'SECUNDARIA', '4.°', 'A', '46000130', 'Fernando', 'Ancajima Flores', '961000130', 'Padre'),
('EST-2026-0131', '87000131', 'Fernanda Nicole'       , 'Sosa Chira'          , DATE '2010-05-25', 'SECUNDARIA', '4.°', 'B', '46000131', 'Carmen Rosa', 'Chira Sernaqué', '961000131', 'Madre'),
('EST-2026-0132', '87000132', 'Franco Rafael'         , 'Ayala Atoche'        , DATE '2010-06-19', 'SECUNDARIA', '4.°', 'B', '46000132', 'Fernando', 'Ayala Garcés', '961000132', 'Padre'),
('EST-2026-0133', '87000133', 'Sofía'                 , 'Alama Mogollón'      , DATE '2011-01-04', 'SECUNDARIA', '4.°', 'B', '46000133', 'Maribel', 'Mogollón Chira', '961000133', 'Madre'),
('EST-2026-0134', '87000134', 'Mariana Guadalupe'     , 'Lizana Sandoval'     , DATE '2011-01-11', 'SECUNDARIA', '4.°', 'B', '46000134', 'Hernán', 'Lizana Sosa', '961000134', 'Padre'),
('EST-2026-0135', '87000135', 'Christopher'           , 'Vilela Ruiz'         , DATE '2010-04-12', 'SECUNDARIA', '4.°', 'B', '46000135', 'Maribel', 'Ruiz Mogollón', '961000135', 'Madre'),
('EST-2026-0136', '87000136', 'Allison'               , 'Juárez Vilela'       , DATE '2009-07-04', 'SECUNDARIA', '5.°', 'A', '46000136', 'Yolanda', 'Vilela Yamunaqué', '961000136', 'Madre'),
('EST-2026-0137', '87000137', 'Allison'               , 'Chunga Ancajima'     , DATE '2009-12-04', 'SECUNDARIA', '5.°', 'A', '46000137', 'Marleni', 'Ancajima Peña', '961000137', 'Madre'),
('EST-2026-0138', '87000138', 'Brayan Ignacio'        , 'Vite Sandoval'       , DATE '2009-10-04', 'SECUNDARIA', '5.°', 'A', '46000138', 'Doris', 'Sandoval Nima', '961000138', 'Madre'),
('EST-2026-0139', '87000139', 'Camila Valentina'      , 'Fiestas Yamunaqué'   , DATE '2009-12-21', 'SECUNDARIA', '5.°', 'A', '46000139', 'Yolanda', 'Yamunaqué Zapata', '961000139', 'Madre'),
('EST-2026-0140', '87000140', 'Franco Ignacio'        , 'Nunura Machare'      , DATE '2009-08-28', 'SECUNDARIA', '5.°', 'A', '46000140', 'Marleni', 'Machare Saavedra', '961000140', 'Madre');

INSERT INTO estudiante (codigo, dni, nombres, apellidos, fecha_nacimiento)
SELECT codigo, dni, nombres, apellidos, fecha_nacimiento
FROM alumno_nuevo
ORDER BY codigo;

-- =====================================================
-- 6. APODERADOS Y VÍNCULO CON ESTUDIANTES
-- =====================================================

INSERT INTO apoderado (dni, nombres, apellidos, telefono, correo, canal_preferido) VALUES
('41234501', 'María Elena',    'Sosa Paiva',        '987654301', 'msosa@correo.pe',     'WHATSAPP'),
('41234502', 'Pedro Pablo',    'Benites Lalupu',    '987654302', NULL,                  'WHATSAPP'),
('41234503', 'Gloria Isabel',  'Ruiz Cordova',      '987654303', 'gruiz@correo.pe',     'CORREO'),
('41234504', 'Luis Alberto',   'Eche Jacinto',      '987654304', NULL,                  'SMS'),
('41234505', 'Rosa María',     'Temoche Inga',      '987654305', NULL,                  'WHATSAPP'),
('41234506', 'Juan Carlos',    'Huamán Puescas',    '987654306', 'jhuaman@correo.pe',   'WHATSAPP'),
('41234507', 'Patricia',       'Morales Ancajima',  '987654307', NULL,                  'LLAMADA'),
('41234508', 'Ricardo',        'López Fiestas',     '987654308', NULL,                  'WHATSAPP'),
('41234509', 'Silvia Roxana',  'Querevalú Nima',    '987654309', 'squerevalu@correo.pe','CORREO'),
('41234510', 'Miguel Ángel',   'Nole Carrasco',     '987654310', NULL,                  'WHATSAPP'),
('41234511', 'Ana Lucía',      'Vilela Ojeda',      '987654311', NULL,                  'WHATSAPP'),
('41234512', 'Víctor Hugo',    'Paico More',        '987654312', NULL,                  'SMS'),
('41234513', 'Elena',          'Ramos Pazo',        '987654313', 'eramos@correo.pe',    'WHATSAPP'),
('41234514', 'José Manuel',    'Ramírez Ato',       '987654314', NULL,                  'WHATSAPP'),
('41234515', 'Carla Patricia', 'Talledo Sullon',    '987654315', NULL,                  'WHATSAPP'),
('41234516', 'Héctor',         'Talledo Ayala',     '987654316', NULL,                  'LLAMADA'),
('41234517', 'Milagros',       'Vite Correa',       '987654317', 'mvite@correo.pe',     'CORREO'),
('41234518', 'Raúl Eduardo',   'Vílchez Pinday',    '987654318', NULL,                  'WHATSAPP'),
('41234519', 'Teresa',         'Zeta Mogollon',     '987654319', NULL,                  'WHATSAPP');

-- Apoderado principal de cada estudiante (1 a 19)
INSERT INTO estudiante_apoderado (id_estudiante, id_apoderado, parentesco, es_principal)
SELECT e.id_estudiante, a.id_apoderado,
       CASE WHEN e.id_estudiante % 3 = 0 THEN 'Padre' ELSE 'Madre' END,
       TRUE
FROM estudiante e
JOIN apoderado a ON a.dni = '412345' || LPAD(e.id_estudiante::TEXT, 2, '0')
WHERE e.id_estudiante <= 19;

-- Apoderados de los estudiantes 21 a 140 (todos prefieren WhatsApp)
INSERT INTO apoderado (dni, nombres, apellidos, telefono, correo, canal_preferido)
SELECT apoderado_dni, apoderado_nombres, apoderado_apellidos, telefono, NULL, 'WHATSAPP'
FROM alumno_nuevo
ORDER BY codigo;

INSERT INTO estudiante_apoderado (id_estudiante, id_apoderado, parentesco, es_principal)
SELECT e.id_estudiante, a.id_apoderado, n.parentesco, TRUE
FROM alumno_nuevo n
JOIN estudiante e ON e.codigo = n.codigo
JOIN apoderado a  ON a.dni = n.apoderado_dni;

-- Apoderado compartido por los estudiantes 1 y 20
INSERT INTO estudiante_apoderado (id_estudiante, id_apoderado, parentesco, es_principal)
VALUES (20, 1, 'Madre', TRUE);

-- Un estudiante con segundo apoderado, no principal
INSERT INTO estudiante_apoderado (id_estudiante, id_apoderado, parentesco, es_principal, recibe_notificaciones)
VALUES (15, 16, 'Tío', FALSE, FALSE);

-- Consentimiento firmado en la matrícula por los apoderados
-- principales (versión 1 del aviso de privacidad)
UPDATE estudiante_apoderado
SET consentimiento_en = TIMESTAMPTZ '2026-02-20 09:00:00-05',
    consentimiento_version = 'v1'
WHERE es_principal;

-- =====================================================
-- 7. MATRÍCULAS
--    1-5    -> Primaria 5.° A
--    6-10   -> Primaria 6.° A
--    11-15  -> Secundaria 3.° B
--    16-20  -> Secundaria 5.° B
--    21-140 -> cinco en cada una de las otras 24 secciones
-- =====================================================

INSERT INTO matricula (id_estudiante, id_seccion, id_periodo, fecha_matricula)
SELECT e.id_estudiante,
       s.id_seccion,
       (SELECT id_periodo FROM periodo_academico WHERE anio = 2026),
       DATE '2026-02-20'
FROM estudiante e
JOIN seccion s ON s.id_seccion = (
    SELECT s2.id_seccion
    FROM seccion s2
    JOIN grado g ON g.id_grado = s2.id_grado
    WHERE (e.id_estudiante BETWEEN 1  AND 5  AND g.nombre = '5.°' AND g.nivel_educativo = 'PRIMARIA'   AND s2.nombre = 'A')
       OR (e.id_estudiante BETWEEN 6  AND 10 AND g.nombre = '6.°' AND g.nivel_educativo = 'PRIMARIA'   AND s2.nombre = 'A')
       OR (e.id_estudiante BETWEEN 11 AND 15 AND g.nombre = '3.°' AND g.nivel_educativo = 'SECUNDARIA' AND s2.nombre = 'B')
       OR (e.id_estudiante BETWEEN 16 AND 20 AND g.nombre = '5.°' AND g.nivel_educativo = 'SECUNDARIA' AND s2.nombre = 'B')
);

INSERT INTO matricula (id_estudiante, id_seccion, id_periodo, fecha_matricula)
SELECT e.id_estudiante, s.id_seccion, p.id_periodo, DATE '2026-02-20'
FROM alumno_nuevo n
JOIN estudiante e        ON e.codigo = n.codigo
JOIN grado g             ON g.nombre = n.grado AND g.nivel_educativo = n.nivel
JOIN seccion s           ON s.id_grado = g.id_grado AND s.nombre = n.seccion
JOIN periodo_academico p ON p.anio = 2026;

-- =====================================================
-- 7.1 SECCIONES A CARGO DE CADA DOCENTE
--     docente  -> tutor de Primaria 5.° A, dicta en 6.° A
--     docente2 -> tutor de Secundaria 3.° B, dicta en 5.° B
-- =====================================================

INSERT INTO asignacion_docente (id_usuario, id_seccion, id_periodo, tipo)
SELECT u.id_usuario, s.id_seccion, p.id_periodo, a.tipo
FROM (VALUES
    ('docente',  'PRIMARIA',   '5.°', 'A', 'TUTOR'),
    ('docente',  'PRIMARIA',   '6.°', 'A', 'DOCENTE'),
    ('docente2', 'SECUNDARIA', '3.°', 'B', 'TUTOR'),
    ('docente2', 'SECUNDARIA', '5.°', 'B', 'DOCENTE')
) AS a(usuario, nivel, grado, seccion, tipo)
JOIN usuario u ON u.nombre_usuario = a.usuario
JOIN grado g   ON g.nombre = a.grado AND g.nivel_educativo = a.nivel
JOIN seccion s ON s.id_grado = g.id_grado AND s.nombre = a.seccion
CROSS JOIN periodo_academico p
WHERE p.anio = 2026;

-- =====================================================
-- 8. CREDENCIALES QR (RF-11)
--    El token es un UUID aleatorio: no contiene datos
--    del estudiante (Ley N.° 29733)
-- =====================================================

-- Credencial revocada del estudiante 4 (perdida)
INSERT INTO credencial (id_estudiante, id_usuario_emisor, id_usuario_revocador,
                        estado, emitida_en, revocada_en, motivo_revocacion)
VALUES (4,
        (SELECT id_usuario FROM usuario WHERE nombre_usuario = 'admin'),
        (SELECT id_usuario FROM usuario WHERE nombre_usuario = 'admin'),
        'REVOCADA',
        TIMESTAMPTZ '2026-03-05 10:00:00-05',
        TIMESTAMPTZ '2026-05-12 08:15:00-05',
        'Pérdida reportada por el apoderado');

-- Credencial activa para todos los estudiantes
INSERT INTO credencial (id_estudiante, id_usuario_emisor, emitida_en)
SELECT e.id_estudiante,
       (SELECT id_usuario FROM usuario WHERE nombre_usuario = 'admin'),
       CASE WHEN e.id_estudiante = 4
            THEN TIMESTAMPTZ '2026-05-12 08:20:00-05'
            ELSE TIMESTAMPTZ '2026-03-05 10:00:00-05' END
FROM estudiante e;

-- =====================================================
-- 9. REGISTROS DE ASISTENCIA (RF-01, RF-02, RF-10)
--    Últimos 10 días laborables anteriores a la fecha actual.
--    Puntual <= 07:40 < Tardanza < 09:00 <= Inasistencia
-- =====================================================

WITH dias AS (
    SELECT fecha
    FROM calendario_escolar
    WHERE es_laborable AND fecha < CURRENT_DATE
    ORDER BY fecha DESC
    LIMIT 10
),
base AS (
    SELECT m.id_matricula,
           d.fecha,
           ((m.id_matricula * 37 + EXTRACT(DOY FROM d.fecha)::INT * 11) % 100) AS r
    FROM matricula m
    CROSS JOIN dias d
),
horas AS (
    SELECT id_matricula, fecha, r,
           CASE
               WHEN r < 8  THEN TIME '09:00'
               WHEN r < 25 THEN TIME '07:41' + (r % 30) * INTERVAL '1 minute'
               ELSE             TIME '07:00' + (r % 40) * INTERVAL '1 minute'
           END AS hora,
           CASE
               WHEN r < 8  THEN 'INASISTENCIA'
               WHEN r < 25 THEN 'TARDANZA'
               ELSE             'PUNTUAL'
           END AS estado,
           CASE
               WHEN r < 8       THEN 'AUTOMATICO'
               WHEN r % 13 = 0  THEN 'MANUAL'
               ELSE                  'QR'
           END AS metodo
    FROM base
)
INSERT INTO registro_asistencia (
    id_matricula, id_usuario_registro, fecha_asistencia,
    capturado_en, registrado_en, estado, metodo_registro,
    origen_registro, estado_sincronizacion, sincronizado_en, observacion
)
SELECT
    h.id_matricula,
    (SELECT id_usuario FROM usuario WHERE nombre_usuario = 'auxiliar'),
    h.fecha,
    (h.fecha + h.hora) AT TIME ZONE 'America/Lima',
    -- Algunos registros se leyeron sin conexion y se
    -- sincronizaron mas tarde: registrado_en > capturado_en
    CASE WHEN h.r % 11 = 0 AND h.estado <> 'INASISTENCIA'
         THEN (h.fecha + TIME '09:30') AT TIME ZONE 'America/Lima'
         ELSE (h.fecha + h.hora) AT TIME ZONE 'America/Lima' + INTERVAL '2 seconds' END,
    h.estado,
    h.metodo,
    CASE WHEN h.r % 11 = 0 AND h.estado <> 'INASISTENCIA'
         THEN 'SIN_CONEXION' ELSE 'EN_LINEA' END,
    'SINCRONIZADO',
    CASE WHEN h.r % 11 = 0 AND h.estado <> 'INASISTENCIA'
         THEN (h.fecha + TIME '09:30') AT TIME ZONE 'America/Lima' END,
    CASE WHEN h.metodo = 'MANUAL'
         THEN 'Registro por DNI: el estudiante no portó su credencial' END
FROM horas h;

-- =====================================================
-- 9.1 CASOS PARA LAS ALERTAS (RF-08)
--     Cinco estudiantes acumulan tardanzas o faltas en el
--     mes que más aparece entre los 10 días de historial
-- =====================================================

CREATE TEMP TABLE caso_alerta (codigo VARCHAR(20), estado VARCHAR(15), cantidad INT) ON COMMIT DROP;
INSERT INTO caso_alerta VALUES
('EST-2026-0003', 'TARDANZA',     5),
('EST-2026-0007', 'TARDANZA',     3),
('EST-2026-0012', 'INASISTENCIA', 3),
('EST-2026-0019', 'INASISTENCIA', 5),
('EST-2026-0027', 'INASISTENCIA', 4);

CREATE TEMP TABLE registro_alerta ON COMMIT DROP AS
WITH dias AS (
    SELECT fecha FROM calendario_escolar
    WHERE es_laborable AND fecha < CURRENT_DATE
    ORDER BY fecha DESC LIMIT 10
),
mes AS (
    SELECT DATE_TRUNC('month', fecha) AS m FROM dias
    GROUP BY 1 ORDER BY COUNT(*) DESC, 1 DESC LIMIT 1
),
dia_alerta AS (
    SELECT fecha, ROW_NUMBER() OVER (ORDER BY fecha) AS n
    FROM dias WHERE DATE_TRUNC('month', fecha) = (SELECT m FROM mes)
)
SELECT ra.id_registro, ra.id_matricula, c.estado, d.fecha, d.n
FROM caso_alerta c
JOIN estudiante e           ON e.codigo = c.codigo
JOIN matricula m            ON m.id_estudiante = e.id_estudiante
JOIN dia_alerta d           ON d.n <= c.cantidad
JOIN registro_asistencia ra ON ra.id_matricula = m.id_matricula AND ra.fecha_asistencia = d.fecha;

-- Tardanzas entre 07:44 y 08:14; faltas que puso el cierre a las 09:00
UPDATE registro_asistencia ra
SET estado = r.estado,
    capturado_en = CASE WHEN r.estado = 'TARDANZA'
                        THEN (r.fecha + TIME '07:38' + r.n * INTERVAL '6 minutes') AT TIME ZONE 'America/Lima'
                        ELSE (r.fecha + TIME '09:00') AT TIME ZONE 'America/Lima' END,
    registrado_en = CASE WHEN r.estado = 'TARDANZA'
                         THEN (r.fecha + TIME '07:38' + r.n * INTERVAL '6 minutes') AT TIME ZONE 'America/Lima' + INTERVAL '2 seconds'
                         ELSE (r.fecha + TIME '09:15') AT TIME ZONE 'America/Lima' END,
    metodo_registro = CASE WHEN r.estado = 'TARDANZA' THEN 'QR' ELSE 'AUTOMATICO' END,
    origen_registro = 'EN_LINEA',
    sincronizado_en = NULL,
    observacion = CASE WHEN r.estado = 'INASISTENCIA' THEN 'Sin registro de ingreso a la hora de corte' END
FROM registro_alerta r
WHERE ra.id_registro = r.id_registro;

-- =====================================================
-- 10. JUSTIFICACIONES (RF-05, RF-06)
-- =====================================================

-- El auxiliar registra la justificación con su sustento y queda
-- PENDIENTE; la dirección o el tutor la aprueban o rechazan (CU-05, CU-06).
-- Tres inasistencias ya aprobadas por la dirección:
INSERT INTO justificacion (
    id_registro, id_usuario_registro, id_usuario_revisor, motivo,
    observacion, estado, presentada_en, revisada_en, comentario_revision
)
SELECT ra.id_registro,
       (SELECT id_usuario FROM usuario WHERE nombre_usuario = 'auxiliar'),
       (SELECT id_usuario FROM usuario WHERE nombre_usuario = 'direccion'),
       CASE WHEN fila % 2 = 1 THEN 'Salud (con certificado médico)' ELSE 'Fallecimiento o emergencia familiar' END,
       'Presentado por el apoderado en dirección',
       'APROBADA',
       ra.capturado_en + INTERVAL '1 day',
       ra.capturado_en + INTERVAL '1 day 2 hours',
       NULL
FROM (
    SELECT id_registro, capturado_en,
           ROW_NUMBER() OVER (ORDER BY fecha_asistencia, id_matricula) AS fila
    FROM registro_asistencia
    WHERE estado = 'INASISTENCIA'
      AND id_matricula NOT IN (SELECT id_matricula FROM registro_alerta)
) ra
WHERE fila <= 3;

-- Dos tardanzas recientes pendientes de revisión (sin documento en los datos de prueba)
INSERT INTO justificacion (
    id_registro, id_usuario_registro, motivo, observacion, estado, presentada_en
)
SELECT ra.id_registro,
       (SELECT id_usuario FROM usuario WHERE nombre_usuario = 'auxiliar'),
       'Problema de transporte',
       'El apoderado indica que la movilidad escolar se malogró',
       'PENDIENTE',
       ra.capturado_en + INTERVAL '2 hours'
FROM (
    SELECT id_registro, capturado_en,
           ROW_NUMBER() OVER (ORDER BY fecha_asistencia DESC, id_matricula) AS fila
    FROM registro_asistencia
    WHERE estado = 'TARDANZA'
      AND id_matricula NOT IN (SELECT id_matricula FROM registro_alerta)
) ra
WHERE fila <= 2;

-- =====================================================
-- 11. ALERTAS POR ACUMULACIÓN (RF-08)
--     Se cuentan las tardanzas e inasistencias del mes
--     sin justificación aprobada. Umbral base 3:
--       tardanzas     3 informativa, 5 preventiva, 6 crítica
--       inasistencias 3 preventiva, 5 crítica
-- =====================================================

WITH conteo AS (
    SELECT ra.id_matricula,
           CASE ra.estado WHEN 'TARDANZA' THEN 'TARDANZAS' ELSE 'INASISTENCIAS' END AS tipo,
           DATE_TRUNC('month', ra.fecha_asistencia)::DATE AS mes,
           COUNT(*) AS cantidad,
           MAX(ra.registrado_en) AS ultima
    FROM registro_asistencia ra
    WHERE ra.estado IN ('TARDANZA', 'INASISTENCIA')
      AND NOT EXISTS (
          SELECT 1 FROM justificacion j
          WHERE j.id_registro = ra.id_registro AND j.estado = 'APROBADA')
    GROUP BY ra.id_matricula, 2, 3
),
niveles (tipo, nivel, minimo) AS (
    VALUES ('TARDANZAS',     'INFORMATIVA', 3),
           ('TARDANZAS',     'PREVENTIVA',  5),
           ('TARDANZAS',     'CRITICA',     6),
           ('INASISTENCIAS', 'PREVENTIVA',  3),
           ('INASISTENCIAS', 'CRITICA',     5)
)
INSERT INTO alerta (id_matricula, tipo, nivel, cantidad_acumulada, mes_referencia, estado, generada_en)
SELECT c.id_matricula, c.tipo, n.nivel, n.minimo, c.mes, 'PENDIENTE', c.ultima
FROM conteo c
JOIN niveles n ON n.tipo = c.tipo AND c.cantidad >= n.minimo;

-- Seguimiento: una alerta ya atendida por la tutora y otra en atención por la dirección
UPDATE alerta al
SET estado = 'ATENDIDA',
    id_usuario_atencion = (SELECT id_usuario FROM usuario WHERE nombre_usuario = 'docente2'),
    observacion = 'Se conversó con la madre: el estudiante estuvo enfermo y traerá el certificado médico.',
    atendida_en = al.generada_en + INTERVAL '1 day'
FROM matricula m JOIN estudiante e ON e.id_estudiante = m.id_estudiante
WHERE al.id_matricula = m.id_matricula AND e.codigo = 'EST-2026-0012';

UPDATE alerta al
SET estado = 'EN_ATENCION',
    id_usuario_atencion = (SELECT id_usuario FROM usuario WHERE nombre_usuario = 'direccion'),
    observacion = 'Se citó al apoderado a la dirección para conversar sobre las faltas.'
FROM matricula m JOIN estudiante e ON e.id_estudiante = m.id_estudiante
WHERE al.id_matricula = m.id_matricula AND e.codigo = 'EST-2026-0027';

-- =====================================================
-- 12. NOTIFICACIONES AL APODERADO (RF-09)
--     Una por cada tardanza o inasistencia, dirigida por
--     WhatsApp al celular del apoderado principal. Para que
--     la cola no se llene, solo los avisos de los estudiantes
--     1 a 20 tienen casos fallidos y pendientes; los demás
--     figuran como enviados
-- =====================================================

INSERT INTO notificacion (
    id_registro, id_apoderado, id_usuario_envio, tipo, canal, destino, mensaje,
    estado, numero_intentos, creada_en, enviada_en, detalle_error
)
SELECT ra.id_registro,
       a.id_apoderado,
       CASE WHEN e.id_estudiante <= 20 AND ra.id_registro % 10 = 0 THEN NULL
            WHEN e.id_estudiante <= 20 AND ra.fecha_asistencia = (SELECT MAX(fecha_asistencia) FROM registro_asistencia)
                 AND ra.id_registro % 3 = 0 THEN NULL
            ELSE (SELECT id_usuario FROM usuario WHERE nombre_usuario = 'auxiliar') END,
       ra.estado,
       'WHATSAPP',
       a.telefono,
       CASE WHEN ra.estado = 'TARDANZA'
            THEN 'I.E. N.° 14762: ' || e.nombres || ' ingresó con tardanza el '
                 || TO_CHAR(ra.fecha_asistencia, 'DD/MM/YYYY') || ' a las '
                 || TO_CHAR(ra.capturado_en AT TIME ZONE 'America/Lima', 'HH24:MI') || '.'
            ELSE 'I.E. N.° 14762: ' || e.nombres || ' no registró su ingreso el '
                 || TO_CHAR(ra.fecha_asistencia, 'DD/MM/YYYY')
                 || '. Si faltó por un motivo justificado, acérquese a la dirección.' END,
       CASE WHEN e.id_estudiante <= 20 AND ra.id_registro % 10 = 0 THEN 'FALLIDA'
            WHEN e.id_estudiante <= 20 AND ra.fecha_asistencia = (SELECT MAX(fecha_asistencia) FROM registro_asistencia)
                 AND ra.id_registro % 3 = 0 THEN 'PENDIENTE'
            ELSE 'ENVIADA' END,
       CASE WHEN e.id_estudiante <= 20 AND ra.id_registro % 10 = 0 THEN 3 ELSE 1 END,
       ra.registrado_en,
       CASE WHEN e.id_estudiante <= 20 AND ra.id_registro % 10 = 0 THEN NULL
            WHEN e.id_estudiante <= 20 AND ra.fecha_asistencia = (SELECT MAX(fecha_asistencia) FROM registro_asistencia)
                 AND ra.id_registro % 3 = 0 THEN NULL
            ELSE ra.registrado_en + INTERVAL '1 minute' END,
       CASE WHEN e.id_estudiante <= 20 AND ra.id_registro % 10 = 0 THEN 'Número no disponible en el proveedor' END
FROM registro_asistencia ra
JOIN matricula m             ON m.id_matricula = ra.id_matricula
JOIN estudiante e            ON e.id_estudiante = m.id_estudiante
JOIN estudiante_apoderado ea ON ea.id_estudiante = e.id_estudiante
                            AND ea.es_principal AND ea.recibe_notificaciones AND ea.activo
JOIN apoderado a             ON a.id_apoderado = ea.id_apoderado
WHERE ra.estado IN ('TARDANZA', 'INASISTENCIA');

-- Los avisos de los casos de alerta (9.1) figuran como enviados
UPDATE notificacion
SET estado = 'ENVIADA',
    numero_intentos = 1,
    id_usuario_envio = (SELECT id_usuario FROM usuario WHERE nombre_usuario = 'auxiliar'),
    enviada_en = creada_en + INTERVAL '1 minute',
    detalle_error = NULL
WHERE id_registro IN (SELECT id_registro FROM registro_alerta)
  AND estado <> 'ENVIADA';

-- Aviso por WhatsApp de las alertas preventivas y críticas,
-- ya enviado por el auxiliar
INSERT INTO notificacion (
    id_alerta, id_apoderado, id_usuario_envio, tipo, canal, destino, mensaje,
    estado, numero_intentos, creada_en, enviada_en
)
SELECT al.id_alerta,
       a.id_apoderado,
       (SELECT id_usuario FROM usuario WHERE nombre_usuario = 'auxiliar'),
       'ALERTA',
       'WHATSAPP',
       a.telefono,
       'I.E. N.° 14762: ' || e.nombres || ' acumula ' || al.cantidad_acumulada || ' '
           || LOWER(al.tipo) || ' sin justificar en el mes. '
           || 'Por favor, acérquese a la institución para conversar con el tutor.',
       'ENVIADA',
       1,
       al.generada_en,
       al.generada_en + INTERVAL '5 minutes'
FROM alerta al
JOIN matricula m             ON m.id_matricula = al.id_matricula
JOIN estudiante e            ON e.id_estudiante = m.id_estudiante
JOIN estudiante_apoderado ea ON ea.id_estudiante = e.id_estudiante
                            AND ea.es_principal AND ea.recibe_notificaciones AND ea.activo
JOIN apoderado a             ON a.id_apoderado = ea.id_apoderado
WHERE al.nivel IN ('PREVENTIVA', 'CRITICA')
  -- Un solo aviso por estudiante, tipo y mes: el del nivel más alto
  AND NOT (al.nivel = 'PREVENTIVA' AND EXISTS (
      SELECT 1 FROM alerta c
      WHERE c.id_matricula = al.id_matricula AND c.tipo = al.tipo
        AND c.mes_referencia = al.mes_referencia AND c.nivel = 'CRITICA'));

-- =====================================================
-- 13. BITÁCORA DE AUDITORÍA (RF-12)
-- =====================================================

INSERT INTO auditoria (id_usuario, tipo_operacion, tabla_afectada, id_registro_afectado, detalle, direccion_ip, realizado_en)
VALUES
((SELECT id_usuario FROM usuario WHERE nombre_usuario = 'admin'), 'LOGIN', 'usuario', NULL,
 '{"resultado": "exitoso"}', '192.168.1.10', TIMESTAMPTZ '2026-03-05 09:55:00-05'),
((SELECT id_usuario FROM usuario WHERE nombre_usuario = 'admin'), 'INSERT', 'credencial', NULL,
 '{"accion": "emisión masiva", "cantidad": 140}', '192.168.1.10', TIMESTAMPTZ '2026-03-05 10:00:00-05'),
((SELECT id_usuario FROM usuario WHERE nombre_usuario = 'admin'), 'UPDATE', 'credencial', 1,
 '{"estado_anterior": "ACTIVA", "estado_nuevo": "REVOCADA", "motivo": "Pérdida reportada por el apoderado"}',
 '192.168.1.10', TIMESTAMPTZ '2026-05-12 08:15:00-05'),
((SELECT id_usuario FROM usuario WHERE nombre_usuario = 'auxiliar'), 'LOGIN', 'usuario', NULL,
 '{"resultado": "exitoso"}', '192.168.1.21', CURRENT_TIMESTAMP - INTERVAL '1 day'),
((SELECT id_usuario FROM usuario WHERE nombre_usuario = 'direccion'), 'EXPORT', 'registro_asistencia', NULL,
 '{"reporte": "R02", "formato": "XLSX"}', '192.168.1.30', CURRENT_TIMESTAMP - INTERVAL '1 day');

COMMIT;

-- =====================================================
-- COMPROBACIÓN: cantidad de filas por tabla
-- =====================================================

SELECT 'rol' AS tabla, COUNT(*) AS filas FROM rol
UNION ALL SELECT 'usuario',              COUNT(*) FROM usuario
UNION ALL SELECT 'auditoria',            COUNT(*) FROM auditoria
UNION ALL SELECT 'grado',                COUNT(*) FROM grado
UNION ALL SELECT 'seccion',              COUNT(*) FROM seccion
UNION ALL SELECT 'periodo_academico',    COUNT(*) FROM periodo_academico
UNION ALL SELECT 'estudiante',           COUNT(*) FROM estudiante
UNION ALL SELECT 'apoderado',            COUNT(*) FROM apoderado
UNION ALL SELECT 'estudiante_apoderado', COUNT(*) FROM estudiante_apoderado
UNION ALL SELECT 'matricula',            COUNT(*) FROM matricula
UNION ALL SELECT 'asignacion_docente',   COUNT(*) FROM asignacion_docente
UNION ALL SELECT 'configuracion',        COUNT(*) FROM configuracion
UNION ALL SELECT 'calendario_escolar',   COUNT(*) FROM calendario_escolar
UNION ALL SELECT 'credencial',           COUNT(*) FROM credencial
UNION ALL SELECT 'registro_asistencia',  COUNT(*) FROM registro_asistencia
UNION ALL SELECT 'justificacion',        COUNT(*) FROM justificacion
UNION ALL SELECT 'alerta',               COUNT(*) FROM alerta
UNION ALL SELECT 'notificacion',         COUNT(*) FROM notificacion;
