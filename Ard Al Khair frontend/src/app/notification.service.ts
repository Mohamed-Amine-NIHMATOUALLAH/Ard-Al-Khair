import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { map } from 'rxjs';
import { present } from './notification-bell.service';

export type NotificationType = 'DIAGNOSTIC'|'IRRIGATION'|'METEO'|'CAPTEUR'|'INTERVENTION';
export type NotificationChannel = 'APPLICATION'|'EMAIL'|'SMS'|'MOBILE';
export interface NotificationItem {
  id: string;
  type: NotificationType;
  title: string;
  message: string;
  date: string;
  status: 'NON_LUE' | 'LUE' | 'ARCHIVEE';
  channel: NotificationChannel;
  reference?: string;
}
interface NotificationDto {
  id: string;
  typeNotification: NotificationType;
  titreKey: string;
  messageKey: string;
  dateCreation: string;
  statut: NotificationItem['status'];
  canal: NotificationChannel;
  referenceObjet?: string;
}
interface NotificationPageDto {
  notifications: NotificationDto[];
  total: number;
}
function toItem(row: NotificationDto): NotificationItem {
  const display = present({...row, referenceObjet: row.referenceObjet ?? null});
  return {
    id: row.id, type: row.typeNotification, title: display.title, message: display.message,
    date: row.dateCreation, status: row.statut, channel: row.canal, reference: row.referenceObjet
  };
}

@Injectable({providedIn:'root'})
export class NotificationService {
  private readonly http=inject(HttpClient);
  private readonly base='/api/v1/notifications';
  readonly pageSize = 20;
  list(page: number, unread: boolean) {
    const params = {page, taille: this.pageSize, ...(unread ? {statut:'NON_LUE'} : {})};
    return this.http.get<NotificationPageDto>(this.base, {params}).pipe(map(result => {
      if (!Array.isArray(result?.notifications) || !Number.isSafeInteger(result.total) || result.total < 0) {
        throw new Error('Unexpected notification page response');
      }
      return {items:result.notifications.map(toItem),total:result.total};
    }));
  }
  markRead(id: string) {
    return this.http.patch<NotificationDto>(`${this.base}/${encodeURIComponent(id)}/read`,{}).pipe(map(result => {
      if (result?.id !== id || result.statut !== 'LUE') throw new Error('Unexpected notification response');
      return toItem(result);
    }));
  }
  markAllRead() {
    return this.http.patch<{updated:number}>(`${this.base}/read-all`,{}).pipe(map(result => {
      if (!Number.isInteger(result?.updated) || result.updated < 0) throw new Error('Unexpected notification update response');
      return result.updated;
    }));
  }
}
