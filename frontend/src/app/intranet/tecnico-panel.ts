import { HttpClient } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { errorApi } from '../core/errores';
import { CodigoPipe, FechaHoraPipe } from '../core/formato';
import { ServicioFila } from '../core/modelos';

/** Panel del técnico: sus órdenes de servicio, pensado para usarse desde el celular. */
@Component({
  selector: 'app-tecnico-panel',
  imports: [RouterLink, FechaHoraPipe, CodigoPipe],
  template: `
    <header class="cabecera">
      <div>
        <h1>Mis órdenes de servicio</h1>
        <div class="sub">Visitas técnicas e instalaciones asignadas a ti</div>
      </div>
      <div class="acciones"><button class="btn" type="button" (click)="cargar()">Actualizar</button></div>
    </header>
    <div class="pagina">
      @if (error()) { <div class="alerta alerta-error">{{ error() }}</div> }

      @if (ordenes(); as lista) {
        <h2 class="subtitulo">Por atender ({{ activas().length }})</h2>
        @for (o of activas(); track o.id) {
          <a class="orden" [routerLink]="['/intranet/tecnico', o.id]">
            <div class="orden-cabecera">
              <span [class]="'tipo tipo-' + o.tipo">{{ o.tipoEtiqueta }}</span>
              <span [class]="'estado estado-serv-' + o.estado.toLowerCase()">{{ o.estadoEtiqueta }}</span>
            </div>
            <strong>{{ o.clienteNombre }}</strong>
            <div class="orden-dato">{{ o.inicio | fechaHora }} a {{ o.fin | fechaHora }}</div>
            <div class="orden-dato">{{ o.direccion }}</div>
            @if (o.descripcion) { <div class="meta-linea">{{ o.descripcion }}</div> }
          </a>
        } @empty {
          <p class="ayuda">No tienes órdenes pendientes.</p>
        }

        @if (finalizadas().length) {
          <h2 class="subtitulo">Finalizadas</h2>
          @for (o of finalizadas(); track o.id) {
            <a class="orden orden-cerrada" [routerLink]="['/intranet/tecnico', o.id]">
              <div class="orden-cabecera"><span [class]="'tipo tipo-' + o.tipo">{{ o.tipoEtiqueta }}</span> {{ o.id | codigo:'OS' }}</div>
              <strong>{{ o.clienteNombre }}</strong>
              <div class="orden-dato">{{ o.inicio | fechaHora }}</div>
            </a>
          }
        }
      } @else if (!error()) {
        <p class="ayuda">Cargando...</p>
      }
    </div>
  `,
})
export class TecnicoPanel {
  private readonly http = inject(HttpClient);
  protected ordenes = signal<ServicioFila[] | null>(null);
  protected error = signal('');
  protected activas = computed(() => (this.ordenes() ?? []).filter((o) => o.estado !== 'FINALIZADO'));
  protected finalizadas = computed(() => (this.ordenes() ?? []).filter((o) => o.estado === 'FINALIZADO'));

  constructor() {
    this.cargar();
  }

  protected cargar() {
    this.error.set('');
    this.http.get<ServicioFila[]>('/api/intranet/tecnico/ordenes').subscribe({
      next: (o) => this.ordenes.set(o),
      error: (e) => this.error.set(errorApi(e).mensaje),
    });
  }
}
