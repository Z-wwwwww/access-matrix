import { describe, it, expect, vi, beforeEach } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'

/**
 * A new role is saved in two steps: create it, then bind permissions / menus / departments.
 * When the second step fails the role exists already, so saving again must continue with it.
 */
const ok = (data) => Promise.resolve({ data: { code: 0, data } })
const api = vi.hoisted(() => ({ add: vi.fn(), update: vi.fn(), bindPermissions: vi.fn(), bindMenus: vi.fn() }))
const toast = vi.hoisted(() => ({ error: vi.fn(), success: vi.fn() }))

vi.mock('@/stores/auth', () => ({ useAuthStore: () => ({ roles: [], authorities: ['tenant:*'] }) }))
vi.mock('@/composables/useDict', () => ({ useDict: () => ({ options: { value: [] }, label: String, cssClass: () => '' }) }))
vi.mock('@/composables/useMenuTitle', () => ({ useMenuTitle: () => ({ translate: (m) => m.code }) }))
vi.mock('@/composables/useToast', () => ({ toast }))
vi.mock('@/services/menu', () => ({ getMenuIndexApi: () => ok([]) }))
vi.mock('@/services/dept', () => ({ getDeptTreeApi: () => ok([]) }))
vi.mock('@/services/permission', () => ({ getPermissionsByModuleApi: () => ok({}) }))
vi.mock('@/services/role', () => ({
  addRoleApi: api.add,
  updateRoleApi: api.update,
  bindRolePermissionsApi: api.bindPermissions,
  bindRoleMenusApi: api.bindMenus,
  bindRoleDeptsApi: vi.fn(),
  getRolePermissionsApi: vi.fn(), getRoleMenusApi: vi.fn(), getRoleDeptsApi: vi.fn()
}))

import RoleEdit from '@/views/system/Role/RoleEdit.vue'

const i18n = createI18n({ legacy: false, locale: 'en', messages: { en: {} }, missingWarn: false, fallbackWarn: false })
const slot = { template: '<div><slot /><slot name="footer" /></div>' }

async function openNew() {
  const w = mount(RoleEdit, {
    props: { open: false, role: null },
    global: { plugins: [i18n], stubs: { Drawer: slot, Tabs: slot, TabsContent: slot, Select: true } }
  })
  await w.setProps({ open: true })
  await flushPromises()
  return w
}
const setName = (w, name) => w.find('input').setValue(name)
async function save(w) {
  await w.findAll('button').find((b) => b.text() === 'common.button.save').trigger('click')
  await flushPromises()
}

beforeEach(() => {
  toast.error.mockReset()
  for (const f of Object.values(api)) f.mockReset().mockImplementation(() => ok(null))
  api.add.mockImplementation(() => ok('r1'))
})

describe('RoleEdit — binding fails after the role was created', () => {
  it.each([
    ['rejected (code 700)', () => Promise.reject(new Error('refused'))],
    ['resolved with another code', () => Promise.resolve({ data: { code: 403, msg: 'refused' } })]
  ])('%s: the form stays open and saving again continues with that role', async (_, fail) => {
    api.bindPermissions.mockImplementationOnce(fail)
    const w = await openNew()
    await setName(w, 'Clerk')
    await save(w)

    expect(toast.error.mock.calls).toEqual([['refused']])
    expect(w.emitted('update:open')).toBeUndefined()
    expect(w.emitted('saved')).toHaveLength(1)   // the list shows the new role

    await setName(w, 'Clerk 2')
    await save(w)
    expect(api.add).toHaveBeenCalledTimes(1)
    expect(api.update).toHaveBeenCalledWith('r1', expect.objectContaining({ name: 'Clerk 2' }))
    expect(api.bindPermissions).toHaveBeenLastCalledWith('r1', [])
    expect(api.bindMenus).toHaveBeenLastCalledWith('r1', [])
    expect(w.emitted('update:open')).toEqual([[false]])
  })

  it('forgets that role when the drawer is opened for another new one', async () => {
    api.bindPermissions.mockImplementationOnce(() => Promise.reject(new Error('refused')))
    const w = await openNew()
    await save(w)
    await w.setProps({ open: false })
    await w.setProps({ open: true })
    await flushPromises()
    await save(w)
    expect(api.add).toHaveBeenCalledTimes(2)
    expect(api.update).not.toHaveBeenCalled()
  })

  it('creates again when the create itself failed', async () => {
    api.add.mockImplementationOnce(() => Promise.reject(new Error('name taken')))
    const w = await openNew()
    await save(w)
    expect(w.emitted('saved')).toBeUndefined()
    await save(w)
    expect(api.add).toHaveBeenCalledTimes(2)
    expect(api.update).not.toHaveBeenCalled()
  })
})
