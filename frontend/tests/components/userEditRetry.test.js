import { describe, it, expect, vi, beforeEach } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'

/**
 * A new user is saved in two steps: create it, then assign its roles. When the second step
 * fails the user exists already, so saving again must continue with it.
 */
const ok = (data) => Promise.resolve({ data: { code: 0, data } })
const api = vi.hoisted(() => ({ add: vi.fn(), update: vi.fn(), assign: vi.fn() }))
const toast = vi.hoisted(() => ({ error: vi.fn(), success: vi.fn() }))

vi.mock('@/composables/useDict', () => ({ useDict: () => ({ options: { value: [] }, label: String, cssClass: () => '' }) }))
vi.mock('@/composables/useToast', () => ({ toast }))
vi.mock('@/services/role', () => ({ getRoleListApi: () => ok({ records: [{ id: 'r1', name: 'Clerk' }] }) }))
vi.mock('@/services/dept', () => ({ getDeptTreeApi: () => ok([]) }))
vi.mock('@/services/user', () => ({
  addUserApi: api.add, updateUserApi: api.update, assignUserRolesApi: api.assign, getUserRolesApi: vi.fn()
}))

import UserEdit from '@/views/system/User/UserEdit.vue'

const i18n = createI18n({ legacy: false, locale: 'en', messages: { en: {} }, missingWarn: false, fallbackWarn: false })
const Drawer = { props: ['title'], template: '<div><h2>{{ title }}</h2><slot /><slot name="footer" /></div>' }
const roles = [{ roleId: 'r1', dataScope: null, deptIds: [] }]

async function openNew() {
  const w = mount(UserEdit, {
    props: { open: false, user: null },
    global: { plugins: [i18n], stubs: { Drawer, Select: true, DeptTreeDialog: true } }
  })
  await w.setProps({ open: true })
  await flushPromises()
  await username(w).setValue('jane')
  await click(w, 'Clerk')
  return w
}
const username = (w) => w.findAll('input')[0]
const displayName = (w) => w.findAll('input')[1]
async function click(w, text) {
  await w.findAll('button').find((b) => b.text() === text).trigger('click')
  await flushPromises()
}
const save = (w) => click(w, 'common.button.save')

beforeEach(() => {
  toast.error.mockReset()
  for (const f of Object.values(api)) f.mockReset().mockImplementation(() => ok(null))
  api.add.mockImplementation(() => ok('u1'))
})

describe('UserEdit — assigning the roles fails after the user was created', () => {
  it.each([
    ['rejected (code 700, network)', () => Promise.reject(new Error('refused'))],
    ['resolved with another code', () => Promise.resolve({ data: { code: 403, msg: 'refused' } })]
  ])('%s: the form stays open and saving again continues with that user', async (_, fail) => {
    api.assign.mockImplementationOnce(fail)
    const w = await openNew()
    await save(w)

    expect(toast.error.mock.calls).toEqual([['refused']])
    expect(w.emitted('update:open')).toBeUndefined()
    expect(w.emitted('saved')).toHaveLength(1)   // the list shows the new user
    expect(w.find('h2').text()).toBe('user.edit.titleEdit')
    expect(username(w).element.disabled).toBe(true)

    await displayName(w).setValue('Jane')
    await save(w)
    expect(api.add).toHaveBeenCalledTimes(1)
    expect(api.update.mock.calls).toEqual([['u1', { email: '', displayName: 'Jane', deptId: '', status: 1 }]])
    expect(api.assign.mock.calls).toEqual([['u1', roles], ['u1', roles]])
    expect(w.emitted('update:open')).toEqual([[false]])
  })

  it('forgets that user when the drawer is opened for another new one', async () => {
    api.assign.mockImplementationOnce(() => Promise.reject(new Error('refused')))
    const w = await openNew()
    await save(w)
    await w.setProps({ open: false })
    await w.setProps({ open: true })
    await flushPromises()
    await username(w).setValue('john')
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
