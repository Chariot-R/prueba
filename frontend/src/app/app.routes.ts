import { Routes } from '@angular/router';
import {
  avisarCambiosPendientes,
  invitadoCliente,
  invitadoPersonal,
  soloCliente,
  soloPersonal,
} from './core/guardias';

/**
 * Dos zonas separadas:
 *  - Portal de clientes: /login, /registro, /mi-cuenta
 *  - Intranet del personal: /intranet/...
 */
export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'login' },

  // ----------------------------- Clientes -----------------------------
  {
    path: 'login',
    canActivate: [invitadoCliente],
    title: 'Iniciar sesión · TI Solutions',
    loadComponent: () => import('./acceso/login-cliente').then((m) => m.LoginCliente),
  },
  {
    path: 'registro',
    canActivate: [invitadoCliente],
    title: 'Crear cuenta · TI Solutions',
    loadComponent: () => import('./acceso/registro').then((m) => m.Registro),
  },
  {
    path: 'terminos',
    title: 'Términos y condiciones · TI Solutions',
    loadComponent: () => import('./acceso/terminos').then((m) => m.Terminos),
  },
  {
    path: 'mi-cuenta',
    canActivate: [soloCliente],
    title: 'Mi cuenta · TI Solutions',
    loadComponent: () => import('./portal/mi-cuenta').then((m) => m.MiCuentaPagina),
  },
  {
    path: 'mi-cuenta/solicitudes/:id',
    canActivate: [soloCliente],
    title: 'Seguimiento · TI Solutions',
    data: { tipo: 'solicitud' },
    loadComponent: () => import('./portal/seguimiento').then((m) => m.SeguimientoPagina),
  },
  {
    path: 'mi-cuenta/cotizaciones/:id',
    canActivate: [soloCliente],
    title: 'Cotización · TI Solutions',
    data: { tipo: 'cotizacion' },
    loadComponent: () => import('./portal/seguimiento').then((m) => m.SeguimientoPagina),
  },

  {
    path: 'mi-cuenta/actas/:id',
    canActivate: [soloCliente],
    title: 'Acta de retiro de equipo · TI Solutions',
    data: { zona: 'cliente' },
    loadComponent: () => import('./actas/acta-documento').then((m) => m.ActaDocumento),
  },

  // ----------------------------- Personal -----------------------------
  {
    // Fuera del menú de la intranet para que se imprima solo el documento
    path: 'intranet/actas/:id',
    canActivate: [soloPersonal('TECNICO', 'VENTAS', 'ADMINISTRADOR')],
    title: 'Acta de retiro de equipo · TI Solutions',
    data: { zona: 'personal' },
    loadComponent: () => import('./actas/acta-documento').then((m) => m.ActaDocumento),
  },
  {
    path: 'intranet/login',
    canActivate: [invitadoPersonal],
    title: 'Intranet · TI Solutions',
    loadComponent: () => import('./acceso/login-intranet').then((m) => m.LoginIntranet),
  },
  {
    path: 'intranet',
    canActivate: [soloPersonal()],
    loadComponent: () => import('./intranet/intranet-layout').then((m) => m.IntranetLayout),
    children: [
      { path: '', pathMatch: 'full', loadComponent: () => import('./intranet/inicio').then((m) => m.InicioIntranet) },
      {
        path: 'cambiar-password',
        title: 'Cambiar contraseña · TI Solutions',
        loadComponent: () => import('./intranet/cambiar-password').then((m) => m.CambiarPassword),
      },
      {
        path: 'admin',
        canActivate: [soloPersonal('ADMINISTRADOR')],
        title: 'Dashboard · TI Solutions',
        loadComponent: () => import('./intranet/admin-resumen').then((m) => m.AdminResumen),
      },
      {
        path: 'admin/usuarios',
        canActivate: [soloPersonal('ADMINISTRADOR')],
        title: 'Usuarios · TI Solutions',
        loadComponent: () => import('./intranet/admin-usuarios').then((m) => m.AdminUsuarios),
      },
      {
        path: 'notificaciones',
        canActivate: [soloPersonal('VENTAS', 'ADMINISTRADOR')],
        title: 'Notificaciones · TI Solutions',
        loadComponent: () => import('./intranet/novedades').then((m) => m.NotificacionesPagina),
      },
      {
        path: 'compras',
        canActivate: [soloPersonal('VENTAS', 'ADMINISTRADOR')],
        title: 'Órdenes de compra · TI Solutions',
        loadComponent: () => import('./compras/compras-lista').then((m) => m.ComprasLista),
      },
      {
        path: 'compras/:id',
        canActivate: [soloPersonal('VENTAS', 'ADMINISTRADOR')],
        title: 'Orden de compra · TI Solutions',
        loadComponent: () => import('./compras/compra-detalle').then((m) => m.CompraDetalle),
      },
      {
        path: 'catalogo',
        canActivate: [soloPersonal('VENTAS', 'ADMINISTRADOR')],
        title: 'Catálogo · TI Solutions',
        loadComponent: () => import('./intranet/catalogo').then((m) => m.Catalogo),
      },
      {
        path: 'admin/tecnicos',
        canActivate: [soloPersonal('ADMINISTRADOR')],
        title: 'Técnicos · TI Solutions',
        loadComponent: () => import('./intranet/admin-tecnicos').then((m) => m.AdminTecnicos),
      },
      {
        path: 'servicios',
        canActivate: [soloPersonal('VENTAS', 'ADMINISTRADOR')],
        title: 'Servicios técnicos · TI Solutions',
        loadComponent: () => import('./intranet/servicios-lista').then((m) => m.ServiciosLista),
      },
      {
        path: 'servicios/:id',
        canActivate: [soloPersonal('VENTAS', 'ADMINISTRADOR')],
        title: 'Servicio técnico · TI Solutions',
        loadComponent: () => import('./intranet/servicio-detalle').then((m) => m.ServicioDetalle),
      },
      {
        path: 'tecnico',
        canActivate: [soloPersonal('TECNICO')],
        title: 'Mis órdenes · TI Solutions',
        loadComponent: () => import('./intranet/tecnico-panel').then((m) => m.TecnicoPanel),
      },
      {
        path: 'tecnico/:id',
        canActivate: [soloPersonal('TECNICO')],
        title: 'Orden de servicio · TI Solutions',
        loadComponent: () => import('./intranet/orden-tecnico').then((m) => m.OrdenTecnico),
      },
      {
        path: 'cotizaciones',
        canActivate: [soloPersonal('VENTAS', 'ADMINISTRADOR')],
        children: [
          {
            path: '',
            title: 'Cotizaciones · TI Solutions',
            loadComponent: () => import('./cotizaciones/cotizaciones-lista').then((m) => m.CotizacionesLista),
          },
          {
            path: 'nueva',
            title: 'Nueva cotización · TI Solutions',
            canDeactivate: [avisarCambiosPendientes],
            loadComponent: () => import('./cotizaciones/cotizacion-form').then((m) => m.CotizacionForm),
          },
          {
            path: ':id/editar',
            title: 'Editar cotización · TI Solutions',
            canDeactivate: [avisarCambiosPendientes],
            loadComponent: () => import('./cotizaciones/cotizacion-form').then((m) => m.CotizacionForm),
          },
          {
            path: ':id',
            title: 'Cotización · TI Solutions',
            loadComponent: () => import('./cotizaciones/cotizacion-detalle').then((m) => m.CotizacionDetalle),
          },
        ],
      },
    ],
  },

  {
    path: '**',
    title: 'Página no encontrada · TI Solutions',
    loadComponent: () => import('./no-encontrado').then((m) => m.NoEncontrado),
  },
];
