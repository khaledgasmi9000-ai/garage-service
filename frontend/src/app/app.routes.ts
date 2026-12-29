import { Routes } from '@angular/router';
import { businessGuard, roleGuard, staffGuard, startGuard } from './core/auth';

const manager = [roleGuard('MANAGER')];

export const routes: Routes = [
  {
    path: 'sign-in-error',
    title: 'Sign-in',
    loadComponent: () => import('./staff/sign-in-error').then((m) => m.SignInError),
  },
  {
    path: 'staff',
    canActivate: [staffGuard],
    loadComponent: () => import('./staff/staff-layout').then((m) => m.StaffLayout),
    children: [
      {
        path: '',
        pathMatch: 'full',
        canActivate: [startGuard],
        children: [],
      },
      {
        path: 'dashboard',
        title: 'Dashboard',
        canActivate: manager,
        loadComponent: () => import('./staff/dashboard').then((m) => m.DashboardPage),
      },
      {
        path: 'appointments',
        title: 'Appointments',
        canActivate: manager,
        loadComponent: () => import('./staff/appointments').then((m) => m.Appointments),
      },
      {
        path: 'orders',
        title: 'Repairs',
        loadComponent: () => import('./staff/orders').then((m) => m.Orders),
      },
      {
        path: 'orders/:id',
        title: 'Repair order',
        loadComponent: () => import('./staff/order-detail').then((m) => m.OrderPage),
      },
      {
        path: 'parts',
        title: 'Parts',
        loadComponent: () => import('./staff/parts').then((m) => m.Parts),
      },
      {
        path: 'services',
        title: 'Fixed-price services',
        canActivate: manager,
        loadComponent: () => import('./staff/services').then((m) => m.Services),
      },
      {
        path: 'customers',
        title: 'Customers',
        canActivate: manager,
        loadComponent: () => import('./staff/customers').then((m) => m.Customers),
      },
      {
        path: 'invoices',
        title: 'Invoices',
        canActivate: manager,
        loadComponent: () => import('./billing/invoices').then((m) => m.Invoices),
      },
      {
        path: 'invoices/:id',
        title: 'Invoice',
        loadComponent: () => import('./billing/invoice').then((m) => m.InvoicePage),
      },
      {
        path: 'settings',
        title: 'Settings',
        canActivate: [roleGuard('ADMIN')],
        loadComponent: () => import('./staff/settings').then((m) => m.SettingsPage),
      },
    ],
  },
  {
    path: 'business',
    canActivate: [businessGuard],
    loadComponent: () => import('./business/business-layout').then((m) => m.BusinessLayout),
    children: [
      {
        path: '',
        title: 'Overview',
        loadComponent: () => import('./business/overview').then((m) => m.Overview),
      },
      {
        path: 'repairs',
        title: 'Repairs',
        loadComponent: () => import('./business/repairs').then((m) => m.CompanyRepairs),
      },
      {
        path: 'repairs/:id',
        title: 'Repair',
        loadComponent: () => import('./business/repair').then((m) => m.CompanyRepair),
      },
      {
        path: 'invoices',
        title: 'Invoices',
        loadComponent: () => import('./billing/invoices').then((m) => m.Invoices),
      },
      {
        path: 'invoices/:id',
        title: 'Invoice',
        loadComponent: () => import('./billing/invoice').then((m) => m.InvoicePage),
      },
    ],
  },
  {
    path: '',
    loadComponent: () => import('./public/public-layout').then((m) => m.PublicLayout),
    children: [
      {
        path: '',
        title: 'Book a repair',
        loadComponent: () => import('./public/home').then((m) => m.Home),
      },
      {
        path: 'booking-sent',
        title: 'Request sent',
        loadComponent: () => import('./public/booking-sent').then((m) => m.BookingSent),
      },
      {
        path: 'track/:token',
        title: 'Your repair',
        loadComponent: () => import('./public/track').then((m) => m.Track),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
