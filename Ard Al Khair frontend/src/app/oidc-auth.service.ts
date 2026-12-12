import { Injectable } from '@angular/core';

const issuer = 'http://localhost:9090/realms/ard-al-khair';
const clientId = 'ard-frontend';
const tokenKey = 'ard_access_token';
const expirationKey = 'ard_access_expires_at';
const verifierKey = 'ard_pkce_verifier';
const stateKey = 'ard_oidc_state';
const returnKey = 'ard_oidc_return';

@Injectable({providedIn:'root'})
export class OidcAuthService {
  private starting = false;
  get accessToken() { return sessionStorage.getItem(tokenKey); }
  get expiresAt() { return Number(sessionStorage.getItem(expirationKey)) || null; }
  get authenticated() {
    const expiry = this.expiresAt;
    return !!this.accessToken && (!expiry || expiry > Date.now());
  }

  async login(action?: string, returnTo?: string) {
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
      location.assign(issuer+'/protocol/openid-connect/auth?'+params);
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
    const token = await response.json() as {access_token?:string;expires_in?:number};
    if (!token.access_token) throw new Error('Réponse OIDC sans jeton d’accès.');
    sessionStorage.setItem(tokenKey,token.access_token);
    if (token.expires_in && token.expires_in > 0) {
      sessionStorage.setItem(expirationKey,String(Date.now()+token.expires_in*1000));
    }
    return returnTo;
  }

  clearSession() {
    for (const key of [tokenKey,expirationKey,'ard_refresh_token',verifierKey,stateKey,returnKey]) sessionStorage.removeItem(key);
  }

  logout() {
    this.clearSession();
    const params = new URLSearchParams({client_id:clientId,post_logout_redirect_uri:location.origin});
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
