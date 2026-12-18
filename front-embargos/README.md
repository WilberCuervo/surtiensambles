# AngularLogin

This project was generated using [Angular CLI](https://github.com/angular/angular-cli) version 19.2.8.

# AngularLogin

This project was generated using [Angular CLI](https://github.com/angular/angular-cli) version 19.2.8.

## Project Structure

```text
src/
└── app/
    ├── core/                       # Módulo Core (singleton services, guards, interceptors)
    │   ├── guards/                 # AuthGuard, RoleGuard…
    │   ├── interceptors/           # HttpInterceptors personalizados
    │   ├── services/               # Servicios globales (AuthService, ConfigService…)
    │   └── core.module.ts          # Define providers únicos en la aplicación
    │
    ├── shared/                     # Módulo Shared (componentes, pipes, directivas reutilizables)
    │   ├── components/             # Componentes “dumb” (UI genéricos)
    │   │   ├── button/             # <app-primary-button>
    │   │   ├── card/               # <app-card>
    │   │   ├── dialog/             # confirm-dialog, info-dialog…
    │   │   └── spinner/            # <app-spinner>
    │   ├── directives/             # Directivas reutilizables
    │   ├── pipes/                  # Pipes personalizadas
    │   ├── material.module.ts      # Agrupa y exporta MatXModule de Angular Material
    │   └── shared.module.ts        # Importa CommonModule, MaterialModule y exporta Shared
    │
    ├── layout/                     # Componentes de layout y shell de la app
    │   ├── header/                 # <app-header>
    │   ├── sidebar/                # <app-sidebar>
    │   ├── footer/                 # <app-footer>
    │   └── layout.component.ts     # Contenedor principal con <router-outlet>
    │
    ├── features/                   # Feature Modules (lazy-loaded)
    │   ├── auth/                   # Módulo de autenticación
    │   │   ├── login/              # LoginComponent
    │   │   ├── register/           # RegisterComponent
    │   │   └── auth.module.ts      # Rutas y configuración de Login/Register
    │   ├── dashboard/              # DashboardModule
    │   │   └── dashboard.module.ts # DashboardComponent, rutas, servicios
    │   ├── products/               # ProductsModule (gestión de productos)
    │   │   ├── list/               # ListComponent
    │   │   ├── detail/             # DetailComponent
    │   │   └── products.module.ts
    │   ├── orders/                 # OrdersModule (gestión de pedidos)
    │   └── not-found/              # NotFoundModule (404)
    │
    ├── app-routing.module.ts       # Rutas principales con lazy-loading de features
    ├── app.module.ts               # Importa CoreModule y SharedModule
    └── main.ts                     # Punto de entrada de la app
```

## Development server

To start a local development server, run:

```bash
ng serve
```

Once the server is running, open your browser and navigate to `http://localhost:4200/`. The application will automatically reload whenever you modify any of the source files.

## Code scaffolding

Angular CLI includes powerful code scaffolding tools. To generate a new component, run:

```bash
ng generate component component-name
```

For a complete list of available schematics (such as `components`, `directives`, or `pipes`), run:

```bash
ng generate --help
```

## Building

To build the project run:

```bash
ng build
```

This will compile your project and store the build artifacts in the `dist/` directory. By default, the production build optimizes your application for performance and speed.

## Running unit tests

To execute unit tests with the [Karma](https://karma-runner.github.io) test runner, use the following command:

```bash
ng test
```

## Running end-to-end tests

For end-to-end (e2e) testing, run:

```bash
ng e2e
```

Angular CLI does not come with an end-to-end testing framework by default. You can choose one that suits your needs.

## Additional Resources

For more information on using the Angular CLI, including detailed command references, visit the [Angular CLI Overview and Command Reference](https://angular.dev/tools/cli) page.

## VARIABLES DE ENTORNO
ejecucion devariables de entorno powershell
```bash
# 1. Asegúrate de que existe la carpeta
if (-not (Test-Path -Path src\environments)) {
  New-Item -ItemType Directory -Path src\environments
}

# 2. Crea environment.ts (desarrollo)
@"
export const environment = {
  production: false,
  // aquí tus variables de entorno de desarrollo
};
"@ | Set-Content -Path src\environments\environment.ts -Encoding UTF8

# 3. Crea environment.prod.ts (producción)
@"
export const environment = {
  production: true,
  // aquí tus variables de entorno de producción
};
"@ | Set-Content -Path src\environments\environment.prod.ts -Encoding UTF8

```

