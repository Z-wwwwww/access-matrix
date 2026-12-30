/**
 * OIDC (OpenID Connect) Authorization Code + PKCE flow against Keycloak.
 *
 * Two entry points:
 *   beginLogin()          - kick off the redirect to the IdP authorize URL
 *   handleCallback(query) - exchange the returned code for an access token
 *
 * State is stashed in sessionStorage (NOT localStorage) so it survives the
 * IdP round-trip but doesn't linger past the tab session.
 */

import { newCodeVerifier, deriveCodeChallenge, newState } from './pkce'
import { currentTenant, DEFAULT_TENANT, SYSTEM_REALM, clearStoredTenant } from './tenant'
import i18n from '@/lang'

const SS_VERIFIER = 'oidc_pkce_verifier'
const SS_STATE    = 'oidc_state'
const SS_FROM     = 'oidc_post_login_from'

/**
 * Read OIDC config. Mix of build-time (`import.meta.env`) and runtime
 * (current subdomain → realm, current origin → redirect URI) so the same
 * SPA build can serve multiple tenants over different subdomains.
 *
 * Precedence:
 *
 *   issuer
 *     - `VITE_OIDC_ISSUER` if set         (legacy single-realm pinning)
 *     - else `VITE_OIDC_ISSUER_BASE/realms/${currentTenant()}`  (multi-realm)
 *
 *   redirectUri
 *     - `VITE_OIDC_REDIRECT_URI` if set   (pin behind a proxy)
 *     - else `${window.location.origin}/sso/callback`           (per-host)
 *
 * The Keycloak client must have valid-redirect-uris that match — for the
 * subdomain rollout, register a wildcard such as
 * `https://*.access-matrix.com/sso/callback`. `<origin>/login` must be registered
 * too: logout and the forgot-password flow return there.
 */
export function oidcConfig() {
  const env = import.meta.env
  const tenant = currentTenant()
  let issuer = env.VITE_OIDC_ISSUER
  if (!issuer) {
    const base = (env.VITE_OIDC_ISSUER_BASE || '').replace(/\/$/, '')
    if (base) issuer = `${base}/realms/${tenant}`
  }
  const redirectUri = env.VITE_OIDC_REDIRECT_URI
    || (typeof window !== 'undefined' ? `${window.location.origin}/sso/callback` : '')
  return {
    enabled:     env.VITE_OIDC_ENABLED === 'true',
    issuer,
    clientId:    env.VITE_OIDC_CLIENT_ID,
    redirectUri,
    scopes:      env.VITE_OIDC_SCOPES || 'openid profile email',
    tenant
  }
}

/**
 * RP-Initiated Logout URL (OIDC spec). Hits Keycloak's end_session_endpoint
 * so the IdP wipes its own session cookie; without this, the next
 * "Sign in with SSO" silent-logins via Keycloak's still-valid cookie
 * and the user can't actually log out.
 *
 * Requires the id_token from the original /token exchange — Keycloak
 * uses it to confirm WHICH session to end. Falls back to a plain
 * post_logout_redirect_uri navigation if id_token isn't available
 * (e.g. legacy session predating this fix); Keycloak 26 may then
 * present a confirmation page asking the user to confirm logout.
 *
 * @param idToken      the id_token from the last successful login (nullable)
 * @param postLogoutTo absolute URL to land on after logout (e.g. /login)
 */
export function keycloakLogoutUrl(idToken, postLogoutTo) {
  const cfg = oidcConfig()
  if (!cfg.enabled || !cfg.issuer) return null
  const params = new URLSearchParams({
    post_logout_redirect_uri: postLogoutTo
  })
  if (idToken) {
    params.append('id_token_hint', idToken)
  } else {
    // Without id_token_hint, Keycloak needs client_id to know which client's
    // post-logout redirect list to validate against.
    params.append('client_id', cfg.clientId)
  }
  return `${cfg.issuer}/protocol/openid-connect/logout?${params}`
}

/**
 * The app's active light/dark mode, read from the `.dark` class useTheme.js
 * applies to <html> on init (covers both the explicit in-app toggle and the
 * OS fallback). Forwarded to Keycloak as `ui_mode` on the authorize URL so
 * the login theme matches the app — KC is a different origin and can't read
 * our localStorage. Keycloak ignores the unknown param but preserves it in
 * the rendered page URL, where the theme's login.js reads it and sets
 * `data-theme` on <html>. Defaults to light if the DOM isn't available.
 */
