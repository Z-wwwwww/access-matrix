import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'

/**
 * Keycloak's forgot-password flow returns to /login?code=…&session_state=…&iss=…. That
 * code has no PKCE verifier; the page must ignore it and start a normal SSO login.
 */
const route = vi.hoisted(() => ({ query: {} }))
const beginLogin = vi.hoisted(() => vi.fn(() => new Promise(() => {})))

const storage = (items = new Map()) => ({
  getItem: (k) => items.get(k) ?? null, setItem: (k, v) => items.set(k, v), removeItem: (k) => items.delete(k)
})
vi.stubGlobal('localStorage', storage())
vi.stubGlobal('sessionStorage', storage())
vi.stubEnv('VITE_OIDC_ENABLED', 'true')

vi.mock('@/router', () => ({ default: { currentRoute: { value: { fullPath: '/login' } }, push: vi.fn() } }))
vi.mock('vue-router', () => ({ useRouter: () => ({ replace: vi.fn() }), useRoute: () => route }))
vi.mock('@/utils/oidc', async (original) => ({ ...(await original()), beginLogin, isSsoReachable: async () => true }))

const { default: Login } = await import('@/views/login/index.vue')
const { stashReturnTo, popReturnTo } = await import('@/utils/oidc')
const i18n = createI18n({ legacy: false, locale: 'en', messages: { en: {} }, missingWarn: false, fallbackWarn: false })

async function open(query) {
  route.query = query
  const w = mount(Login, { global: { plugins: [i18n] } })
  await flushPromises()
  await vi.advanceTimersByTimeAsync(1500)
  return w
}

beforeEach(() => { vi.useFakeTimers(); beginLogin.mockClear(); popReturnTo() })
afterEach(() => { vi.useRealTimers() })

describe('login page — back from Keycloak', () => {
  it('starts a normal SSO login when a reset-password code is in the URL', async () => {
    const w = await open({ code: 'abc', session_state: 's1', iss: 'https://kc.example.com/realms/acme' })
    expect(beginLogin).toHaveBeenCalledTimes(1)
    expect(w.find('.text-destructive').exists()).toBe(false)
  })

  it('shows the reason and stays when the SSO callback failed', async () => {
    const w = await open({ sso_error: '1', detail: encodeURIComponent('Missing parameter: x') })
    expect(beginLogin).not.toHaveBeenCalled()
    expect(w.text()).toContain('Missing parameter: x')
  })
})

describe('login page — page to open after the automatic SSO login', () => {
  it('is the one named by ?from=', async () => {
    await open({ from: '/demo/task?status=2' })
    expect(beginLogin).toHaveBeenCalledTimes(1)
    expect(popReturnTo()).toBe('/demo/task?status=2')
  })

  it('is still the one stashed before the forgot-password flow', async () => {
    stashReturnTo('/demo/task')
    await open({ code: 'abc', session_state: 's1', iss: 'https://kc.example.com/realms/acme' })
    expect(beginLogin).toHaveBeenCalledTimes(1)
    expect(popReturnTo()).toBe('/demo/task')
  })

  it('is the home page without either', async () => {
    await open({})
    expect(beginLogin).toHaveBeenCalledTimes(1)
    expect(popReturnTo()).toBe('/')
  })
})
