import { HttpClient, HttpParams } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { errorApi } from '../core/errores';
import { CodigoPipe, FechaHoraPipe } from '../core/formato';
import { ServicioFila } from '../core/modelos';

/**
 * Órdenes de servicio técnico. Solo existen para:
 *  - cotizaciones ACEPTADAS (instalación), y
 *  - cotizaciones que REQUIEREN VISITA TÉCNICA (visita para medir).
 */
@Component({
  selector: 'app-servicios-lista',
  imports: [FormsModule, RouterLink, FechaHoraPipe, CodigoPipe],
  template: `
    <header class="cabecera">
      <div>
        <h1>Servicios técnicos</h1>
        <div class="sub">Visitas técnicas e instalaciones de cotizaciones aceptadas: asigna técnico, fecha y dirección</div>
      </div>
    </header>
    <div class="pagina">
      <form class="tarjeta filtros filtros-servicios" (ngSubmit)="buscar()">
        <div class="campo">
          <label for="tipo">Tipo</label>
          <select id="tipo" name="tipo" [(ngModel)]="filtros.tipo">
            <option value="">Todos</option>
            <option value="VISITA">Visita técnica</option>
            <option value="INSTALACION">Instalación / mantenimiento / soporte</option>
          </select>
        </div>
        <div class="campo">
          <label for="estado">Estado</label>
          <select id="estado" name="estado" [(ngModel)]="filtros.estado">
            <option value="">Pendientes y en curso</option>
            <option value="PENDIENTE">Pendiente de programar</option>
            <option value="PROGRAMADO">Programado</option>
            <option value="EN_PROCESO">En proceso</option>
            <option value="FINALIZADO">Finalizado</option>
            <option value="ANULADO">Anulado</option>
          </select>
        </div>
        <button class="btn" type="submit">Filtrar</button>
      </form>

      @if (error()) {
        <div class="alerta alerta-error">{{ error() }}</div>
      }

      <section class="tarjeta">
        <div class="tabla-envoltura">
          <table>
            <thead>
              <tr><th>N.°</th><th>Tipo</th><th>Cotización</th><th>Cliente</th><th>Técnico</th><th>Fecha</th><th>Estado</th><th></th></tr>
            </thead>
            <tbody>
              @for (s of servicios() ?? []; track s.id) {
                <tr class="clic" (click)="abrir(s.id)">
                  <td class="sin-salto">{{ s.id | codigo:'OS' }}</td>
                  <td><span [class]="'tipo tipo-' + s.tipo">{{ s.tipoEtiqueta }}</span></td>
                  <td class="sin-salto">
                    <a [routerLink]="['/intranet/cotizaciones', s.cotizacionId]" (click)="$event.stopPropagation()">{{ s.cotizacionCodigo }}</a>
                  </td>
                  <td>{{ s.clienteNombre }}</td>
                  <td>{{ s.tecnicoNombre ?? '—' }}</td>
                  <td class="sin-salto">{{ s.inicio ? (s.inicio | fechaHora) : '—' }}</td>
                  <td>
                    <span [class]="'estado estado-serv-' + s.estado.toLowerCase()">{{ s.estadoEtiqueta }}</span>
                  </td>
                  <td>
                    <button class="btn btn-chico" [class.btn-primario]="s.estado === 'PENDIENTE'" type="button">
                      {{ s.estado === 'PENDIENTE' ? 'Asignar técnico' : 'Ver' }}
                    </button>
                  </td>
                </tr>
              } @empty {
                <tr><td colspan="8" class="vacio">{{ servicios() === null ? 'Cargando...' : 'No hay servicios con estos filtros.' }}</td></tr>
              }
            </tbody>
          </table>
        </div>
      </section>
    </div>
  `,
})
export class ServiciosLista {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  protected servicios = signal<ServicioFila[] | null>(null);
  protected error = signal('');
  protected filtros = { tipo: '', estado: '' };

  constructor() {
    this.buscar();
  }

  protected buscar() {
    let p = new HttpParams();
    if (this.filtros.tipo) p = p.set('tipo', this.filtros.tipo);
    if (this.filtros.estado) p = p.set('estado', this.filtros.estado);
    this.http.get<ServicioFila[]>('/api/intranet/servicios', { params: p }).subscribe({
      next: (s) => this.servicios.set(s),
      error: (e) => this.error.set(errorApi(e).mensaje),
    });
  }

  protected abrir(id: number) {
    this.router.navigate(['/intranet/servicios', id]);
  }
}
