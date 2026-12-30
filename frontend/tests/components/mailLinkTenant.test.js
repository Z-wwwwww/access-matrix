import { describe, it, expect, vi, beforeEach } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'

/**
 * Invite and reset links share one base URL. After the password is set, everything that
 * follows (the login first) must go to the tenant the link was issued for.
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

const push = vi.hoisted(() => vi.fn())
vi.mock('@/router', () => ({ default: { currentRoute: { value: { fullPath: '/' } }, push: vi.fn() } }))
vi.mock('vue-router', () => ({ useRouter: () => ({ push }), useRoute: () => ({ params: { token: 'tok' } }) }))

const { default: request } = await import('@/services/request')
const { currentTenant, clearTenantCache } = await import('@/utils/tenant')
const { useAuthStore } = await import('@/stores/auth')
const { default: InviteAccept } = await import('@/views/login/InviteAccept.vue')
const { default: ResetPasswordAccept } = await import('@/views/login/ResetPasswordAccept.vue')

const i18n = createI18n({ legacy: false, locale: 'en', messages: { en: {} }, missingWarn: false, fallbackWarn: false })
const ok = (data) => ({ code: 0, data })
let answers

beforeEach(() => {
  push.mockReset()
  localStorage.clear()
  clearTenantCache()
  answers = { get: ok({ valid: true, tenantId: 'acme' }), post: ok(null) }
  request.defaults.adapter = async (config) =>
    ({ data: answers[config.method], status: 200, statusText: 'OK', headers: {}, config })
})

async function open(component) {
  const w = mount(component, { global: { plugins: [i18n] } })
  await flushPromises()
  return w
}
async function setPassword(w) {
  for (const input of w.findAll('input')) await input.setValue('long-enough')
  await w.find('form').trigger('submit')
  await flushPromises()
}

describe.each([['invite', InviteAccept], ['reset password', ResetPasswordAccept]])('%s link', (_, component) => {
  it("switches to the link's tenant, then goes to /login", async () => {
    const w = await open(component)
    expect(currentTenant()).toBe('demo')
    await setPassword(w)
    await w.find('button').trigger('click')
    expect(currentTenant()).toBe('acme')
    expect(localStorage.getItem('tenant_id')).toBe('acme')
    expect(push).toHaveBeenCalledWith('/login')
  })

  it('ends a session of another tenant left in this browser', async () => {
    useAuthStore().setAccessToken('old.token.x')
    await setPassword(await open(component))
    expect(useAuthStore().isAuthenticated).toBe(false)
    expect(localStorage.getItem('access_token')).toBeNull()
  })

  it('changes nothing when the token is invalid or the password is refused', async () => {
    useAuthStore().setAccessToken('old.token.x')
    answers.post = { code: 701, msg: 'weak' }
    await setPassword(await open(component))
    answers.get = { code: 404, msg: 'gone' }
    const w = await open(component)
    await w.find('button').trigger('click')
    expect(push).toHaveBeenCalledWith('/login')
    expect(currentTenant()).toBe('demo')
    expect(localStorage.getItem('tenant_id')).toBeNull()
    expect(useAuthStore().isAuthenticated).toBe(true)
  })
})
