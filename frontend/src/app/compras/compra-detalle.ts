import { HttpClient } from '@angular/common/http';
import { Component, inject, input, OnChanges, OnInit, signal, SimpleChanges } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { errorApi, erroresPorCampo } from '../core/errores';
import { FechaHoraPipe, NumeroPipe, SolesPipe } from '../core/formato';
import { OrdenCompra } from '../core/modelos';
import { CadenaDocumentos } from '../intranet/cadena-documentos';

/**
 * Detalle de una orden de compra: qué se le compra al proveedor y, cuando se recoge,
 * registrar la recepción con el número de serie de cada equipo (sirve para la garantía).
 */
@Component({
  selector: 'app-compra-detalle',
  imports: [FormsModule, RouterLink, SolesPipe, NumeroPipe, FechaHoraPipe, CadenaDocumentos],
  template: `
    @if (o(); as o) {
      <header class="cabecera">
        <div>
          <h1>Orden de compra {{ o.codigo }} <span [class]="'estado oc-' + o.estado">{{ o.estadoEtiqueta }}</span></h1>
          <div class="sub">
            Proveedor {{ o.proveedor }} · Cotización <a [routerLink]="['/intranet/cotizaciones', o.cotizacionId]">{{ o.cotizacion }}</a>
            · {{ o.cliente }}
          </div>
          <app-cadena-documentos [cotizacionId]="o.cotizacionId" [actual]="o.codigo" [recargar]="o.estado === 'RECIBIDA' ? 2 : 1" />
        </div>
        <div class="acciones">
          <a class="btn" routerLink="/intranet/compras">Volver</a>
        </div>
      </header>
      <div class="pagina">
        @if (error()) { <div class="alerta alerta-error" role="alert">{{ error() }}</div> }
        @if (aviso()) { <div class="alerta alerta-ok" role="status">{{ aviso() }}</div> }

        <section class="tarjeta">
          <h2>Proveedor</h2>
          <div class="datos">
            <div class="dato"><small>Nombre</small>{{ o.proveedor }}</div>
            <div class="dato"><small>RUC</small>{{ o.proveedorRuc ?? '—' }}</div>
            <div class="dato"><small>Contacto</small>{{ o.proveedorContacto ?? '—' }}</div>
            <div class="dato"><small>Teléfono</small>{{ o.proveedorTelefono ?? '—' }}</div>
            <div class="dato"><small>Generada</small>{{ o.fechaCreacion | fechaHora }}</div>
            <div class="dato"><small>Recibida</small>{{ o.fechaRecepcion ? (o.fechaRecepcion | fechaHora) : '—' }}</div>
            <div class="dato"><small>Factura / guía</small>{{ o.comprobante ?? '—' }}</div>
          </div>
          @if (o.nota) { <p class="ayuda">Nota: {{ o.nota }}</p> }
        </section>

        <section class="tarjeta">
          <h2>Productos <span class="nota">Costo del proveedor, IGV incluido</span></h2>
          <div class="tabla-envoltura">
            <table>
              <thead><tr><th>Descripción</th><th>Unidad</th><th class="num">Cantidad</th><th class="num">Costo unit.</th>
                <th class="num">Importe</th><th>Números de serie</th></tr></thead>
              <tbody>
                @for (l of o.lineas; track l.id) {
                  <tr>
                    <td>{{ l.descripcion }}</td>
                    <td>{{ l.unidad }}</td>
                    <td class="num">{{ l.cantidad | numero }}</td>
                    <td class="num">{{ l.costoUnitario | soles }}</td>
                    <td class="num">{{ l.importe | soles }}</td>
                    <td>
                      @if (!l.conSerie) {
                        <span class="meta-linea">No lleva serie</span>
                      } @else if (l.series.length) {
                        {{ l.series.join(', ') }}
                      } @else {
                        <span class="meta-linea">{{ l.seriesEsperadas }} serie(s) al recibir</span>
                      }
                    </td>
                  </tr>
                }
              </tbody>
              <tfoot><tr><td colspan="4" class="num"><strong>Total</strong></td><td class="num"><strong>{{ o.total | soles }}</strong></td><td></td></tr></tfoot>
            </table>
          </div>
        </section>

        @if (o.estado === 'PENDIENTE' || o.estado === 'PEDIDA') {
          <section class="tarjeta">
            <h2>Registrar recepción</h2>
            <p class="ayuda">Cuando lleguen los productos, anota la factura o guía del proveedor y la serie de cada equipo
              (está en la etiqueta o en la caja). Con la serie se sabe después a qué proveedor reclamar la garantía.</p>
            <form (ngSubmit)="recibir()">
              <div class="dos-columnas">
                <div class="campo">
                  <label for="comprobante">Factura o guía del proveedor</label>
                  <input id="comprobante" name="comprobante" maxlength="30" placeholder="Ejemplo: F001-000123" [(ngModel)]="comprobante"
                         [class.invalido]="errores()['comprobante']" />
                  @if (errores()['comprobante']; as m) { <div class="msg-error">{{ m }}</div> }
                </div>
                <div class="campo">
                  <label for="nota">Nota (opcional)</label>
                  <input id="nota" name="nota" maxlength="300" [(ngModel)]="nota" />
                </div>
              </div>
              @for (l of conSerie(); track l.id) {
                <fieldset class="series">
                  <legend>{{ l.descripcion }} · {{ l.seriesEsperadas }} unidad(es)</legend>
                  <div class="series-grilla">
                    @for (s of series[l.id]; track $index; let i = $index) {
                      <input [name]="'s-' + l.id + '-' + i" maxlength="60" [placeholder]="'Serie unidad ' + (i + 1)"
                             [(ngModel)]="series[l.id][i]" [class.invalido]="errores()['serie-' + l.id]" />
                    }
                  </div>
                  @if (errores()['serie-' + l.id]; as m) { <div class="msg-error">{{ m }}</div> }
                </fieldset>
              }
              <div class="pie-acciones">
                <button class="btn btn-primario" type="submit" [disabled]="ocupado()">Registrar recepción</button>
              </div>
            </form>
          </section>
        }
      </div>
    } @else {
      <div class="pagina">
        @if (error()) { <div class="alerta alerta-error">{{ error() }}</div> } @else { <p class="vacio">Cargando...</p> }
      </div>
    }
  `,
})
export class CompraDetalle implements OnInit, OnChanges {
  private readonly http = inject(HttpClient);
  readonly id = input.required<string>();

