import { Injectable } from '@angular/core';
const issuer = 'http://localhost:9090/realms/ard-al-khair';
const clientId = 'ard-frontend';
const callback = `${location.origin}/auth/callback`;
@Injectable({ providedIn: 'root' })
export class OidcAuthService {
  get authenticated() { return !!sessionStorage.getItem('ard_access_token'); }
  async login(action?: string) { const verifier=this.random(48), challenge=await this.challenge(verifier); sessionStorage.setItem('ard_pkce_verifier',verifier); const state=this.random(32); sessionStorage.setItem("ard_oidc_state",state); const p=new URLSearchParams({state,client_id:clientId,redirect_uri:callback,response_type:'code',scope:'openid profile email',code_challenge:challenge,code_challenge_method:'S256'}); if(action)p.set('kc_action',action); location.assign(`${issuer}/protocol/openid-connect/auth?${p}`); }
  async callback(code: string, state: string|null) { const expected=sessionStorage.getItem('ard_oidc_state'); sessionStorage.removeItem('ard_oidc_state'); if(!expected||state!==expected)throw new Error('Session OIDC introuvable.'); const verifier=sessionStorage.getItem('ard_pkce_verifier'); if(!verifier) throw new Error('Session OIDC introuvable.'); const r=await fetch(`${issuer}/protocol/openid-connect/token`,{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:new URLSearchParams({grant_type:'authorization_code',client_id:clientId,redirect_uri:callback,code,code_verifier:verifier})}); if(!r.ok) throw new Error('La connexion OIDC a échoué.'); const t=await r.json() as {access_token:string,refresh_token?:string}; sessionStorage.setItem('ard_access_token',t.access_token); if(t.refresh_token)sessionStorage.setItem('ard_refresh_token',t.refresh_token); sessionStorage.removeItem('ard_pkce_verifier'); }
  logout() { for(const key of ['ard_access_token','ard_refresh_token','ard_pkce_verifier','ard_oidc_state'])sessionStorage.removeItem(key); location.assign(`${issuer}/protocol/openid-connect/logout?client_id=${encodeURIComponent(clientId)}&post_logout_redirect_uri=${encodeURIComponent(location.origin)}`); }
  private random(n:number){const b=crypto.getRandomValues(new Uint8Array(n));return btoa(String.fromCharCode(...b)).replaceAll('+','-').replaceAll('/','_').replaceAll('=','');}
  private async challenge(v:string){const d=await crypto.subtle.digest('SHA-256',new TextEncoder().encode(v));return btoa(String.fromCharCode(...new Uint8Array(d))).replaceAll('+','-').replaceAll('/','_').replaceAll('=','');}
}
