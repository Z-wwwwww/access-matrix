import { describe, it, expect, vi, beforeEach } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'

/**
 * An edit form sends back the `updateTime` it was loaded with. When somebody else saved the
 * record since, the server answers 702 and writes nothing: the form must stay open with what
 * was typed, and the list behind it must be loaded again so that reopening shows current data.
 */
const toast = vi.hoisted(() => ({ error: vi.fn(), success: vi.fn() }))
const confirm = vi.hoisted(() => vi.fn())
vi.mock('@/composables/useToast', () => ({ toast }))
vi.mock('@/composables/useConfirm', () => ({ useConfirm: () => ({ confirm }) }))
vi.mock('@/composables/useDict', () => ({ useDict: () => ({ options: { value: [] }, label: String, cssClass: () => '' }) }))
vi.mock('@/composables/useMenuTitle', () => ({ useMenuTitle: () => ({ translate: (m) => m.code }) }))
vi.mock('@/stores/auth', () => ({ useAuthStore: () => ({ roles: [], authorities: ['*:*', 'tenant:*'], userId: 'me' }) }))
vi.mock('@/stores/dict', () => ({ useDictStore: () => ({ invalidate: vi.fn() }) }))
vi.mock('@/stores/notification', () => ({ useNotificationStore: () => ({ pendingNav: null, takePendingNav: () => null }) }))
vi.mock('@/services/demoTask')
vi.mock('@/services/dept')
vi.mock('@/services/dict')
vi.mock('@/services/job')
vi.mock('@/services/menu')
vi.mock('@/services/permission')
vi.mock('@/services/platformUser')
vi.mock('@/services/role')
vi.mock('@/services/tenant')
vi.mock('@/services/user')
vi.stubGlobal('localStorage', { getItem: () => null, setItem: () => {}, removeItem: () => {} })

const services = {
  ...await import('@/services/demoTask'), ...await import('@/services/dept'), ...await import('@/services/dict'),
  ...await import('@/services/job'), ...await import('@/services/menu'), ...await import('@/services/permission'),
  ...await import('@/services/platformUser'), ...await import('@/services/role'), ...await import('@/services/tenant'),
  ...await import('@/services/user')
}
const views = import.meta.glob('../../src/views/**/*.vue')

const LOADED = '2026-01-01T00:00:00.123456Z'
const CHANGED = '2026-01-01T00:05:00.654321Z'
const ok = (data) => ({ data: { code: 0, data } })
const outdated = { data: { code: 702, msg: 'changed by someone else' } }

const i18n = createI18n({ legacy: false, locale: 'en', messages: { en: {} }, missingWarn: false, fallbackWarn: false })
const slot = { template: '<div><slot /></div>' }
const Drawer = {
  props: ['open'],
  template: `<div v-if="open" class="drawer"><slot /><slot name="footer" />
    <button class="close" @click="$emit('update:open', false); $emit('close')" /></div>`
}

const drawer = (w) => w.find('.drawer')
const text = (w) => drawer(w).findAll('input').find((i) => !i.element.disabled && !['number', 'checkbox'].includes(i.element.type))
async function click(w, selector, nth = 0) {
  await w.findAll(selector)[nth].trigger('click')
  await flushPromises()
}
async function save(w) {
  await drawer(w).findAll('button').find((b) => ['common.button.save', 'platform.user.edit.save'].includes(b.text())).trigger('click')
  await flushPromises()
}

