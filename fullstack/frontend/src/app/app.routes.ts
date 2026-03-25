import { Routes } from '@angular/router';
import { LoginPage } from './features/auth/login.page';
import { PassengerPage } from './features/passenger/passenger.page';
import { DispatcherPage } from './features/dispatcher/dispatcher.page';
import { AdminPage } from './features/admin/admin.page';
import { AppShellComponent } from './core/layout/app-shell.component';
import { authGuard } from './core/guards/auth.guard';
import { roleGuard } from './core/guards/role.guard';

export const routes: Routes = [
  { path: '', redirectTo: 'login', pathMatch: 'full' },
  { path: 'login', component: LoginPage },
  {
    path: '',
    component: AppShellComponent,
    canActivate: [authGuard],
    children: [
      { path: 'passenger', redirectTo: 'passenger/dashboard', pathMatch: 'full' },
      { path: 'passenger/dashboard', component: PassengerPage, canActivate: [roleGuard('PASSENGER')] },
      { path: 'passenger/search', component: PassengerPage, canActivate: [roleGuard('PASSENGER')] },
      { path: 'passenger/reservations', component: PassengerPage, canActivate: [roleGuard('PASSENGER')] },
      { path: 'passenger/preferences', component: PassengerPage, canActivate: [roleGuard('PASSENGER')] },
      { path: 'passenger/messages', component: PassengerPage, canActivate: [roleGuard('PASSENGER')] },

      { path: 'dispatcher', redirectTo: 'dispatcher/dashboard', pathMatch: 'full' },
      { path: 'dispatcher/dashboard', component: DispatcherPage, canActivate: [roleGuard('DISPATCHER')] },
      { path: 'dispatcher/tasks', component: DispatcherPage, canActivate: [roleGuard('DISPATCHER')] },
      { path: 'dispatcher/workflow', component: DispatcherPage, canActivate: [roleGuard('DISPATCHER')] },

      { path: 'admin', redirectTo: 'admin/dashboard', pathMatch: 'full' },
      { path: 'admin/dashboard', component: AdminPage, canActivate: [roleGuard('ADMIN')] },
      { path: 'admin/templates', component: AdminPage, canActivate: [roleGuard('ADMIN')] },
      { path: 'admin/weights', component: AdminPage, canActivate: [roleGuard('ADMIN')] },
      { path: 'admin/dictionaries', component: AdminPage, canActivate: [roleGuard('ADMIN')] },
      { path: 'admin/integration', component: AdminPage, canActivate: [roleGuard('ADMIN')] }
    ]
  },
  { path: '**', redirectTo: 'login' }
];