function currentUiMode() {
  try {
    return document.documentElement.classList.contains('dark') ? 'dark' : 'light'
  } catch {
    return 'light'
  }
}

/**
 * URL of the Keycloak built-in "forgot password" flow. Lands the user at
 * the email-collection page; Keycloak handles the rest (sending the
 * reset email, validating the link, prompting for a new password).
 *
 * Returns to /login, not to /sso/callback: the code Keycloak appends belongs to
 * no PKCE verifier of ours. /login ignores it and starts a normal SSO login.
 */
export function keycloakForgotPasswordUrl() {
  const cfg = oidcConfig()
  if (!cfg.enabled || !cfg.issuer || !cfg.clientId) return null
  const params = new URLSearchParams({
    client_id:    cfg.clientId,
    redirect_uri: `${window.location.origin}/login`,
    ui_mode:      currentUiMode()
  })
  return `${cfg.issuer}/login-actions/reset-credentials?${params}`
}

/**
 * Probe whether the configured OIDC server is reachable BEFORE we commit
 * to a {@link window.location.assign} — without this the browser navigates
 * away and renders its own native "refused to connect" page, which gives
 * the user no in-app path back to break-glass.
 *
 * <p>Implementation: GET {issuer}/.well-known/openid-configuration with
 * a 3s timeout. Keycloak exposes that endpoint without auth and with
 * permissive CORS (since 12.x); a successful 2xx means the realm is up.
 * Anything else — network error, CORS rejection, timeout, 404 (wrong
 * realm), 5xx — we treat as "unreachable" because the redirect would
 * also fail.
 *
 * <p>Why 3s: on a healthy KC this responds in <100ms; we don't want to
 * wait too long if KC is down (the user's already waiting for the auto-
 * redirect grace window). Three seconds is short enough to avoid being
 * annoying and long enough to absorb a slow link.
 */
const SSO_PROBE_TIMEOUT_MS = 3000

export async function isSsoReachable() {
  return isSsoReachableForTenant(currentTenant())
}

/**
 * Same probe as {@link isSsoReachable} but for an EXPLICIT tenant rather
 * than the one currentTenant() resolved to. Used by {@link diagnoseSsoFailure}
 * to test the fallback tenant independent of whatever the user has stored,
 * so we can disambiguate "the stored tenant's realm got deleted" from
 * "Keycloak is genuinely down".
 */
export async function isSsoReachableForTenant(tenant) {
  const env = import.meta.env
  if (env.VITE_OIDC_ENABLED !== 'true') return false
  let issuer = env.VITE_OIDC_ISSUER
  if (!issuer) {
    const base = (env.VITE_OIDC_ISSUER_BASE || '').replace(/\/$/, '')
    if (base) issuer = `${base}/realms/${tenant}`
  }
  if (!issuer) return false
  try {
    const ctrl = new AbortController()
    const t = setTimeout(() => ctrl.abort(), SSO_PROBE_TIMEOUT_MS)
    const res = await fetch(`${issuer}/.well-known/openid-configuration`, {
      method: 'GET',
      mode: 'cors',
      cache: 'no-store',
      credentials: 'omit',
      signal: ctrl.signal
    })
    clearTimeout(t)
    return res.ok
  } catch {
    // network error / CORS rejection / timeout / abort — all treated as
    // unreachable. We can't distinguish between "KC down" and "CORS
    // misconfigured", but either way the redirect would fail with the
    // same browser-level error page.
    return false
  }
}

/**
 * Breadcrumb key — sessionStorage flag that survives the recovery reload.
 * Holds the stale tenant name so /login can show a "switched to default"
 * notice. Cleared on read.
 */
export const TENANT_RECOVERED_SS_KEY = 'tenant_recovered_from'

/**
 * Called when {@link isSsoReachable} returns false. Decides what really
 * went wrong and, when possible, recovers without user intervention:
 *
 *   - 'recovered' — the user had a stored tenant (e.g. `default`) whose
 *     realm has been deleted; the default tenant still answers. Cleared
 *     the stale value and stashed the old name; caller should hard-reload
 *     so currentTenant() re-resolves to DEFAULT_TENANT.
 *   - 'kc-down'   — even DEFAULT_TENANT can't be reached; KC is genuinely
 *     unreachable. Caller should show the standard unreachable banner.
 *   - 'no-recover'— current tenant IS the default (nothing to fall back
 *     to) or there's no stored override to clear. Same UX as 'kc-down'.
 *
 * Loop-safe: once a recovery has fired this tab session, repeats are
 * suppressed (a real KC outage shouldn't masquerade as another stale-
 * tenant case after the first reload).
 */