/** [form, page, list API, row, title of its edit button, update API, which of those buttons] */
const FORMS = [
  ['task', 'demo/Task/Task', 'getDemoTaskListApi', { title: 'T', deptId: 'd1' }, 'common.button.edit', 'updateDemoTaskApi'],
  ['role', 'system/Role/Role', 'getRoleListApi', { name: 'Clerk', isBuiltIn: 0 }, 'role.tooltip.edit', 'updateRoleApi'],
  ['user', 'system/User/User', 'getUserListApi', { username: 'jane' }, 'user.tooltip.edit', 'updateUserApi'],
  ['dept', 'system/Dept/Dept', 'getDeptAdminTreeApi', { code: 'HQ', name: 'HQ', level: 1, status: 1, children: [] }, 'dept.tooltip.edit', 'updateDeptApi'],
  ['menu', 'platform/Menu/Menu', 'getMenuIndexApi', { code: 'home', title: 'Home', titleI18n: { ja_JP: 'Home' }, menuType: 2 }, 'menu.tooltip.edit', 'editMenuApi'],
  ['dictionary type', 'platform/Dict/Dict', 'listDictTypesApi', { dictCode: 'gender', builtin: 0 }, 'common.button.edit', 'updateDictTypeApi'],
  ['dictionary item', 'platform/Dict/Dict', 'listDictItemsApi', { itemValue: '1', status: 1 }, 'common.button.edit', 'updateDictItemApi', 1],
  ['tenant', 'platform/Tenant/Tenant', 'listTenantsApi', { tenantCode: 'acme', displayName: 'Acme', status: 1 }, 'platform.tenant.tooltip.edit', 'updateTenantApi'],
  ['platform user', 'platform/PlatformUser/PlatformUser', 'listPlatformUsersApi', { username: 'op', email: 'op@example.com', displayName: 'Op', status: 1 }, 'platform.user.action.edit', 'updatePlatformUserApi'],
  ['job', 'platform/Job/Job', 'getJobListApi', { jobCode: 'j', name: 'J', cron: '0 0 3 * * *', enabled: 1 }, 'job.action.edit', 'updateJobApi']
]

/** The page with one stored row; `stored.updateTime` is what the server holds now. */
async function open([, page, listApi, fields, , , nth = 0]) {
  const stored = { id: 'x1', ...fields, updateTime: LOADED }
  services[listApi].mockImplementation(async () =>
    ok(Object.assign([{ ...stored }], { records: [{ ...stored }], total: 1 })))
  services.getTenantApi.mockImplementation(async () => ok({ ...stored }))
  const w = mount((await views[`../../src/views/${page}.vue`]()).default, {
    global: { plugins: [i18n], stubs: { Drawer, Tabs: slot, TabsContent: slot }, directives: { permission: {} } }
  })
  await flushPromises()
  if (nth) {
    await w.findAll('button').find((b) => b.text().includes('gender')).trigger('click')
    await flushPromises()
  }
  return { w, stored }
}
/** The updateTime a call sent: the body is its first argument that is an object. */
const sent = (api, call = 0) => services[api].mock.calls[call].find((a) => typeof a === 'object').updateTime

beforeEach(() => {
  for (const f of [toast.error, toast.success, confirm]) f.mockReset()
  confirm.mockResolvedValue(true)
  for (const f of Object.values(services)) f.mockReset().mockImplementation(async () => ok([]))
  services.getPermissionsByModuleApi.mockImplementation(async () => ok({}))
  services.listDictTypesApi.mockImplementation(async () => ok([{ id: 't1', dictCode: 'gender', builtin: 0 }]))
})

describe.each(FORMS)('%s form', (...form) => {
  const [name, , listApi, , title, updateApi, nth = 0] = form
  const edit = (w) => click(w, `button[title="${title}"]`, nth)

  it('stays open with the input after a 702, reloads the list, and works after reopening', async () => {
    const { w, stored } = await open(form)
    await edit(w)
    await text(w).setValue('typed@example.com')
    stored.updateTime = CHANGED                    // somebody else saves
    const loads = services[listApi].mock.calls.length
    services[updateApi].mockResolvedValueOnce(outdated)
    await save(w)

    expect(sent(updateApi)).toBe(LOADED)
    expect(drawer(w).exists()).toBe(true)
    expect(text(w).element.value).toBe('typed@example.com')
    expect(services[listApi]).toHaveBeenCalledTimes(loads + 1)
    expect(toast.success).not.toHaveBeenCalled()
    if (name === 'tenant') expect(drawer(w).text()).toContain('changed by someone else')
    else expect(toast.error).toHaveBeenCalledWith('changed by someone else')
    for (const [api, f] of Object.entries(services)) {
      if (/^(bind|assign)/.test(api)) expect(f, api).not.toHaveBeenCalled()
    }

    await click(w, '.drawer .close')
    await edit(w)
    await text(w).setValue('typed@example.com')
    await save(w)
    expect(sent(updateApi, 1)).toBe(CHANGED)
    expect(drawer(w).exists()).toBe(false)
  })
})

