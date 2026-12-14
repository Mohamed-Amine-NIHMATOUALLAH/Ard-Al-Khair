import { Injectable, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';

export interface UserProfile {
  id: string;
  email: string;
  nom: string;
  prenom: string;
  telephone?: string;
  role: 'AGRICULTEUR' | 'CONSEILLER_AGRICOLE' | 'ADMINISTRATEUR';
  statut: 'ACTIF' | 'EN_ATTENTE' | 'SUSPENDU' | 'DESACTIVE';
  dateCreation: string;
  derniereMaj?: string;
}

@Injectable({ providedIn: 'root' })
export class UserProfileService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = '/api/v1/accounts/me';
  
  // Signal pour stocker le profil de l'utilisateur
  readonly profile = signal<UserProfile | null>(null);

  getProfile(): Observable<UserProfile> {
    return this.http.get<UserProfile>(this.apiUrl).pipe(
      tap(profile => this.profile.set(profile))
    );
  }

  updateProfile(updates: Partial<UserProfile>): Observable<UserProfile> {
    return this.http.patch<UserProfile>(this.apiUrl, updates).pipe(
      tap(profile => this.profile.set(profile))
    );
  }

  getStatus(): Observable<{ statut: string; sessions: any[] }> {
    return this.http.get<{ statut: string; sessions: any[] }>(`${this.apiUrl}/status`);
  }

  getSessions(): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/sessions`);
  }
}
