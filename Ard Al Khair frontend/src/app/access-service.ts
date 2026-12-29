import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Observable, catchError, throwError, OperatorFunction } from 'rxjs';

export type AccessRole = 'AGRICULTEUR' | 'CONSEILLER_AGRICOLE' | 'ADMINISTRATEUR';
export type AccessStatus = 'EN_ATTENTE' | 'ACTIF' | 'BLOQUE' | 'DESACTIVE';
export interface AccessProfile { id: string; email?: string | null; role: AccessRole; statut: AccessStatus; creeLe: string; modifieLe: string; profil: { nom?: string; prenom?: string; telephone?: string }; version: number; }
export interface AccessAccount { id: string; keycloakId: string; role: AccessRole; statut: AccessStatus; version: number; }
export interface AccessCreateRequest { email: string; nom?: string; prenom?: string; }
export interface AccessAccountRow { id:string; role:AccessRole; statut:AccessStatus; nom:string|null; prenom:string|null; creeLe:string; modifieLe:string; }
export interface AccessPage { comptes: AccessAccountRow[]; page: number; taille: number; total: number; }

@Injectable({ providedIn: 'root' })
export class AccessService {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/v1/accounts';
  sessionProfile(): Observable<AccessProfile> { return this.http.get<AccessProfile>(`${this.base}/me`); }
  me(): Observable<AccessProfile> { return this.sessionProfile().pipe(this.errors()); }
  updateProfile(value: { nom?: string; prenom?: string; telephone?: string; version: number }): Observable<AccessProfile> { return this.http.patch<AccessProfile>(`${this.base}/me`, value).pipe(this.errors()); }
  registrationStatus() { return this.http.get<{statut: AccessStatus}>(`${this.base}/me/status`); }
  register() { return this.http.post<{statut: AccessStatus}>(`${this.base}/register`, null); }
  prepareEmailChange(): Observable<unknown> { return this.http.post(`${this.base}/me/email-change`, {}).pipe(this.errors()); }
  confirmEmailChange(value: unknown): Observable<unknown> { return this.http.post(`${this.base}/me/email-change/confirm`, value).pipe(this.errors()); }
  list(page = 0, taille = 25, recherche = ''): Observable<AccessPage> { return this.http.get<AccessPage>(this.base, { params: { page, taille, recherche } }).pipe(this.errors()); }
  createAdvisor(value: AccessCreateRequest): Observable<AccessAccount> { return this.http.post<AccessAccount>(`${this.base}/advisors`, value).pipe(this.errors()); }
  createAdministrator(value: AccessCreateRequest): Observable<AccessAccount> { return this.http.post<AccessAccount>(`${this.base}/administrators`, value).pipe(this.errors()); }
  transition(id: string, action: 'activate'|'reactivate'|'unblock'|'block'|'disable'): Observable<AccessAccount> { return this.http.post<AccessAccount>(`${this.base}/${id}/${action}`, {}).pipe(this.errors()); }
  assignRole(id: string, role: AccessRole): Observable<AccessAccount> { return this.http.post<AccessAccount>(`${this.base}/${id}/roles/${role}`, {}).pipe(this.errors()); }
  revokeRole(id: string): Observable<AccessAccount> { return this.http.delete<AccessAccount>(`${this.base}/${id}/roles`).pipe(this.errors()); }
  sessions(): Observable<string[]> { return this.http.get<string[]>(`${this.base}/me/sessions`).pipe(this.errors()); }
  revokeSession(id: string): Observable<void> { return this.http.delete<void>(`${this.base}/me/sessions/${encodeURIComponent(id)}`).pipe(this.errors()); }
  private errors<T>(): OperatorFunction<T, T> { return catchError((error: HttpErrorResponse) => throwError(() => new Error(this.message(error)))); }
  private message(error: HttpErrorResponse): string { return error.status === 0 ? 'Service inaccessible. Vérifiez la connexion.' : error.status === 400 ? 'Vérifiez les champs du profil.' : error.status === 401 ? 'Votre session a expiré.' : error.status === 403 ? 'Vous n\'êtes pas autorisé à effectuer cette action.' : error.status === 409 ? 'Cette opération est en conflit avec une modification récente.' : 'Une erreur Access Service est survenue.'; }
}
