import { Component, OnDestroy, OnInit, ViewChild, inject} from '@angular/core';
import { MatSidenav } from '@angular/material/sidenav';
import { Router } from '@angular/router'
import { RouterOutlet } from '@angular/router';
import { MatToolbarModule } from '@angular/material/toolbar';
import { MatIconModule } from '@angular/material/icon';
import { MatButtonModule } from '@angular/material/button';
import { MatSidenavModule } from '@angular/material/sidenav';
import { SidebarComponent } from '../sidebar/sidebar.component';
import { AuthService } from '../../core/services/auth.service';
import { HeaderComponent } from '../header/header.component';
import { Subscription } from 'rxjs';


@Component({
  selector: 'app-layout',
  standalone: true,
  templateUrl: './layout.component.html',
  styleUrls: ['./layout.component.css'],
  imports: [
    MatToolbarModule,
    MatIconModule,
    MatButtonModule,
    MatSidenavModule,
    SidebarComponent,
    RouterOutlet,
    HeaderComponent
  ],
})
export class LayoutComponent implements OnInit, OnDestroy{

  private auth = inject(AuthService);
  private route = inject(Router);
  private sub!: Subscription;
  isMenuOpen = true;

  ngOnInit(): void {
    this.sub = this.auth.isLoggedIn().subscribe(isLogged => {      
        if(!isLogged && this.route.url !== '/') {
          this.route.navigate(['/']);
        }
      }
    );
  }

  ngOnDestroy(): void {
    this.sub?.unsubscribe();
  }

  toggleMenu() {
    this.isMenuOpen = !this.isMenuOpen;
  }

}