  protected o = signal<OrdenCompra | null>(null);
  protected error = signal('');
  protected aviso = signal('');
  protected ocupado = signal(false);
  protected errores = signal<Record<string, string>>({});
  protected comprobante = '';
  protected nota = '';
  /** id de línea -> series escritas (una casilla por unidad). */
  protected series: Record<number, string[]> = {};

  ngOnInit() {
    this.cargar();
  }

  /** Al pasar de una OC a otra (chips de la cadena) Angular reutiliza esta pantalla: hay que volver a cargar. */
  ngOnChanges(cambios: SimpleChanges) {
    if (cambios['id'] && !cambios['id'].firstChange) {
      this.o.set(null);
      this.mensajes();
      this.cargar();
    }
  }

  private async cargar() {
    try {
      this.mostrar(await firstValueFrom(this.http.get<OrdenCompra>(`/api/intranet/compras/${this.id()}`)));
    } catch (e) {
      this.error.set(errorApi(e).mensaje);
    }
  }

  private mostrar(o: OrdenCompra) {
    this.o.set(o);
    this.series = {};
    for (const l of o.lineas) {
      if (l.conSerie) this.series[l.id] = Array.from({ length: l.seriesEsperadas }, () => '');
    }
  }

  protected conSerie() {
    return this.o()?.lineas.filter((l) => l.conSerie) ?? [];
  }

  protected async recibir() {
    if (!confirm('¿Registrar la recepción? Después ya no se pueden cambiar las series.')) return;
    this.mensajes();
    this.ocupado.set(true);
    try {
      const o = await firstValueFrom(this.http.post<OrdenCompra>(`/api/intranet/compras/${this.id()}/recibida`, {
        comprobante: this.comprobante, nota: this.nota, series: this.series,
      }));
      this.mostrar(o);
      this.aviso.set('Recepción registrada. Las series quedaron guardadas para la garantía.');
    } catch (e) {
      const err = errorApi(e);
      const campos = erroresPorCampo(err);
      this.errores.set(campos);
      this.error.set(Object.keys(campos).length ? 'Revisa los datos marcados.' : err.mensaje);
    } finally {
      this.ocupado.set(false);
    }
  }

  private mensajes() {
    this.error.set('');
    this.aviso.set('');
    this.errores.set({});
  }
}
