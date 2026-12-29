import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { DomSanitizer, SafeResourceUrl } from '@angular/platform-browser';
import { finalize } from 'rxjs';
import { RouterLink } from '@angular/router';
import { LayoutState } from './layout-state';
import { IconComponent } from './icon.component';
import { DatePipe } from '@angular/common';
import { DashboardSearchComponent } from './dashboard-search.component';
import { NotificationBellService } from './notification-bell.service';
import { ReportApiService } from './report-api.service';
import { WorkspaceStateService } from './workspace-state.service';

@Component({
  selector: 'header[akHeader]', standalone: true,
  imports: [RouterLink, DatePipe, IconComponent, DashboardSearchComponent],
  providers: [NotificationBellService],
  templateUrl: './header.component.html',
  styleUrl: './header.component.scss'
})
export class HeaderComponent {
  readonly ui = inject(LayoutState);
  readonly notices = inject(NotificationBellService);
  readonly workspace=inject(WorkspaceStateService);
  readonly opening = signal(false);
  readonly preview = signal<SafeResourceUrl | null>(null);
  private readonly reports = inject(ReportApiService);
  private readonly sanitizer = inject(DomSanitizer);
  private readonly destroy = inject(DestroyRef);
  private objectUrl?: string;

  constructor() {
    this.destroy.onDestroy(() => this.closeReport());
  }

  toggleNotifications(): void {
    this.ui.toggleMenu('alerts');
    if (this.ui.menu() === 'alerts') this.notices.reload();
  }

  openReport(id: string, dialog: HTMLDialogElement): void {
    if (this.opening()) return;
    this.opening.set(true);
    this.notices.actionError.set('');
    this.reports.pdf(id).pipe(
      takeUntilDestroyed(this.destroy), finalize(() => this.opening.set(false))
    ).subscribe({
      next: pdf => {
        // Only a locally created blob URL from the authenticated PDF endpoint.
        this.objectUrl = URL.createObjectURL(pdf);
        this.preview.set(this.sanitizer.bypassSecurityTrustResourceUrl(this.objectUrl + '#toolbar=0'));
        dialog.showModal();
      },
      error: () => this.notices.actionError.set('Impossible d’ouvrir ce rapport.')
    });
  }

  closeReport(): void {
    this.preview.set(null);
    if (this.objectUrl) URL.revokeObjectURL(this.objectUrl);
    this.objectUrl = undefined;
  }
}
