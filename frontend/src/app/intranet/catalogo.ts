import { HttpClient, HttpParams } from '@angular/common/http';
import { Component, ElementRef, inject, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { errorApi, erroresPorCampo } from '../core/errores';
import { FechaHoraPipe, FechaPipe, SolesPipe } from '../core/formato';
import { HistorialFila, Opcion, ProductoFila, ProductoRequest, ProveedorFila } from '../core/modelos';

/**
 * Catálogo (módulo 4.2, HU-03 y HU-04): productos con marca, modelo, categoría y precio
 * por proveedor. Sin stock: la empresa no tiene almacén; la disponibilidad es referencial
 * (si el proveedor lo tiene) y la compra se hace con la orden de compra al aceptar la cotización; historial de precios; proveedores.
 */
@Component({
  selector: 'app-catalogo',
  imports: [FormsModule, SolesPipe, FechaPipe, FechaHoraPipe],
  templateUrl: './catalogo.html',
})
export class Catalogo {
  private readonly http = inject(HttpClient);
  private readonly dlgProducto = viewChild<ElementRef<HTMLDialogElement>>('dlgProducto');
  private readonly dlgHistorial = viewChild<ElementRef<HTMLDialogElement>>('dlgHistorial');
  private readonly dlgProveedor = viewChild<ElementRef<HTMLDialogElement>>('dlgProveedor');

  protected pestana = signal<'productos' | 'proveedores'>('productos');
  protected categorias = signal<Opcion[]>([]);
  protected disponibilidades = signal<Opcion[]>([]);
  protected proveedores = signal<ProveedorFila[]>([]);
  protected productos = signal<ProductoFila[] | null>(null);
  protected error = signal('');
  protected aviso = signal('');

  protected filtros = { texto: '', categoria: '', proveedorId: '', incluirInactivos: false };

  // Formulario de producto
  protected editandoId = signal<number | null>(null);
  protected producto: ProductoRequest = this.productoVacio();
  protected erroresProducto = signal<Record<string, string>>({});
  protected guardando = signal(false);

  // Historial
  protected historialDe = signal<ProductoFila | null>(null);
  protected historial = signal<HistorialFila[]>([]);

  // Proveedor
  protected proveedorId = signal<number | null>(null);
  protected proveedor = { nombre: '', ruc: '', contacto: '', telefono: '' };
  protected erroresProveedor = signal<Record<string, string>>({});

  constructor() {
    this.http.get<Opcion[]>('/api/intranet/productos/categorias').subscribe((c) => this.categorias.set(c));
    this.http.get<Opcion[]>('/api/intranet/productos/disponibilidades').subscribe((d) => this.disponibilidades.set(d));
    this.cargarProveedores();
    this.buscar();
  }

  private productoVacio(): ProductoRequest {
    return { proveedorId: null, categoria: '', nombre: '', marca: '', modelo: '', unidad: 'UND', precio: null,
             disponibilidad: 'DISPONIBLE', conSerie: false };
  }

  private mensajes(error = '', aviso = '') {
    this.error.set(error);
    this.aviso.set(aviso);
  }

  // ------------------------------------------------------------------ productos

  protected buscar() {
    let p = new HttpParams();
    if (this.filtros.texto.trim()) p = p.set('texto', this.filtros.texto.trim());
    if (this.filtros.categoria) p = p.set('categoria', this.filtros.categoria);
    if (this.filtros.proveedorId) p = p.set('proveedorId', this.filtros.proveedorId);
    if (this.filtros.incluirInactivos) p = p.set('incluirInactivos', true);
    this.http.get<ProductoFila[]>('/api/intranet/productos', { params: p }).subscribe({
      next: (r) => this.productos.set(r),
      error: (e) => this.error.set(errorApi(e).mensaje),
    });
  }

  protected nuevoProducto() {
    this.editandoId.set(null);
    this.producto = this.productoVacio();
    this.erroresProducto.set({});
    this.dlgProducto()?.nativeElement.showModal();
  }

  protected editarProducto(p: ProductoFila) {
    this.editandoId.set(p.id);
    this.producto = {
      proveedorId: p.proveedorId,
      categoria: p.categoria,
      nombre: p.nombre,
      marca: p.marca ?? '',
      modelo: p.modelo ?? '',
      unidad: p.unidad,
      precio: Number(p.precio),
      disponibilidad: p.disponibilidad,
      conSerie: p.conSerie,
    };
    this.erroresProducto.set({});
    this.dlgProducto()?.nativeElement.showModal();
  }

  protected async guardarProducto() {
    this.erroresProducto.set({});
    this.guardando.set(true);
    const id = this.editandoId();
    try {
      await firstValueFrom(
        id
          ? this.http.put(`/api/intranet/productos/${id}`, this.producto)
          : this.http.post('/api/intranet/productos', this.producto),
      );
      this.dlgProducto()?.nativeElement.close();
      this.mensajes('', id ? 'Producto actualizado.' : 'Producto agregado al catálogo.');
      this.buscar();
      this.cargarProveedores();
    } catch (e) {
      const err = errorApi(e);
      const campos = erroresPorCampo(err);
      this.erroresProducto.set(Object.keys(campos).length ? campos : { general: err.mensaje });
    } finally {
      this.guardando.set(false);
    }
  }

  protected cerrarProducto() {
    this.dlgProducto()?.nativeElement.close();
  }

  protected async cambiarActivo(p: ProductoFila) {
    const texto = p.activo
      ? `¿Desactivar "${p.nombre}"? Ya no aparecerá al armar cotizaciones (las anteriores no cambian).`
      : `¿Activar "${p.nombre}"?`;
    if (!confirm(texto)) return;
    this.mensajes();
    try {
      await firstValueFrom(this.http.put(`/api/intranet/productos/${p.id}/activo`, { activo: !p.activo }));
      this.mensajes('', p.activo ? 'Producto desactivado.' : 'Producto activado.');
      this.buscar();
    } catch (e) {
      this.mensajes(errorApi(e).mensaje);
    }
  }

  protected async eliminar(p: ProductoFila) {
    if (!confirm(`¿Eliminar "${p.nombre}" del catálogo? No se puede deshacer.`)) return;
    this.mensajes();
    try {
      await firstValueFrom(this.http.delete(`/api/intranet/productos/${p.id}`));
      this.mensajes('', 'Producto eliminado.');
      this.buscar();
      this.cargarProveedores();
    } catch (e) {
      this.mensajes(errorApi(e).mensaje);
    }
  }

  protected verHistorial(p: ProductoFila) {
    this.historialDe.set(p);
    this.historial.set([]);
    this.dlgHistorial()?.nativeElement.showModal();
    this.http.get<HistorialFila[]>(`/api/intranet/productos/${p.id}/historial`).subscribe((h) => this.historial.set(h));
  }

  protected cerrarHistorial() {
    this.dlgHistorial()?.nativeElement.close();
  }

  // ------------------------------------------------------------------ proveedores

  private cargarProveedores() {
    this.http.get<ProveedorFila[]>('/api/intranet/proveedores').subscribe((p) => this.proveedores.set(p));
  }

  protected proveedoresActivos() {
    return this.proveedores().filter((p) => p.activo || p.id === this.producto.proveedorId);
  }

  protected nuevoProveedor() {
    this.proveedorId.set(null);
    this.proveedor = { nombre: '', ruc: '', contacto: '', telefono: '' };
    this.erroresProveedor.set({});
    this.dlgProveedor()?.nativeElement.showModal();
  }

  protected editarProveedor(p: ProveedorFila) {
    this.proveedorId.set(p.id);
    this.proveedor = { nombre: p.nombre, ruc: p.ruc ?? '', contacto: p.contacto ?? '', telefono: p.telefono ?? '' };
    this.erroresProveedor.set({});
    this.dlgProveedor()?.nativeElement.showModal();
  }

  protected async guardarProveedor() {
    this.erroresProveedor.set({});
    const id = this.proveedorId();
    try {
      await firstValueFrom(
        id
          ? this.http.put(`/api/intranet/proveedores/${id}`, this.proveedor)
          : this.http.post('/api/intranet/proveedores', this.proveedor),
      );
      this.dlgProveedor()?.nativeElement.close();
      this.mensajes('', id ? 'Proveedor actualizado.' : 'Proveedor registrado.');
      this.cargarProveedores();
    } catch (e) {
      const err = errorApi(e);
      const campos = erroresPorCampo(err);
      this.erroresProveedor.set(Object.keys(campos).length ? campos : { general: err.mensaje });
    }
  }

  protected cerrarProveedor() {
    this.dlgProveedor()?.nativeElement.close();
  }

  protected async activarProveedor(p: ProveedorFila) {
    if (p.activo && !confirm(`¿Desactivar a ${p.nombre}? Sus productos dejarán de aparecer al cotizar.`)) return;
    this.mensajes();
    try {
      await firstValueFrom(this.http.put(`/api/intranet/proveedores/${p.id}/activo`, { activo: !p.activo }));
      this.cargarProveedores();
    } catch (e) {
      this.mensajes(errorApi(e).mensaje);
    }
  }
}