export async function diagnoseSsoFailure() {
  // Already recovered once this tab? Take the 'kc-down' verdict and stop —
  // otherwise a real KC outage during the post-recovery probe could trigger
  // another spurious recovery attempt.
  try {
    if (sessionStorage.getItem(TENANT_RECOVERED_SS_KEY) !== null) return 'kc-down'
  } catch { /* no-op */ }
  const stored = (() => {
    try { return localStorage.getItem('tenant_id') } catch { return null }
  })()
  const cur = currentTenant()
  if (!stored || stored === DEFAULT_TENANT || cur === DEFAULT_TENANT) return 'no-recover'
  // The stored tenant failed. Probe the platform-ops realm (SYSTEM_REALM)
  // to disambiguate "KC down" from "stored tenant gone" — system is the
  // tenant-independent canary. If it answers, KC is up and the stored
  // value is what's broken; clear it and breadcrumb. We probe system
  // rather than DEFAULT_TENANT (=demo) because demo is a business tenant
  // that can legitimately be disabled in some deployments, whereas
  // system always exists.
  const probeOk = await isSsoReachableForTenant(SYSTEM_REALM)
  if (!probeOk) return 'kc-down'
  clearStoredTenant()
  try { sessionStorage.setItem(TENANT_RECOVERED_SS_KEY, stored) } catch { /* no-op */ }
  return 'recovered'
}

/** Pages show an error's message as it is, so it is a text for the user; the technical detail goes to the console. */
function ssoError(message, detail) {
  console.warn('[oidc]', detail)
  return new Error(message)
}

/** POST to the realm's token endpoint; throws only when there is no answer at all. */
async function postToken(cfg, body) {
  try {
    return await fetch(`${cfg.issuer}/protocol/openid-connect/token`, {
      method:  'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body
    })
  } catch (e) {
    throw ssoError(i18n.global.t('login.ssoUnreachable.title'), e)
  }
}

/** Where the user wanted to land — preserved through the IdP round-trip. */
export function stashReturnTo(path) {
  if (path) sessionStorage.setItem(SS_FROM, path)
}

export function popReturnTo() {
  const v = sessionStorage.getItem(SS_FROM)
  sessionStorage.removeItem(SS_FROM)
  return v || '/'
}

/**
 * Generate PKCE + state, redirect the browser to Keycloak's /authorize.
 * Returns a Promise that never resolves (we navigate away first).
 *
 * @param opts.kcAction optional Keycloak Application-Initiated Action
 *        (e.g. 'UPDATE_PASSWORD'): the user is taken straight to that
 *        action's screen (their KC session satisfies the login step) and
 *        then returns through the normal /sso/callback code exchange —
 *        so the app session is refreshed and the user lands back in-app.
 */
export async function beginLogin(opts = {}) {
  const cfg = oidcConfig()
  if (!cfg.enabled || !cfg.issuer || !cfg.clientId || !cfg.redirectUri) {
    throw ssoError(i18n.global.t('login.message.ssoMisconfigured'), 'disabled or incomplete — check VITE_OIDC_* env vars')
  }

  const verifier  = newCodeVerifier()
  const challenge = await deriveCodeChallenge(verifier)
  const state     = newState()

  sessionStorage.setItem(SS_VERIFIER, verifier)
  sessionStorage.setItem(SS_STATE,    state)

  const params = new URLSearchParams({
    response_type:         'code',
    client_id:             cfg.clientId,
    redirect_uri:          cfg.redirectUri,
    scope:                 cfg.scopes,
    state:                 state,
    code_challenge:        challenge,
    code_challenge_method: 'S256',
    // Forward the app's light/dark mode so the KC login theme matches it.
    ui_mode:               currentUiMode()
  })
  if (opts.kcAction) params.append('kc_action', opts.kcAction)

  window.location.assign(`${cfg.issuer}/protocol/openid-connect/auth?${params}`)
  // We've left the SPA — return a never-resolving promise so callers don't
  // race with the navigation.
  return new Promise(() => {})
}

/**
 * Self-service password change via Keycloak's UPDATE_PASSWORD
 * Application-Initiated Action. Unlike linking to the account console
 * root (where the password form hides two levels deep under
 * Account security → Signing in), this lands the user DIRECTLY on
 * Keycloak's "update password" screen; on save (or cancel) Keycloak
 * redirects back through /sso/callback and the user is back in the app.
 */
