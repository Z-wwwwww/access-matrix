import { describe, it, expect, vi, beforeEach } from 'vitest'
import { flushPromises, mount, shallowMount } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'

/**
 * Two overlapping loads can be answered in any order. Whatever the order, only the latest
 * one may fill the page, end its loading state or show an error.
 */
const toastError = vi.hoisted(() => vi.fn())
vi.mock('@/stores/auth', () => ({ useAuthStore: () => ({ roles: [], authorities: ['*:*'], userId: 'me' }) }))
vi.mock('@/stores/notification', () => ({ useNotificationStore: () => ({ pendingNav: null, takePendingNav: () => null }) }))
vi.mock('@/composables/useToast', () => ({ toast: { error: toastError, success: vi.fn() } }))
vi.mock('@/composables/useDict', () => ({ useDict: () => ({ options: { value: [] }, label: String, cssClass: () => '' }) }))
vi.mock('@/composables/useMenuTitle', () => ({ useMenuTitle: () => ({ translate: (m) => m.code }) }))
vi.mock('@/services/demoTask')
vi.mock('@/services/dept')
vi.mock('@/services/dict')
vi.mock('@/services/event')
vi.mock('@/services/job')
vi.mock('@/services/menu')
vi.mock('@/services/oplog')
vi.mock('@/services/permission')
vi.mock('@/services/platformUser')
vi.mock('@/services/role')
vi.mock('@/services/tenant')
vi.mock('@/services/user')

vi.stubGlobal('localStorage', { getItem: () => null, setItem: () => {}, removeItem: () => {} })

const services = {
  ...await import('@/services/demoTask'), ...await import('@/services/dept'), ...await import('@/services/dict'),
  ...await import('@/services/event'), ...await import('@/services/job'), ...await import('@/services/menu'),
  ...await import('@/services/oplog'), ...await import('@/services/permission'), ...await import('@/services/platformUser'),
  ...await import('@/services/role'), ...await import('@/services/tenant'), ...await import('@/services/user')
}
const ok = (data) => ({ data: { code: 0, data } })
/** One-row answer in both shapes the pages read: a plain array and a `{ records, total }` page. */
const rows = (id) => ok(Object.assign([{ id, tenantCode: id, displayName: id }], { records: [{ id, tenantCode: id, displayName: id }], total: 1 }))

function deferred() {
  const d = {}
  d.promise = new Promise((resolve, reject) => Object.assign(d, { resolve, reject }))
  return d
}
/** The next two calls of `api` stay open until the test answers them. */
function twoCalls(api) {
  const older = deferred()
  const newer = deferred()
  api.mockReturnValueOnce(older.promise).mockReturnValueOnce(newer.promise)
  return [older, newer]
}

const i18n = createI18n({ legacy: false, locale: 'en', messages: { en: {} }, missingWarn: false, fallbackWarn: false })
const slot = { template: '<div><slot /><slot name="footer" /></div>' }
const DataTable = { props: ['data', 'loading'], template: '<div>{{ loading }} {{ data.map((r) => r.id) }}</div>' }
const listPage = (component) => shallowMount(component, {
  global: { plugins: [i18n], stubs: { DataTable, Card: slot, Drawer: true }, directives: { permission: {} } }
})

beforeEach(() => {
  toastError.mockReset()
  for (const f of Object.values(services)) f.mockReset().mockImplementation(async () => ok([]))
})

/** [page, list API, load function, loading flag] */
const LISTS = [
  ['demo/Task/Task', 'getDemoTaskListApi'],
  ['platform/Dict/Dict', 'listDictTypesApi', 'loadTypes', 'typesLoading'],
  ['platform/Event/Event', 'listEventsApi'],
  ['platform/Job/Job', 'getJobListApi'],
  ['platform/Menu/Menu', 'getMenuIndexApi'],
  ['platform/PlatformUser/PlatformUser', 'listPlatformUsersApi'],
  ['platform/Tenant/Tenant', 'listTenantsApi'],
  ['system/Dept/Dept', 'getDeptAdminTreeApi'],
  ['system/OpLog/OpLog', 'getOpLogListApi'],
  ['system/Role/Role', 'getRoleListApi'],
  ['system/User/User', 'getUserListApi']
]
const views = import.meta.glob('../../src/views/**/*.vue')
const load = async (path) => (await views[`../../src/views/${path}.vue`]()).default

