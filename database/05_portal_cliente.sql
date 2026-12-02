/* =====================================================================
   TI Solutions - Respuesta del cliente y seguimiento de sus trabajos
   Ejecutar DESPUÉS de 04_tecnicos_catalogo.sql. Se puede volver a ejecutar.

   - El cliente, desde "Mi cuenta", puede aceptar o rechazar una cotización
     emitida, o enviar comentarios (pedir cambios = negociación).
   - Ventas responde en la misma conversación desde la intranet.
   - La conversación se guarda por cotización; al mostrarla se juntan todas
     las versiones del mismo código (C-00001, C-00001 v2...).
   ===================================================================== */
USE tisolutions;
GO

IF OBJECT_ID('cotizacion_comentario') IS NULL
BEGIN
    CREATE TABLE cotizacion_comentario (
        id             INT IDENTITY(1,1) CONSTRAINT pk_cotizacion_comentario PRIMARY KEY,
        cotizacion_id  INT          NOT NULL CONSTRAINT fk_ccom_cotizacion REFERENCES cotizacion(id) ON DELETE CASCADE,
        autor_tipo     VARCHAR(10)  NOT NULL CONSTRAINT ck_ccom_autor CHECK (autor_tipo IN ('CLIENTE','PERSONAL')),
        autor_nombre   VARCHAR(100) NOT NULL,
        usuario_id     INT          NULL CONSTRAINT fk_ccom_usuario REFERENCES usuario(id),   -- si escribió el personal
        mensaje        VARCHAR(500) NOT NULL CONSTRAINT ck_ccom_mensaje CHECK (LEN(LTRIM(RTRIM(mensaje))) > 0),
        -- Decisión del cliente que acompañó al mensaje (NULL = solo comentario)
        accion         VARCHAR(15)  NULL CONSTRAINT ck_ccom_accion CHECK (accion IN ('ACEPTADA','RECHAZADA','EN_NEGOCIACION')),
        fecha          DATETIME2(0) NOT NULL CONSTRAINT df_ccom_fecha DEFAULT SYSDATETIME()
    );
    CREATE INDEX ix_ccom_cotizacion ON cotizacion_comentario(cotizacion_id, fecha);
END
GO

/* ---------- Visto bueno del cliente para la visita técnica ----------
   Cuando una cotización "Requiere visita técnica", el cliente la ve como
   cotización preliminar y aprueba la visita desde su cuenta. */
IF COL_LENGTH('servicio_tecnico', 'aprobado_cliente') IS NULL
    ALTER TABLE servicio_tecnico ADD aprobado_cliente DATETIME2(0) NULL;
GO

/* ---------- Agenda: disponibilidad del cliente y confirmación de la fecha ----------
   Al aceptar la cotización (o aprobar la visita) el cliente indica qué días y en
   qué franja puede recibir al técnico, la dirección y quién lo recibe.
   Cuando Ventas programa, el cliente confirma la fecha desde su cuenta. */
IF COL_LENGTH('servicio_tecnico', 'disp_dias') IS NULL
    ALTER TABLE servicio_tecnico ADD
        disp_dias           VARCHAR(40)  NULL,   -- LUN,MAR,...,SAB o CUANTO_ANTES
        disp_franja         VARCHAR(12)  NULL CONSTRAINT ck_serv_disp_franja CHECK (disp_franja IN ('MANANA','TARDE','CUALQUIERA')),
        contacto_lugar      VARCHAR(100) NULL,   -- quién recibe al técnico
        telefono_lugar      VARCHAR(15)  NULL,
        nota_cliente        VARCHAR(300) NULL,   -- referencias, indicaciones de acceso...
        disp_fecha          DATETIME2(0) NULL,   -- cuándo la registró el cliente
        confirmado_cliente  DATETIME2(0) NULL;   -- el cliente confirmó la fecha programada
GO

