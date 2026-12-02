/* =====================================================================
   TI Solutions - Servicios técnicos (4.3) y catálogo de proveedores (4.2)
   Ejecutar DESPUÉS de 03_login.sql. Se puede volver a ejecutar sin problema.

   - Cotización: nuevo estado REQUIERE_VISITA (antes de cotizar hay que medir
     el lugar, p. ej. cuántos tubos Conduit se necesitan).
   - Servicios: VISITA (antes de cotizar) o INSTALACION (cotización aceptada),
     con técnico, fechas, dirección, reprogramación y anulación con motivo.
   - Informe técnico: actividades, datos del lugar, observaciones, materiales y fotos.
   - Catálogo: marca, modelo y categoría por producto; proveedores con RUC.
   ===================================================================== */
USE tisolutions;
GO
SET QUOTED_IDENTIFIER ON;   -- necesario para el índice filtrado de técnicos
SET ANSI_NULLS ON;
GO

/* ---------- Cotización: estado "Requiere visita técnica" ---------- */
ALTER TABLE cotizacion DROP CONSTRAINT IF EXISTS ck_cot_estado;
ALTER TABLE cotizacion DROP CONSTRAINT IF EXISTS ck_cot_emision;
ALTER TABLE cotizacion ADD
    CONSTRAINT ck_cot_estado CHECK (estado IN
        ('BORRADOR','REQUIERE_VISITA','EMITIDA','EN_NEGOCIACION','ACEPTADA','RECHAZADA','SIN_RESPUESTA','ANULADA','REEMPLAZADA')),
    -- Un borrador (o uno a la espera de la visita) todavía no tiene fecha de emisión.
    -- Tampoco la tiene una anulada que nunca se emitió (por ejemplo, cerrada sin cobrar por garantía).
    CONSTRAINT ck_cot_emision CHECK (estado IN ('BORRADOR','REQUIERE_VISITA','ANULADA') OR fecha_emision IS NOT NULL);
GO

/* ---------- Técnicos: enlazados a su cuenta de usuario ---------- */
IF COL_LENGTH('tecnico', 'usuario_id') IS NULL
    ALTER TABLE tecnico ADD
        usuario_id  INT          NULL CONSTRAINT fk_tecnico_usuario REFERENCES usuario(id),
        telefono    VARCHAR(15)  NULL,
        activo      BIT          NOT NULL CONSTRAINT df_tecnico_activo DEFAULT 1;
GO
-- Una cuenta de usuario solo puede ser un técnico (permite varios NULL)
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'uq_tecnico_usuario')
    CREATE UNIQUE INDEX uq_tecnico_usuario ON tecnico(usuario_id) WHERE usuario_id IS NOT NULL;
GO

/* ---------- Servicios técnicos: tipo, dirección, seguimiento ---------- */
IF COL_LENGTH('servicio_tecnico', 'tipo') IS NULL
    ALTER TABLE servicio_tecnico ADD
        tipo              VARCHAR(12)  NOT NULL CONSTRAINT df_serv_tipo DEFAULT 'INSTALACION'
                          CONSTRAINT ck_serv_tipo CHECK (tipo IN ('VISITA','INSTALACION')),
        descripcion       VARCHAR(300) NULL,     -- qué hay que hacer o revisar
        direccion         VARCHAR(200) NULL,     -- dónde (la registra Ventas al programar)
        confirmado        BIT          NOT NULL CONSTRAINT df_serv_confirmado DEFAULT 0,
        fecha_creacion    DATETIME2(0) NOT NULL CONSTRAINT df_serv_creacion DEFAULT SYSDATETIME(),
        fecha_inicio_real DATETIME2(0) NULL,
        fecha_fin_real    DATETIME2(0) NULL,
        motivo_anulacion  VARCHAR(300) NULL,
        fila_version      INT          NOT NULL CONSTRAINT df_serv_version DEFAULT 0;
GO
ALTER TABLE servicio_tecnico DROP CONSTRAINT IF EXISTS ck_serv_fechas;
ALTER TABLE servicio_tecnico ADD CONSTRAINT ck_serv_fechas
    CHECK (fecha_estimada_fin IS NULL OR fecha_programada IS NULL OR fecha_estimada_fin > fecha_programada);