export function beginPasswordUpdate() {
  return beginLogin({ kcAction: 'UPDATE_PASSWORD' })
}

/**
 * Handle the IdP redirect back to /sso/callback. Validates state, swaps the
 * one-time code for an access token via the OIDC token endpoint, and returns
 * { accessToken, idToken, refreshToken, expiresIn }.
 *
 * Throws on:
 *   - an `error` from the IdP (e.g. the user cancelled)
 *   - missing or mismatched state (CSRF)
 *   - missing code_verifier (browser cleared sessionStorage)
 *   - HTTP error from /token (network or invalid_grant)
 */
export async function handleCallback(query) {
  const cfg = oidcConfig()
  if (!cfg.enabled) throw ssoError(i18n.global.t('login.message.ssoMisconfigured'), 'VITE_OIDC_ENABLED is not true')

  if (query.error) throw new Error(query.error_description || query.error)

  const code  = query.code
  const state = query.state
  const invalid = (detail) => ssoError(i18n.global.t('login.message.ssoAttemptInvalid'), detail)
  if (!code)  throw invalid('authorization code missing from callback')
  if (!state) throw invalid('OAuth state missing from callback')

  const expectedState = sessionStorage.getItem(SS_STATE)
  const verifier      = sessionStorage.getItem(SS_VERIFIER)
  sessionStorage.removeItem(SS_STATE)
  sessionStorage.removeItem(SS_VERIFIER)

  if (state !== expectedState) {
    throw invalid('OAuth state mismatch — possible CSRF; refusing to exchange code')
  }
  if (!verifier) {
    throw invalid('PKCE verifier lost')
  }

  const body = new URLSearchParams({
    grant_type:    'authorization_code',
    client_id:     cfg.clientId,
    code:          code,
    redirect_uri:  cfg.redirectUri,
    code_verifier: verifier
  })

  const res = await postToken(cfg, body)
  if (!res.ok) {
    let reason = ''
    try { reason = (await res.json()).error_description || '' } catch { /* noop */ }
    throw ssoError(reason || i18n.global.t('login.ssoUnreachable.title'), `token exchange failed (${res.status}) ${reason}`)
  }
  const json = await res.json()
  return {
    accessToken:  json.access_token,
    idToken:      json.id_token,
    refreshToken: json.refresh_token,
    expiresIn:    json.expires_in
  }
}

/**
 * Renew the KC tokens with the refresh_token grant — the SSO-mode
 * counterpart of the backend /auth/refresh cookie flow (password mode).
 * Besides renewing the Bearer, each call resets Keycloak's SSO-session
 * idle clock; without that, an actively working user is still thrown at
 * the KC login form when ssoSessionIdleTimeout (= accessTokenLifespan,
 * 30 min) runs out, because the SPA never otherwise talks to KC after
 * login. stores/auth.js persists the rotated refresh_token and calls
 * this both proactively (shortly before exp) and from the 401 path.
 *
 * Multi-tab note: safe while the realm keeps `revokeRefreshToken: false`
 * (rotation doesn't invalidate the previous token, so concurrent tabs
 * can't race each other out of a session).
 *
 * Throws on failure. `err.invalidGrant === true` means KC explicitly
 * rejected the token (session idle/max reached, or logged out server-side)
 * — the caller should drop the stored token and start a fresh login.
 * Network errors / 5xx don't set the flag (the token may still be good).
 */
export async function refreshTokens(refreshToken) {
  const cfg = oidcConfig()
  if (!cfg.enabled) throw ssoError(i18n.global.t('login.message.ssoMisconfigured'), 'VITE_OIDC_ENABLED is not true')

  const body = new URLSearchParams({
    grant_type:    'refresh_token',
    client_id:     cfg.clientId,
    refresh_token: refreshToken
  })

  const res = await postToken(cfg, body)
  if (!res.ok) {
    let detail = ''
    try { detail = (await res.json()).error_description || '' } catch { /* noop */ }
    const invalidGrant = res.status === 400 || res.status === 401
    const err = ssoError(
      i18n.global.t(invalidGrant ? 'common.message.sessionExpired' : 'login.ssoUnreachable.title'),
      `token refresh failed (${res.status}) ${detail}`
    )
    err.invalidGrant = invalidGrant
    throw err
  }
  const json = await res.json()
  return {
    accessToken:  json.access_token,
    idToken:      json.id_token,
    refreshToken: json.refresh_token,
    expiresIn:    json.expires_in
  }
}
