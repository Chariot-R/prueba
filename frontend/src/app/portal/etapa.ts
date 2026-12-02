/** Color del indicador de "en qué va" un trabajo del cliente. */
export function claseEtapa(etapa: string | null | undefined): string {
  const e = (etapa ?? '').toLowerCase();
  if (e.startsWith('esperando')) return 'estado estado-emitida';
  if (e.includes('negociación')) return 'estado estado-en-negociacion';
  if (e.includes('terminado')) return 'estado estado-aceptada';
  if (e.includes('rechazada') || e.includes('vencida')) return 'estado estado-rechazada';
  if (e.includes('instalación') || e.includes('mantenimiento') || e.includes('soporte') || e.includes('aceptada'))
    return 'estado estado-aceptada';
  if (e.includes('visita')) return 'estado estado-requiere-visita';
  return 'estado';
}