ALTER TABLE servicio_tecnico DROP CONSTRAINT IF EXISTS ck_serv_programado;
ALTER TABLE servicio_tecnico ADD CONSTRAINT ck_serv_programado
    CHECK (estado IN ('PENDIENTE','ANULADO') OR (tecnico_id IS NOT NULL AND fecha_programada IS NOT NULL));
GO
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'ix_serv_tecnico_fecha')
    CREATE INDEX ix_serv_tecnico_fecha ON servicio_tecnico(tecnico_id, fecha_programada);
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'ix_serv_cotizacion')
    CREATE INDEX ix_serv_cotizacion ON servicio_tecnico(cotizacion_id);
GO

/* ---------- Informe técnico (uno por servicio) ---------- */
DROP TABLE IF EXISTS informe_foto;
DROP TABLE IF EXISTS informe_material;
DROP TABLE IF EXISTS informe_tecnico;
CREATE TABLE informe_tecnico (
    id               INT IDENTITY(1,1) CONSTRAINT pk_informe_tecnico PRIMARY KEY,
    servicio_id      INT            NOT NULL CONSTRAINT fk_informe_servicio REFERENCES servicio_tecnico(id)
                                    CONSTRAINT uq_informe_servicio UNIQUE,
    actividades      VARCHAR(1000)  NULL,
    datos_lugar      VARCHAR(1000)  NULL,   -- medidas, recorridos, altura, tipo de pared...
    observaciones    VARCHAR(1000)  NULL,
    fecha_registro   DATETIME2(0)   NOT NULL CONSTRAINT df_informe_fecha DEFAULT SYSDATETIME()
);

CREATE TABLE informe_material (
    id           INT IDENTITY(1,1) CONSTRAINT pk_informe_material PRIMARY KEY,
    informe_id   INT            NOT NULL CONSTRAINT fk_imat_informe REFERENCES informe_tecnico(id) ON DELETE CASCADE,
    producto_id  INT            NULL     CONSTRAINT fk_imat_producto REFERENCES producto(id),
    descripcion  VARCHAR(150)   NOT NULL,
    unidad       VARCHAR(10)    NOT NULL,
    cantidad     DECIMAL(10,2)  NOT NULL CONSTRAINT ck_imat_cantidad CHECK (cantidad > 0)
);

CREATE TABLE informe_foto (
    id               INT IDENTITY(1,1) CONSTRAINT pk_informe_foto PRIMARY KEY,
    informe_id       INT           NOT NULL CONSTRAINT fk_ifoto_informe REFERENCES informe_tecnico(id) ON DELETE CASCADE,
    archivo          VARCHAR(80)   NOT NULL CONSTRAINT uq_ifoto_archivo UNIQUE,  -- nombre aleatorio en disco
    nombre_original  VARCHAR(150)  NOT NULL,
    tipo_mime        VARCHAR(30)   NOT NULL CONSTRAINT ck_ifoto_tipo CHECK (tipo_mime IN ('image/jpeg','image/png','image/webp')),
    tamano_bytes     INT           NOT NULL,
    fecha            DATETIME2(0)  NOT NULL CONSTRAINT df_ifoto_fecha DEFAULT SYSDATETIME()
);
GO

/* ---------- Catálogo: proveedores ---------- */
IF COL_LENGTH('proveedor', 'ruc') IS NULL
    ALTER TABLE proveedor ADD
        ruc       VARCHAR(11)  NULL,
        telefono  VARCHAR(15)  NULL,
        activo    BIT          NOT NULL CONSTRAINT df_proveedor_activo DEFAULT 1;
GO

/* ---------- Catálogo: productos con marca, modelo y categoría ---------- */
IF COL_LENGTH('producto', 'categoria') IS NULL
    ALTER TABLE producto ADD
        categoria  VARCHAR(20)  NOT NULL CONSTRAINT df_producto_categoria DEFAULT 'ACCESORIOS'
                   CONSTRAINT ck_producto_categoria CHECK (categoria IN
                   ('CCTV','REDES','CABLEADO','CANALIZACION','CERCO','INCENDIO','INTRUSION','ENERGIA','ACCESORIOS')),
        marca      VARCHAR(60)  NULL,
        modelo     VARCHAR(60)  NULL;
GO

