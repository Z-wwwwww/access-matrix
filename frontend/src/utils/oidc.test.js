import { describe, it, expect, vi, beforeEach } from 'vitest'

function memoryStorage() {
  const map = new Map()
  return {
    getItem: (k) => (map.has(k) ? map.get(k) : null),
    setItem: (k, v) => map.set(k, String(v)),
    removeItem: (k) => map.delete(k),
    clear: () => map.clear()
  }
}
vi.stubGlobal('localStorage', memoryStorage())
vi.stubGlobal('sessionStorage', memoryStorage())
vi.stubEnv('VITE_OIDC_ENABLED', 'true')
vi.stubEnv('VITE_OIDC_ISSUER', '')
vi.stubEnv('VITE_OIDC_ISSUER_BASE', 'https://kc.example.com')
vi.stubEnv('VITE_OIDC_CLIENT_ID', 'web')
vi.stubEnv('VITE_OIDC_REDIRECT_URI', '')

const { keycloakForgotPasswordUrl, beginLogin, handleCallback, refreshTokens } = await import('./oidc')
const { setTenantOverride } = await import('./tenant')
const { default: i18n } = await import('@/lang')

/** What Keycloak's token endpoint answers; `body` null = nothing readable (a proxy's error page). */
const tokenAnswer = (status, body) => vi.stubGlobal('fetch', vi.fn(async () => ({
  ok: false, status, json: async () => { if (!body) throw new SyntaxError('not JSON'); return body }
})))
const noAnswer = () => vi.stubGlobal('fetch', vi.fn(async () => { throw new TypeError('Failed to fetch') }))
const logged = () => console.warn.mock.calls.flat().map(String).join('\n')

beforeEach(() => {
  i18n.global.locale.value = 'zh_CN'
  vi.spyOn(console, 'warn').mockReset().mockImplementation(() => {})
  sessionStorage.clear()
  setTenantOverride('acme')
})

describe('keycloakForgotPasswordUrl', () => {
  // The authorize endpoint refuses a request without PKCE and has no "reset" action.
  it("opens the realm's reset form and comes back to /login", () => {
    const url = new URL(keycloakForgotPasswordUrl())
    expect(url.origin + url.pathname).toBe('https://kc.example.com/realms/acme/login-actions/reset-credentials')
    expect(Object.fromEntries(url.searchParams)).toEqual({
      client_id: 'web',
      redirect_uri: `${window.location.origin}/login`,
      ui_mode: 'light'
    })
  })
})

describe('handleCallback', () => {
  it('reports what Keycloak says went wrong', async () => {
    await expect(handleCallback({ error: 'invalid_request', error_description: 'Missing parameter: code_challenge_method' }))
      .rejects.toThrow('Missing parameter: code_challenge_method')
    await expect(handleCallback({ error: 'access_denied', state: 's' })).rejects.toThrow('access_denied')
  })

  it.each([
    ['no code', {}, 'code missing'],
    ['no state', { code: 'c' }, 'state missing'],
    ['a foreign state', { code: 'c', state: 'other' }, 'state mismatch'],
    ['no verifier left', { code: 'c', state: 's' }, 'verifier lost']
  ])('refuses a callback with %s: the user reads what to do, the console why', async (_, query, detail) => {
    sessionStorage.setItem('oidc_state', 's')
    await expect(handleCallback(query)).rejects.toThrow('本次登录已失效，请重新登录。')
    expect(logged()).toContain(detail)
  })

  describe('exchanging the code', () => {
    const exchange = () => {
      sessionStorage.setItem('oidc_state', 's')
      sessionStorage.setItem('oidc_pkce_verifier', 'v')
      return handleCallback({ code: 'c', state: 's' })
    }

    it("shows Keycloak's own reason", async () => {
      tokenAnswer(400, { error: 'invalid_grant', error_description: 'Code not valid' })
      await expect(exchange()).rejects.toThrow(/^Code not valid$/)
      expect(logged()).toContain('token exchange failed (400) Code not valid')
    })

    it.each([
      ['an error page', () => tokenAnswer(502, null), '(502)'],
      ['no answer', noAnswer, 'Failed to fetch']
    ])('says that the SSO server cannot be reached on %s', async (_, arrange, detail) => {
      arrange()
      await expect(exchange()).rejects.toThrow('SSO 服务器无法访问')
      expect(logged()).toContain(detail)
    })
  })
})

describe('refreshTokens', () => {
  it('says that the session has expired when Keycloak rejects the token', async () => {
    tokenAnswer(400, { error: 'invalid_grant', error_description: 'Session not active' })
    const error = await refreshTokens('r').catch((e) => e)
    expect(error.message).toBe('会话已过期')
    expect(error.invalidGrant).toBe(true)
    expect(logged()).toContain('token refresh failed (400) Session not active')
  })

  // The token may still be good, so the caller must not drop it.
  it.each([
    ['an error page', () => tokenAnswer(503, null), '(503)'],
    ['no answer', noAnswer, 'Failed to fetch']
  ])('says that the SSO server cannot be reached on %s', async (_, arrange, detail) => {
    arrange()
    const error = await refreshTokens('r').catch((e) => e)
    expect(error.message).toBe('SSO 服务器无法访问')
    expect(error.invalidGrant).toBeFalsy()
    expect(logged()).toContain(detail)
  })
})

describe('SSO is not configured', () => {
  it('says so in the UI language', async () => {
    vi.stubEnv('VITE_OIDC_CLIENT_ID', '')
    await expect(beginLogin()).rejects.toThrow('SSO 配置不正确，请联系管理员。')
    vi.stubEnv('VITE_OIDC_CLIENT_ID', 'web')
  })
})
