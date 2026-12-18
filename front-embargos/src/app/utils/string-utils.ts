/** Extrae el nombre del archivo sin extensión de una ruta */
export function extraerLabelSegura(ruta: string): string {
  if (!ruta) return '';

  const match = ruta.match(/\/([^\/]+)\.[^\/]+$/);
  return match ? match[1].split('_')[0] : '';
}

export function extraerNombreArchivoRegex(ruta: string): string {
  if (!ruta) return '';
  const match = ruta.match(/\/([^\/]+\.pdf)$/);
  return match ? match[1] : '';
}
