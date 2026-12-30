import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'

/**
 * Where SSO errors reach the user: the toast of the page that was open when the session
 * ended, and the callback page, which hands its reason on to the login page.
 */
function memoryStorage() {
  const map = new Map()
  return {
    getItem: (k) => map.get(k) ?? null, setItem: (k, v) => map.set(k, String(v)),
    removeItem: (k) => map.delete(k), clear: () => map.clear()
  }
}
const route = vi.hoisted(() => ({ query: {} }))
const router = vi.hoisted(() => ({
  currentRoute: { value: { fullPath: '/system/user' } }, push: vi.fn(), replace: vi.fn(), hasRoute: () => false
}))
vi.stubGlobal('localStorage', memoryStorage())
vi.stubGlobal('sessionStorage', memoryStorage())
vi.stubEnv('VITE_OIDC_ENABLED', 'true')
vi.stubEnv('VITE_OIDC_ISSUER_BASE', 'https://kc.example.com')
vi.stubEnv('VITE_OIDC_CLIENT_ID', 'web')
vi.mock('@/router', () => ({ default: router }))
vi.mock('vue-router', () => ({ useRouter: () => router, useRoute: () => route }))

const { default: request } = await import('@/services/request')
const { default: i18n } = await import('@/lang')
const { useAuthStore } = await import('@/stores/auth')
const { default: SsoCallback } = await import('@/views/login/SsoCallback.vue')

/** Every API call is answered with this HTTP status and body. */
function apiAnswers(status, data) {
  request.defaults.adapter = async (config) => {
    throw Object.assign(new Error(`Request failed with status code ${status}`), {
      config, response: { status, data, headers: {}, config }
    })
  }
}
const keycloakAnswers = (status, body) => vi.stubGlobal('fetch', vi.fn(async () => ({
  ok: status < 400, status, json: async () => body
})))

beforeEach(() => {
  vi.useFakeTimers()
  localStorage.clear()
  sessionStorage.clear()
  router.replace.mockClear()
  setActivePinia(createPinia())
  i18n.global.locale.value = 'zh_CN'
  for (const level of ['warn', 'error']) vi.spyOn(console, level).mockImplementation(() => {})
})
afterEach(() => { vi.useRealTimers() })

it('a page whose SSO session has ended gets a translated error', async () => {
  useAuthStore().setAccessToken('expired')
  useAuthStore().setKcRefreshToken('refresh')
  apiAnswers(401, { code: 401, msg: 'Unauthorized' })
  keycloakAnswers(400, { error: 'invalid_grant', error_description: 'Session not active' })
  await expect(request.get('/admin/user/list')).rejects.toThrow(/^会话已过期$/)
})

describe('SSO callback page', () => {
  async function open(query) {
    route.query = query
    const w = mount(SsoCallback, { global: { plugins: [i18n] } })
    await flushPromises()
    await vi.advanceTimersByTimeAsync(3000)
    return w
  }
  const reasonForLogin = () => decodeURIComponent(router.replace.mock.calls[0][0].query.detail)

  it('says that the user profile could not be read, and why', async () => {
    sessionStorage.setItem('oidc_state', 's')
    sessionStorage.setItem('oidc_pkce_verifier', 'v')
    keycloakAnswers(200, { access_token: 'a' })
    apiAnswers(500, { code: 500, msg: '数据库不可用' })
    const w = await open({ code: 'c', state: 's' })
    expect(w.text()).toContain('无法读取您的用户信息 — 数据库不可用')
    expect(reasonForLogin()).toBe('无法读取您的用户信息 — 数据库不可用')
  })

  it("keeps Keycloak's own reason under a translated title", async () => {
    const w = await open({ error: 'access_denied', error_description: 'User is disabled' })
    expect(w.find('h1').text()).toBe('SSO 登录失败')
    expect(w.text()).toContain('User is disabled')
    expect(w.text()).toContain('正在返回登录页')
    expect(reasonForLogin()).toBe('User is disabled')
  })
})