/* ---------- Tipo de servicio que pide el cliente ----------
   Los 3 servicios de la web de la empresa: Instalación, Mantenimiento y
   Soporte técnico. El cliente lo elige al enviar su solicitud. */
IF COL_LENGTH('solicitud', 'categoria') IS NULL
    ALTER TABLE solicitud ADD
        categoria VARCHAR(20) NOT NULL CONSTRAINT df_solicitud_categoria DEFAULT 'INSTALACION'
                  CONSTRAINT ck_solicitud_categoria CHECK (categoria IN ('INSTALACION','MANTENIMIENTO','SOPORTE_TECNICO'));
GO

/* ---------- Numeración sin saltos ----------
   - Las cotizaciones C-00001, C-00002... las numera la aplicación (mayor número + 1),
     ya no la SEQUENCE (que guardaba números en caché y saltaba de C-00012 a C-00052).
   - Los IDENTITY (solicitudes, órdenes) tampoco saltan de 1000 en 1000 al reiniciar SQL Server. */
DROP SEQUENCE IF EXISTS seq_cotizacion;
ALTER DATABASE SCOPED CONFIGURATION SET IDENTITY_CACHE = OFF;
GO

/* ---------- Limpieza: lo que ya no usa la aplicación ----------
   - contacto: tabla de una versión anterior, sin datos ni código que la use.
   - solicitud.usuario_id: nunca se llenó (las solicitudes las registra el cliente desde la web). */
DROP TABLE IF EXISTS contacto;
IF COL_LENGTH('solicitud', 'usuario_id') IS NOT NULL
BEGIN
    IF OBJECT_ID('fk_solicitud_usuario') IS NOT NULL ALTER TABLE solicitud DROP CONSTRAINT fk_solicitud_usuario;
    ALTER TABLE solicitud DROP COLUMN usuario_id;
END
GO

/* ---------- Acta de retiro de equipo (AR-001, AR-002...) ----------
   Cuando el técnico se lleva un equipo del cliente (cámara, grabador...) al taller,
   registra en su orden: qué equipo, serie, estado, accesorios y la falla.
   - El cliente confirma la entrega desde su cuenta y puede imprimir el acta o guardarla en PDF.
   - Ventas o el administrador siguen el equipo: en taller -> en garantía (solo si aplica)
     -> listo para devolver -> devuelto. El cliente confirma también la devolución.
   - Garantía: aplica si el equipo fue vendido e instalado por la empresa a ese cliente
     y no pasaron más de app.garantia.meses desde la instalación (se evalúa al retirarlo). */
IF OBJECT_ID('acta_equipo') IS NULL
BEGIN
    CREATE TABLE acta_equipo (
        id                     INT IDENTITY(1,1) CONSTRAINT pk_acta_equipo PRIMARY KEY,
        servicio_id            INT          NOT NULL CONSTRAINT fk_acta_servicio REFERENCES servicio_tecnico(id),
        tecnico_id             INT          NOT NULL CONSTRAINT fk_acta_tecnico  REFERENCES tecnico(id),   -- quién lo retiró
        producto_id            INT          NULL     CONSTRAINT fk_acta_producto REFERENCES producto(id),  -- si es del catálogo
        descripcion            VARCHAR(150) NOT NULL,
        marca                  VARCHAR(60)  NULL,
        modelo                 VARCHAR(60)  NULL,
        serie                  VARCHAR(60)  NOT NULL,
        estado_fisico          VARCHAR(300) NOT NULL,   -- cómo se recibe (golpes, rayones, enciende o no)
        accesorios             VARCHAR(200) NULL,       -- soporte, fuente, cables...
        falla                  VARCHAR(300) NOT NULL,   -- qué problema tiene
        aplica_garantia        BIT          NOT NULL,
        garantia_detalle       VARCHAR(200) NOT NULL,   -- por qué aplica o no
        estado                 VARCHAR(12)  NOT NULL CONSTRAINT df_acta_estado DEFAULT 'RETIRADO'
                               CONSTRAINT ck_acta_estado CHECK (estado IN ('RETIRADO','EN_TALLER','EN_GARANTIA','LISTO','DEVUELTO')),
        nota                   VARCHAR(300) NULL,       -- último avance (a qué proveedor se envió, qué se reparó...)
        fecha_retiro           DATETIME2(0) NOT NULL CONSTRAINT df_acta_fecha DEFAULT SYSDATETIME(),
        confirmado_retiro      DATETIME2(0) NULL,       -- el cliente confirmó que entregó el equipo así
        fecha_taller           DATETIME2(0) NULL,
        fecha_garantia         DATETIME2(0) NULL,
        fecha_listo            DATETIME2(0) NULL,
        fecha_devolucion       DATETIME2(0) NULL,
        observacion_devolucion VARCHAR(300) NULL,
        confirmado_devolucion  DATETIME2(0) NULL,       -- el cliente confirmó que recibió su equipo
        CONSTRAINT ck_acta_garantia CHECK (fecha_garantia IS NULL OR aplica_garantia = 1),
        CONSTRAINT ck_acta_devuelto CHECK (estado <> 'DEVUELTO' OR fecha_devolucion IS NOT NULL)
    );
    CREATE INDEX ix_acta_servicio ON acta_equipo(servicio_id);
