import { describe, it, expect, vi, beforeEach } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'

/**
 * Saving a role or user replaces its permissions / menus / departments / roles as a whole.
 * Until the current ones have been read the form holds empty sets, and saving would wipe them.
 */
const toastError = vi.hoisted(() => vi.fn())
vi.hoisted(() => vi.stubGlobal('localStorage', { getItem: () => null, setItem: () => {}, removeItem: () => {} }))
vi.mock('@/stores/auth', () => ({ useAuthStore: () => ({ roles: [], authorities: ['tenant:*'] }) }))
vi.mock('@/composables/useDict', () => ({ useDict: () => ({ options: { value: [] }, label: String, cssClass: () => '' }) }))
vi.mock('@/composables/useMenuTitle', () => ({ useMenuTitle: () => ({ translate: (m) => m.code }) }))
vi.mock('@/composables/useToast', () => ({ toast: { error: toastError, success: vi.fn() } }))
vi.mock('@/services/dept')
vi.mock('@/services/menu')
vi.mock('@/services/permission')
vi.mock('@/services/role')
vi.mock('@/services/user')

import * as dept from '@/services/dept'
import * as menu from '@/services/menu'
import * as permission from '@/services/permission'
import * as role from '@/services/role'
import * as user from '@/services/user'
import RoleEdit from '@/views/system/Role/RoleEdit.vue'
import UserEdit from '@/views/system/User/UserEdit.vue'

const services = { ...dept, ...menu, ...permission, ...role, ...user }
const ok = (data) => ({ data: { code: 0, data } })
const pending = () => new Promise(() => {})
const i18n = createI18n({ legacy: false, locale: 'en', messages: { en: {} }, missingWarn: false, fallbackWarn: false })
const slot = { template: '<div><slot /><slot name="footer" /></div>' }

const roleA = { id: 'a', name: 'A', dataScope: 4 }
const userA = { id: 'a', username: 'a' }
const userRoles = [{ roleId: 'r1', dataScope: null, deptIds: [] }]
/** [what must be read first, form, its props, the read, the write that would wipe it, what it must send] */
const READS = [
  ['role permissions', RoleEdit, { role: roleA }, 'getRolePermissionsApi', 'bindRolePermissionsApi', ['p1']],
  ['role menus', RoleEdit, { role: roleA }, 'getRoleMenusApi', 'bindRoleMenusApi', ['m1']],
  ['role departments', RoleEdit, { role: { ...roleA, dataScope: 5 } }, 'getRoleDeptsApi', 'bindRoleDeptsApi', ['d1']],
  ['role departments (scope not CUSTOM)', RoleEdit, { role: roleA }, 'getRoleDeptsApi', 'bindRolePermissionsApi', ['p1']],
  ['user roles', UserEdit, { user: userA }, 'getUserRolesApi', 'assignUserRolesApi', userRoles]
]
const WRITES = [
  'addRoleApi', 'updateRoleApi', 'bindRolePermissionsApi', 'bindRoleMenusApi', 'bindRoleDeptsApi',
  'addUserApi', 'updateUserApi', 'assignUserRolesApi'
]

async function open(form, props) {
  const w = mount(form, {
    props: { open: false, ...props },
    global: { plugins: [i18n], stubs: { Drawer: slot, Tabs: slot, TabsContent: slot, Select: true, DeptTreeDialog: true, DeptScopeTree: true } }
  })
  await w.setProps({ open: true })
  await flushPromises()
  return w
}
const saveButton = (w) => w.findAll('button').find((b) => b.text() === 'common.button.save')
/** Neither the button nor save() itself sends anything. */
async function expectNotSavable(w) {
  expect(saveButton(w).element.disabled).toBe(true)
  await w.vm.save()
  for (const write of WRITES) expect(services[write], write).not.toHaveBeenCalled()
}
async function expectSaves(w, write, value) {
  expect(saveButton(w).element.disabled).toBe(false)
  await saveButton(w).trigger('click')
  await flushPromises()
  expect(services[write].mock.calls).toEqual([['a', value]])
}

beforeEach(() => {
  toastError.mockReset()
  for (const f of Object.values(services)) f.mockReset().mockImplementation(async () => ok([]))
  services.getRolePermissionsApi.mockImplementation(async () => ok(['p1']))
  services.getRoleMenusApi.mockImplementation(async () => ok(['m1']))
  services.getRoleDeptsApi.mockImplementation(async () => ok(['d1']))
  services.getUserRolesApi.mockImplementation(async () => ok(userRoles))
})

describe('editing: no saving before the current selections are there', () => {
  it.each(READS)('%s', async (_, form, props, read, write, value) => {
    let answer
    services[read].mockReturnValueOnce(new Promise((resolve) => { answer = resolve }))
    const w = await open(form, props)
    await expectNotSavable(w)
    answer(await services[read]())
    await flushPromises()
    await expectSaves(w, write, value)
  })

  it.each(READS)('%s: a failed load blocks saving until reopening succeeds', async (_, form, props, read, write, value) => {
    services[read].mockRejectedValueOnce(new Error('timeout'))
    const w = await open(form, props)
    expect(toastError).toHaveBeenCalledTimes(1)
    await expectNotSavable(w)
    await w.setProps({ open: false })
    await w.setProps({ open: true })
    await flushPromises()
    await expectSaves(w, write, value)
  })

  it.each([
    ['role', RoleEdit, { role: roleA }, 'getPermissionsByModuleApi'],
    ['user', UserEdit, { user: userA }, 'getRoleListApi']
  ])('%s: nor while the lists to choose from are still loading', async (_, form, props, list) => {
    services[list].mockImplementationOnce(pending)
    await expectNotSavable(await open(form, props))
  })
})

describe('creating needs no such wait', () => {
  it.each([
    ['role', RoleEdit, 'getPermissionsByModuleApi', 'addRoleApi'],
    ['user', UserEdit, 'getRoleListApi', 'addUserApi']
  ])('%s', async (_, form, list, write) => {
    services[list].mockImplementationOnce(pending)
    const w = await open(form, {})
    await w.find('input').setValue('clerk')
    await saveButton(w).trigger('click')
    expect(services[write]).toHaveBeenCalledTimes(1)
  })
})
