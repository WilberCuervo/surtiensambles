import { Injectable } from '@angular/core';


@Injectable({ providedIn: 'root' })
export class LastRouteService {
  private key = 'last_route';


  set(url: string): void {
    // evita guardar login
    if (!url || url === '/' || url.startsWith('/login')) return;
    localStorage.setItem(this.key, url);
  }


  get(): string | null {
    return localStorage.getItem(this.key);
  }


  clear(): void {
    localStorage.removeItem(this.key);
  }
}



