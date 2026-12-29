import { describe, it, expect, vi, beforeEach } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'

/**
 * The tenant typed on the login page must reach the X-Tenant-Id header of the login
 * request itself. currentTenant() is memoised and the page fills that memo during setup
 * (oidcConfig()), so this runs the real page, store, interceptor and tenant module.
 */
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
vi.stubEnv('VITE_OIDC_ENABLED', 'false')   // password form

vi.mock('@/router', () => ({ default: { currentRoute: { value: { fullPath: '/login' } }, push: vi.fn() } }))
vi.mock('vue-router', () => ({
  useRouter: () => ({ hasRoute: () => false, replace: vi.fn() }),
  useRoute: () => ({ query: {} })
}))

const { default: request } = await import('@/services/request')
const { currentTenant, clearTenantCache } = await import('@/utils/tenant')
const { default: Login } = await import('@/views/login/index.vue')

const i18n = createI18n({ legacy: false, locale: 'en', messages: { en: {} }, missingWarn: false, fallbackWarn: false })
let sent

async function signIn(tenant) {
  const w = mount(Login, { global: { plugins: [i18n] } })
  await w.find('input[type=password]').setValue('secret')
  const [username, tenantField] = w.findAll('input[type=text]')
  await username.setValue('alice')
  await tenantField.setValue(tenant)
  await w.find('form').trigger('submit')
  await flushPromises()
  return w
}

beforeEach(() => {
  sent = []
  request.defaults.adapter = async (config) => {
    sent.push([config.url, config.headers['X-Tenant-Id']])
    return { data: { code: 0, data: { access_token: 'a.e30.c' } }, status: 200, statusText: 'OK', headers: {}, config }
  }
  localStorage.clear()
  localStorage.setItem('tenant_id', 'acme')
  clearTenantCache()
  expect(currentTenant()).toBe('acme')
})

describe('login page — typed tenant', () => {
  it('is used by the login request and everything after it', async () => {
    await signIn(' Sozonext ')

    expect(sent).toEqual([['/auth/login', 'sozonext'], ['/user/me', 'sozonext']])
    expect(localStorage.getItem('tenant_id')).toBe('sozonext')
  })

  it('falls back to demo when left empty', async () => {
    await signIn('  ')

    expect(sent[0]).toEqual(['/auth/login', 'demo'])
  })

  it('sends nothing and shows an error when it is not a valid name', async () => {
    const w = await signIn('acme corp')

    expect(sent).toEqual([])
    expect(w.text()).toContain('login.message.invalidTenant')
    expect(currentTenant()).toBe('acme')
    expect(localStorage.getItem('tenant_id')).toBe('acme')
  })
})
