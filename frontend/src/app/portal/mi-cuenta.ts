import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { errorApi } from '../core/errores';
import { ClaseEstadoPipe, CodigoPipe, FechaPipe, SolesPipe } from '../core/formato';
import { MiCuenta } from '../core/modelos';
import { SesionService } from '../core/sesion.service';
import { claseEtapa } from './etapa';

/** "Mi cuenta" del cliente: sus datos, nueva solicitud de servicio, sus solicitudes y cotizaciones. */
@Component({
  selector: 'app-mi-cuenta',
  imports: [FormsModule, RouterLink, FechaPipe, SolesPipe, ClaseEstadoPipe, CodigoPipe],
  templateUrl: './mi-cuenta.html',
})
export class MiCuentaPagina {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  protected readonly sesion = inject(SesionService);

  protected datos = signal<MiCuenta | null>(null);
  protected error = signal('');
  protected aviso = signal('');
  protected descripcion = signal('');
  protected categoria = signal<string | null>(null);

  /** Los 3 servicios que ofrece la empresa en su página web. */
  protected readonly categorias = [
    { codigo: 'INSTALACION', nombre: 'Instalación', ayuda: 'Equipos nuevos: cámaras, alarmas, cerco eléctrico, redes, videoportero...' },
    { codigo: 'MANTENIMIENTO', nombre: 'Mantenimiento', ayuda: 'Revisión y limpieza preventiva de un sistema que ya tienes funcionando.' },
    { codigo: 'SOPORTE_TECNICO', nombre: 'Soporte técnico', ayuda: 'Algo falla o dejó de funcionar y necesitas que lo revisemos o reparemos.' },
  ];

  protected ayudaCategoria() {
    return this.categorias.find((c) => c.codigo === this.categoria())?.ayuda ?? '';
  }
  protected enviando = signal(false);

  constructor() {
    this.cargar();
  }

  private cargar() {
    this.http.get<MiCuenta>('/api/portal/mi-cuenta').subscribe({
      next: (d) => this.datos.set(d),
      error: (e) => this.error.set(errorApi(e).mensaje),
    });
  }

  protected async solicitar() {
    this.error.set('');
    this.aviso.set('');
    const d = this.descripcion().trim();
    if (!this.categoria()) {
      this.error.set('Elige el tipo de servicio que necesitas.');
      return;
    }
    if (d.length < 10) {
      this.error.set('Describe lo que necesitas (al menos 10 caracteres).');
      return;
    }
    this.enviando.set(true);
    try {
      await firstValueFrom(this.http.post('/api/portal/solicitudes', { categoria: this.categoria(), descripcion: d }));
      this.descripcion.set('');
      this.categoria.set(null);
      this.aviso.set('Recibimos tu solicitud. Un asesor de ventas te contactará pronto.');
      this.cargar();
    } catch (e) {
      const err = errorApi(e);
      this.error.set(err.errores[0]?.mensaje ?? err.mensaje);
    } finally {
      this.enviando.set(false);
    }
  }

  protected async salir() {
    await this.sesion.salirCliente();
    await this.router.navigate(['/login'], { queryParams: { salio: 1 } });
  }

  protected pendientes(d: MiCuenta) {
    return d.cotizaciones.filter((c) => c.requiereRespuesta).length;
  }

  protected claseEtapa(etapa: string) {
    return claseEtapa(etapa);
  }
}