UPDATE proveedor SET ruc = '20100000001', telefono = '014001000' WHERE nombre = 'SEGO' AND ruc IS NULL;
UPDATE proveedor SET ruc = '20100000002', telefono = '014002000' WHERE nombre = 'DIGICORP' AND ruc IS NULL;
IF NOT EXISTS (SELECT 1 FROM proveedor WHERE nombre = 'ELECTROANDES')
    INSERT INTO proveedor (nombre, contacto, ruc, telefono) VALUES ('ELECTROANDES', 'ventas@electroandes.pe', '20100000003', '014003000');
GO

-- Productos que ya existían: completar categoría, marca y modelo
UPDATE producto SET categoria = 'CCTV',     marca = 'Hikvision', modelo = 'DS-2CE56D0T-IRF' WHERE nombre = 'Cámara domo 2MP Hikvision';
UPDATE producto SET categoria = 'CCTV',     marca = 'Hikvision', modelo = 'iDS-7208HQHI-M1' WHERE nombre = 'DVR 8 canales 1080p';
UPDATE producto SET categoria = 'CABLEADO', marca = 'Dixon',     modelo = 'Cat6 UTP 23AWG'  WHERE nombre = 'Cable UTP Cat6 (metro)';
UPDATE producto SET categoria = 'CCTV',     marca = 'Seagate',   modelo = 'SkyHawk 2TB'     WHERE nombre = 'Disco duro 2TB videovigilancia';
UPDATE producto SET categoria = 'CERCO',    marca = 'Hagroy',    modelo = 'HG-10K'          WHERE nombre = 'Energizador cerco eléctrico 10 km';
UPDATE producto SET categoria = 'REDES',    marca = 'TP-Link',   modelo = 'EAP650'          WHERE nombre = 'Access point WiFi 6 doble banda';
GO

/* Catálogo ampliado (precios referenciales con IGV). Solo se insertan los que no existen. */
DECLARE @sego INT = (SELECT id FROM proveedor WHERE nombre = 'SEGO');
DECLARE @digi INT = (SELECT id FROM proveedor WHERE nombre = 'DIGICORP');
DECLARE @elec INT = (SELECT id FROM proveedor WHERE nombre = 'ELECTROANDES');

DECLARE @nuevos TABLE (prov INT, categoria VARCHAR(20), nombre VARCHAR(150), marca VARCHAR(60), modelo VARCHAR(60),
                       unidad VARCHAR(10), precio DECIMAL(12,2), stock INT);
