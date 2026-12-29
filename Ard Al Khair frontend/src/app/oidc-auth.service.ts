import { Injectable } from '@angular/core';

const issuer = 'http://localhost:9090/realms/ard-al-khair';
const clientId = 'ard-frontend';
const tokenKey = 'ard_access_token';
const idTokenKey = 'ard_id_token';
const refreshKey = 'ard_refresh_token';
const expirationKey = 'ard_access_expires_at';
const verifierKey = 'ard_pkce_verifier';
const stateKey = 'ard_oidc_state';
const returnKey = 'ard_oidc_return';

interface TokenResponse {
  access_token?: string;
  id_token?: string;
  refresh_token?: string;
  expires_in?: number;
}

@Injectable({providedIn:'root'})
export class OidcAuthService {
  private starting = false;
  private renewal?: Promise<boolean>;
  get accessToken() { return sessionStorage.getItem(tokenKey); }
  get expiresAt() { return Number(sessionStorage.getItem(expirationKey)) || null; }
  get authenticated() {
    const expiry = this.expiresAt;
    return !!this.accessToken && (!expiry || expiry > Date.now());
  }

  get agriculturalAdvisor(): boolean {
    try {
      const encoded = sessionStorage.getItem('ard_access_token')?.split('.')[1];
      if (!encoded) return false;
      const claims = JSON.parse(atob(encoded.replaceAll('-', '+').replaceAll('_', '/')));
      return claims.realm_access?.roles?.includes('CONSEILLER_AGRICOLE') === true;
    } catch { return false; }
  }
  get adminMfa(): boolean {
    try {
      const encoded = this.accessToken?.split('.')[1];
      if (!encoded) return false;
      const claims = JSON.parse(atob(encoded.replaceAll('-', '+').replaceAll('_', '/')));
      return claims.acr === 'ard-admin-mfa';
    } catch { return false; }
  }
  async login(action?: string, returnTo?: string, flow: 'auth' | 'registrations' | 'forgot-credentials' = 'auth', locale?: string, acr?: string) {
    if (this.starting) return;
    this.starting = true;
    try {
      const verifier = this.random(48);
      const challenge = await this.challenge(verifier);
      const state = this.random(32);
      sessionStorage.setItem(verifierKey,verifier);
      sessionStorage.setItem(stateKey,state);
      if (returnTo) sessionStorage.setItem(returnKey,returnTo);
      else sessionStorage.removeItem(returnKey);
      const params = new URLSearchParams({
        state,client_id:clientId,redirect_uri:location.origin+'/auth/callback',
        response_type:'code',scope:'openid profile email',code_challenge:challenge,code_challenge_method:'S256'
      });
      if (action) params.set('kc_action',action);
      if (acr) params.set('acr_values',acr);
      if (locale) params.set('ui_locales',locale);
      location.assign(issuer+'/protocol/openid-connect/'+flow+'?'+params);
    } finally { this.starting = false; }
  }

  async callback(code: string, state: string | null): Promise<string | null> {
    const expected = sessionStorage.getItem(stateKey);
    const verifier = sessionStorage.getItem(verifierKey);
    const returnTo = sessionStorage.getItem(returnKey);
    for (const key of [verifierKey,stateKey,returnKey]) sessionStorage.removeItem(key);
    if (!expected || state !== expected || !verifier) throw new Error('Session OIDC introuvable.');
    this.clearSession();
    const response = await fetch(issuer+'/protocol/openid-connect/token',{
      method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},
      body:new URLSearchParams({
        grant_type:'authorization_code',client_id:clientId,redirect_uri:location.origin+'/auth/callback',code,code_verifier:verifier
      })
    });
    if (!response.ok) throw new Error('La connexion OIDC a échoué.');
    this.storeTokens(await response.json() as TokenResponse);
    return returnTo;
  }

  refresh(): Promise<boolean> {
    if (this.renewal) return this.renewal;
    const refreshToken = sessionStorage.getItem(refreshKey);
    const accessToken = this.accessToken;
    if (!refreshToken || !accessToken) return Promise.resolve(false);
    const pending = this.exchangeRefreshToken(refreshToken, accessToken).finally(() => {
      if (this.renewal === pending) this.renewal = undefined;
    });
    this.renewal = pending;
    return pending;
  }

  private async exchangeRefreshToken(refreshToken: string, accessToken: string): Promise<boolean> {
    try {
      const response = await fetch(issuer + '/protocol/openid-connect/token', {
        method: 'POST',
        headers: {'Content-Type': 'application/x-www-form-urlencoded'},
        signal: AbortSignal.timeout(7000),
        body: new URLSearchParams({grant_type: 'refresh_token', client_id: clientId, refresh_token: refreshToken})
      });
      if (!response.ok) return false;
      const tokens = await response.json() as TokenResponse;
      if (this.accessToken !== accessToken || sessionStorage.getItem(refreshKey) !== refreshToken) return false;
      this.storeTokens(tokens);
      return true;
    } catch {
      return false;
    }
  }

  private storeTokens(tokens: TokenResponse) {
    if (!tokens.access_token || !tokens.expires_in || tokens.expires_in <= 0) {
      throw new Error('Réponse OIDC incomplète.');
    }
    sessionStorage.setItem(tokenKey, tokens.access_token);
    sessionStorage.setItem(expirationKey, String(Date.now() + tokens.expires_in * 1000));
    if (tokens.id_token) sessionStorage.setItem(idTokenKey, tokens.id_token);
    if (tokens.refresh_token) sessionStorage.setItem(refreshKey, tokens.refresh_token);
  }

  clearSession() {
    this.renewal = undefined;
    for (const key of [tokenKey,idTokenKey,expirationKey,refreshKey,verifierKey,stateKey,returnKey]) sessionStorage.removeItem(key);
  }

  logout() {
    const idToken = sessionStorage.getItem(idTokenKey);
    this.clearSession();
    const params = new URLSearchParams({client_id:clientId,post_logout_redirect_uri:location.origin+'/accueil'});
    if (idToken) params.set('id_token_hint', idToken);
    location.assign(issuer+'/protocol/openid-connect/logout?'+params);
  }

  private random(length: number) {
    return btoa(String.fromCharCode(...crypto.getRandomValues(new Uint8Array(length)))).replaceAll('+','-').replaceAll('/','_').replaceAll('=','');
  }
  private async challenge(verifier: string) {
    const digest = await crypto.subtle.digest('SHA-256',new TextEncoder().encode(verifier));
    return btoa(String.fromCharCode(...new Uint8Array(digest))).replaceAll('+','-').replaceAll('/','_').replaceAll('=','');
  }
}
