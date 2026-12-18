export interface NavigationItem {
  label: string;
  icon: string;
  route?: string;
  description?: string;
  /** Solo los elementos con ruta y disponibilidad explícita habilitan navegación. */
  available?: boolean;
}

export interface NavigationGroup {
  label: string;
  items: NavigationItem[];
}
