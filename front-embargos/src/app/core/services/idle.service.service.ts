import { Injectable, NgZone } from '@angular/core';
import { fromEvent, merge, Subscription, timer } from 'rxjs';
import { throttleTime } from 'rxjs/operators';
import { Router } from '@angular/router';
import { AuthService } from './auth.service';
import { environment } from '../../../environments/environment.production';


@Injectable({ providedIn: 'root' })
export class IdleService {
  //private idleMs = environment.idleTimeoutMs ?? 60000;


  private activitySub?: Subscription;
  private timerSub?: Subscription;


  constructor(
    private ngZone: NgZone,
    private auth: AuthService,
    private router: Router
  ) { }


  start(): void {
    this.stop();


    // si no hay token, no iniciamos
    if (!this.auth.getToken()) return;


    const activity$ = merge(
      fromEvent(window, 'mousemove'),
      fromEvent(window, 'mousedown'),
      fromEvent(window, 'keydown'),
      fromEvent(window, 'scroll'),
      fromEvent(window, 'touchstart')
    ).pipe(throttleTime(500));


    this.ngZone.runOutsideAngular(() => {
      this.activitySub = activity$.subscribe(() => this.reset());
    });


    this.reset();
  }


  stop(): void {
    this.activitySub?.unsubscribe();
    this.timerSub?.unsubscribe();
    this.activitySub = undefined;
    this.timerSub = undefined;
  }


  /** Útil si quieres reiniciar el contador desde otro lado */
  reset(): void {
    this.timerSub?.unsubscribe();

    const remainingMs = this.auth.getTokenRemainingMs();


    if (remainingMs <= 0) {
      this.forceLogout();
      return;
    }

    const safeMarginMs = 20000;
    const idleMs = Math.max(remainingMs - safeMarginMs, 0);


    const epoch = this.auth.getSessionEpoch();
    this.timerSub = timer(idleMs).subscribe(() => {
      if (this.auth.isCurrentEpoch(epoch)) this.forceLogout();
    });
  }



  private forceLogout(): void {
    this.ngZone.run(() => {
      const epoch = this.auth.getSessionEpoch();
      const finish = () => {
        this.stop();
        if (this.auth.isCurrentEpoch(epoch + 1)) void this.router.navigate(['/']);
      };
      this.auth.logout().subscribe({
        complete: finish,
        error: finish
      });
    });


  }
}
