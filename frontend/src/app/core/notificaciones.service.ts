import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { BandejaNotificaciones, Notificacion } from './modelos';

/**
 * Notificaciones de Ventas y el administrador (lo que hicieron los clientes y técnicos).
 * El contador de la campana se consulta al entrar y luego cada 30 segundos.
 */
@Injectable({ providedIn: 'root' })
export class NotificacionesService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private temporizador: ReturnType<typeof setInterval> | undefined;

  readonly noLeidas = signal(0);

  iniciar() {
    this.detener();
    this.actualizarConteo();
    this.temporizador = setInterval(() => this.actualizarConteo(), 30_000);
  }

  detener() {
    if (this.temporizador) clearInterval(this.temporizador);
    this.temporizador = undefined;
  }

  actualizarConteo() {
    this.http.get<{ noLeidas: number }>('/api/intranet/notificaciones/conteo').subscribe({
      next: (r) => this.noLeidas.set(r.noLeidas),
      error: () => { /* sin sesión o sin red: se reintenta en el siguiente ciclo */ },
    });
  }

  async bandeja(): Promise<BandejaNotificaciones> {
    const b = await firstValueFrom(this.http.get<BandejaNotificaciones>('/api/intranet/notificaciones'));
    this.noLeidas.set(b.noLeidas);
    return b;
  }

  /** Marca la notificación como leída y va a la pantalla que corresponde. */
  async abrir(n: Notificacion) {
    if (!n.leida) {
      n.leida = true;
      try {
        const r = await firstValueFrom(this.http.post<{ noLeidas: number }>(`/api/intranet/notificaciones/${n.id}/leida`, {}));
        this.noLeidas.set(r.noLeidas);
      } catch { /* si falla, igual se abre la pantalla */ }
    }
    await this.router.navigateByUrl(n.enlace);
  }

  async leerTodas() {
    const r = await firstValueFrom(this.http.post<{ noLeidas: number }>('/api/intranet/notificaciones/leer-todas', {}));
    this.noLeidas.set(r.noLeidas);
  }
}
