import { describe, it, expect, vi, beforeEach } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'

/**
 * The support-session and resend-invite dialogs only emit; the tenant page sends the
 * request. After a failure the open dialog must accept another try.
 */
const api = vi.hoisted(() => ({ support: vi.fn(), resend: vi.fn() }))
const ok = (data) => Promise.resolve({ data: { code: 0, data } })

vi.stubGlobal('localStorage', { getItem: () => null, setItem: () => {}, removeItem: () => {} })
vi.mock('@/stores/auth', () => ({ useAuthStore: () => ({ enterSupportSession: vi.fn() }) }))
vi.mock('@/composables/useDict', () => ({ useDict: () => ({ options: { value: [] }, label: String, cssClass: () => '' }) }))
vi.mock('@/composables/useToast', () => ({ toast: { error: vi.fn(), success: vi.fn() } }))
vi.mock('@/services/tenant', () => ({
  listTenantsApi: () => ok({ records: [{ id: 't1', tenantCode: 'acme', displayName: 'Acme', status: 1, contactEmail: 'admin@example.com' }], total: 1 }),
  getTenantStatsApi: () => ok({}),
  startSupportSessionApi: api.support,
  resendInviteApi: api.resend,
  suspendTenantApi: vi.fn(), resumeTenantApi: vi.fn(), createTenantApi: vi.fn(), updateTenantApi: vi.fn(), hardDeleteTenantApi: vi.fn()
}))

import Tenant from '@/views/platform/Tenant/Tenant.vue'
import TenantRowActions from '@/views/platform/Tenant/TenantRowActions.vue'

const i18n = createI18n({ legacy: false, locale: 'en', messages: { en: {} }, missingWarn: false, fallbackWarn: false })
const Drawer = { props: ['open'], template: '<div v-if="open" class="drawer"><slot /><slot name="footer" /></div>' }

beforeEach(() => { api.support.mockReset(); api.resend.mockReset() })

const DIALOGS = [
  ['support session', 'support', 'support', async (d) => d.find('textarea').setValue('checking a report')],
  ['resend invite', 'resend', 'resend', async (d) => d.find('input').setValue('new@example.com')]
]
const FAILURES = [
  ['rejected', () => Promise.reject(new Error('refused'))],
  ['resolved with an error code', () => Promise.resolve({ data: { code: 404, msg: 'gone' } })]
]

describe.each(DIALOGS)('%s dialog', (_, event, call, fill) => {
  it.each(FAILURES)('can be submitted again after the request was %s', async (_, fail) => {
    let answer
    api[call].mockImplementationOnce(() => new Promise((resolve) => { answer = () => resolve(fail()) }))
    api[call].mockImplementation(fail)
    const w = mount(Tenant, { global: { plugins: [i18n], stubs: { Drawer }, directives: { permission: {} } } })
    await flushPromises()
    const row = w.findComponent(TenantRowActions)
    row.vm.$emit(event, row.props('row'))
    await flushPromises()
    const dialog = w.find('.drawer')
    await fill(dialog)
    const submit = () => dialog.findAll('button').at(-1)

    await submit().trigger('click')
    expect(submit().attributes('disabled')).toBeDefined()   // no double submit while it runs
    answer()
    await flushPromises()

    expect(submit().attributes('disabled')).toBeUndefined()
    await submit().trigger('click')
    expect(api[call]).toHaveBeenCalledTimes(2)
    expect(api[call].mock.calls[1]).toEqual(api[call].mock.calls[0])   // the input was kept
  })
})
