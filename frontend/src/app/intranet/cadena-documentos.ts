import { HttpClient } from '@angular/common/http';
import { Component, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

interface Eslabon {
  id: number;
  codigo: string;
  detalle: string;
  estado: string;
  cerrado: boolean;
}

interface Cadena {
  solicitud: Eslabon | null;
  cotizaciones: Eslabon[];
  servicios: Eslabon[];
  compras: Eslabon[];
  actas: Eslabon[];
}

/**
 * Cadena de documentos relacionados: S-001 › C-00001 › OS-001 · OS-004 › OC-001 › AR-001.
 * Cada código tiene su propio correlativo (por eso no coinciden); lo que los une es la cotización.
 * El documento que se está viendo va resaltado y sin enlace; los anulados o reemplazados, tachados.
 */
@Component({
  selector: 'app-cadena-documentos',
  imports: [RouterLink],
  template: `
    @if (cadena(); as k) {
      <nav class="cadena" aria-label="Documentos relacionados">
        @if (k.solicitud; as s) {
          <span class="grupo">
            <span class="eslabon" [class.actual]="s.codigo === actual()" [class.cerrado]="s.cerrado"
                  [title]="'Solicitud del cliente · ' + s.detalle">{{ s.codigo }}</span>
          </span>
          <span class="sep" aria-hidden="true">›</span>
        }
        <span class="grupo">
          @for (c of k.cotizaciones; track c.id) {
            @if (c.codigo === actual()) {
              <span class="eslabon actual" [class.cerrado]="c.cerrado" [title]="'Cotización · ' + c.detalle">{{ c.codigo }}</span>
            } @else {
              <a class="eslabon" [class.cerrado]="c.cerrado" [routerLink]="['/intranet/cotizaciones', c.id]"
                 [title]="'Cotización · ' + c.detalle">{{ c.codigo }}</a>
            }
          }
        </span>
        @if (k.servicios.length) {
          <span class="sep" aria-hidden="true">›</span>
          <span class="grupo">
            @for (o of k.servicios; track o.id) {
              @if (o.codigo === actual()) {
                <span class="eslabon actual" [class.cerrado]="o.cerrado" [title]="'Orden de servicio · ' + o.detalle">{{ o.codigo }}</span>
              } @else {
                <a class="eslabon" [class.cerrado]="o.cerrado" [routerLink]="['/intranet/servicios', o.id]"
                   [title]="'Orden de servicio · ' + o.detalle">{{ o.codigo }}</a>
              }
            }
          </span>
        }
        @if (k.compras.length) {
          <span class="sep" aria-hidden="true">›</span>
          <span class="grupo">
            @for (o of k.compras; track o.id) {
              @if (o.codigo === actual()) {
                <span class="eslabon actual" [class.cerrado]="o.cerrado" [title]="'Orden de compra · ' + o.detalle">{{ o.codigo }}</span>
              } @else {
                <a class="eslabon" [class.cerrado]="o.cerrado" [routerLink]="['/intranet/compras', o.id]"
                   [title]="'Orden de compra · ' + o.detalle">{{ o.codigo }}</a>
              }
            }
          </span>
        }
        @if (k.actas.length) {
          <span class="sep" aria-hidden="true">›</span>
          <span class="grupo">
            @for (a of k.actas; track a.id) {
              <a class="eslabon" [routerLink]="['/intranet/actas', a.id]" target="_blank"
                 [title]="'Acta de retiro de equipo · ' + a.detalle">{{ a.codigo }}</a>
            }
          </span>
        }
      </nav>
    }
  `,
})
export class CadenaDocumentos {
  private readonly http = inject(HttpClient);
  /** Cotización a la que pertenece el documento que se está viendo. */
  readonly cotizacionId = input.required<number>();
  /** Código del documento que se está viendo (va resaltado). */
  readonly actual = input<string>('');
  /** Cambia este número para volver a consultar (por ejemplo, después de aceptar o recibir). */
  readonly recargar = input(0);

  protected readonly cadena = signal<Cadena | null>(null);

  constructor() {
    effect(() => {
      const id = this.cotizacionId();
      this.recargar();
      this.http.get<Cadena>(`/api/intranet/cotizaciones/${id}/cadena`).subscribe({
        next: (c) => this.cadena.set(c),
        error: () => this.cadena.set(null),
      });
    });
  }
}
