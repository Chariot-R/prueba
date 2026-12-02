import { HttpClient } from '@angular/common/http';
import { Location } from '@angular/common';
import { Component, OnInit, inject, input, signal } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { errorApi } from '../core/errores';
import { CodigoPipe, FechaHoraPipe } from '../core/formato';
import { Acta } from '../core/modelos';
import { SesionService } from '../core/sesion.service';

/**
 * Acta de retiro de equipo lista para imprimir o guardar en PDF (el navegador lo hace con "Imprimir").
 * La abren el cliente (/mi-cuenta/actas/:id) y el personal (/intranet/actas/:id).
 */
@Component({
  selector: 'app-acta-documento',
  imports: [FechaHoraPipe, CodigoPipe],
  template: `
    <div class="acta-barra no-imprimir">
      <button class="btn" type="button" (click)="volver()">Volver</button>
      @if (a()) { <button class="btn btn-primario" type="button" (click)="imprimir()">Imprimir o guardar PDF</button> }
    </div>

    @if (a(); as a) {
      <main class="acta-hoja">
        <header class="acta-hoja-cabecera">
          <div>
            <div class="acta-marca"><span class="marca-icono">TI</span> TI SOLUTIONS</div>
            <div class="acta-empresa">Seguridad electrónica, redes y soporte técnico</div>
          </div>
          <div class="acta-titulo">
            <h1>Acta de retiro de equipo</h1>
            <div class="acta-codigo">{{ a.codigo }}</div>
            <div>{{ a.fechaRetiro | fechaHora }}</div>
          </div>
        </header>

        <section>
          <h2>Cliente</h2>
          <table class="acta-tabla">
            <tr><th>Nombre o razón social</th><td>{{ a.clienteNombre }}</td><th>{{ a.clienteDocumento.length === 11 ? 'RUC' : 'DNI' }}</th><td>{{ a.clienteDocumento }}</td></tr>
            <tr><th>Dirección</th><td>{{ a.direccion ?? '—' }}</td><th>Teléfono</th><td>{{ a.clienteTelefono ?? '—' }}</td></tr>
          </table>
        </section>

        <section>
          <h2>Servicio</h2>
          <table class="acta-tabla">
            <tr><th>Orden</th><td>{{ a.servicioId | codigo:'OS' }} · {{ a.servicioTipo }}</td><th>Cotización</th><td>{{ a.cotizacion }}</td></tr>
            <tr><th>Técnico que retira</th><td colspan="3">{{ a.tecnico }}</td></tr>
          </table>
        </section>

        <section>
          <h2>Equipo retirado</h2>
          <table class="acta-tabla">
            <tr><th>Equipo</th><td colspan="3">{{ a.descripcion }}</td></tr>
            <tr><th>Marca</th><td>{{ a.marca ?? '—' }}</td><th>Modelo</th><td>{{ a.modelo ?? '—' }}</td></tr>
            <tr><th>N.° de serie</th><td colspan="3"><strong>{{ a.serie }}</strong></td></tr>
            <tr><th>Estado en que se recibe</th><td colspan="3">{{ a.estadoFisico }}</td></tr>
            <tr><th>Accesorios</th><td colspan="3">{{ a.accesorios ?? 'Ninguno' }}</td></tr>
            <tr><th>Falla reportada</th><td colspan="3">{{ a.falla }}</td></tr>
            <tr><th>Garantía</th><td colspan="3">{{ a.aplicaGarantia ? 'Aplica. ' : 'No aplica. ' }}{{ a.garantiaDetalle }}</td></tr>
          </table>
        </section>

        <section>
          <h2>Seguimiento del equipo</h2>
          <table class="acta-tabla">
            <tr><th>Estado actual</th><td colspan="3"><strong>{{ a.estadoEtiqueta }}</strong>@if (a.nota) { · {{ a.nota }} }</td></tr>
            <tr><th>En taller</th><td>{{ a.fechaTaller | fechaHora }}</td><th>Enviado a garantía</th><td>{{ a.fechaGarantia | fechaHora }}</td></tr>
            <tr><th>Listo</th><td>{{ a.fechaListo | fechaHora }}</td><th>Devuelto</th><td>{{ a.fechaDevolucion | fechaHora }}</td></tr>
            @if (a.observacionDevolucion) { <tr><th>Devolución</th><td colspan="3">{{ a.observacionDevolucion }}</td></tr> }
          </table>
        </section>

        <section class="acta-conformidad">
          <div class="acta-firma">
            <div class="acta-firma-titulo">Entrega el equipo (cliente)</div>
            <div>{{ a.clienteNombre }}</div>
            <div class="acta-firma-estado">
              {{ a.confirmadoRetiro ? 'Conformidad registrada en su cuenta el ' + (a.confirmadoRetiro | fechaHora) : 'Conformidad pendiente' }}
            </div>
          </div>
          <div class="acta-firma">
            <div class="acta-firma-titulo">Recibe el equipo (TI Solutions)</div>
            <div>{{ a.tecnico }}, técnico</div>
            <div class="acta-firma-estado">Registrado el {{ a.fechaRetiro | fechaHora }}</div>
          </div>
          @if (a.fechaDevolucion) {
            <div class="acta-firma">
              <div class="acta-firma-titulo">Devolución recibida (cliente)</div>
              <div>{{ a.clienteNombre }}</div>
              <div class="acta-firma-estado">
                {{ a.confirmadoDevolucion ? 'Conformidad registrada en su cuenta el ' + (a.confirmadoDevolucion | fechaHora) : 'Conformidad pendiente' }}
              </div>
            </div>
          }
        </section>

        <p class="acta-pie">
          El cliente declara que el equipo se entrega en el estado descrito. TI Solutions se compromete a devolverlo
          reparado, reemplazado o con el informe correspondiente. Documento generado por el sistema de TI Solutions.
        </p>
      </main>
    } @else if (error()) {
      <div class="pagina"><div class="alerta alerta-error">{{ error() }}</div></div>
    } @else {
      <div class="pagina"><p class="ayuda">Cargando...</p></div>
    }
  `,
})
export class ActaDocumento implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly ruta = inject(ActivatedRoute);
  private readonly sesion = inject(SesionService);
  private readonly location = inject(Location);
  private readonly router = inject(Router);
  readonly id = input.required<string>();

  protected a = signal<Acta | null>(null);
  protected error = signal('');

  async ngOnInit() {
    const cliente = this.ruta.snapshot.data['zona'] === 'cliente';
    const url = cliente
      ? `/api/portal/actas/${this.id()}`
      : this.sesion.personal()?.rol === 'TECNICO'
        ? `/api/intranet/tecnico/actas/${this.id()}`
        : `/api/intranet/servicios/actas/${this.id()}`;
    try {
      this.a.set(await firstValueFrom(this.http.get<Acta>(url)));
    } catch (e) {
      this.error.set(errorApi(e).mensaje);
    }
  }

  protected imprimir() {
    window.print();
  }

  /**
   * Si se llegó desde otra pantalla de la app, regresa a ella. Si el acta se abrió en una pestaña nueva
   * (o se recargó), no hay a dónde regresar: lleva a la orden del servicio, o a Mi cuenta si es el cliente.
   */
  protected volver() {
    if ((history.state?.navigationId ?? 1) > 1) {
      this.location.back();
      return;
    }
    const servicioId = this.a()?.servicioId;
    if (this.ruta.snapshot.data['zona'] === 'cliente' || !servicioId) {
      this.router.navigateByUrl(this.ruta.snapshot.data['zona'] === 'cliente' ? '/mi-cuenta' : '/intranet');
    } else if (this.sesion.personal()?.rol === 'TECNICO') {
      this.router.navigate(['/intranet/tecnico', servicioId]);
    } else {
      this.router.navigate(['/intranet/servicios', servicioId]);
    }
  }
}
