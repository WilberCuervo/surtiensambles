import { Component, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { safeReturnUrl } from '../../../core/navigation/return-url';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { AuthService } from '../../../core/services/auth.service';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    MatButtonModule,
    MatCardModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressSpinnerModule,
  ],
  templateUrl: './login.component.html',
  styleUrls: ['./login.component.scss'],
})
export class LoginComponent {
  private readonly fb = inject(FormBuilder);
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  readonly isLoading = signal(false);
  errorMessage = '';
  hidePassword = true;

  readonly form = this.fb.group({
    username: ['', [Validators.required, Validators.maxLength(100)]],
    password: ['', Validators.required],
  });

  constructor() {
    this.authService.endSession();
  }

  togglePassword(): void {
    this.hidePassword = !this.hidePassword;
  }

  onSubmit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const { username, password } = this.form.getRawValue();
    this.errorMessage = '';
    this.isLoading.set(true);

    this.authService.login({ username: username!, password: password! }).subscribe({
      next: outcome => {
        this.isLoading.set(false);
        const returnUrl = safeReturnUrl(this.router, this.route.snapshot.queryParamMap.get('returnUrl'));
        void this.router.navigateByUrl(outcome === 'mfa-required'
          ? this.router.createUrlTree(['/mfa'], { queryParams: { returnUrl } }) : returnUrl);
      },
      error: error => {
        this.isLoading.set(false);
        this.errorMessage = this.authenticationErrorMessage(error?.status, 'No fue posible iniciar sesión.');
        this.form.controls.password.reset();
      },
    });
  }

  private authenticationErrorMessage(status: number | undefined, fallback: string): string {
    if (status === 0) return 'No fue posible conectar con el servicio de autenticación.';
    if (status === 400 || status === 401) return 'Las credenciales ingresadas no son válidas.';
    if (status === 403) return 'No tiene autorización para ingresar.';
    if (status === 423) return 'La cuenta se encuentra bloqueada.';
    if (status && status >= 500) return 'El servicio de autenticación no está disponible. Intente más tarde.';
    return fallback;
  }
}
