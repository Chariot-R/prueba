import { Component, inject, input, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { errorApi } from '../core/errores';
import { FechaHoraPipe } from '../core/formato';
import { Notificacion } from '../core/modelos';
import { NotificacionesService } from '../core/notificaciones.service';

/** Etiqueta corta de cada tipo de aviso. */
export const TIPO_AVISO: Record<string, string> = {
  COMENTARIO: 'Comentario',
  ACEPTADA: 'Aceptada',
  RECHAZADA: 'Rechazada',
  VISITA: 'Visita',
  FECHA: 'Agenda',
  SOLICITUD: 'Solicitud',
  INFORME: 'Informe',
  EQUIPO: 'Equipo',
};

/**
 * Lista de notificaciones. Se usa en dos lugares:
 *  - completa: pantalla /intranet/notificaciones
 *  - resumen: panel "Novedades" en la página principal de Ventas y del administrador (solo las no leídas)
 */
@Component({
  selector: 'app-novedades',
  imports: [RouterLink, FechaHoraPipe],
  template: `
    <section class="tarjeta novedades">
      <h2>
        <span>{{ resumen() ? 'Novedades' : 'Notificaciones' }}
          @if (avisos.noLeidas() > 0) { <span class="contador-aviso">{{ avisos.noLeidas() }} sin leer</span> }
        </span>
        <span class="acciones">
          @if (avisos.noLeidas() > 0) {
            <button class="btn btn-chico" type="button" (click)="leerTodas()">Marcar todas como leídas</button>
          }
          @if (resumen()) { <a class="btn btn-chico" routerLink="/intranet/notificaciones">Ver todas</a> }
        </span>
      </h2>
      @if (error()) { <div class="alerta alerta-error">{{ error() }}</div> }
      <ul class="lista-avisos">
        @for (n of visibles(); track n.id) {
          <li [class.no-leida]="!n.leida">
            <button type="button" (click)="avisos.abrir(n)">
              <span [class]="'tipo-aviso aviso-' + n.tipo">{{ tipo(n.tipo) }}</span>
              <span class="texto-aviso">
                <strong>{{ n.titulo }}</strong>
                @if (n.detalle) { <small>{{ n.detalle }}</small> }
              </span>
              <span class="fecha-aviso">{{ n.fecha | fechaHora }}</span>
            </button>
          </li>
        } @empty {
          <li class="vacio">{{ cargando() ? 'Cargando...' : resumen() ? 'No hay novedades sin leer.' : 'Todavía no hay notificaciones.' }}</li>
        }
      </ul>
    </section>
  `,
})
export class Novedades implements OnInit {
  protected readonly avisos = inject(NotificacionesService);
  /** true = panel de la página principal (máximo 6, solo no leídas). */
  readonly resumen = input(false);

  private readonly lista = signal<Notificacion[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal('');

  ngOnInit() {
    this.cargar();
  }

  protected visibles(): Notificacion[] {
    return this.resumen() ? this.lista().filter((n) => !n.leida).slice(0, 6) : this.lista();
  }

  protected tipo(t: string) {
    return TIPO_AVISO[t] ?? 'Aviso';
  }

  private async cargar() {
    try {
      this.lista.set((await this.avisos.bandeja()).lista);
    } catch (e) {
      this.error.set(errorApi(e).mensaje);
    } finally {
      this.cargando.set(false);
    }
  }

  protected async leerTodas() {
    try {
      await this.avisos.leerTodas();
      this.lista.update((l) => l.map((n) => ({ ...n, leida: true })));
    } catch (e) {
      this.error.set(errorApi(e).mensaje);
    }
  }
}

/** Pantalla /intranet/notificaciones. */
@Component({
  selector: 'app-notificaciones',
  imports: [Novedades],
  template: `
    <header class="cabecera">
      <div>
        <h1>Notificaciones</h1>
        <div class="sub">Lo que hicieron los clientes y los técnicos: comentarios, respuestas, fechas confirmadas, informes y equipos</div>
      </div>
    </header>
    <div class="pagina"><app-novedades /></div>
  `,
})
export class NotificacionesPagina {}
