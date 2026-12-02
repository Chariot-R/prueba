import { HttpClient, HttpParams } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { errorApi } from '../core/errores';
import { FechaPipe, SolesPipe } from '../core/formato';
import { OrdenCompraFila } from '../core/modelos';

/**
 * Órdenes de compra al proveedor. La empresa no tiene almacén: se generan solas al aceptar
 * la cotización (una por proveedor) y aquí se registra la recepción.
 */
@Component({
  selector: 'app-compras-lista',
  imports: [FormsModule, RouterLink, SolesPipe, FechaPipe],
  template: `
    <header class="cabecera">
      <div>
        <h1>Órdenes de compra</h1>
        <div class="sub">Se generan al aceptar una cotización: una por proveedor. Al recibirlas se anota la serie de cada equipo.</div>
      </div>
    </header>
    <div class="pagina">
      <form class="tarjeta filtros" (ngSubmit)="buscar()">
        <div class="campo">
          <label for="estado">Estado</label>
          <select id="estado" name="estado" [(ngModel)]="estado">
            <option value="">Todas</option>
            <option value="PENDIENTE">Por recibir</option>
            <option value="RECIBIDA">Recibida</option>
            <option value="ANULADA">Anulada</option>
          </select>
        </div>
        <button class="btn" type="submit">Filtrar</button>
      </form>
      @if (error()) { <div class="alerta alerta-error">{{ error() }}</div> }
      <section class="tarjeta">
        <h2>Órdenes <span class="nota">{{ ordenes()?.length ?? 0 }} encontradas</span></h2>
        <div class="tabla-envoltura">
          <table>
            <thead>
              <tr><th>Orden</th><th>Proveedor</th><th>Cotización</th><th>Cliente</th><th>Estado</th>
                <th class="num">Total</th><th>Generada</th><th>Recibida</th></tr>
            </thead>
            <tbody>
              @for (o of ordenes() ?? []; track o.id) {
                <tr>
                  <td>
                    <a [routerLink]="['/intranet/compras', o.id]"><strong>{{ o.codigo }}</strong></a>
                    @if (o.equiposConSerie > 0) { <div class="meta-linea">{{ o.equiposConSerie }} equipo(s) con serie</div> }
                  </td>
                  <td>{{ o.proveedor }}</td>
                  <td><a [routerLink]="['/intranet/cotizaciones', o.cotizacionId]">{{ o.cotizacion }}</a></td>
                  <td>{{ o.cliente }}</td>
                  <td><span [class]="'estado oc-' + o.estado">{{ o.estadoEtiqueta }}</span></td>
                  <td class="num">{{ o.total | soles }}</td>
                  <td class="sin-salto">{{ o.fechaCreacion | fecha }}</td>
                  <td class="sin-salto">{{ o.fechaRecepcion ? (o.fechaRecepcion | fecha) : '—' }}</td>
                </tr>
              } @empty {
                <tr><td colspan="8" class="vacio">{{ ordenes() === null ? 'Cargando...' : 'No hay órdenes de compra con este filtro.' }}</td></tr>
              }
            </tbody>
          </table>
        </div>
      </section>
    </div>
  `,
})
export class ComprasLista {
  private readonly http = inject(HttpClient);
  protected ordenes = signal<OrdenCompraFila[] | null>(null);
  protected error = signal('');
  protected estado = '';

  constructor() {
    this.buscar();
  }

  protected buscar() {
    const p = this.estado ? new HttpParams().set('estado', this.estado) : new HttpParams();
    this.http.get<OrdenCompraFila[]>('/api/intranet/compras', { params: p }).subscribe({
      next: (r) => this.ordenes.set(r),
      error: (e) => this.error.set(errorApi(e).mensaje),
    });
  }
}
