import { HttpClient } from '@angular/common/http';
import { Component, ElementRef, OnChanges, OnInit, SimpleChanges, inject, input, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { errorApi } from '../core/errores';
import { ClaseEstadoPipe, CodigoPipe, FechaHoraPipe, FechaPipe, NumeroPipe, SolesPipe } from '../core/formato';
import { CadenaDocumentos } from '../intranet/cadena-documentos';
import { Comentario, CotizacionResponse, OpcionEstado, OrdenCompraFila, ServicioFila } from '../core/modelos';

/** Vista de una cotización: datos, detalle, totales y acciones (emitir, cambiar estado, versión, eliminar). */
@Component({
  selector: 'app-cotizacion-detalle',
  imports: [FormsModule, RouterLink, SolesPipe, NumeroPipe, FechaPipe, FechaHoraPipe, ClaseEstadoPipe, CodigoPipe, CadenaDocumentos],
  templateUrl: './cotizacion-detalle.html',
})
export class CotizacionDetalle implements OnInit, OnChanges {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly dlgMotivo = viewChild<ElementRef<HTMLDialogElement>>('dlgMotivo');
  private readonly txtMotivo = viewChild<ElementRef<HTMLTextAreaElement>>('txtMotivo');

  readonly id = input.required<string>();
  readonly guardado = input<string>();
  readonly enviada = input<string>();

  protected c = signal<CotizacionResponse | null>(null);
  protected servicios = signal<ServicioFila[]>([]);
  /** Órdenes de compra al proveedor (se generan al aceptar). */
  protected compras = signal<OrdenCompraFila[]>([]);
  protected error = signal('');
  protected aviso = signal('');
  protected ocupado = signal(false);

  protected pendiente = signal<OpcionEstado | null>(null);
  protected motivo = signal('');
  protected errorMotivo = signal('');

  /** Conversación con el cliente (todas las versiones de la cotización). */
  protected comentarios = signal<Comentario[]>([]);
  protected mensaje = signal('');
  protected errorMensaje = signal('');

  ngOnInit() {
    if (this.guardado()) this.aviso.set('Cotización guardada correctamente.');
    if (this.enviada()) this.aviso.set('Cotización enviada. El cliente ya la ve en su cuenta y puede aceptarla.');
    const errorEnvio = history.state?.errorEnvio;
    if (errorEnvio) this.error.set('Se guardó el borrador, pero no se pudo enviar: ' + errorEnvio);
    this.cargar();
  }

  /** Al pasar de una versión a otra (chips de la cadena) Angular reutiliza esta pantalla: hay que volver a cargar. */
  ngOnChanges(cambios: SimpleChanges) {
    if (cambios['id'] && !cambios['id'].firstChange) {
      this.c.set(null);
      this.servicios.set([]);
      this.compras.set([]);
      this.comentarios.set([]);
      this.error.set('');
      this.aviso.set('');
      this.cargar();
    }
  }

  private async cargar() {
    try {
      this.c.set(await firstValueFrom(this.http.get<CotizacionResponse>(`/api/intranet/cotizaciones/${this.id()}`)));
      this.cargarServicios();
      this.cargarComentarios();
    } catch (e) {
      this.error.set(errorApi(e).mensaje);
    }
  }

  private cargarComentarios() {
    this.http
      .get<Comentario[]>(`/api/intranet/cotizaciones/${this.id()}/comentarios`)
      .subscribe((m) => this.comentarios.set(m));
  }

  /** Se puede escribir al cliente cuando ya ve la cotización y sigue abierta o aceptada. */
  protected admiteMensajes(estado: string) {
    return ['REQUIERE_VISITA', 'EMITIDA', 'EN_NEGOCIACION', 'SIN_RESPUESTA', 'ACEPTADA'].includes(estado);
  }

  protected textoAccion(accion: string | null) {
    if (accion === 'ACEPTADA') return 'Aceptó';
    if (accion === 'RECHAZADA') return 'Rechazó';
    if (accion === 'EN_NEGOCIACION') return 'Pidió cambios';
    return '';
  }

  protected async enviarMensaje() {
    const c = this.c();
    const texto = this.mensaje().trim();
    if (!c) return;
    if (!texto) {
      this.errorMensaje.set('Escribe un mensaje.');
      return;
    }
    this.errorMensaje.set('');
    this.ocupado.set(true);
    try {
      this.comentarios.set(
        await firstValueFrom(
          this.http.post<Comentario[]>(`/api/intranet/cotizaciones/${c.id}/comentarios`, { mensaje: texto }),
        ),
      );
      this.mensaje.set('');
    } catch (e) {
      const err = errorApi(e);
      this.errorMensaje.set(err.errores[0]?.mensaje ?? err.mensaje);
    } finally {
      this.ocupado.set(false);
    }
  }

  private cargarServicios() {
    this.http
      .get<ServicioFila[]>('/api/intranet/servicios', { params: { cotizacionId: this.id() } })
      .subscribe((s) => this.servicios.set(s));
    this.http
      .get<OrdenCompraFila[]>('/api/intranet/compras', { params: { cotizacionId: this.id() } })
      .subscribe((o) => this.compras.set(o));
  }

  protected textoBoton(op: OpcionEstado) {
    if (op.valor === 'EMITIDA') return 'Emitir';
    if (op.valor === 'ANULADA') return this.c()?.estado === 'BORRADOR' ? 'Cerrar sin cobrar' : 'Anular';
    if (op.valor === 'REQUIERE_VISITA') return 'Requiere visita técnica';
    return 'Marcar: ' + op.etiqueta;
  }

  protected claseBoton(op: OpcionEstado) {
    if (op.valor === 'EMITIDA') return 'btn btn-primario';
    if (op.valor === 'REQUIERE_VISITA') return 'btn';
    if (op.valor === 'ANULADA') return 'btn btn-peligro';
    return 'btn';
  }

  /** El precio del proveedor cambió después de cotizar (la línea conserva el original). */
  protected precioCambiado(costoActual: number | null, costo: number | null) {
    return costoActual != null && costo != null && Number(costoActual) !== Number(costo);
  }

  protected elegirEstado(op: OpcionEstado) {
    if (op.requiereMotivo) {
      this.pendiente.set(op);
      this.motivo.set('');
      this.errorMotivo.set('');
      // Se limpia también la caja ya mismo: ngModel la vacía recién en el siguiente ciclo y,
      // si se escribe en ese instante, el texto anterior se mezclaba con el nuevo.
      const caja = this.txtMotivo()?.nativeElement;
      if (caja) caja.value = '';
      this.dlgMotivo()?.nativeElement.showModal();
      return;
    }
    if (op.valor === 'EMITIDA' && !confirm('¿Emitir la cotización? Los precios quedarán fijos y ya no podrás editar el borrador.')) {
      return;
    }
    this.enviarEstado(op.valor, null);
  }

  protected confirmarMotivo() {
    const m = this.motivo().trim();
    if (!m) {
      this.errorMotivo.set('Indica el motivo.');
      return;
    }
    this.dlgMotivo()?.nativeElement.close();
    this.enviarEstado(this.pendiente()!.valor, m);
  }

  protected cerrarMotivo() {
    this.dlgMotivo()?.nativeElement.close();
  }

  private async enviarEstado(estado: string, motivo: string | null) {
    const c = this.c();
    if (!c) return;
    this.mensajes();
    this.ocupado.set(true);
    try {
      const r = await firstValueFrom(
        this.http.post<CotizacionResponse>(`/api/intranet/cotizaciones/${c.id}/estado`, {
          estado,
          motivo,
          filaVersion: c.filaVersion,
        }),
      );
      this.c.set(r);
      if (estado === 'REQUIERE_VISITA' || estado === 'ACEPTADA') {
        // Se abre de una vez la orden recién creada para asignar técnico y fecha.
        const tipo = estado === 'REQUIERE_VISITA' ? 'VISITA' : 'INSTALACION';
        const lista = await firstValueFrom(this.http.get<ServicioFila[]>('/api/intranet/servicios', { params: { cotizacionId: c.id } }));
        const orden = lista.find((s) => s.tipo === tipo && s.estado === 'PENDIENTE');
        if (orden) {
          await this.router.navigate(['/intranet/servicios', orden.id]);
          return;
        }
      }
      this.cargarServicios();
      this.aviso.set(
        estado === 'REQUIERE_VISITA'
          ? 'Se creó la orden de visita técnica. Asígnale un técnico en Servicios técnicos. La cotización sigue editable.'
          : estado === 'ACEPTADA'
            ? 'Cotización aceptada. Se generó la orden de instalación: asígnale un técnico.'
            : 'Estado actualizado: ' + r.estadoEtiqueta + '.',
      );
    } catch (e) {
      this.mostrarError(e);
    } finally {
      this.ocupado.set(false);
    }
  }

  protected async nuevaVersion() {
    const c = this.c();
    if (!c || !confirm('Se abrirá una copia para corregir. Al enviarla, reemplaza a esta. ¿Continuar?')) return;
    this.mensajes();
    this.ocupado.set(true);
    try {
      const r = await firstValueFrom(this.http.post<CotizacionResponse>(`/api/intranet/cotizaciones/${c.id}/nueva-version`, {}));
      await this.router.navigate(['/intranet/cotizaciones', r.id, 'editar']);
    } catch (e) {
      this.mostrarError(e);
    } finally {
      this.ocupado.set(false);
    }
  }

  protected async eliminar() {
    const c = this.c();
    if (!c || !confirm('Se eliminará el borrador y todas sus líneas. ¿Continuar?')) return;
    this.mensajes();
    this.ocupado.set(true);
    try {
      await firstValueFrom(this.http.delete(`/api/intranet/cotizaciones/${c.id}`));
      await this.router.navigate(['/intranet/cotizaciones']);
    } catch (e) {
      this.mostrarError(e);
    } finally {
      this.ocupado.set(false);
    }
  }

  protected imprimir() {
    window.print();
  }

  private mensajes() {
    this.error.set('');
    this.aviso.set('');
  }

  private mostrarError(e: unknown) {
    const err = errorApi(e);
    const detalle = err.tipo === 'VALIDACION' && err.errores.length ? err.errores.map((x) => x.mensaje).join('. ') : err.mensaje;
    this.error.set(detalle);
  }
}
