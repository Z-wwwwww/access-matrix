import { describe, it, expect, vi, beforeEach } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'

/**
 * Keycloak refuses usernames shorter than 3 characters. Both create forms say so before
 * sending; an existing account with a shorter name must stay editable.
 */
const ok = (data) => Promise.resolve({ data: { code: 0, data } })
const api = vi.hoisted(() => ({ addUser: vi.fn(), updateUser: vi.fn(), createTenant: vi.fn(), toastError: vi.fn() }))

vi.mock('@/composables/useDict', () => ({ useDict: () => ({ options: { value: [] }, label: String, cssClass: () => '' }) }))
vi.mock('@/composables/useToast', () => ({ toast: { error: api.toastError, success: vi.fn() } }))
vi.mock('@/services/role', () => ({ getRoleListApi: () => ok({ records: [] }) }))
vi.mock('@/services/dept', () => ({ getDeptTreeApi: () => ok([]) }))
vi.mock('@/services/user', () => ({
  addUserApi: api.addUser,
  updateUserApi: api.updateUser,
  getUserRolesApi: () => ok([]),
  assignUserRolesApi: () => ok(null)
}))
vi.mock('@/services/tenant', () => ({ createTenantApi: api.createTenant }))

import UserEdit from '@/views/system/User/UserEdit.vue'
import TenantCreate from '@/views/platform/Tenant/TenantCreate.vue'

const i18n = createI18n({ legacy: false, locale: 'en', messages: { en: {} }, missingWarn: false, fallbackWarn: false })
const Drawer = { template: '<div><slot /><slot name="footer" /></div>' }

async function open(component, props = {}) {
  const w = mount(component, {
    props: { open: false, ...props },
    global: { plugins: [i18n], stubs: { Drawer, DeptTreeDialog: true } }
  })
  await w.setProps({ open: true })
  await flushPromises()
  return w
}
const save = async (w) => {
  await w.findAll('button').find((b) => b.text() === 'common.button.save').trigger('click')
  await flushPromises()
}

beforeEach(() => {
  api.toastError.mockReset()
  for (const f of [api.addUser, api.updateUser, api.createTenant]) f.mockReset().mockImplementation(() => ok('id'))
})

describe('UserEdit', () => {
  it('refuses a new user name of two characters without sending it', async () => {
    const w = await open(UserEdit)
    await w.find('input').setValue('zl')
    await save(w)
    expect(api.toastError).toHaveBeenCalledWith('user.edit.message.usernameTooShort')
    expect(api.addUser).not.toHaveBeenCalled()

    await w.find('input').setValue('zli')
    await save(w)
    expect(api.addUser).toHaveBeenCalledWith(expect.objectContaining({ username: 'zli' }))
  })

  it('still saves an existing user whose name is shorter', async () => {
    const w = await open(UserEdit, { user: { id: 'u1', username: 'zl', email: 'zl@example.com' } })
    await save(w)
    expect(api.updateUser).toHaveBeenCalledWith('u1', expect.anything())
  })
})

describe('TenantCreate', () => {
  // The expected names are the ones TenantAdminServiceTest pins for deriveUsernameFromEmail.
  it.each([
    ['li@example.com', 'li-admin'],
    ['_Z.@example.com', 'z-admin'],
    ['bob@example.com', 'bob'],
    ['info+team@example.com', 'infoteam'],
    ['...@example.com', 'admin']
  ])('previews the admin name the server derives from %s', async (email, expected) => {
    const w = await open(TenantCreate)
    const inputs = w.findAll('input')
    await inputs[2].setValue(email)
    expect(inputs[3].attributes('placeholder')).toBe(expected)
  })

  it('refuses an explicit admin name of two characters', async () => {
    const w = await open(TenantCreate)
    const [code, name, , admin] = w.findAll('input')
    await code.setValue('acme')
    await name.setValue('Acme')
    await admin.setValue('li')
    await save(w)
    expect(w.text()).toContain('platform.tenant.edit.error.invalidAdminUsername')
    expect(api.createTenant).not.toHaveBeenCalled()

    await admin.setValue('lin')
    await save(w)
    expect(api.createTenant).toHaveBeenCalledWith(expect.objectContaining({ adminUsername: 'lin' }))
  })
})
