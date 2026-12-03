import { HttpClient } from '@angular/common/http';
import { Component, OnInit, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { NgTemplateOutlet } from '@angular/common';
import { firstValueFrom } from 'rxjs';
import { errorApi } from '../core/errores';
import { ClaseEstadoPipe, CodigoPipe, FechaHoraPipe, FechaPipe, NumeroPipe, SolesPipe } from '../core/formato';
import { CotizacionPortal, Seguimiento } from '../core/modelos';
import { ActasLista } from '../actas/actas-lista';
import { SesionService } from '../core/sesion.service';
import { claseEtapa } from './etapa';

type Accion = 'ACEPTAR' | 'RECHAZAR';

/**
 * Seguimiento de un trabajo del cliente: en qué va, línea de tiempo, cotización (con la opción de
 * aceptarla, rechazarla o comentarla), conversación con Ventas, visitas e instalación con su informe.
 */
@Component({
  selector: 'app-seguimiento',
  imports: [FormsModule, RouterLink, SolesPipe, NumeroPipe, FechaPipe, FechaHoraPipe, ClaseEstadoPipe, CodigoPipe, NgTemplateOutlet, ActasLista],
  templateUrl: './seguimiento.html',
})
export class SeguimientoPagina implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  protected readonly sesion = inject(SesionService);

  /** Parámetro :id de la ruta y tipo (solicitud o cotizacion) definido en la ruta. */
  readonly id = input.required<string>();
  readonly tipo = input<'solicitud' | 'cotizacion'>('solicitud');

  protected datos = signal<Seguimiento | null>(null);
  protected error = signal('');
  protected aviso = signal('');
  protected ocupado = signal(false);

  /** Decisión que el cliente está por confirmar, por cotización. */
  protected decision = signal<{ cotizacionId: number; accion: Accion } | null>(null);
  protected textoDecision = signal('');
  protected errorDecision = signal('');

  /** Borrador del comentario por cotización. */
  protected comentario = signal<Record<number, string>>({});
  protected errorComentario = signal<Record<number, string>>({});

  ngOnInit() {
    this.cargar();
  }

  private async cargar() {
    const url = this.tipo() === 'cotizacion' ? `/api/portal/cotizaciones/${this.id()}` : `/api/portal/solicitudes/${this.id()}`;
    try {
      this.datos.set(await firstValueFrom(this.http.get<Seguimiento>(url)));
    } catch (e) {
      this.error.set(errorApi(e).mensaje);
    }
  }

  protected claseEtapa(etapa: string) {
    return claseEtapa(etapa);
  }

  protected abrirDecision(c: CotizacionPortal, accion: Accion) {
    this.aviso.set('');
    this.error.set('');
    this.textoDecision.set('');
    this.errorDecision.set('');
    this.decision.set({ cotizacionId: c.id, accion });
  }

  protected cancelarDecision() {
    this.decision.set(null);
  }

  protected async confirmarDecision() {
    const d = this.decision();
    if (!d) return;
    const texto = this.textoDecision().trim();
    if (d.accion === 'RECHAZAR' && texto.length < 5) {
      this.errorDecision.set('Cuéntanos brevemente por qué la rechazas (al menos 5 caracteres).');
      return;
    }
    const ok = await this.responder(d.cotizacionId, d.accion, texto);
    if (ok) {
      this.decision.set(null);
      this.aviso.set(
        d.accion === 'ACEPTAR'
          ? 'Aceptaste la cotización. Te llamaremos para acordar el día de la instalación.'
          : 'Registramos que rechazaste la cotización. Gracias por responder.',
      );
    }
  }

  protected textoComentario(id: number) {
    return this.comentario()[id] ?? '';
  }

  protected cambiarComentario(id: number, valor: string) {
    this.comentario.update((m) => ({ ...m, [id]: valor }));
  }

  protected async enviarComentario(c: CotizacionPortal) {
    const texto = this.textoComentario(c.id).trim();
    if (texto.length < 5) {
      this.errorComentario.update((m) => ({ ...m, [c.id]: 'Escribe tu comentario (al menos 5 caracteres).' }));
      return;
    }
    this.errorComentario.update((m) => ({ ...m, [c.id]: '' }));
    this.aviso.set('');
    const ok = await this.responder(c.id, 'COMENTAR', texto);
    if (ok) {
      this.comentario.update((m) => ({ ...m, [c.id]: '' }));
      this.aviso.set('Enviamos tu comentario. Un asesor te responderá en esta misma página.');
    }
  }

  private async responder(cotizacionId: number, accion: 'ACEPTAR' | 'RECHAZAR' | 'COMENTAR', mensaje: string): Promise<boolean> {
    this.error.set('');
    this.ocupado.set(true);
    try {
      const r = await firstValueFrom(
        this.http.post<Seguimiento>(`/api/portal/cotizaciones/${cotizacionId}/respuesta`, { accion, mensaje }),
      );
      this.datos.set(r);
      return true;
    } catch (e) {
      const err = errorApi(e);
      const texto = err.errores[0]?.mensaje ?? err.mensaje;
      if (accion === 'COMENTAR') {
        this.errorComentario.update((m) => ({ ...m, [cotizacionId]: texto }));
      } else {
        this.errorDecision.set(texto);
      }
      return false;
    } finally {
      this.ocupado.set(false);
    }
  }

  protected textoAccion(accion: string | null) {
    if (accion === 'ACEPTADA') return 'Aceptaste la cotización';
    if (accion === 'RECHAZADA') return 'Rechazaste la cotización';
    if (accion === 'EN_NEGOCIACION') return 'Pediste cambios';
    return '';
  }

  protected imprimir() {
    window.print();
  }

  protected async salir() {
    await this.sesion.salirCliente();
    await this.router.navigate(['/login'], { queryParams: { salio: 1 } });
  }
}