describe('department', () => {
  it('is checked again when disabling it is confirmed', async () => {
    const form = FORMS.find(([name]) => name === 'dept')
    const { w } = await open(form)
    await click(w, 'button[title="dept.tooltip.edit"]')
    services.updateDeptApi
      .mockResolvedValueOnce({ data: { code: 703, data: { roles: 1 } } })
      .mockResolvedValueOnce(outdated)
    await save(w)
    expect(sent('updateDeptApi', 1)).toBe(LOADED)
    expect(services.updateDeptApi.mock.calls[1][2]).toEqual({ force: true })
    expect(drawer(w).exists()).toBe(true)
    expect(services.getDeptAdminTreeApi).toHaveBeenCalledTimes(2)
  })
})

/** The row is saved first, then its permissions / roles. The second step can fail on its own. */
describe.each([
  ['role', 'bindRolePermissionsApi'],
  ['user', 'assignUserRolesApi']
])('%s form, own earlier save', (name, bindApi) => {
  const form = FORMS.find(([n]) => n === name)
  const [, , listApi, , title, updateApi] = form
  const OWN = '2026-01-01T00:03:00.111111111Z'

  it.each([
    ['resolved with another code', async () => ({ data: { code: 403, msg: 'refused' } })],
    ['rejected', async () => { throw new Error('refused') }]
  ])('sends the version its first save wrote when the next step failed (%s)', async (_, fail) => {
    const { w, stored } = await open(form)
    await click(w, `button[title="${title}"]`)
    const loads = services[listApi].mock.calls.length
    services[updateApi].mockImplementation(async () => { stored.updateTime = OWN; return ok(OWN) })
    services[bindApi].mockImplementationOnce(fail)
    await save(w)
    expect(drawer(w).exists()).toBe(true)
    // Closing now and opening the row again must not start from the version before the own save.
    expect(services[listApi].mock.calls.length).toBeGreaterThan(loads)

    await save(w)
    expect(services[updateApi].mock.calls.map((_, i) => sent(updateApi, i))).toEqual([LOADED, OWN])
    expect(services[bindApi]).toHaveBeenCalledTimes(2)
    expect(drawer(w).exists()).toBe(false)
  })
})

it('a tenant edited from its detail drawer starts from the stored row, not from the one shown there', async () => {
  const form = FORMS.find(([name]) => name === 'tenant')
  const { w, stored } = await open(form)
  w.vm.drawerTenant = { ...stored }
  stored.updateTime = CHANGED                      // the own "suspend" from that drawer
  await flushPromises()
  await w.findAll('aside button').find((b) => b.text() === 'platform.tenant.button.edit').trigger('click')
  await flushPromises()
  await save(w)
  expect(sent('updateTenantApi')).toBe(CHANGED)
})

it('resetting a password reloads the users: in password mode it is a new version of the row', async () => {
  const { w } = await open(FORMS.find(([name]) => name === 'user'))
  services.resetUserPasswordApi.mockResolvedValue(ok({ username: 'jane', tempPassword: 'x' }))
  await click(w, 'button[title="user.tooltip.resetPassword"]')
  expect(services.getUserListApi).toHaveBeenCalledTimes(2)
})