describe('list pages', () => {
  it.each(LISTS)('%s ignores an older answer', async (path, api, fetch = 'fetchData', loading = 'loading') => {
    const component = await load(path)

    // older answer last
    let [older, newer] = twoCalls(services[api])
    let w = listPage(component)
    w.vm[fetch]()
    newer.resolve(rows('new-row'))
    await flushPromises()
    older.resolve(rows('old-row'))
    await flushPromises()
    expect(w.text()).toContain('new-row')
    expect(w.text()).not.toContain('old-row')
    expect(w.vm[loading]).toBe(false)
    w.unmount()

    // older answer first: the page is still loading
    ;[older, newer] = twoCalls(services[api])
    w = listPage(component)
    w.vm[fetch]()
    older.resolve(rows('old-row'))
    await flushPromises()
    expect(w.text()).not.toContain('old-row')
    expect(w.vm[loading]).toBe(true)
    newer.resolve(rows('new-row'))
    await flushPromises()
    expect(w.text()).toContain('new-row')
    expect(w.vm[loading]).toBe(false)
  })

  it.each(LISTS.filter(([path]) => /Task|Dict|Event|PlatformUser|Tenant/.test(path)))(
    '%s shows the error of the latest request only', async (path, api, fetch = 'fetchData') => {
      const [older, newer] = twoCalls(services[api])
      const w = listPage(await load(path))
      w.vm[fetch]()
      older.reject(new Error('old failure'))
      await flushPromises()
      expect(toastError).not.toHaveBeenCalled()
      newer.reject(new Error('new failure'))
      await flushPromises()
      expect(toastError.mock.calls).toEqual([['new failure']])
    })

  it('dictionary items belong to the type clicked last', async () => {
    const w = listPage(await load('platform/Dict/Dict'))
    const [older, newer] = twoCalls(services.listDictItemsApi)
    w.vm.selectType('a')
    w.vm.selectType('b')
    newer.resolve(rows('item-of-b'))
    older.resolve(rows('item-of-a'))
    await flushPromises()
    expect(w.vm.items.map((i) => i.id)).toEqual(['item-of-b'])
  })

  it('job runs belong to the job opened last', async () => {
    const w = listPage(await load('platform/Job/Job'))
    const [older, newer] = twoCalls(services.getJobLogListApi)
    w.vm.openLogs({ jobCode: 'a' })
    w.vm.openLogs({ jobCode: 'b' })
    newer.resolve(rows('run-of-b'))
    older.resolve(rows('run-of-a'))
    await flushPromises()
    expect(w.vm.logList.map((i) => i.id)).toEqual(['run-of-b'])
  })
})

describe('detail drawers', () => {
  /** [page, detail API, what the drawer emits when it is closed] */
  const DETAILS = [
    ['platform/Event/Event', 'getEventApi', ['close']],
    ['system/OpLog/OpLog', 'getOpLogApi', ['update:open', false]]
  ]
  const shown = (w) => {
    const open = w.findComponent({ name: 'Drawer' }).props('open')
    return open ? w.vm.detail.id : null
  }

  it.each(DETAILS)('%s shows the row opened last', async (path, api) => {
    const w = listPage(await load(path))
    const [older, newer] = twoCalls(services[api])
    w.vm.openDetail({ id: 'a' })
    w.vm.openDetail({ id: 'b' })
    newer.resolve(ok({ id: 'b' }))
    await flushPromises()
    older.resolve(ok({ id: 'a' }))
    await flushPromises()
    expect(shown(w)).toBe('b')
  })

  it.each(DETAILS)('%s keeps the row opened last when the older request fails', async (path, api) => {
    const w = listPage(await load(path))
    const [older, newer] = twoCalls(services[api])
    w.vm.openDetail({ id: 'a' })
    w.vm.openDetail({ id: 'b' })
    newer.resolve(ok({ id: 'b' }))
    await flushPromises()
    older.reject(new Error('timeout'))
    await flushPromises()
    expect(shown(w)).toBe('b')
    expect(toastError).not.toHaveBeenCalled()
  })

  it.each(DETAILS)('%s stays closed when an answer arrives after closing', async (path, api, closing) => {
    const w = listPage(await load(path))
    for (const finish of [(d) => d.resolve(ok({ id: 'b' })), (d) => d.reject(new Error('timeout'))]) {
      services[api].mockResolvedValueOnce(ok({ id: 'a' }))
      await w.vm.openDetail({ id: 'a' })
      const late = deferred()
      services[api].mockReturnValueOnce(late.promise)
      w.vm.openDetail({ id: 'b' })
      await flushPromises()
      w.findComponent({ name: 'Drawer' }).vm.$emit(...closing)
      await flushPromises()
      finish(late)
      await flushPromises()
      expect(shown(w)).toBe(null)
    }
    expect(toastError).not.toHaveBeenCalled()
  })

  it('Event keeps showing "loading" until the row opened last is there', async () => {
    const w = listPage(await load('platform/Event/Event'))
    const [older, newer] = twoCalls(services.getEventApi)
    w.vm.openDetail({ id: 'a' })
    w.vm.openDetail({ id: 'b' })
    older.resolve(ok({ id: 'a' }))
    await flushPromises()
    expect(w.vm.detailLoading).toBe(true)
    newer.resolve(ok({ id: 'b' }))
    await flushPromises()
    expect(w.vm.detailLoading).toBe(false)
  })
})

