import { describe, it, expect, vi, beforeEach } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'

/**
 * PUT convention: null / absent = leave unchanged, '' = clear. A form that sends null
 * for a field the user emptied gets "saved" back while nothing changed.
 */
const ok = (data) => Promise.resolve({ data: { code: 0, data } })
const api = vi.hoisted(() => ({
  adminTree: vi.fn(), updateDept: vi.fn(), addDept: vi.fn(),
  updateDictType: vi.fn(), updateDictItem: vi.fn(),
  updateTask: vi.fn(), addTask: vi.fn(),
  menus: vi.fn(), editMenu: vi.fn(), addMenu: vi.fn()
}))

vi.mock('@/composables/useDict', () => ({
  useDict: () => ({ options: { value: [] }, label: (v) => (v === 0 ? 'inactive' : 'active'), cssClass: () => 'outline' })
}))
vi.mock('@/composables/useMenuTitle', () => ({ useMenuTitle: () => ({ translate: (m) => m.code }) }))
vi.mock('@/composables/useToast', () => ({ toast: { error: vi.fn(), success: vi.fn() } }))
vi.mock('@/stores/auth', () => ({ useAuthStore: () => ({ roles: [], authorities: ['*:*'] }) }))
vi.mock('@/stores/notification', () => ({ useNotificationStore: () => ({ pendingNav: null, takePendingNav: () => null }) }))
vi.mock('@/services/user', () => ({ getUserListApi: () => ok({ records: [] }), getUserApi: (id) => ok({ id, username: id }) }))
vi.mock('@/services/permission', () => ({ getPermissionsByModuleApi: () => ok({}) }))
vi.mock('@/services/dept', () => ({
  getDeptTreeApi: () => ok([]),
  getDeptAdminTreeApi: api.adminTree,
  addDeptApi: api.addDept,
  updateDeptApi: api.updateDept,
  deleteDeptApi: vi.fn()
}))
vi.mock('@/services/dict', () => ({
  listDictTypesApi: () => ok([{ id: 't1', dictCode: 'gender', builtin: 0, nameI18n: { en: 'Gender' }, remark: 'note' }]),
  listDictItemsApi: () => ok([{ id: 'i1', itemValue: '1', labelI18n: { en: 'Male' }, sortNo: 1, cssClass: 'outline', status: 1 }]),
  updateDictTypeApi: api.updateDictType,
  updateDictItemApi: api.updateDictItem,
  addDictTypeApi: vi.fn(), deleteDictTypeApi: vi.fn(), addDictItemApi: vi.fn(), deleteDictItemApi: vi.fn(),
  getDictApi: () => ok({ items: [] })
}))
vi.mock('@/services/demoTask', () => ({
  getDemoTaskListApi: () => ok({
    records: [{ id: 'k1', title: 'T', deptId: 'd1', content: 'c', status: 1, priority: 2, assigneeUserId: 'u1', dueDate: '2026-01-31' }],
    total: 1
  }),
  getDemoTaskApi: vi.fn(),
  addDemoTaskApi: api.addTask,
  updateDemoTaskApi: api.updateTask,
  deleteDemoTaskApi: vi.fn()
}))
vi.mock('@/services/menu', () => ({
  getMenuIndexApi: api.menus,
  addMenuApi: api.addMenu, editMenuApi: api.editMenu, deleteMenuApi: vi.fn()
}))

import Dept from '@/views/system/Dept/Dept.vue'
import Dict from '@/views/platform/Dict/Dict.vue'
import Task from '@/views/demo/Task/Task.vue'
import Menu from '@/views/platform/Menu/Menu.vue'
import TreePicker from '@/components/shared/TreePicker.vue'
import UserPicker from '@/components/shared/UserPicker.vue'
import MenuPicker from '@/components/shared/MenuPicker.vue'
import DatePicker from '@/components/ui/DatePicker.vue'
import Select from '@/components/ui/Select.vue'

const i18n = createI18n({ legacy: false, locale: 'en', messages: { en: {} }, missingWarn: false, fallbackWarn: false })
const Drawer = { props: ['open'], template: '<div v-if="open" class="drawer"><slot /><slot name="footer" /></div>' }

