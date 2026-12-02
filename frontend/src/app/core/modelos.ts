/** Tipos de los datos que envía y recibe la API (mismos nombres que los DTO de Java). */

export interface Sesion {
  tipo: 'PERSONAL' | 'CLIENTE';
  id: number;
  nombre: string;
  email: string;
  rol: string;
  rolEtiqueta: string;
  debeCambiarPassword: boolean;
}

export interface ErrorCampo {
  campo: string;
  mensaje: string;
}

export interface ErrorApi {
  status: number;
  tipo: string;
  mensaje: string;
  errores: ErrorCampo[];
  referencia?: string | null;
}

export interface Pagina<T> {
  contenido: T[];
  pagina: number;
  totalPaginas: number;
  totalElementos: number;
}

export interface Opcion {
  valor: string;
  etiqueta: string;
}

// ----------------------------- Cotizaciones -----------------------------

export interface CotizacionResumen {
  id: number;
  codigoCompleto: string;
  clienteNombre: string;
  fecha: string;
  estado: string;
  estadoEtiqueta: string;
  montoTotal: number;
}

export interface ClienteOpcion {
  id: number;
  nombre: string;
  documento: string;
}

export interface ConfigCotizacion {
  margenDefecto: number;
  tasaIgv: number;
  estados: Opcion[];
  clientes: ClienteOpcion[];
}

export type TipoItem = 'PRODUCTO' | 'MATERIAL' | 'MANO_OBRA';

export interface LineaResponse {
  id: number;
  nroLinea: number;
  tipoItem: TipoItem;
  tipoEtiqueta: string;
  productoId: number | null;
  proveedorNombre: string | null;
  descripcion: string;
  unidad: string;
  cantidad: number;
  costoUnitario: number | null;
  margenPct: number | null;
  precioUnitario: number;
  importe: number;
  costoActualProveedor: number | null;
}

export interface OpcionEstado {
  valor: string;
  etiqueta: string;
  requiereMotivo: boolean;
}

export interface CotizacionResponse {
  id: number;
  codigo: string;
  codigoCompleto: string;
  numeroVersion: number;
  codigoOrigen: string | null;
  origenId: number | null;
  estado: string;
  estadoEtiqueta: string;
  clienteId: number;
  clienteNombre: string;
  clienteDocumento: string;
  solicitudId: number | null;
  solicitudDescripcion: string | null;
  usuarioNombre: string;
  fecha: string;
  fechaEmision: string | null;
  fechaVencimiento: string | null;
  diasValidez: number;
  margenAplicado: number;
  tasaIgv: number;
  subtotal: number;
  igv: number;
  montoTotal: number;
  observaciones: string | null;
  motivoNoCierre: string | null;
  motivoAnulacion: string | null;
  filaVersion: number;
  editable: boolean;
  eliminable: boolean;
  permiteNuevaVersion: boolean;
  estadosSiguientes: OpcionEstado[];
  lineas: LineaResponse[];
}

export interface ProductoOpcion {
  id: number;
  nombre: string;
  proveedor: string;
  proveedorTelefono: string | null;
  unidad: string;
  precio: number;
  /** Referencial: si el proveedor lo tiene (no es stock). */
  disponibilidad: string;
  disponibilidadEtiqueta: string;
}

export interface SolicitudOpcion {
  id: number;
  etiqueta: string;
  estado: string;
}

// ----------------------------- Administración -----------------------------

export interface Rol {
  id: number;
  nombre: string;
  etiqueta: string;
}

export interface UsuarioFila {
  id: number;
  nombre: string;
  email: string;
  rolId: number;
  rol: string;
  rolEtiqueta: string;
  estado: 'ACTIVO' | 'BLOQUEADO' | 'BAJA';
  bloqueoTemporal: boolean;
  bloqueadoHasta: string | null;
  debeCambiarPassword: boolean;
  ultimoAcceso: string | null;
  esUsted: boolean;
}

export interface ClaveTemporal {
  email: string;
  temporal: string;
}

export interface Acceso {
  fecha: string;
  tipoCuenta: 'PERSONAL' | 'CLIENTE';
  email: string;
  exito: boolean;
  motivo: string | null;
  ip: string | null;
}

export interface ResumenAdmin {
  personalActivo: number;
  clientesWeb: number;
  cotizaciones: number;
  fallidos24h: number;
  accesos: Acceso[];
  cotizacionesPorEstado: { estado: string; etiqueta: string; cantidad: number }[];
}

// ----------------------------- Portal de clientes -----------------------------

export interface RegistroCliente {
  tipo: 'N' | 'J';
  nombres: string;
  apellidos: string;
  razonSocial: string;
  nombreContacto: string;
  documento: string;
  email: string;
  telefono: string;
  password: string;
  confirmar: string;
  terminos: boolean;
  sitioWeb: string;
}

