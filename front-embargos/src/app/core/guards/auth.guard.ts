// src/app/core/guards/auth.guard.ts
import { Injectable, inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';
import { map, take } from 'rxjs';

export const authGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);

  return auth.isLoggedIn().pipe(
    take(1),
    map(isLogged => /*{
      const valid = isLogged && !auth.isTokenExpired();
      return valid ? true : router.parseUrl('/');
      
    }*/
   (isLogged ? true : router.parseUrl('/'))
   )
  ) 
  
  //|| router.parseUrl('/');
};
