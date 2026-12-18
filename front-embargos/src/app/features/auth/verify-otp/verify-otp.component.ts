import { CommonModule } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { safeReturnUrl } from '../../../core/navigation/return-url';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { AuthService } from '../../../core/services/auth.service';

@Component({
  selector: 'app-verify-otp',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, MatButtonModule, MatCardModule, MatFormFieldModule, MatInputModule, MatProgressSpinnerModule],
  templateUrl: './verify-otp.component.html',
  styleUrls: ['./verify-otp.component.scss'],
})
export class VerifyOtpComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  readonly isLoading = signal(false);
  readonly isResending = signal(false);
  errorMessage = '';
  successMessage = '';

  readonly form = this.fb.group({
    code: ['', [Validators.required, Validators.pattern(/^\d{6}$/)]],
  });

  ngOnInit(): void {
    if (!this.authService.hasPendingMfa()) {
      this.goBackToLogin();
    }
  }

  onSubmitOtp(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.errorMessage = '';
    this.successMessage = '';
    this.isLoading.set(true);
    this.authService.verifyMfa(this.form.controls.code.value!).subscribe({
      next: () => {
        this.isLoading.set(false);
        void this.router.navigateByUrl(safeReturnUrl(this.router, this.route.snapshot.queryParamMap.get('returnUrl')));
      },
      error: error => {
        this.isLoading.set(false);
        this.errorMessage = this.mfaErrorMessage(error?.status, 'No fue posible verificar el código.');
        this.form.controls.code.reset();
      },
    });
  }

  onResend(): void {
    this.errorMessage = '';
    this.successMessage = '';
    this.isResending.set(true);
    this.authService.resendMfa().subscribe({
      next: () => {
        this.isResending.set(false);
        this.successMessage = 'La solicitud de reenvío fue recibida. Verifica tu correo.';
      },
      error: error => {
        this.isResending.set(false);
        this.errorMessage = this.mfaErrorMessage(error?.status, 'No fue posible solicitar el reenvío.');
      },
    });
  }

  goBackToLogin(): void {
    this.authService.cancelMfa();
    void this.router.navigate(['/login'], { queryParams: {
      returnUrl: safeReturnUrl(this.router, this.route.snapshot.queryParamMap.get('returnUrl'))
    } });
  }

  private mfaErrorMessage(status: number | undefined, fallback: string): string {
    if (status === 0) return 'No fue posible conectar con el servicio de autenticación.';
    if (status === 400 || status === 401) return 'El código no es válido o el desafío venció.';
    if (status === 403) return 'No tiene autorización para completar esta verificación.';
    if (status === 429) return 'Se alcanzó el límite de intentos. Intente más tarde.';
    if (status && status >= 500) return 'El servicio de autenticación no está disponible. Intente más tarde.';
    return fallback;
  }
}
