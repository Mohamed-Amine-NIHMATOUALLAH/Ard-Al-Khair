export const PARCEL_API_BASE_URL = '/api/v1';
export const KEYCLOAK_ISSUER = 'http://localhost:9090/realms/ard-al-khair';
export const KEYCLOAK_CLIENT_ID = 'ard-frontend';

export interface ParcelDto {
  id: string;
  nom: string;
  superficieHectares: number;
  localisation: string;
  latitude: number | null;
  longitude: number | null;
  creeLe: string;
  modifieLe: string;
  version: number;
}

export interface ParcelRequest {
  nom: string;
  superficieHectares: number;
  localisation: string;
  latitude: number | null;
  longitude: number | null;
}
