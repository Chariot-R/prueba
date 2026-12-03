import { HttpClient } from '@angular/common/http';
import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { errorApi, erroresPorCampo } from '../core/errores';
import { CodigoPipe, FechaHoraPipe } from '../core/formato';
import { Acta, ProductoOpcion, ServicioDetalle } from '../core/modelos';
import { ActasLista } from '../actas/actas-lista';
import { InformeVista } from './informe-vista';

interface MaterialEdit {
  productoId: number | null;
  descripcion: string;
  unidad: string;
  cantidad: string;
  sugerencias: ProductoOpcion[] | null;
}

/**
 * Una orden vista por el técnico (HU-07, HU-08): confirmar, iniciar, registrar el informe con
 * materiales y fotos, y finalizar. Diseñada para el celular.
 */
@Component({
  selector: 'app-orden-tecnico',
  imports: [FormsModule, RouterLink, FechaHoraPipe, CodigoPipe, InformeVista, ActasLista],
  templateUrl: './orden-tecnico.html',
})
export class OrdenTecnico implements OnInit {
  private readonly http = inject(HttpClient);
  readonly id = input.required<string>();

  protected d = signal<ServicioDetalle | null>(null);
  /** El informe se llena desde el día de la cita (el servidor también lo exige). */
  protected yaEsElDia = computed(() => {
    const inicio = this.d()?.servicio.inicio;
    if (!inicio) return false;
    const hoy = new Date();
    const dia = inicio.slice(0, 10);
    const hoyTexto = hoy.getFullYear() + '-' + String(hoy.getMonth() + 1).padStart(2, '0') + '-' + String(hoy.getDate()).padStart(2, '0');
    return hoyTexto >= dia;
  });
  protected error = signal('');
  protected aviso = signal('');
  protected errores = signal<Record<string, string>>({});
  protected ocupado = signal(false);
  protected subiendo = signal(false);

  protected informe = { actividades: '', datosLugar: '', observaciones: '' };
  protected materiales = signal<MaterialEdit[]>([]);
  private temporizador: ReturnType<typeof setTimeout> | undefined;

  private get base() {
    return `/api/intranet/tecnico/ordenes/${this.id()}`;
  }

  protected get urlFotos() {
    return `${this.base}/fotos`;
  }

  ngOnInit() {
    this.cargar();
  }

  private async cargar() {
    try {
      this.usar(await firstValueFrom(this.http.get<ServicioDetalle>(this.base)));
    } catch (e) {
      this.error.set(errorApi(e).mensaje);
    }
  }

  private usar(d: ServicioDetalle) {
    this.d.set(d);
    const i = d.informe;
    this.informe = { actividades: i?.actividades ?? '', datosLugar: i?.datosLugar ?? '', observaciones: i?.observaciones ?? '' };
    this.materiales.set(
      (i?.materiales ?? []).map((m) => ({
        productoId: m.productoId, descripcion: m.descripcion, unidad: m.unidad, cantidad: String(Number(m.cantidad)), sugerencias: null,
      })),
    );
  }

  private async accion(ruta: string, aviso: string) {
    this.error.set('');
    this.aviso.set('');
    this.errores.set({});
    this.ocupado.set(true);
    try {
      this.usar(await firstValueFrom(this.http.post<ServicioDetalle>(`${this.base}/${ruta}`, {})));
      this.aviso.set(aviso);
    } catch (e) {
      const err = errorApi(e);
      const campos = erroresPorCampo(err);
      this.errores.set(campos);
      this.error.set(Object.keys(campos).length ? 'Falta completar: ' + Object.values(campos).join(' ') : err.mensaje);
    } finally {
      this.ocupado.set(false);
    }
  }

  /** Solo se actualizan las actas: no se pierde lo que el técnico esté escribiendo en el informe. */
  protected actualizarActas(lista: Acta[]) {
    const actual = this.d();
    if (actual) this.d.set({ ...actual, actas: lista });
  }