async function page(component) {
  const w = mount(component, { global: { plugins: [i18n], stubs: { Drawer }, directives: { permission: {} } } })
  await flushPromises()
  return w
}
const click = async (w, title, nth = 0) => {
  await w.findAll(`button[title="${title}"]`)[nth].trigger('click')
  await flushPromises()
}
const drawer = (w) => w.find('.drawer')
const save = async (w) => {
  await drawer(w).findAll('button').find((b) => b.text() === 'common.button.save').trigger('click')
  await flushPromises()
}
const empty = (w, component) => w.find('.drawer').findComponent(component).vm.$emit('update:modelValue', '')

beforeEach(() => {
  for (const f of Object.values(api)) f.mockReset().mockImplementation(() => ok(null))
  api.adminTree.mockImplementation(() => ok([
    { id: 'off', code: 'OFF', name: 'Closed', level: 1, status: 0, children: [
      { id: 'kid', parentId: 'off', code: 'KID', name: 'Kid', level: 2, status: 1, leaderUserId: 'u1', children: [] }
    ] },
    { id: 'off2', code: 'OFF2', name: 'Closed too', level: 1, status: 0, children: [] }
  ]))
})

describe('Dept form', () => {
  it('lists a disabled department and shows it as the parent of its child', async () => {
    const w = await page(Dept)
    expect(w.find('table').text()).toContain('Closed')
    await click(w, 'dept.tooltip.edit', 1)
    expect(w.findComponent(TreePicker).text()).toBe('Closed (OFF) [inactive]')
  })

  it('refuses a disabled department as a new parent, but not the current one', async () => {
    const w = await page(Dept)
    expect(w.findAll('button[title="dept.tooltip.addChild"]')).toHaveLength(1) // the enabled one only
    await click(w, 'dept.tooltip.edit', 1)
    expect(w.findComponent(TreePicker).props('disabledIds')).toEqual(['off2'])
    empty(w, TreePicker)
    await flushPromises()
    expect(w.findComponent(TreePicker).props('disabledIds')).toEqual(['off2'])
    await w.findAll('button').find((b) => b.text() === 'dept.button.addRoot').trigger('click')
    expect(w.findComponent(TreePicker).props('disabledIds')).toEqual(['off', 'off2'])
  })

  it('keeps an untouched parent and leader', async () => {
    const w = await page(Dept)
    await click(w, 'dept.tooltip.edit', 1)
    await save(w)
    expect(api.updateDept).toHaveBeenCalledWith('kid', expect.objectContaining({ parentId: 'off', leaderUserId: 'u1' }))
  })

  it("sends '' for an emptied parent and leader", async () => {
    const w = await page(Dept)
    await click(w, 'dept.tooltip.edit', 1)
    empty(w, TreePicker)
    empty(w, UserPicker)
    await save(w)
    expect(api.updateDept).toHaveBeenCalledWith('kid', expect.objectContaining({ parentId: '', leaderUserId: '' }))
  })
})

describe('Dict form', () => {
  it("sends '' for an emptied remark and {} for an emptied name", async () => {
    const w = await page(Dict)
    await click(w, 'common.button.edit')
    for (const input of drawer(w).findAll('input').slice(1)) await input.setValue('')
    await save(w)
    expect(api.updateDictType).toHaveBeenCalledWith('t1', { nameI18n: {}, remark: '' })
  })

  it("sends '' for the default colour and {} for an emptied label", async () => {
    const w = await page(Dict)
    await w.findAll('button').find((b) => b.text().includes('gender')).trigger('click')
    await flushPromises()
    await click(w, 'common.button.edit', 1)
    const [status, colour] = w.find('.drawer').findAllComponents(Select)
    expect(status.props('clearable')).toBe(false)
    colour.vm.$emit('update:modelValue', '')
    for (const input of drawer(w).findAll('input:not([type=number])').slice(1)) await input.setValue('')
    await save(w)
    expect(api.updateDictItem).toHaveBeenCalledWith('i1', { labelI18n: {}, sortNo: 1, cssClass: '', status: 1 })
  })
})

