import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { OidcAuthService } from './oidc-auth.service';
import { SessionContext } from './session-context';
import { AccessRole } from './access-service';

export const accessAuthGuard: CanActivateFn = async (_route,state) => {
  const auth = inject(OidcAuthService);
  const session = inject(SessionContext);
  const router = inject(Router);
  const result = await session.verify();
  switch (result.status) {
    case 'active': return true;
    case 'denied': return router.parseUrl('/403');
    case 'unavailable': return router.parseUrl('/503');
    case 'expired': return router.parseUrl('/401');
    default:
      if (session.preview) return router.parseUrl('/401');
      void auth.login(undefined,state.url,'auth',undefined,
        state.url.startsWith('/administration') ? 'ard-admin-mfa' : undefined).catch(() => {});
      return router.parseUrl('/connexion');
  }
};

export const workspaceRoleGuard: CanActivateFn = async route => {
  const session = inject(SessionContext);
  const router = inject(Router);
  const required = route.data['requiredRole'] as AccessRole | undefined;
  const allowed = route.data['requiredRoles'] as AccessRole[] | undefined;
  if (!required && !allowed) return true;
  const result = await session.verify();
  // Authentication failures are handled by the preceding guard.
  if (result.status !== 'active') return true;
  return result.role && (allowed?.includes(result.role) ?? result.role === required)
    && result.identity?.roles.includes(result.role) ? true : router.parseUrl('/403');
};
