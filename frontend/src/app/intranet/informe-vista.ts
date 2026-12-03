import { Component, input } from '@angular/core';
import { FechaHoraPipe, NumeroPipe } from '../core/formato';
import { InformeTecnico } from '../core/modelos';

/** Muestra el informe técnico (solo lectura): actividades, lugar, observaciones, materiales y fotos. */
@Component({
  selector: 'app-informe-vista',
  imports: [FechaHoraPipe, NumeroPipe],
  template: `
    @if (informe(); as i) {
      <div class="informe">
        <p class="ayuda">Registrado el {{ i.fechaRegistro | fechaHora }}</p>
        <dl class="datos-lista">
          <dt>Actividades realizadas</dt>
          <dd class="texto-largo">{{ i.actividades ?? '—' }}</dd>
          <dt>Datos del lugar</dt>
          <dd class="texto-largo">{{ i.datosLugar ?? '—' }}</dd>
          <dt>Observaciones</dt>
          <dd class="texto-largo">{{ i.observaciones ?? '—' }}</dd>
        </dl>

        <h3 class="subtitulo">Materiales {{ esVisita() ? 'estimados' : 'utilizados' }}</h3>
        @if (i.materiales.length) {
          <div class="tabla-envoltura">
            <table>
              <thead><tr><th>Material</th><th>Unidad</th><th class="num">Cantidad</th></tr></thead>
              <tbody>
                @for (m of i.materiales; track $index) {
                  <tr>
                    <td>{{ m.descripcion }} @if (!m.productoId) { <span class="meta-linea">(fuera de catálogo)</span> }</td>
                    <td>{{ m.unidad }}</td>
                    <td class="num">{{ m.cantidad | numero }}</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        } @else {
          <p class="ayuda">Sin materiales registrados.</p>
        }

        <h3 class="subtitulo">Fotos</h3>
        @if (i.fotos.length) {
          <div class="galeria">
            @for (f of i.fotos; track f.id) {
              <a [href]="urlFotos() + '/' + f.id" target="_blank" rel="noopener">
                <img [src]="urlFotos() + '/' + f.id" [alt]="f.nombre" loading="lazy" />
              </a>
            }
          </div>
        } @else {
          <p class="ayuda">Sin fotos.</p>
        }
      </div>
    } @else {
      <p class="ayuda">El técnico todavía no registra el informe.</p>
    }
  `,
})
export class InformeVista {
  readonly informe = input<InformeTecnico | null>(null);
  /** Base de la URL de las fotos, p. ej. /api/intranet/servicios/5/fotos */
  readonly urlFotos = input.required<string>();
  readonly esVisita = input(false);
}
