import { describe, it, expect, vi, beforeEach } from 'vitest'
import { flushPromises, shallowMount } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'

/**
 * The department and task tables only have user ids. The user list the names come from ends
 * at 500 users and needs `user:read`, so an id missing there says nothing about the user.
 */
const auth = vi.hoisted(() => ({ roles: [], authorities: [] }))
const toastError = vi.hoisted(() => vi.fn())
const api = vi.hoisted(() => ({ list: vi.fn(), get: vi.fn(), depts: vi.fn(), tasks: vi.fn() }))
vi.mock('@/stores/auth', () => ({ useAuthStore: () => auth }))
vi.mock('@/stores/notification', () => ({ useNotificationStore: () => ({ pendingNav: null, takePendingNav: () => null }) }))
vi.mock('@/composables/useDict', () => ({ useDict: () => ({ options: { value: [] }, label: String, cssClass: () => '' }) }))
vi.mock('@/composables/useToast', () => ({ toast: { error: toastError, success: vi.fn() } }))
vi.mock('@/services/user', () => ({ getUserListApi: api.list, getUserApi: api.get }))
vi.mock('@/services/dept', () => ({
  getDeptAdminTreeApi: api.depts, getDeptTreeApi: async () => ok([]),
  addDeptApi: vi.fn(), updateDeptApi: vi.fn(), deleteDeptApi: vi.fn()
}))
vi.mock('@/services/demoTask', () => ({
  getDemoTaskListApi: api.tasks, getDemoTaskApi: vi.fn(),
  addDemoTaskApi: vi.fn(), updateDemoTaskApi: vi.fn(), deleteDemoTaskApi: vi.fn()
}))

import Dept from '@/views/system/Dept/Dept.vue'
import Task from '@/views/demo/Task/Task.vue'

const ok = (data) => ({ data: { code: 0, data } })
const DELETED = 'common.message.userDeleted'
const UNAVAILABLE = 'common.message.userNameUnavailable'
const i18n = createI18n({ legacy: false, locale: 'en', messages: { en: {} }, missingWarn: false, fallbackWarn: false })
const slot = { template: '<div><slot /></div>' }
const DataTable = {
  props: ['data'],
  template: `<div><p v-for="row in data" class="row"><i><slot name="cell-leaderUserId" :row="row" /></i>
    <i><slot name="cell-assigneeUserId" :row="row" /></i><i><slot name="cell-createUser" :row="row" /></i></p></div>`
}

/** [page, puts the given user ids into its rows] */
const PAGES = [
  ['Dept', Dept, (ids) => api.depts.mockResolvedValue(ok(ids.map((id, i) => ({ id: `d${i}`, level: 1, leaderUserId: id, children: [] }))))],
  ['Task', Task, (ids) => api.tasks.mockResolvedValue(ok({ records: ids.map((id, i) => ({ id: `t${i}`, assigneeUserId: id })), total: ids.length }))]
]
async function open(page) {
  const w = shallowMount(page, { global: { plugins: [i18n], stubs: { DataTable, Card: slot, Drawer: true }, directives: { permission: {} } } })
  await flushPromises()
  return w
}
const names = (w) => w.findAll('.row').map((p) => p.findAll('i').map((i) => i.text()).find((text) => text && text !== '-'))

beforeEach(() => {
  auth.authorities = ['user:read']
  toastError.mockReset()
  for (const f of Object.values(api)) f.mockReset()
  api.list.mockResolvedValue(ok({ records: [{ id: 'listed', username: 'kim', displayName: 'Kim' }] }))
  api.get.mockImplementation(async (id) => ok({ id, username: `name-of-${id}` }))
})

describe.each(PAGES)('%s — user names', (_, page, showUsers) => {
  it('asks only for users outside the list, each of them once', async () => {
    showUsers(['listed', 'old', 'old', null])
    const w = await open(page)
    expect(names(w)).toEqual(['Kim (kim)', 'name-of-old', 'name-of-old', undefined])
    showUsers(['old', 'older'])
    await w.vm.fetchData()
    await flushPromises()
    expect(names(w)).toEqual(['name-of-old', 'name-of-older'])
    expect(api.get.mock.calls).toEqual([['old'], ['older']])
    expect(api.list).toHaveBeenCalledTimes(1)
  })

  it('says "deleted" only when the server does not know the user', async () => {
    api.get.mockImplementation(async (id) => {
      if (id === 'gone') return { data: { code: 404, msg: 'User not found' } }
      if (id === 'refused') return { data: { code: 403, msg: 'Forbidden' } }
      throw new Error('timeout')
    })
    showUsers(['gone', 'refused', 'unreachable'])
    expect(names(await open(page))).toEqual([`gone ${DELETED}`, UNAVAILABLE, UNAVAILABLE])
  })

  it('claims nothing while the answer is pending', async () => {
    api.get.mockImplementation(() => new Promise(() => {}))
    showUsers(['old'])
    expect(names(await open(page))).toEqual(['…'])
  })

  it('still finds the names when the list cannot be loaded', async () => {
    api.list.mockRejectedValue(new Error('timeout'))
    showUsers(['old'])
    expect(names(await open(page))).toEqual(['name-of-old'])
  })

  it('asks nothing and shows no error without user:read', async () => {
    auth.authorities = ['dept:read', 'task:read']
    showUsers(['listed', 'old'])
    expect(names(await open(page))).toEqual([UNAVAILABLE, UNAVAILABLE])
    expect(api.list).not.toHaveBeenCalled()
    expect(api.get).not.toHaveBeenCalled()
    expect(toastError).not.toHaveBeenCalled()
  })
})

it('Task — a row created by the system itself has no user to look up', async () => {
  api.tasks.mockResolvedValue(ok({ records: [{ id: 't1', createUser: 'system' }], total: 1 }))
  expect(names(await open(Task))).toEqual(['system'])
  expect(api.get).not.toHaveBeenCalled()
})
