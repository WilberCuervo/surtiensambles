import { Component,EventEmitter,Output, ViewChild, inject} from '@angular/core';
import { Router } from '@angular/router'
import { MatToolbarModule } from '@angular/material/toolbar';
import { MatIconModule } from '@angular/material/icon';
import { MatButtonModule } from '@angular/material/button';
import { MatSidenavModule } from '@angular/material/sidenav';
import { AuthService } from '../../core/services/auth.service';

@Component({
  selector: 'app-header',
  standalone: true,
  imports: [
    MatToolbarModule,
    MatIconModule,
    MatButtonModule,
    MatSidenavModule
  ],
  templateUrl: './header.component.html',
  styleUrls: ['./header.component.css']
})
export class HeaderComponent {

  @Output() menuToggled = new EventEmitter<void>();

//isMenuOpen = true;
  private authService = inject(AuthService);
  private router = inject(Router);
  username = this.authService.getDecodedToken()?.sub || 'Usuario';

  toggleMenu() {
    //this.isMenuOpen = !this.isMenuOpen;
    this.menuToggled.emit();
  }

  logout() {
    this.authService.logout();
    this.router.navigate(['/']);
  }
}