export interface MiCuenta {
  nombre: string;
  contacto: string;
  empresa: boolean;
  documento: string;
  email: string;
  telefono: string | null;
  solicitudes: {
    id: number;
    codigo: string;
    fecha: string;
    categoria: string;
    descripcion: string;
    estado: string;
    etapa: string;
    requiereRespuesta: boolean;
  }[];
  cotizaciones: {
    id: number;
    codigo: string;
    fecha: string;
    vence: string | null;
    total: number;
    estado: string;
    estadoEtiqueta: string;
    solicitudId: number | null;
    requiereRespuesta: boolean;
  }[];
}

/** Cuándo y dónde puede el cliente recibir al técnico. dias: LUN..SAB o CUANTO_ANTES. */
export interface DisponibilidadCliente {
  dias: string[];
  franja: 'MANANA' | 'TARDE' | 'CUALQUIERA';
  direccion: string;
  contacto: string;
  telefono: string;
  nota: string | null;
  fecha: string | null;
}

/** Mensaje de la conversación cliente - Ventas sobre una cotización. */
export interface Comentario {
  fecha: string;
  autorTipo: 'CLIENTE' | 'PERSONAL';
  autor: string;
  mensaje: string;
  accion: 'ACEPTADA' | 'RECHAZADA' | 'EN_NEGOCIACION' | null;
  cotizacion: string;
}

/** Seguimiento de un trabajo que ve el cliente. */
export interface Seguimiento {
  solicitudId: number | null;
  solicitudCodigo: string | null;
  categoria: string | null;
  titulo: string;
  fecha: string | null;
  etapa: string;
  siguientePaso: string;
  lineaTiempo: { fecha: string; titulo: string; detalle: string | null; realizado: boolean }[];
  cotizaciones: CotizacionPortal[];
  servicios: ServicioPortal[];
  horarioAtencion: string;
  telefonoSugerido: string | null;
}

export interface CotizacionPortal {
  id: number;
  codigo: string;
  estado: string;
  estadoEtiqueta: string;
  fechaEmision: string | null;
  vence: string | null;
  vencida: boolean;
  subtotal: number;
  igv: number;
  total: number;
  observaciones: string | null;
  asesor: string;
  lineas: {
    nro: number;
    tipo: string;
    descripcion: string;
    unidad: string;
    cantidad: number;
    precioUnitario: number;
    importe: number;
  }[];
  comentarios: Comentario[];
  puedeResponder: boolean;
  puedeComentar: boolean;
  /** "Requiere visita técnica": el cliente la ve como cotización preliminar. */
  preliminar: boolean;
  /** Hay una visita técnica esperando el visto bueno del cliente. */
  visitaPorAprobar: boolean;
}

export interface ServicioPortal {
  id: number;
  tipo: 'VISITA' | 'INSTALACION';
  tipoEtiqueta: string;
  estado: string;
  estadoEtiqueta: string;
  descripcion: string | null;
  direccion: string | null;
  fechaProgramada: string | null;
  fechaEstimadaFin: string | null;
  inicioReal: string | null;
  finReal: string | null;
  tecnico: string | null;
  cotizacion: string;
  aprobadoCliente: string | null;
  disponibilidad: DisponibilidadCliente | null;
  confirmadoCliente: string | null;
  actas: Acta[];
  informe: {
    actividades: string | null;
    datosLugar: string | null;
    observaciones: string | null;
    fecha: string;
    materiales: { descripcion: string; unidad: string; cantidad: number }[];
    fotos: { id: number; nombre: string }[];
  } | null;
}

// ----------------------------- Catálogo (4.2) -----------------------------

export interface ProductoFila {
  id: number;
  nombre: string;
  marca: string | null;
  modelo: string | null;
  categoria: string;
  categoriaEtiqueta: string;
  proveedorId: number;
  proveedorNombre: string;
  proveedorContacto: string | null;
  proveedorTelefono: string | null;
  unidad: string;
  precio: number;
  disponibilidad: string;
  disponibilidadEtiqueta: string;
  conSerie: boolean;
  activo: boolean;
  fechaActualizacion: string;
}

export interface ProductoRequest {
  proveedorId: number | null;
  categoria: string;
  nombre: string;
  marca: string;
  modelo: string;
  unidad: string;
  precio: number | null;
  disponibilidad: string;
  conSerie: boolean;
}

export interface HistorialFila {
  fecha: string;
  precio: number;
  disponibilidad: string | null;
}

export interface ProveedorFila {
  id: number;
  nombre: string;
  ruc: string | null;
  contacto: string | null;
  telefono: string | null;
  activo: boolean;
  productos: number;
}

// ----------------------------- Servicios técnicos (4.3) -----------------------------

