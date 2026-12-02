import { HttpClient } from '@angular/common/http';
import { Component, effect, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { errorApi, erroresPorCampo } from '../core/errores';
import { FechaHoraPipe } from '../core/formato';
import { Acta, ProductoOpcion, ServicioDetalle } from '../core/modelos';

/** Color del estado del equipo. */
export function claseActa(estado: Acta['estado']): string {
  const clases: Record<Acta['estado'], string> = {
    RETIRADO: 'estado-aviso',
    EN_TALLER: 'estado-emitida',
    EN_GARANTIA: 'estado-reemplazada',
    LISTO: 'estado-aceptada',
    DEVUELTO: 'estado-borrador',
  };
  return 'estado ' + clases[estado];
}

interface Formulario {
  productoId: number | null;
  descripcion: string;
  marca: string;
  modelo: string;
  serie: string;
  estadoFisico: string;
  accesorios: string;
  falla: string;
}

const VACIO: Formulario = { productoId: null, descripcion: '', marca: '', modelo: '', serie: '', estadoFisico: '', accesorios: '', falla: '' };

/**
 * Actas de retiro de equipo de una orden (AR-001...). La misma lista sirve para:
 *  - tecnico:  registrar el equipo que se lleva (y quitar un acta mal hecha mientras la orden sigue abierta)
 *  - intranet: Ventas / Administrador registran la devolución (equipo cambiado por garantía o reparado)
 *  - cliente:  ver qué equipo se llevó y cuándo se devolvió
 * Todas pueden abrir el acta para imprimirla o guardarla en PDF.
 */
@Component({
  selector: 'app-actas-lista',
  imports: [FormsModule, RouterLink, FechaHoraPipe],
  template: `
    @for (a of lista(); track a.id) {
      <article class="acta">
        <div class="acta-cabecera">
          <div>
            <strong>{{ a.codigo }}</strong> · {{ a.descripcion }}
            <span [class]="clase(a.estado)">{{ a.estadoEtiqueta }}</span>
          </div>
          <a class="btn btn-chico" [routerLink]="[modo() === 'cliente' ? '/mi-cuenta/actas' : '/intranet/actas', a.id]">Ver e imprimir</a>
        </div>
        <dl class="datos-lista acta-datos">
          <dt>Marca / modelo</dt><dd>{{ a.marca ?? '—' }} / {{ a.modelo ?? '—' }}</dd>
          <dt>N.° de serie</dt><dd>{{ a.serie }}</dd>
          <dt>Estado en que se recibió</dt><dd>{{ a.estadoFisico }}</dd>
          <dt>Accesorios</dt><dd>{{ a.accesorios ?? 'Ninguno' }}</dd>
          <dt>Falla</dt><dd>{{ a.falla }}</dd>
          <dt>Garantía</dt><dd>{{ a.aplicaGarantia ? 'Aplica. ' : 'No aplica. ' }}{{ a.garantiaDetalle }}</dd>
          <dt>Retirado</dt><dd>{{ a.fechaRetiro | fechaHora }} por {{ a.tecnico }}</dd>
          @if (a.fechaDevolucion) {
            <dt>Devuelto</dt><dd>{{ a.fechaDevolucion | fechaHora }} · {{ a.observacionDevolucion }}</dd>
          }
        </dl>

        @if (modo() === 'tecnico' && puedeRegistrar() && a.estado === 'RETIRADO') {
          <button class="btn-texto" type="button" (click)="quitar(a)">Quitar acta</button>
        }

        @if (modo() === 'intranet') {
          @if (a.estado !== 'DEVUELTO') {
            <div class="acta-accion">
              <input [(ngModel)]="edicion[a.id].nota" [name]="'dev' + a.id" maxlength="300"
                     placeholder="Qué se hizo (cambio por garantía, reparación) y quién lo entregó" />
              <button class="btn btn-primario" type="button" [disabled]="ocupado()" (click)="devolver(a)">Registrar devolución</button>
            </div>
          }
        }
      </article>
    } @empty {
      @if (!puedeRegistrar()) { <p class="ayuda">No se retiró ningún equipo en esta orden.</p> }
    }

    @if (error()) { <div class="alerta alerta-error" role="alert">{{ error() }}</div> }

    @if (modo() === 'tecnico' && puedeRegistrar()) {
      @if (!abierto()) {
        <button class="btn" type="button" (click)="abierto.set(true)">Registrar equipo retirado</button>
        <p class="ayuda">Úsalo cuando te llevas un equipo del cliente al taller o para enviarlo a garantía.</p>
      } @else {
        <form class="acta-form" (ngSubmit)="registrar()">
          <div class="campo buscador">
            <label for="actaDesc">Equipo <span class="req">*</span></label>
            <input id="actaDesc" name="actaDesc" maxlength="150" autocomplete="off" placeholder="Buscar en el catálogo o escribir"
                   [value]="f.descripcion" (input)="buscar($any($event.target).value)" (blur)="cerrar()"
                   [class.invalido]="errores()['descripcion']" />
            @if (sugerencias().length) {
              <div class="sugerencias">
                @for (p of sugerencias(); track p.id) {
                  <div (mousedown)="$event.preventDefault(); elegir(p)"><strong>{{ p.nombre }}</strong><small>{{ p.proveedor }}</small></div>
                }
              </div>
            }
            <div class="ayuda">{{ f.productoId ? 'Del catálogo: se revisará si está en garantía.' : 'Si no está en el catálogo, escribe qué equipo es.' }}</div>
          </div>
          <div class="fila-2">
            <div class="campo"><label for="actaMarca">Marca</label><input id="actaMarca" name="actaMarca" maxlength="60" [(ngModel)]="f.marca" /></div>
            <div class="campo"><label for="actaModelo">Modelo</label><input id="actaModelo" name="actaModelo" maxlength="60" [(ngModel)]="f.modelo" /></div>
          </div>
          <div class="campo">
            <label for="actaSerie">N.° de serie <span class="req">*</span></label>
            <input id="actaSerie" name="actaSerie" maxlength="60" [(ngModel)]="f.serie" [class.invalido]="errores()['serie']" />
          </div>
          <div class="campo">
            <label for="actaEstado">Estado en que lo recibes <span class="req">*</span></label>
            <textarea id="actaEstado" name="actaEstado" rows="2" maxlength="300" [(ngModel)]="f.estadoFisico"
                      placeholder="Ejemplo: carcasa sin golpes, lente limpio, no enciende" [class.invalido]="errores()['estadoFisico']"></textarea>
          </div>
          <div class="campo">
            <label for="actaAcc">Accesorios que te llevas</label>
            <input id="actaAcc" name="actaAcc" maxlength="200" [(ngModel)]="f.accesorios" placeholder="Ejemplo: soporte y fuente 12V" />
          </div>
          <div class="campo">
            <label for="actaFalla">Falla <span class="req">*</span></label>
            <textarea id="actaFalla" name="actaFalla" rows="2" maxlength="300" [(ngModel)]="f.falla" [class.invalido]="errores()['falla']"></textarea>
          </div>
          <div class="pie-form-izq">
            <button class="btn btn-primario" type="submit" [disabled]="ocupado()">Registrar acta</button>
            <button class="btn" type="button" (click)="abierto.set(false)">Cancelar</button>
          </div>
        </form>
      }
    }
  `,
})
export class ActasLista {
  private readonly http = inject(HttpClient);

  readonly actas = input.required<Acta[]>();
  readonly modo = input.required<'tecnico' | 'intranet' | 'cliente'>();
  readonly servicioId = input<number>(0);
  /** Técnico con la orden en proceso: puede registrar y quitar actas. */
  readonly puedeRegistrar = input(false);
  /** Avisa al padre con la lista actualizada. */
  readonly cambio = output<Acta[]>();

  protected lista = signal<Acta[]>([]);
  protected error = signal('');
  protected errores = signal<Record<string, string>>({});
  protected ocupado = signal(false);
  protected abierto = signal(false);
  protected sugerencias = signal<ProductoOpcion[]>([]);
  protected f: Formulario = { ...VACIO };
  /** Nota de devolución que Ventas está escribiendo en cada acta. */
  protected edicion: Record<number, { estado: string; nota: string }> = {};
  private temporizador: ReturnType<typeof setTimeout> | undefined;

  constructor() {
    effect(() => this.usar(this.actas()));
  }

  private usar(lista: Acta[]) {
    this.lista.set(lista);
    for (const a of lista) this.edicion[a.id] ??= { estado: '', nota: '' };
  }

  protected clase(estado: Acta['estado']) {
    return claseActa(estado);
  }

  private publicar(lista: Acta[]) {
    this.usar(lista);
    this.cambio.emit(lista);
  }

  private reemplazar(a: Acta) {
    this.edicion[a.id] = { estado: '', nota: '' };
    this.publicar(this.lista().map((x) => (x.id === a.id ? a : x)));
  }

  private async ejecutar(trabajo: () => Promise<void>) {
    this.error.set('');
    this.errores.set({});
    this.ocupado.set(true);
    try {
      await trabajo();
    } catch (e) {
      const err = errorApi(e);
      const campos = erroresPorCampo(err);
      this.errores.set(campos);
      this.error.set(Object.keys(campos).length ? Object.values(campos).join(' ') : err.mensaje);
    } finally {
      this.ocupado.set(false);
    }
  }

  // ------------------------------------------------------------------ técnico

  protected buscar(texto: string) {
    this.f.descripcion = texto;
    this.f.productoId = null;
    clearTimeout(this.temporizador);
    if (texto.trim().length < 2) {
      this.sugerencias.set([]);
      return;
    }
    this.temporizador = setTimeout(() => {
      this.http.get<ProductoOpcion[]>('/api/intranet/catalogo/productos', { params: { q: texto.trim() } })
        .subscribe({ next: (l) => this.sugerencias.set(l), error: () => {} });
    }, 250);
  }

  protected elegir(p: ProductoOpcion) {
    this.f.productoId = p.id;
    this.f.descripcion = p.nombre;
    this.sugerencias.set([]);
  }

  protected cerrar() {
    setTimeout(() => this.sugerencias.set([]), 150);
  }

  protected registrar() {
    this.ejecutar(async () => {
      const d = await firstValueFrom(
        this.http.post<ServicioDetalle>(`/api/intranet/tecnico/ordenes/${this.servicioId()}/actas`, this.f),
      );
      this.f = { ...VACIO };
      this.abierto.set(false);
      this.publicar(d.actas);
    });
  }

  protected quitar(a: Acta) {
    if (!confirm(`¿Quitar el acta ${a.codigo}?`)) return;
    this.ejecutar(async () => {
      const d = await firstValueFrom(
        this.http.delete<ServicioDetalle>(`/api/intranet/tecnico/ordenes/${this.servicioId()}/actas/${a.id}`),
      );
      this.publicar(d.actas);
    });
  }

  // ------------------------------------------------------------------ Ventas / Administrador

  protected devolver(a: Acta) {
    this.ejecutar(async () => {
      this.reemplazar(await firstValueFrom(
        this.http.post<Acta>(`/api/intranet/servicios/actas/${a.id}/devolucion`, { observacion: this.edicion[a.id].nota }),
      ));
    });
  }
}