describe('Task form', () => {
  it('clears the assignee and the due date', async () => {
    const w = await page(Task)
    await click(w, 'common.button.edit')
    empty(w, UserPicker)
    empty(w, DatePicker)
    await save(w)
    expect(api.updateTask).toHaveBeenCalledWith('k1', expect.objectContaining({ assigneeUserId: '', dueDate: null, clearDueDate: true }))
  })

  it('keeps an untouched assignee and due date', async () => {
    const w = await page(Task)
    await click(w, 'common.button.edit')
    await save(w)
    expect(api.updateTask).toHaveBeenCalledWith('k1', expect.objectContaining({ assigneeUserId: 'u1', dueDate: '2026-01-31', clearDueDate: false }))
  })

  it('offers no clear button on the required department, status and priority', async () => {
    const w = await page(Task)
    await click(w, 'common.button.edit')
    const required = w.find('.drawer').findAllComponents(Select).slice(0, 3)
    expect(required.map((s) => s.props('clearable'))).toEqual([false, false, false])
  })
})

describe('Menu form', () => {
  // As the API sends them: a key whose value is NULL is not there at all.
  const FLAGS = { hide: 0, hideFooter: 0, hideSidebar: 0, pinned: 0, status: 1 }
  const CHILD = {
    id: 'm2', parentId: 'm1', code: 'leaf', title: 'Leaf', titleI18n: { ja_JP: 'Leaf' }, menuType: 2, sortOrder: 1, ...FLAGS,
    path: '/root/leaf', component: '/root/Leaf', icon: 'user', tabUnique: 'leaf', redirect: '/root/leaf/a',
    permissionCode: 'leaf:read', updateTime: '2026-01-01T00:00:00Z'
  }
  const ROOT = {
    id: 'm3', code: 'other', title: 'Other', titleI18n: { ja_JP: 'Other' }, menuType: 1, sortOrder: 2, ...FLAGS,
    updateTime: '2026-01-02T00:00:00Z'
  }
  beforeEach(() => {
    api.menus.mockImplementation(() => ok([{ id: 'm1', code: 'root', menuType: 1, sortOrder: 1 }, CHILD, ROOT]))
  })
  const cancel = (w) => w.findAll('.drawer button').find((b) => b.text() === 'common.button.cancel').trigger('click')

  it('sends an untouched root menu as it is stored, also after a child was open', async () => {
    const w = await page(Menu)
    await click(w, 'menu.tooltip.edit', 1)
    await cancel(w)
    await click(w, 'menu.tooltip.edit', 2)
    await save(w)
    const sent = api.editMenu.mock.calls[0][0]
    expect(sent.parentId).toBeNull()
    // null = unchanged; '' would turn a stored NULL into an empty string.
    expect(Object.fromEntries(Object.entries(sent).filter(([, v]) => v !== null))).toEqual(ROOT)
  })

  it('starts a new menu empty after another one was edited', async () => {
    const w = await page(Menu)
    await click(w, 'menu.tooltip.edit', 1)
    await cancel(w)
    await click(w, 'menu.tooltip.addChild', 2)
    const [code, title] = w.findAll('.drawer input')
    await code.setValue('fresh')
    await title.setValue('Fresh')
    await save(w)
    expect(api.addMenu.mock.calls[0][0]).toEqual({
      id: null, parentId: 'm3', code: 'fresh', title: 'Fresh', titleI18n: { ja_JP: 'Fresh' }, menuType: 2, sortOrder: 0, ...FLAGS,
      path: '', component: '', icon: '', tabUnique: null, redirect: null, permissionCode: '', updateTime: null
    })
  })

  it("sends '' for an emptied parent and cannot empty the type", async () => {
    const w = await page(Menu)
    await click(w, 'menu.tooltip.edit', 1)
    expect(w.find('.drawer').findComponent(Select).props('clearable')).toBe(false)
    empty(w, MenuPicker)
    await save(w)
    expect(api.editMenu).toHaveBeenCalledWith(expect.objectContaining({ id: 'm2', parentId: '' }))
  })
})