END
GO

/* ---------- Inventario referencial: disponibilidad en lugar de stock ----------
   TI Solutions es una empresa pequeña sin almacén propio: no lleva stock.
   El catálogo solo indica si el proveedor TIENE el producto (dato referencial,
   para saber a quién consultar). La compra real se hace con una orden de compra
   recién cuando el cliente acepta la cotización.
   - DISPONIBLE: el proveedor lo tiene.  CONSULTAR: hay que preguntarle.  NO_DISPONIBLE: no lo tiene.
   - con_serie = 1: equipo con número de serie (cámaras, grabadores...) que se registra
     al recibir la compra y sirve para la garantía. Cables, canaletas, tarugos: 0. */
IF COL_LENGTH('producto', 'disponibilidad') IS NULL
    ALTER TABLE producto ADD
        disponibilidad VARCHAR(15) NOT NULL CONSTRAINT df_producto_disp DEFAULT 'CONSULTAR'
                       CONSTRAINT ck_producto_disp CHECK (disponibilidad IN ('DISPONIBLE','CONSULTAR','NO_DISPONIBLE')),
        con_serie      BIT         NOT NULL CONSTRAINT df_producto_con_serie DEFAULT 0;
GO
IF COL_LENGTH('producto', 'stock') IS NOT NULL
BEGIN
    -- El stock que había pasa a ser disponibilidad; los equipos (UND) de estas categorías llevan serie
    EXEC('UPDATE producto SET disponibilidad = CASE WHEN stock > 0 THEN ''DISPONIBLE'' ELSE ''NO_DISPONIBLE'' END,
                              con_serie = CASE WHEN unidad = ''UND'' AND categoria IN (''CCTV'',''REDES'',''CERCO'',''INCENDIO'',''INTRUSION'',''ENERGIA'')
                                                AND nombre NOT LIKE ''%organizador%'' AND nombre NOT LIKE ''%patch panel%''
                                                AND nombre NOT LIKE ''%gabinete%'' AND nombre NOT LIKE ''%conector%''
                                                AND nombre NOT LIKE ''%letrero%'' AND nombre NOT LIKE ''%interruptor%''
                                                AND nombre NOT LIKE ''%contacto magn%'' AND nombre NOT LIKE ''Bater%'' THEN 1 ELSE 0 END');
    ALTER TABLE producto DROP CONSTRAINT ck_producto_stock;
    ALTER TABLE producto DROP COLUMN stock;
END
GO
IF COL_LENGTH('producto_precio_historial', 'disponibilidad') IS NULL
    ALTER TABLE producto_precio_historial ADD disponibilidad VARCHAR(15) NULL;
GO
IF COL_LENGTH('producto_precio_historial', 'stock') IS NOT NULL
BEGIN
    EXEC('UPDATE producto_precio_historial SET disponibilidad = CASE WHEN stock > 0 THEN ''DISPONIBLE'' ELSE ''NO_DISPONIBLE'' END');
    ALTER TABLE producto_precio_historial DROP COLUMN stock;
END
GO

/* ---------- Orden de compra al proveedor (OC-001, OC-002...) ----------
   Al ACEPTAR la cotización se genera una orden de compra por cada proveedor, con los
   productos y materiales de la cotización (la mano de obra no se compra).
   PENDIENTE -> PEDIDA (se hizo el pedido al proveedor) -> RECIBIDA (llegaron los equipos).
   Al recibirla se anotan los números de serie de los equipos: con ellos se sabe después
   a qué proveedor reclamar la garantía. Si la cotización se anula, sus órdenes no recibidas se anulan. */
IF OBJECT_ID('orden_compra') IS NULL
BEGIN
    CREATE TABLE orden_compra (
        id               INT IDENTITY(1,1) CONSTRAINT pk_orden_compra PRIMARY KEY,
        cotizacion_id    INT           NOT NULL CONSTRAINT fk_oc_cotizacion REFERENCES cotizacion(id),
        proveedor_id     INT           NOT NULL CONSTRAINT fk_oc_proveedor  REFERENCES proveedor(id),
        estado           VARCHAR(10)   NOT NULL CONSTRAINT df_oc_estado DEFAULT 'PENDIENTE'
                         CONSTRAINT ck_oc_estado CHECK (estado IN ('PENDIENTE','PEDIDA','RECIBIDA','ANULADA')),
        total            DECIMAL(12,2) NOT NULL,          -- costo del proveedor, IGV incluido
        comprobante      VARCHAR(30)   NULL,              -- factura o guía del proveedor
        nota             VARCHAR(300)  NULL,
        fecha_creacion   DATETIME2(0)  NOT NULL CONSTRAINT df_oc_fecha DEFAULT SYSDATETIME(),
        fecha_pedido     DATETIME2(0)  NULL,
        fecha_recepcion  DATETIME2(0)  NULL,
        CONSTRAINT ck_oc_recibida CHECK (estado <> 'RECIBIDA' OR fecha_recepcion IS NOT NULL)
    );
    CREATE INDEX ix_oc_cotizacion ON orden_compra(cotizacion_id);

    CREATE TABLE orden_compra_detalle (
        id               INT IDENTITY(1,1) CONSTRAINT pk_orden_compra_detalle PRIMARY KEY,
        orden_id         INT           NOT NULL CONSTRAINT fk_ocd_orden    REFERENCES orden_compra(id) ON DELETE CASCADE,
        producto_id      INT           NOT NULL CONSTRAINT fk_ocd_producto REFERENCES producto(id),
        descripcion      VARCHAR(200)  NOT NULL,
        unidad           VARCHAR(10)   NOT NULL,
        cantidad         DECIMAL(12,2) NOT NULL CONSTRAINT ck_ocd_cantidad CHECK (cantidad > 0),
        costo_unitario   DECIMAL(12,2) NOT NULL,
        con_serie        BIT           NOT NULL           -- copiado del producto al generar la orden
    );

    -- Un registro por cada equipo recibido
    CREATE TABLE equipo_serie (
        id               INT IDENTITY(1,1) CONSTRAINT pk_equipo_serie PRIMARY KEY,
        detalle_id       INT           NOT NULL CONSTRAINT fk_serie_detalle  REFERENCES orden_compra_detalle(id) ON DELETE CASCADE,
        producto_id      INT           NOT NULL CONSTRAINT fk_serie_producto REFERENCES producto(id),
        serie            VARCHAR(60)   NOT NULL,
        CONSTRAINT uq_serie_producto UNIQUE (producto_id, serie)
    );
    CREATE INDEX ix_serie_serie ON equipo_serie(serie);
END
GO

/* ---------- Notificaciones para Ventas y el administrador ----------
   Avisos de lo que hacen los clientes y técnicos: comentarios, aceptaciones, rechazos,
   visitas aprobadas, fechas confirmadas, solicitudes nuevas, informes terminados...
   Las ven todos los usuarios de Ventas y el administrador; cada uno marca las suyas como leídas. */
IF OBJECT_ID('notificacion') IS NULL
BEGIN
    CREATE TABLE notificacion (
        id       INT IDENTITY(1,1) CONSTRAINT pk_notificacion PRIMARY KEY,
        tipo     VARCHAR(20)  NOT NULL,      -- COMENTARIO, ACEPTADA, RECHAZADA, VISITA, FECHA, SOLICITUD, INFORME, EQUIPO, COMPRA
        titulo   VARCHAR(100) NOT NULL,
        detalle  VARCHAR(300) NULL,
        enlace   VARCHAR(100) NOT NULL,      -- pantalla de la intranet a la que lleva
        fecha    DATETIME2(0) NOT NULL CONSTRAINT df_notif_fecha DEFAULT SYSDATETIME()
    );
    CREATE INDEX ix_notif_fecha ON notificacion(fecha DESC);

    CREATE TABLE notificacion_leida (
        notificacion_id INT NOT NULL CONSTRAINT fk_nleida_notif   REFERENCES notificacion(id) ON DELETE CASCADE,
        usuario_id      INT NOT NULL CONSTRAINT fk_nleida_usuario REFERENCES usuario(id),
        fecha           DATETIME2(0) NOT NULL CONSTRAINT df_nleida_fecha DEFAULT SYSDATETIME(),
        CONSTRAINT pk_notificacion_leida PRIMARY KEY (notificacion_id, usuario_id)
    );
END
GO

/* ---------- Estado de la solicitud según su cotización ----------
   La solicitud avanza sola (la aplicación lo hace en EstadoSolicitudService):
     NUEVA        sin cotización
     EN_ATENCION  cotización en borrador o esperando visita técnica
     COTIZADA     cotización emitida, en negociación o sin respuesta
     ATENDIDA     el cliente aceptó (trabajo por hacer o en curso)
     CERRADA      trabajo terminado, o cotización rechazada o anulada
   Al crear una cotización solo se ofrecen las solicitudes NUEVA o EN_ATENCION.
   Esto corrige las solicitudes que ya existían (antes casi no cambiaban de estado). */
UPDATE s SET estado =
    CASE
        WHEN EXISTS (SELECT 1 FROM cotizacion c JOIN servicio_tecnico st ON st.cotizacion_id = c.id
                     WHERE c.solicitud_id = s.id AND c.estado = 'ACEPTADA'
                       AND st.tipo = 'INSTALACION' AND st.estado = 'FINALIZADO')              THEN 'CERRADA'
        WHEN EXISTS (SELECT 1 FROM cotizacion c WHERE c.solicitud_id = s.id AND c.estado = 'ACEPTADA') THEN 'ATENDIDA'
        WHEN EXISTS (SELECT 1 FROM cotizacion c WHERE c.solicitud_id = s.id
                     AND c.estado IN ('EMITIDA','EN_NEGOCIACION','SIN_RESPUESTA'))            THEN 'COTIZADA'
        WHEN EXISTS (SELECT 1 FROM cotizacion c WHERE c.solicitud_id = s.id
                     AND c.estado IN ('BORRADOR','REQUIERE_VISITA'))                          THEN 'EN_ATENCION'
        WHEN EXISTS (SELECT 1 FROM cotizacion c WHERE c.solicitud_id = s.id
                     AND c.estado IN ('RECHAZADA','ANULADA'))                                 THEN 'CERRADA'
        ELSE 'NUEVA'
    END
FROM solicitud s;
GO