  /** Guarda el informe y luego cierra la orden: un solo botón para el técnico. */
  protected async finalizar() {
    if (!confirm('¿Finalizar la orden? Después ya no podrás modificar el informe.')) return;
    if (!(await this.guardarInforme())) return;
    await this.accion('finalizar', 'Orden finalizada. Gracias.');
  }

  // ------------------------------------------------------------------ informe

  protected agregarMaterial() {
    this.materiales.update((m) => [...m, { productoId: null, descripcion: '', unidad: 'UND', cantidad: '1', sugerencias: null }]);
  }

  protected quitarMaterial(m: MaterialEdit) {
    this.materiales.update((lista) => lista.filter((x) => x !== m));
  }

  protected escribirMaterial(m: MaterialEdit, texto: string) {
    m.descripcion = texto;
    m.productoId = null;
    clearTimeout(this.temporizador);
    if (texto.trim().length < 2) {
      m.sugerencias = null;
      return;
    }
    this.temporizador = setTimeout(() => {
      this.http.get<ProductoOpcion[]>('/api/intranet/catalogo/productos', { params: { q: texto.trim() } }).subscribe({
        next: (lista) => {
          m.sugerencias = lista;
          this.materiales.update((x) => [...x]);
        },
        error: () => {},
      });
    }, 250);
  }

  protected elegirProducto(m: MaterialEdit, p: ProductoOpcion) {
    Object.assign(m, { productoId: p.id, descripcion: p.nombre, unidad: p.unidad, sugerencias: null });
    this.materiales.update((x) => [...x]);
  }

  protected cerrarSugerencias(m: MaterialEdit) {
    setTimeout(() => {
      m.sugerencias = null;
      this.materiales.update((x) => [...x]);
    }, 150);
  }

  protected async guardarInforme(): Promise<boolean> {
    this.error.set('');
    this.aviso.set('');
    this.errores.set({});
    this.ocupado.set(true);
    try {
      const d = await firstValueFrom(
        this.http.put<ServicioDetalle>(`${this.base}/informe`, {
          ...this.informe,
          materiales: this.materiales().map((m) => ({
            productoId: m.productoId,
            descripcion: m.descripcion,
            unidad: m.unidad,
            cantidad: Number(String(m.cantidad).replace(',', '.')) || null,
          })),
        }),
      );
      this.usar(d);
      this.aviso.set('Informe guardado.');
      return true;
    } catch (e) {
      const err = errorApi(e);
      const campos = erroresPorCampo(err);
      this.errores.set(campos);
      this.error.set(Object.keys(campos).length ? 'Revisa: ' + Object.values(campos).join(' ') : err.mensaje);
      return false;
    } finally {
      this.ocupado.set(false);
    }
  }

  protected async subirFoto(evento: Event) {
    const input = evento.target as HTMLInputElement;
    const archivo = input.files?.[0];
    input.value = '';
    if (!archivo) return;
    this.error.set('');
    this.subiendo.set(true);
    try {
      const datos = new FormData();
      datos.append('foto', archivo);
      const d = await firstValueFrom(this.http.post<ServicioDetalle>(`${this.base}/fotos`, datos));
      // Conserva lo que el técnico esté escribiendo; solo actualiza las fotos
      const actual = this.d();
      if (actual) this.d.set({ ...actual, informe: d.informe ? { ...(actual.informe ?? d.informe), fotos: d.informe.fotos } : null });
      this.aviso.set('Foto agregada.');
    } catch (e) {
      const err = errorApi(e);
      this.error.set(err.errores[0]?.mensaje ?? err.mensaje);
    } finally {
      this.subiendo.set(false);
    }
  }

  protected async borrarFoto(fotoId: number) {
    if (!confirm('¿Quitar esta foto?')) return;
    try {
      const d = await firstValueFrom(this.http.delete<ServicioDetalle>(`${this.base}/fotos/${fotoId}`));
      const actual = this.d();
      if (actual && d.informe) this.d.set({ ...actual, informe: { ...(actual.informe ?? d.informe), fotos: d.informe.fotos } });
    } catch (e) {
      this.error.set(errorApi(e).mensaje);
    }
  }
}
