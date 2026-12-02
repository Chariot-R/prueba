import { HttpClient } from '@angular/common/http';
import { Component, ElementRef, inject, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { errorApi, erroresPorCampo } from '../core/errores';
import { CuentaTecnico, TecnicoFila } from '../core/modelos';

/** Registro de técnicos (4.3): especialidad, zona, teléfono y la cuenta con la que entran a su panel. */
@Component({
  selector: 'app-admin-tecnicos',
  imports: [FormsModule],
  template: `
    <header class="cabecera">
      <div>
        <h1>Técnicos</h1>
        <div class="sub">Datos, especialidad y zona de trabajo. Enlaza cada técnico con su cuenta para que vea sus órdenes.</div>
      </div>
      <div class="acciones"><button class="btn btn-primario" type="button" (click)="nuevo()">Nuevo técnico</button></div>
    </header>
    <div class="pagina">
      @if (error()) { <div class="alerta alerta-error">{{ error() }}</div> }
      @if (aviso()) { <div class="alerta alerta-ok">{{ aviso() }}</div> }
      <div class="alerta alerta-info">
        Al crear un usuario con rol Técnico en Usuarios, se registra aquí automáticamente. Completa su especialidad y zona.
      </div>
      <section class="tarjeta">
        <div class="tabla-envoltura">
          <table>
            <thead><tr><th>Nombre</th><th>Especialidad</th><th>Zona</th><th>Teléfono</th><th>Cuenta</th><th>Estado</th><th>Acciones</th></tr></thead>
            <tbody>
              @for (t of tecnicos(); track t.id) {
                <tr [class.inactivo]="!t.activo">
                  <td><strong>{{ t.nombre }}</strong></td>
                  <td>{{ t.especialidad ?? '—' }}</td>
                  <td>{{ t.zona ?? '—' }}</td>
                  <td>{{ t.telefono ?? '—' }}</td>
                  <td>
                    @if (t.usuarioEmail) { {{ t.usuarioEmail }} }
                    @else { <span class="estado estado-aviso">Sin cuenta: no verá sus órdenes</span> }
                  </td>
                  <td><span [class]="'estado ' + (t.activo ? 'estado-activo' : 'estado-baja')">{{ t.activo ? 'Activo' : 'Inactivo' }}</span></td>
                  <td>
                    <div class="acciones">
                      <button class="btn btn-chico" type="button" (click)="editar(t)">Editar</button>
                      <button class="btn btn-chico" type="button" (click)="activar(t)">{{ t.activo ? 'Desactivar' : 'Activar' }}</button>
                    </div>
                  </td>
                </tr>
              } @empty {
                <tr><td colspan="7" class="vacio">No hay técnicos registrados.</td></tr>
              }
            </tbody>
          </table>
        </div>
      </section>
    </div>

    <dialog #dlg>
      <h3>{{ editandoId() ? 'Editar técnico' : 'Nuevo técnico' }}</h3>
      @if (errores()['general']; as m) { <div class="alerta alerta-error">{{ m }}</div> }
      <form (ngSubmit)="guardar()">
        <div class="campo">
          <label for="tNombre">Nombre <span class="req">*</span></label>
          <input id="tNombre" name="tNombre" maxlength="100" [(ngModel)]="form.nombre" [class.invalido]="errores()['nombre']" />
          @if (errores()['nombre']; as m) { <div class="msg-error">{{ m }}</div> }
        </div>
        <div class="dos-columnas">
          <div class="campo">
            <label for="tEsp">Especialidad</label>
            <input id="tEsp" name="tEsp" maxlength="60" placeholder="CCTV, redes, cerco eléctrico..." [(ngModel)]="form.especialidad" />
          </div>
          <div class="campo">
            <label for="tZona">Zona de trabajo</label>
            <input id="tZona" name="tZona" maxlength="60" placeholder="Lima Norte, Lima Este..." [(ngModel)]="form.zona" />
          </div>
        </div>
        <div class="campo">
          <label for="tTel">Teléfono</label>
          <input id="tTel" name="tTel" maxlength="15" [(ngModel)]="form.telefono" [class.invalido]="errores()['telefono']" />
          @if (errores()['telefono']; as m) { <div class="msg-error">{{ m }}</div> }
        </div>
        <div class="campo">
          <label for="tCuenta">Cuenta de usuario (rol Técnico)</label>
          <select id="tCuenta" name="tCuenta" [(ngModel)]="form.usuarioId" [class.invalido]="errores()['usuarioId']">
            <option [ngValue]="null">Sin cuenta</option>
            @for (c of cuentas(); track c.id) { <option [ngValue]="c.id">{{ c.nombre }} · {{ c.email }}</option> }
          </select>
          @if (errores()['usuarioId']; as m) { <div class="msg-error">{{ m }}</div> }
        </div>
        <div class="pie">
          <button class="btn" type="button" (click)="cerrar()">Cancelar</button>
          <button class="btn btn-primario" type="submit">Guardar</button>
        </div>
      </form>
    </dialog>
  `,
})
export class AdminTecnicos {
  private readonly http = inject(HttpClient);
  private readonly dlg = viewChild<ElementRef<HTMLDialogElement>>('dlg');

  protected tecnicos = signal<TecnicoFila[]>([]);
  protected cuentas = signal<CuentaTecnico[]>([]);
  protected error = signal('');
  protected aviso = signal('');
  protected errores = signal<Record<string, string>>({});
  protected editandoId = signal<number | null>(null);
  protected form = { nombre: '', especialidad: '', zona: '', telefono: '', usuarioId: null as number | null };

  constructor() {
    this.cargar();
  }

  private cargar() {
    this.http.get<TecnicoFila[]>('/api/intranet/tecnicos').subscribe({
      next: (t) => this.tecnicos.set(t),
      error: (e) => this.error.set(errorApi(e).mensaje),
    });
    this.http.get<CuentaTecnico[]>('/api/intranet/tecnicos/cuentas').subscribe((c) => this.cuentas.set(c));
  }

  protected nuevo() {
    this.editandoId.set(null);
    this.form = { nombre: '', especialidad: '', zona: '', telefono: '', usuarioId: null };
    this.errores.set({});
    this.dlg()?.nativeElement.showModal();
  }

  protected editar(t: TecnicoFila) {
    this.editandoId.set(t.id);
    this.form = { nombre: t.nombre, especialidad: t.especialidad ?? '', zona: t.zona ?? '', telefono: t.telefono ?? '', usuarioId: t.usuarioId };
    this.errores.set({});
    this.dlg()?.nativeElement.showModal();
  }

  protected cerrar() {
    this.dlg()?.nativeElement.close();
  }

  protected async guardar() {
    this.errores.set({});
    const id = this.editandoId();
    try {
      await firstValueFrom(id ? this.http.put(`/api/intranet/tecnicos/${id}`, this.form) : this.http.post('/api/intranet/tecnicos', this.form));
      this.cerrar();
      this.aviso.set(id ? 'Técnico actualizado.' : 'Técnico registrado.');
      this.cargar();
    } catch (e) {
      const err = errorApi(e);
      const campos = erroresPorCampo(err);
      this.errores.set(Object.keys(campos).length ? campos : { general: err.mensaje });
    }
  }

  protected async activar(t: TecnicoFila) {
    if (t.activo && !confirm(`¿Desactivar a ${t.nombre}? Ya no se le podrán asignar servicios.`)) return;
    try {
      await firstValueFrom(this.http.put(`/api/intranet/tecnicos/${t.id}/activo`, { activo: !t.activo }));
      this.cargar();
    } catch (e) {
      this.error.set(errorApi(e).mensaje);
    }
  }
}