export interface ServicioFila {
  id: number;
  tipo: 'VISITA' | 'INSTALACION';
  tipoEtiqueta: string;
  estado: 'PENDIENTE' | 'PROGRAMADO' | 'EN_PROCESO' | 'FINALIZADO' | 'ANULADO';
  estadoEtiqueta: string;
  confirmado: boolean;
  cotizacionId: number;
  cotizacionCodigo: string;
  clienteNombre: string;
  tecnicoId: number | null;
  tecnicoNombre: string | null;
  inicio: string | null;
  fin: string | null;
  direccion: string | null;
  descripcion: string | null;
  /** Cuándo el cliente dio su visto bueno a la visita (null = todavía no). */
  aprobadoCliente: string | null;
  /** Cuándo el cliente confirmó la fecha programada (null = todavía no). */
  confirmadoCliente: string | null;
}

export interface MaterialInforme {
  productoId: number | null;
  descripcion: string;
  unidad: string;
  cantidad: number;
  proveedorNombre?: string | null;
  precioActual?: number | null;
}

export interface FotoInforme {
  id: number;
  nombre: string;
  fecha: string;
}

export interface InformeTecnico {
  actividades: string | null;
  datosLugar: string | null;
  observaciones: string | null;
  fechaRegistro: string;
  materiales: MaterialInforme[];
  fotos: FotoInforme[];
}

export interface ServicioDetalle {
  servicio: ServicioFila;
  clienteDocumento: string;
  clienteTelefono: string | null;
  clienteEmail: string | null;
  motivoReprogramacion: string | null;
  motivoAnulacion: string | null;
  fechaCreacion: string;
  inicioReal: string | null;
  finReal: string | null;
  filaVersion: number;
  informe: InformeTecnico | null;
  disponibilidad: DisponibilidadCliente | null;
  actas: Acta[];
}

/** Acta de retiro de equipo (AR-001): el técnico se lleva un equipo del cliente al taller. */
export interface Acta {
  id: number;
  codigo: string;
  servicioId: number;
  servicioTipo: string;
  cotizacion: string;
  clienteNombre: string;
  clienteDocumento: string;
  clienteTelefono: string | null;
  direccion: string | null;
  tecnico: string;
  productoId: number | null;
  descripcion: string;
  marca: string | null;
  modelo: string | null;
  serie: string;
  estadoFisico: string;
  accesorios: string | null;
  falla: string;
  aplicaGarantia: boolean;
  garantiaDetalle: string;
  estado: 'RETIRADO' | 'EN_TALLER' | 'EN_GARANTIA' | 'LISTO' | 'DEVUELTO';
  estadoEtiqueta: string;
  nota: string | null;
  fechaRetiro: string;
  confirmadoRetiro: string | null;
  fechaTaller: string | null;
  fechaGarantia: string | null;
  fechaListo: string | null;
  fechaDevolucion: string | null;
  observacionDevolucion: string | null;
  confirmadoDevolucion: string | null;
  siguientes: { valor: string; etiqueta: string }[];
}

export interface TecnicoFila {
  id: number;
  nombre: string;
  especialidad: string | null;
  zona: string | null;
  telefono: string | null;
  activo: boolean;
  usuarioId: number | null;
  usuarioEmail: string | null;
}

export interface Disponibilidad {
  id: number;
  nombre: string;
  especialidad: string | null;
  zona: string | null;
  libre: boolean;
  cruce: string | null;
}

export interface CuentaTecnico {
  id: number;
  nombre: string;
  email: string;
}

// ------------------------------------------------------------------ órdenes de compra

export interface OrdenCompraFila {
  id: number;
  codigo: string;
  cotizacionId: number;
  cotizacion: string;
  cliente: string;
  proveedor: string;
  estado: string;
  estadoEtiqueta: string;
  total: number;
  fechaCreacion: string;
  fechaRecepcion: string | null;
  equiposConSerie: number;
}

export interface LineaOrdenCompra {
  id: number;
  descripcion: string;
  unidad: string;
  cantidad: number;
  costoUnitario: number;
  importe: number;
  conSerie: boolean;
  seriesEsperadas: number;
  series: string[];
}

export interface OrdenCompra {
  id: number;
  codigo: string;
  cotizacionId: number;
  cotizacion: string;
  cliente: string;
  proveedor: string;
  proveedorRuc: string | null;
  proveedorContacto: string | null;
  proveedorTelefono: string | null;
  estado: string;
  estadoEtiqueta: string;
  total: number;
  comprobante: string | null;
  nota: string | null;
  fechaCreacion: string;
  fechaPedido: string | null;
  fechaRecepcion: string | null;
  lineas: LineaOrdenCompra[];
}

// ------------------------------------------------------------------ notificaciones

export interface Notificacion {
  id: number;
  tipo: string;
  titulo: string;
  detalle: string | null;
  enlace: string;
  fecha: string;
  leida: boolean;
}

export interface BandejaNotificaciones {
  noLeidas: number;
  lista: Notificacion[];
}