INSERT INTO @nuevos VALUES
 -- CCTV
 (@sego, 'CCTV', 'Cámara bullet 4MP IP exterior',           'Hikvision', 'DS-2CD1043G2-I',   'UND', 245.00,  18),
 (@sego, 'CCTV', 'Cámara domo 4MP IP con audio',            'Dahua',     'IPC-HDW1431T-A',   'UND', 230.00,  12),
 (@sego, 'CCTV', 'Cámara PTZ 2MP 25x',                       'Hikvision', 'DS-2DE4225IW-DE',  'UND', 1890.00,  2),
 (@sego, 'CCTV', 'NVR 8 canales PoE 4K',                     'Hikvision', 'DS-7608NI-Q1/8P',  'UND', 820.00,   5),
 (@sego, 'CCTV', 'NVR 16 canales 4K',                        'Dahua',     'NVR4216-4KS2/L',   'UND', 960.00,   3),
 (@digi, 'CCTV', 'Disco duro 4TB videovigilancia',           'Western Digital', 'WD Purple 4TB', 'UND', 420.00, 8),
 (@sego, 'CCTV', 'Balun de video HD (par)',                  'Epcom',     'TT-101-PLUS',      'PAR',  18.00, 60),
 (@sego, 'CCTV', 'Fuente centralizada 12V 10A 9 salidas',    'Epcom',     'PL-12DC-9CH',      'UND',  95.00, 10),
 -- REDES
 (@digi, 'REDES', 'Switch PoE 8 puertos gigabit',            'TP-Link',   'TL-SG1210P',       'UND', 310.00,   9),
 (@digi, 'REDES', 'Switch 24 puertos gigabit administrable', 'TP-Link',   'TL-SG3428',        'UND', 890.00,   4),
 (@digi, 'REDES', 'Router WiFi 6 empresarial',               'MikroTik',  'hAP ax2',          'UND', 520.00,   6),
 (@digi, 'REDES', 'Gabinete de pared 9RU',                   'Dixon',     'GP-9U',            'UND', 380.00,   5),
 (@digi, 'REDES', 'Patch panel 24 puertos Cat6',             'Dixon',     'PP-24C6',          'UND', 145.00,   7),
 -- CABLEADO
 (@digi, 'CABLEADO', 'Cable coaxial RG59 + alimentación (metro)', 'Dixon', 'RG59-2C',        'M',     1.80, 1200),
 (@digi, 'CABLEADO', 'Cable UTP Cat6 exterior (metro)',      'Dixon',     'Cat6 FTP EXT',     'M',     3.20,  800),
 (@digi, 'CABLEADO', 'Conector RJ45 Cat6 (bolsa x100)',      'Dixon',     'RJ45-C6-100',      'BOL',  65.00,  15),
 (@elec, 'CABLEADO', 'Cable vulcanizado 2x14 AWG (metro)',   'Indeco',    'NLT 2x14',         'M',     4.10,  500),
 (@elec, 'CABLEADO', 'Cable THW 14 AWG (metro)',             'Indeco',    'THW-90 14',        'M',     1.40, 1000),
 -- CANALIZACION
 (@elec, 'CANALIZACION', 'Tubo Conduit EMT 3/4" x 3 m',      'Pavco',     'EMT-3/4',          'UND',  14.50, 300),
 (@elec, 'CANALIZACION', 'Tubo Conduit EMT 1" x 3 m',        'Pavco',     'EMT-1',            'UND',  21.90, 150),
 (@elec, 'CANALIZACION', 'Curva Conduit EMT 3/4" 90°',       'Pavco',     'CUR-EMT-3/4',      'UND',   4.80, 200),
 (@elec, 'CANALIZACION', 'Unión Conduit EMT 3/4"',           'Pavco',     'UNI-EMT-3/4',      'UND',   1.90, 400),
 (@elec, 'CANALIZACION', 'Conector Conduit EMT 3/4"',        'Pavco',     'CON-EMT-3/4',      'UND',   1.70, 400),
 (@elec, 'CANALIZACION', 'Abrazadera Conduit 3/4" (bolsa x50)', 'Genérico', 'ABR-3/4-50',     'BOL',  22.00,  30),
 (@elec, 'CANALIZACION', 'Caja de paso metálica 4x4"',       'Genérico',  'CP-4X4',           'UND',   6.50, 120),
 (@elec, 'CANALIZACION', 'Canaleta PVC 20x12 mm x 2 m',      'Dexson',    'DXN-1010',         'UND',   5.90, 250),
 (@elec, 'CANALIZACION', 'Tubo corrugado 3/4" (metro)',      'Pavco',     'CORR-3/4',         'M',     1.30, 600),
 -- CERCO
 (@sego, 'CERCO', 'Aislador para cerco eléctrico (bolsa x100)', 'Hagroy', 'AIS-100',          'BOL',  48.00,  20),
 (@sego, 'CERCO', 'Alambre de acero para cerco 1.6 mm (rollo 500 m)', 'Hagroy', 'ALA-16-500','ROL', 165.00,  12),
 (@sego, 'CERCO', 'Letrero de advertencia cerco eléctrico',  'Genérico',  'LET-CE',           'UND',   8.00, 100),
 (@sego, 'CERCO', 'Batería 12V 7Ah',                         'Ultracell', 'UL7-12',           'UND',  48.00,  25),
 -- INCENDIO / DACI
 (@sego, 'INCENDIO', 'Panel de detección de incendios 4 zonas', 'Bosch',  'FPA-1000',         'UND', 1450.00,  2),
 (@sego, 'INCENDIO', 'Detector de humo fotoeléctrico convencional', 'System Sensor', '2151', 'UND',  78.00, 40),
 (@sego, 'INCENDIO', 'Estación manual de alarma',            'System Sensor', 'BG-12',        'UND', 120.00,  15),
 (@sego, 'INCENDIO', 'Sirena con estrobo',                   'System Sensor', 'P2R',          'UND', 145.00,  15),
 -- INTRUSION
 (@sego, 'INTRUSION', 'Panel de alarma 8 zonas',             'DSC',       'PC1616',           'UND', 360.00,   6),
 (@sego, 'INTRUSION', 'Sensor de movimiento PIR',            'DSC',       'LC-100-PI',        'UND',  55.00,  50),
 (@sego, 'INTRUSION', 'Contacto magnético para puerta',      'DSC',       'DC-1025',          'UND',  12.00,  80),
 (@sego, 'INTRUSION', 'Teclado LCD para alarma',             'DSC',       'PK5500',           'UND', 290.00,   5),
 -- ENERGIA
 (@digi, 'ENERGIA', 'UPS 1 kVA interactivo',                 'APC',       'BX1000M',          'UND', 480.00,   7),
 (@elec, 'ENERGIA', 'Interruptor termomagnético 2x16 A',     'Schneider', 'EZ9F34216',        'UND',  32.00,  40),
 -- PUNTOS DE RED (cableado estructurado): face plate + jack + caja -> cable UTP Cat6 -> patch panel -> patch cords
 -- En la pared (el punto de red en sí)
 (@digi, 'CABLEADO',     'Kit punto de red Cat6 (jack + face plate + caja)', 'Dixon',  'KIT-PR-C6',   'UND',  18.00, 80),
 (@digi, 'CABLEADO',     'Jack RJ45 Cat6 keystone para punto de red',   'Dixon',    'JK-C6',        'UND',   9.50, 200),
 (@digi, 'CABLEADO',     'Face plate 1 puerto para punto de red',       'Dixon',    'FP-1P',        'UND',   4.50, 150),
 (@digi, 'CABLEADO',     'Face plate 2 puertos para punto de red',      'Dixon',    'FP-2P',        'UND',   5.50, 150),
 (@elec, 'CANALIZACION', 'Caja sobrepuesta para punto de red',          'Dexson',   'CS-PR',        'UND',   3.80, 200),
 (@elec, 'CANALIZACION', 'Caja rectangular empotrada para punto de red','Pavco',    'CR-PR',        'UND',   2.20, 200),
 -- Recorrido del cable
 (@digi, 'CABLEADO',     'Cable UTP Cat6 caja de 305 m',                'Dixon',    'Cat6 UTP 305', 'CAJ', 680.00, 12),
 (@elec, 'CANALIZACION', 'Canaleta PVC 40x25 mm x 2 m',                 'Dexson',   'DXN-1040',     'UND',  12.50, 120),
 (@elec, 'CANALIZACION', 'Accesorios de canaleta 20x12 (ángulos y uniones, bolsa x10)', 'Dexson', 'DXN-ACC-10', 'BOL', 9.00, 60),
 -- En el gabinete
 (@digi, 'CABLEADO',     'Patch cord Cat6 1 m',                         'Dixon',    'PC-C6-1M',     'UND',   9.00, 150),
 (@digi, 'CABLEADO',     'Patch cord Cat6 3 m',                         'Dixon',    'PC-C6-3M',     'UND',  14.00, 120),
 (@digi, 'REDES',        'Organizador horizontal de cables 1RU',        'Dixon',    'OH-1U',        'UND',  45.00, 20),
 (@digi, 'CABLEADO',     'Capuchón para conector RJ45 (bolsa x100)',    'Dixon',    'CAP-RJ45-100', 'BOL',  18.00, 30),
 -- Accesorios de instalación
 (@elec, 'ACCESORIOS',   'Cintillos plásticos 20 cm (bolsa x100)',      'Genérico', 'CIN-20-100',   'BOL',   8.00, 80),
 (@digi, 'ACCESORIOS',   'Velcro organizador de cables (rollo 3 m)',    'Genérico', 'VEL-3M',       'ROL',  15.00, 40),
 (@elec, 'ACCESORIOS',   'Tarugos y tornillos 1/4" (bolsa x100)',       'Genérico', 'TAR-14-100',   'BOL',  10.00, 60),
 (@digi, 'ACCESORIOS',   'Etiquetas para identificar puntos de red (paquete x50)', 'Brady', 'ETQ-PR-50', 'PAQ', 12.00, 40);

INSERT INTO producto (proveedor_id, categoria, nombre, marca, modelo, unidad, precio, stock)
SELECT n.prov, n.categoria, n.nombre, n.marca, n.modelo, n.unidad, n.precio, n.stock
FROM @nuevos n
WHERE NOT EXISTS (SELECT 1 FROM producto p WHERE p.nombre = n.nombre);

-- Primer registro del historial de precios para los productos nuevos
INSERT INTO producto_precio_historial (producto_id, precio, stock)
SELECT p.id, p.precio, p.stock FROM producto p
WHERE NOT EXISTS (SELECT 1 FROM producto_precio_historial h WHERE h.producto_id = p.id);
GO
