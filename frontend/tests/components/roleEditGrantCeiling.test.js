import { describe, it, expect, vi, beforeEach } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'

/**
 * An administrator may only add permissions they hold to a role, and may not edit a
 * role they hold themselves. The backend (GrantCeiling) enforces both; the drawer has
 * to show it up front instead of failing on save.
 */
const me = vi.hoisted(() => ({ roles: [], authorities: [] }))
const api = vi.hoisted(() => ({ bindPermissions: vi.fn() }))
const ok = (data) => Promise.resolve({ data: { code: 0, data } })

vi.mock('@/stores/auth', () => ({ useAuthStore: () => me }))
vi.mock('@/composables/useDict', () => ({ useDict: () => ({ options: { value: [] }, label: String, cssClass: () => '' }) }))
vi.mock('@/composables/useMenuTitle', () => ({ useMenuTitle: () => ({ translate: (m) => m.code }) }))
vi.mock('@/composables/useToast', () => ({ toast: { error: vi.fn(), success: vi.fn() } }))
vi.mock('@/services/menu', () => ({ getMenuIndexApi: () => ok([]) }))
vi.mock('@/services/dept', () => ({ getDeptTreeApi: () => ok([]) }))
vi.mock('@/services/permission', () => ({
  getPermissionsByModuleApi: () => ok({
    task: [
      { id: 'p-read', code: 'task:read' },
      { id: 'p-update', code: 'task:update' },
      { id: 'p-delete', code: 'task:delete' }
    ]
  })
}))
vi.mock('@/services/role', () => ({
  addRoleApi: () => ok('new-role'),
  updateRoleApi: () => ok(null),
  getRolePermissionsApi: () => ok(['p-delete']),
  bindRolePermissionsApi: api.bindPermissions,
  getRoleMenusApi: () => ok([]),
  bindRoleMenusApi: () => ok(null),
  getRoleDeptsApi: () => ok([]),
  bindRoleDeptsApi: () => ok(null)
}))

import RoleEdit from '@/views/system/Role/RoleEdit.vue'

const i18n = createI18n({ legacy: false, locale: 'en', messages: { en: {} }, missingWarn: false, fallbackWarn: false })
const slot = { template: '<div><slot /><slot name="footer" /></div>' }

async function open(role) {
  const w = mount(RoleEdit, {
    props: { open: false, role },
    global: { plugins: [i18n], stubs: { Drawer: slot, Tabs: slot, TabsContent: slot, Select: true } }
  })
  await w.setProps({ open: true })
  await flushPromises()
  return w
}
const permRow = (w, code) => w.findAll('.rounded-md.text-sm').find((e) => e.text().includes(code) && e.find('[role=checkbox]').exists())
const checked = (w, code) => permRow(w, code).find('[role=checkbox]').attributes('aria-checked')
const saveButton = (w) => w.findAll('button').find((b) => b.text() === 'common.button.save')

beforeEach(() => {
  me.roles = ['mine']
  me.authorities = ['role:update', 'task:read']
  api.bindPermissions.mockReset().mockImplementation(() => ok(null))
})

describe('RoleEdit — grant ceiling', () => {
  it('offers only permissions the caller holds, but lets existing ones be removed and restored', async () => {
    const w = await open({ id: 'other', name: 'Other', isBuiltIn: 0 })

    await permRow(w, 'task:update').trigger('click')
    expect(checked(w, 'task:update')).toBe('false')
    expect(permRow(w, 'task:update').attributes('title')).toBe('role.edit.tooltip.notHeld')

    await permRow(w, 'task:read').trigger('click')
    expect(checked(w, 'task:read')).toBe('true')

    await permRow(w, 'task:delete').trigger('click')
    expect(checked(w, 'task:delete')).toBe('false')
    await permRow(w, 'task:delete').trigger('click')
    expect(checked(w, 'task:delete')).toBe('true')
  })

  it('"select all" skips what the caller cannot grant', async () => {
    const w = await open({ id: 'other', name: 'Other', isBuiltIn: 0 })
    await w.findAll('[role=checkbox]')[0].trigger('click')
    await saveButton(w).trigger('click')
    await flushPromises()
    expect([...api.bindPermissions.mock.calls[0][1]].sort()).toEqual(['p-delete', 'p-read'])
  })

  it('makes a role the caller holds read-only', async () => {
    const w = await open({ id: 'mine', name: 'Mine', isBuiltIn: 0 })
    expect(w.text()).toContain('role.edit.ownRoleHint')
    expect(saveButton(w).attributes('disabled')).toBeDefined()
  })

  it('does not restrict the tenant super admin', async () => {
    me.authorities = ['tenant:*']
    const w = await open({ id: 'mine', name: 'Mine', isBuiltIn: 0 })
    expect(saveButton(w).attributes('disabled')).toBeUndefined()
    await permRow(w, 'task:update').trigger('click')
    expect(checked(w, 'task:update')).toBe('true')
  })

  it('closes after creating a role whose permissions were refused, so a retry cannot duplicate it', async () => {
    api.bindPermissions.mockImplementation(() => Promise.resolve({ data: { code: 403, msg: 'no' } }))
    const w = await open(null)
    await saveButton(w).trigger('click')
    await flushPromises()
    expect(w.emitted('saved')).toHaveLength(1)
    expect(w.emitted('update:open').at(-1)).toEqual([false])
  })
})