describe('edit drawers', () => {
  const stubs = { Drawer: slot, Tabs: slot, TabsContent: slot, Select: true, DeptTreeDialog: true, DeptScopeTree: true }
  const drawer = (component) => mount(component, { props: { open: false }, global: { plugins: [i18n], stubs } })
  const save = async (w) => {
    await w.findAll('button').find((b) => b.text() === 'common.button.save').trigger('click')
    await flushPromises()
  }

  it("a role's late permissions do not reach the form opened after it", async () => {
    const [ofA] = twoCalls(services.getRolePermissionsApi)
    services.addRoleApi.mockResolvedValue(ok('new-role'))
    const w = drawer(await load('system/Role/RoleEdit'))
    await w.setProps({ open: true, role: { id: 'a', name: 'A' } })
    await flushPromises()
    await w.setProps({ open: false })
    await w.setProps({ open: true, role: null })
    await flushPromises()
    ofA.resolve(ok(['perm-of-a']))
    await flushPromises()
    await save(w)
    expect(services.bindRolePermissionsApi).toHaveBeenCalledWith('new-role', [])
  })

  it('a role load that fails after the drawer was closed shows no error', async () => {
    const [ofA] = twoCalls(services.getRolePermissionsApi)
    const w = drawer(await load('system/Role/RoleEdit'))
    await w.setProps({ open: true, role: { id: 'a', name: 'A' } })
    await flushPromises()
    await w.setProps({ open: false })
    ofA.reject(new Error('timeout'))
    await flushPromises()
    expect(toastError).not.toHaveBeenCalled()
  })

  it('a save still running keeps its own permissions when another role is opened', async () => {
    services.getRolePermissionsApi.mockImplementation(async (id) => ok([`perm-of-${id}`]))
    const update = deferred()
    services.updateRoleApi.mockReturnValueOnce(update.promise)
    const w = drawer(await load('system/Role/RoleEdit'))
    await w.setProps({ open: true, role: { id: 'a', name: 'A' } })
    await flushPromises()
    await save(w)
    await w.setProps({ open: false })
    await w.setProps({ open: true, role: { id: 'b', name: 'B' } })
    await flushPromises()
    update.resolve(ok(null))
    await flushPromises()
    expect(services.bindRolePermissionsApi.mock.calls).toEqual([['a', ['perm-of-a']]])
    expect(w.emitted('saved')).toHaveLength(1)
    expect(w.emitted('update:open')).toBeUndefined()   // B's form stays open
  })

  it.each([
    ['edited', { id: 'a', username: 'a' }, 'updateUserApi', null],
    ['new', null, 'addUserApi', 'a']
  ])('a save still running keeps its own roles when another user is opened (%s user)', async (_, user, api, answer) => {
    services.getUserRolesApi.mockImplementation(async (id) => ok([{ roleId: `role-of-${id}`, dataScope: null, deptIds: [] }]))
    const first = deferred()
    services[api].mockReturnValueOnce(first.promise)
    const w = drawer(await load('system/User/UserEdit'))
    await w.setProps({ open: true, user })
    await flushPromises()
    if (!user) await w.find('input').setValue('jane')
    await save(w)
    await w.setProps({ open: false })
    await w.setProps({ open: true, user: { id: 'b', username: 'b' } })
    await flushPromises()
    first.resolve(ok(answer))
    await flushPromises()
    expect(services.assignUserRolesApi.mock.calls).toEqual([
      ['a', user ? [{ roleId: 'role-of-a', dataScope: null, deptIds: [] }] : []]
    ])
    expect(w.emitted('saved')).toBeTruthy()
    expect(w.emitted('update:open')).toBeUndefined()   // B's form stays open
  })

  it.each([
    ['answer', (d) => d.resolve(ok([{ roleId: 'role-of-a', dataScope: null, deptIds: [] }]))],
    ['failure', (d) => d.reject(new Error('timeout'))]
  ])("a user's late role %s does not reach the form opened after it", async (_, finish) => {
    const [ofA, ofB] = twoCalls(services.getUserRolesApi)
    const w = drawer(await load('system/User/UserEdit'))
    await w.setProps({ open: true, user: { id: 'a', username: 'a' } })
    await flushPromises()
    await w.setProps({ open: false })
    await w.setProps({ open: true, user: { id: 'b', username: 'b' } })
    await flushPromises()
    ofB.resolve(ok([{ roleId: 'role-of-b', dataScope: null, deptIds: [] }]))
    await flushPromises()
    finish(ofA)
    await flushPromises()
    expect(toastError).not.toHaveBeenCalled()
    await save(w)
    expect(services.assignUserRolesApi).toHaveBeenCalledWith('b', [{ roleId: 'role-of-b', dataScope: null, deptIds: [] }])
  })
})
