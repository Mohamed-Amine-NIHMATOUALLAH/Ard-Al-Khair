import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { AuthService } from './auth.service';

@Component({
  standalone: true,
  template: '<main class="auth-callback"><p>{{ message() }}</p></main>',
  styles: [':host{display:grid;min-height:60vh;place-items:center}.auth-callback{font:600 18px system-ui;color:#174d20}']
})
export class AuthCallbackComponent {
  readonly message = signal('Connexion à ARD AL KHAIR…');
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  constructor(route: ActivatedRoute) {
    void this.auth.completeLogin(route.snapshot.queryParamMap.get('code'), route.snapshot.queryParamMap.get('state'))
      .then(() => this.router.navigateByUrl('/ferme'))
      .catch((error: unknown) => this.message.set(error instanceof Error ? error.message : 'Connexion impossible.'));
  }
}
