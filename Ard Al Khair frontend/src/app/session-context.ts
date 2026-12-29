import { computed, inject, Injectable, InjectionToken, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { Router } from '@angular/router';
import { firstValueFrom, map, Observable, timeout } from 'rxjs';
import { AccessProfile, AccessRole, AccessService } from './access-service';
import { OidcAuthService } from './oidc-auth.service';

export const dashboards: Record<AccessRole,string> = {
  AGRICULTEUR: '/tableau-de-bord',
  CONSEILLER_AGRICOLE: '/conseiller',
  ADMINISTRATEUR: '/administration'
};
export const accessRoles = Object.keys(dashboards) as AccessRole[];

export interface VerifiedIdentity {
  profile: AccessProfile;
  roles: readonly AccessRole[];
  permissions: readonly string[];
}
export interface SessionIdentitySource {
  readonly mode: 'oidc' | 'preview';
  credential(): string | null;
  read(): Observable<VerifiedIdentity>;
  clear(): void;
  expiresAt?(): number | null;
  refresh?(): Promise<boolean>;
}
export const SESSION_IDENTITY_SOURCE = new InjectionToken<SessionIdentitySource>('Session identity source', {
  providedIn: 'root',
  factory: () => {
    const oidc = inject(OidcAuthService);
    const access = inject(AccessService);
    return {
      mode: 'oidc',
      credential: () => oidc.accessToken,
      expiresAt: () => oidc.expiresAt,
      refresh: () => oidc.refresh(),
      clear: () => oidc.clearSession(),
      // The current /me contract attests one role. The permissions catalogue
      // is not a per-account entitlement response.
      read: () => access.sessionProfile().pipe(map(profile => ({
        profile, roles: [profile.role], permissions: []
      })))
    };
  }
});

export type SessionStatus = 'anonymous' | 'loading' | 'active' | 'denied' | 'unavailable' | 'expired';
export interface UserSession {
  status: SessionStatus;
  identity: VerifiedIdentity | null;
  role: AccessRole | null;
}

function emptySession(status: SessionStatus): UserSession {
  return { status, identity: null, role: null };
}

@Injectable({providedIn: 'root'})
export class SessionContext {
  private readonly source = inject(SESSION_IDENTITY_SOURCE);
  private readonly router = inject(Router);
  private readonly state = signal<UserSession>(emptySession('anonymous'));
  readonly session = this.state.asReadonly();
  readonly roles = computed(() => this.state().identity?.roles ?? []);
  readonly permissions = computed(() => this.state().identity?.permissions ?? []);
  readonly activeRole = computed(() => this.state().role);
  readonly dashboard = computed(() => {
    const role = this.activeRole();
    return role ? dashboards[role] : '/accueil';
  });
  readonly preview = this.source.mode === 'preview';
  private verifiedCredential: string | null = null;
  private pending?: { credential: string; result: Promise<UserSession> };
  private generation = 0;
  private expiryTimer?: ReturnType<typeof setTimeout>;

  verify(force = false): Promise<UserSession> {
    const credential = this.source.credential();
    if (!credential) {
      const status = this.state().status;
      if (status !== 'expired' && status !== 'anonymous') this.reset('anonymous');
      return Promise.resolve(this.state());
    }
    const expiry = this.source.expiresAt?.();
    if (expiry && expiry <= Date.now()) {
      return this.renewOrExpire(credential);
    }
    if (this.pending?.credential === credential) return this.pending.result;
    if (!force && this.verifiedCredential === credential && ['active','denied'].includes(this.state().status)) {
      return Promise.resolve(this.state());
    }
    const generation = ++this.generation;
    const previous = this.state();
    if (credential !== this.verifiedCredential || previous.status !== 'active') this.state.set(emptySession('loading'));
    const result = this.load(credential,generation);
    this.pending = {credential,result};
    return result;
  }

  private async load(credential: string, generation: number): Promise<UserSession> {
    try {
      const received = await firstValueFrom(this.source.read().pipe(timeout(15000)));
      if (!this.matches(generation,credential)) return this.state();
      const {profile} = received;
      const roles = [...new Set(received.roles)].filter(role => accessRoles.includes(role));
      if (!profile?.id || profile.statut !== 'ACTIF' || roles.length === 0) {
        this.state.set(emptySession('denied'));
      } else {
        const preference = this.readPreference(profile.id);
        const role = roles.find(item => item === profile.role) ?? roles.find(item => item === preference) ?? roles[0];
        this.state.set({status:'active',identity:{profile,roles,permissions:received.permissions},role});
        this.scheduleExpiry(credential);
      }
      this.verifiedCredential = credential;
    } catch (error) {
      if (!this.matches(generation,credential)) return this.state();
      if (error instanceof HttpErrorResponse && error.status === 401) this.expire(credential);
      else this.state.set(emptySession(error instanceof HttpErrorResponse && error.status === 403 ? 'denied' : 'unavailable'));
    } finally {
      if (generation === this.generation) this.pending = undefined;
    }
    return this.state();
  }

  private matches(generation: number, credential: string) {
    return generation === this.generation && credential === this.source.credential();
  }

  selectRole(role: AccessRole): boolean {
    const session = this.state();
    if (session.status !== 'active' || !session.identity?.roles.includes(role)) return false;
    this.state.set({...session,role});
    try { sessionStorage.setItem(this.preferenceKey(session.identity.profile.id),role); } catch { /* In memory. */ }
    return true;
  }

  acceptProfileDetails(profile: AccessProfile) {
    const session = this.state();
    if (!session.identity || session.identity.profile.id !== profile.id) return;
    this.state.set({...session,identity:{...session.identity,profile:{
      ...session.identity.profile,profil:profile.profil,version:profile.version,modifieLe:profile.modifieLe
    }}});
  }

  expire(credential: string) {
    if (this.source.credential() !== credential) return;
    const wasActive = this.state().status === 'active';
    this.source.clear();
    this.reset('expired');
    if (wasActive) void this.router.navigateByUrl('/401',{replaceUrl:true});
  }

  reset(status: SessionStatus = 'anonymous') {
    this.generation++;
    this.verifiedCredential = null;
    this.pending = undefined;
    clearTimeout(this.expiryTimer);
    this.state.set(emptySession(status));
  }

  private async renewOrExpire(credential: string): Promise<UserSession> {
    const renewed = await this.source.refresh?.();
    if (renewed) return this.verify(true);
    if (this.source.credential() !== credential) return this.state();
    const expiry = this.source.expiresAt?.() ?? 0;
    if (expiry <= Date.now()) this.expire(credential);
    else this.scheduleExpiry(credential, false);
    return this.state();
  }

  private scheduleExpiry(credential: string, early = true) {
    clearTimeout(this.expiryTimer);
    const expiry = this.source.expiresAt?.();
    if (!expiry) return;
    const remaining = expiry - Date.now();
    const delay = early && this.source.refresh ? remaining - Math.min(60_000, remaining / 2) : remaining;
    this.expiryTimer = setTimeout(() => {
      if (this.source.credential() === credential) void this.renewOrExpire(credential);
    }, Math.min(Math.max(0, delay), 2_147_483_647));
  }

  private preferenceKey(id: string) { return 'ard-al-khair.active-role.'+this.source.mode+'.'+id; }
  private readPreference(id: string) {
    try { return sessionStorage.getItem(this.preferenceKey(id)); }
    catch { return null; }
  }
}
