import { Injectable, signal } from '@angular/core';
import { KEYCLOAK_CLIENT_ID, KEYCLOAK_ISSUER } from './parcel-api.config';

interface PendingLogin { state: string; verifier: string }
interface TokenResponse { access_token: string; expires_in: number }

@Injectable({ providedIn: 'root' })
export class AuthService {
  readonly authenticated = signal(this.validToken() !== null);
  readonly error = signal('');

  async login(): Promise<void> {
    this.error.set('');
    const verifier = this.randomValue();
    const state = this.randomValue();
    sessionStorage.setItem('ard-pkce-login', JSON.stringify({ state, verifier } satisfies PendingLogin));
    const challenge = await this.sha256(verifier);
    const query = new URLSearchParams({
      client_id: KEYCLOAK_CLIENT_ID,
      redirect_uri: `${location.origin}/auth/callback`,
      response_type: 'code', scope: 'openid profile email', state,
      code_challenge: challenge, code_challenge_method: 'S256'
    });
    location.assign(`${KEYCLOAK_ISSUER}/protocol/openid-connect/auth?${query}`);
  }

  async completeLogin(code: string | null, state: string | null): Promise<void> {
    const raw = sessionStorage.getItem('ard-pkce-login');
    sessionStorage.removeItem('ard-pkce-login');
    if (!raw || !code || !state) throw new Error('Réponse de connexion Keycloak incomplète.');
    const pending = JSON.parse(raw) as PendingLogin;
    if (pending.state !== state) throw new Error('État OIDC invalide. Relancez la connexion.');
    const response = await fetch(`${KEYCLOAK_ISSUER}/protocol/openid-connect/token`, {
      method: 'POST', headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: new URLSearchParams({
        grant_type: 'authorization_code', client_id: KEYCLOAK_CLIENT_ID, code,
        redirect_uri: `${location.origin}/auth/callback`, code_verifier: pending.verifier
      })
    });
    if (!response.ok) throw new Error(`Keycloak a refusé la connexion (${response.status}).`);
    const token = await response.json() as TokenResponse;
    sessionStorage.setItem('ard-access-token', token.access_token);
    sessionStorage.setItem('ard-access-token-exp', String(Date.now() + token.expires_in * 1000));
    this.authenticated.set(true);
    history.replaceState({}, document.title, '/ferme');
  }

  accessToken(): string | null { return this.validToken(); }

  logout(): void {
    sessionStorage.removeItem('ard-access-token');
    sessionStorage.removeItem('ard-access-token-exp');
    this.authenticated.set(false);
  }

  private validToken(): string | null {
    const token = sessionStorage.getItem('ard-access-token');
    const expiry = Number(sessionStorage.getItem('ard-access-token-exp'));
    if (!token || !expiry || expiry <= Date.now() + 5000) return null;
    return token;
  }

  private randomValue(): string {
    const bytes = crypto.getRandomValues(new Uint8Array(32));
    return btoa(String.fromCharCode(...bytes)).replaceAll('+', '-').replaceAll('/', '_').replaceAll('=', '');
  }

  private async sha256(value: string): Promise<string> {
    const digest = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(value));
    return btoa(String.fromCharCode(...new Uint8Array(digest))).replaceAll('+', '-').replaceAll('/', '_').replaceAll('=', '');
  }
}
