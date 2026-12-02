import { HttpClient, HttpParams } from '@angular/common/http';
import { Component, ElementRef, OnChanges, OnInit, SimpleChanges, inject, input, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { errorApi, erroresPorCampo } from '../core/errores';
import { CodigoPipe, FechaHoraPipe } from '../core/formato';
import { Disponibilidad, OrdenCompraFila, ServicioDetalle as Detalle } from '../core/modelos';
import { InformeVista } from './informe-vista';
import { CadenaDocumentos } from './cadena-documentos';
import { ActasLista } from '../actas/actas-lista';


/** "2026-11-13T09:00" para los campos datetime-local. */
interface HorarioDia {
  abre: string;
  cierra: string;
}
interface Horario {
  texto: string;
  /** 0 = domingo ... 6 = sábado; un día sin atención no aparece. */
  dias: Record<string, HorarioDia>;
  anticipacionMinutos: number;
}

/** Cada cuántos minutos se ofrecen horas para elegir. */
const PASO = 30;
const NOMBRE_DIA = ['domingo', 'lunes', 'martes', 'miércoles', 'jueves', 'viernes', 'sábado'];
const aMin = (h: string) => Number(h.slice(0, 2)) * 60 + Number(h.slice(3, 5));
const aHora = (m: number) => String(Math.floor(m / 60)).padStart(2, '0') + ':' + String(m % 60).padStart(2, '0');

function aLocal(d: Date): string {
  const p = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(d.getHours())}:${p(d.getMinutes())}`;
}

/** Detalle de una orden de servicio: asignar técnico y horario (HU-05, HU-06), reprogramar, anular y ver el informe. */
@Component({
  selector: 'app-servicio-detalle',
  imports: [FormsModule, RouterLink, FechaHoraPipe, CodigoPipe, InformeVista, ActasLista, CadenaDocumentos],
  templateUrl: './servicio-detalle.html',
})
export class ServicioDetalle implements OnInit, OnChanges {
  private readonly http = inject(HttpClient);
  private readonly dlgAnular = viewChild<ElementRef<HTMLDialogElement>>('dlgAnular');
  private readonly txtAnular = viewChild<ElementRef<HTMLTextAreaElement>>('txtAnular');

  readonly id = input.required<string>();

  protected d = signal<Detalle | null>(null);
  /** Compras de la cotización (en una instalación: avisar si faltan recibir equipos). */
  protected compras = signal<OrdenCompraFila[]>([]);
  protected error = signal('');
  protected aviso = signal('');
  protected errores = signal<Record<string, string>>({});
  protected guardando = signal(false);
  protected tecnicos = signal<Disponibilidad[]>([]);
  protected horario = signal<Horario | null>(null);
  /** Fecha y hora por separado: la hora se elige de una lista que solo tiene horas dentro del horario de atención. */
  protected partes = { fechaInicio: '', horaInicio: '', fechaFin: '', horaFin: '' };

  protected prog = { tecnicoId: null as number | null, inicio: '', fin: '', direccion: '', motivo: '' };
  protected motivoAnulacion = signal('');
  protected errorAnulacion = signal('');

  async ngOnInit() {
    try {
      this.horario.set(await firstValueFrom(this.http.get<Horario>('/api/intranet/servicios/horario')));
    } catch {
      /* sin horario igual se puede ver el servicio; el servidor valida al guardar */
    }
    await this.cargar();
  }

  /** Al pasar de una OS a otra (chips de la cadena) Angular reutiliza esta pantalla: hay que volver a cargar. */
  ngOnChanges(cambios: SimpleChanges) {
    if (cambios['id'] && !cambios['id'].firstChange) {
      this.d.set(null);
      this.compras.set([]);
      this.error.set('');
      this.aviso.set('');
      this.errores.set({});
      this.cargar();
    }
  }

  // ------------------------------------------------------------ fecha y hora dentro del horario

  protected hoy() {
    return aLocal(new Date()).slice(0, 10);
  }

  private diaDe(fecha: string): HorarioDia | null {
    if (!fecha) return null;
    const d = new Date(fecha + 'T00:00');
    return this.horario()?.dias[String(d.getDay())] ?? null;
  }

  /** Mensaje cuando la fecha elegida no tiene horas disponibles. */
  protected sinHoras(fecha: string, esInicio: boolean) {
    if (!fecha) return '';
    if (!this.diaDe(fecha)) return 'El ' + NOMBRE_DIA[new Date(fecha + 'T00:00').getDay()] + ' no se atiende. Elige otro día.';
    if (esInicio && fecha < this.hoy()) return 'La fecha ya pasó.';
    return esInicio ? 'Ya no quedan horas disponibles para ese día. Elige otro día.' : 'Elige una hora de fin posterior al inicio.';
  }

  /** Horas de inicio: desde que abre hasta media hora antes del cierre (si es hoy, con la anticipación mínima). */
  protected horasInicio(): string[] {
    const dia = this.diaDe(this.partes.fechaInicio);
    if (!dia || this.partes.fechaInicio < this.hoy()) return [];
    let desde = aMin(dia.abre);
    if (this.partes.fechaInicio === this.hoy()) {
      const ahora = new Date();
      const min = ahora.getHours() * 60 + ahora.getMinutes() + (this.horario()?.anticipacionMinutos ?? 0);
      desde = Math.max(desde, Math.ceil(min / PASO) * PASO);
    }
    const r: string[] = [];
    for (let m = desde; m <= aMin(dia.cierra) - PASO; m += PASO) r.push(aHora(m));
    return r;
  }

  /** Horas de fin: dentro del horario de ese día y, si es el mismo día, después del inicio. */
  protected horasFin(): string[] {
    const dia = this.diaDe(this.partes.fechaFin);
    if (!dia || !this.partes.fechaFin || this.partes.fechaFin < this.partes.fechaInicio) return [];
    let desde = aMin(dia.abre) + PASO;
    if (this.partes.fechaFin === this.partes.fechaInicio && this.partes.horaInicio) {
      desde = Math.max(desde, aMin(this.partes.horaInicio) + PASO);
    }
    const r: string[] = [];
    for (let m = desde; m <= aMin(dia.cierra); m += PASO) r.push(aHora(m));
    return r;
  }

  protected cambiarFechaInicio(valor: string) {
    this.partes.fechaInicio = valor;
    // La mayoría de trabajos terminan el mismo día; si dura más, se cambia la fecha de fin después
    this.partes.fechaFin = valor;
    this.cambiarHoraInicio(this.horasInicio().includes(this.partes.horaInicio) ? this.partes.horaInicio : (this.horasInicio()[0] ?? ''));
  }

  protected cambiarHoraInicio(valor: string) {
    this.partes.horaInicio = valor;
    this.ajustarFin();
    this.sincronizar();
  }

  protected cambiarFechaFin(valor: string) {
    this.partes.fechaFin = valor;
    this.ajustarFin();
    this.sincronizar();
  }

  protected cambiarHoraFin(valor: string) {
    this.partes.horaFin = valor;
    this.sincronizar();
  }

  /** Si la hora de fin quedó fuera de las opciones, propone una: +2 h en visitas, el cierre en instalaciones. */
  private ajustarFin() {
    const op = this.horasFin();
    if (op.includes(this.partes.horaFin)) return;
    const visita = this.d()?.servicio.tipo === 'VISITA';
    const objetivo = this.partes.horaInicio ? aMin(this.partes.horaInicio) + (visita ? 120 : 480) : 0;
    this.partes.horaFin = op.find((h) => aMin(h) >= objetivo) ?? op[op.length - 1] ?? '';
  }

  private sincronizar() {
    const p = this.partes;
    this.prog.inicio = p.fechaInicio && p.horaInicio ? `${p.fechaInicio}T${p.horaInicio}` : '';
    this.prog.fin = p.fechaFin && p.horaFin ? `${p.fechaFin}T${p.horaFin}` : '';
    this.cargarDisponibilidad();
  }

  /** Separa prog.inicio / prog.fin en fecha y hora para el formulario. */
  private partir() {
    this.partes = {
      fechaInicio: this.prog.inicio.slice(0, 10),
      horaInicio: this.prog.inicio.slice(11, 16),
      fechaFin: this.prog.fin.slice(0, 10),
      horaFin: this.prog.fin.slice(11, 16),
    };
  }

  /** Mantiene en la lista la hora ya guardada aunque hoy no esté disponible (p. ej. un servicio de esta mañana). */
  protected conActual(opciones: string[], actual: string) {
    return actual && !opciones.includes(actual) ? [actual, ...opciones] : opciones;
  }

  /** Órdenes de compra todavía no recibidas (por recibir). */
  protected comprasPorRecibir() {
    return this.compras().filter((o) => o.estado === 'PENDIENTE' || o.estado === 'PEDIDA');
  }

  private async cargar() {
    try {
      const d = await firstValueFrom(this.http.get<Detalle>(`/api/intranet/servicios/${this.id()}`));
      this.d.set(d);
      const s = d.servicio;
      if (s.tipo === 'INSTALACION') {
        this.http.get<OrdenCompraFila[]>('/api/intranet/compras', { params: { cotizacionId: s.cotizacionId } })
          .subscribe((o) => this.compras.set(o.filter((x) => x.estado !== 'ANULADA')));
      }
      if (s.inicio && s.fin) {
        this.prog = { tecnicoId: s.tecnicoId, inicio: s.inicio.slice(0, 16), fin: s.fin.slice(0, 16), direccion: s.direccion ?? '', motivo: '' };
        this.partir();
      } else {
        // Sugerencia: el próximo día hábil a las 9:00 (Ventas la cambia por la que acordó con el cliente)
        const inicio = new Date();
        inicio.setDate(inicio.getDate() + 1);
        if (inicio.getDay() === 0) inicio.setDate(inicio.getDate() + 1);
        inicio.setHours(9, 0, 0, 0);
        const fin = new Date(inicio.getTime() + (s.tipo === 'VISITA' ? 2 : 8) * 3600 * 1000);
        this.prog = { tecnicoId: null, inicio: aLocal(inicio), fin: aLocal(fin), direccion: s.direccion ?? '', motivo: '' };
        this.partir();
        // Que la sugerencia quede dentro del horario (p. ej. un sábado termina a las 13:00)
        if (!this.horasInicio().includes(this.partes.horaInicio)) this.partes.horaInicio = this.horasInicio()[0] ?? '';
        this.ajustarFin();
        this.sincronizar();
      }
      this.cargarDisponibilidad();
    } catch (e) {
      this.error.set(errorApi(e).mensaje);
    }
  }

  protected programable() {
    const e = this.d()?.servicio.estado;
    return e === 'PENDIENTE' || e === 'PROGRAMADO';
  }

  protected esReprogramacion() {
    const s = this.d()?.servicio;
    if (!s || s.estado !== 'PROGRAMADO') return false;
    return s.tecnicoId !== this.prog.tecnicoId || s.inicio?.slice(0, 16) !== this.prog.inicio || s.fin?.slice(0, 16) !== this.prog.fin;
  }

  protected ocupados() {
    return this.tecnicos().filter((t) => !t.libre);
  }

  /** Muestra qué técnicos están libres en el horario elegido. */
  protected cargarDisponibilidad() {
    if (!this.prog.inicio || !this.prog.fin) return;
    const p = new HttpParams()
      .set('inicio', this.prog.inicio + ':00')
      .set('fin', this.prog.fin + ':00')
      .set('excluir', this.id());
    this.http.get<Disponibilidad[]>('/api/intranet/servicios/disponibilidad', { params: p }).subscribe((t) => this.tecnicos.set(t));
  }

  protected async programar() {
    this.errores.set({});
    this.error.set('');
    this.aviso.set('');
    this.guardando.set(true);
    try {
      const d = await firstValueFrom(
        this.http.put<Detalle>(`/api/intranet/servicios/${this.id()}/programacion`, {
          tecnicoId: this.prog.tecnicoId,
          inicio: this.prog.inicio ? this.prog.inicio + ':00' : null,
          fin: this.prog.fin ? this.prog.fin + ':00' : null,
          direccion: this.prog.direccion,
          motivo: this.prog.motivo || null,
          filaVersion: this.d()?.filaVersion,
        }),
      );
      this.d.set(d);
      this.prog.motivo = '';
      this.aviso.set(`Servicio programado con ${d.servicio.tecnicoNombre}. El técnico lo verá en su panel.`);
      this.cargarDisponibilidad();
    } catch (e) {
      const err = errorApi(e);
      const campos = erroresPorCampo(err);
      this.errores.set(campos);
      this.error.set(Object.keys(campos).length ? 'Revisa los datos marcados.' : err.mensaje);
    } finally {
      this.guardando.set(false);
    }
  }

  protected abrirAnular() {
    this.motivoAnulacion.set('');
    this.errorAnulacion.set('');
    // Vaciar la caja ya mismo (ngModel lo hace recién en el siguiente ciclo)
    const caja = this.txtAnular()?.nativeElement;
    if (caja) caja.value = '';
    this.dlgAnular()?.nativeElement.showModal();
  }

  protected cerrarAnular() {
    this.dlgAnular()?.nativeElement.close();
  }

  protected async anular() {
    if (!this.motivoAnulacion().trim()) {
      this.errorAnulacion.set('Indica el motivo.');
      return;
    }
    try {
      const d = await firstValueFrom(
        this.http.post<Detalle>(`/api/intranet/servicios/${this.id()}/anular`, { motivo: this.motivoAnulacion() }),
      );
      this.d.set(d);
      this.cerrarAnular();
      this.aviso.set('Servicio anulado.');
    } catch (e) {
      this.errorAnulacion.set(errorApi(e).mensaje);
    }
  }
}
