import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'

/**
 * The server returns at most 500 users per request, so a larger tenant is only reachable
 * through the server-side search.
 */
const api = vi.hoisted(() => ({ list: vi.fn(), get: vi.fn() }))
vi.mock('@/services/user', () => ({ getUserListApi: api.list, getUserApi: api.get }))

import UserPicker from '@/components/shared/UserPicker.vue'

document.elementsFromPoint = () => []   // jsdom has none; the popup positioning calls it

const ok = (data) => Promise.resolve({ data: { code: 0, data } })
const alice = { id: 'u1', username: 'alice', displayName: 'Alice' }
const zoe = { id: 'u900', username: 'zoe', displayName: 'Zoe' }
const zack = { id: 'u901', username: 'zack', displayName: '' }

const i18n = createI18n({ legacy: false, locale: 'en', messages: { en: {} }, missingWarn: false, fallbackWarn: false })
let w

async function open(props = {}) {
  w = mount(UserPicker, { props, global: { plugins: [i18n], stubs: { teleport: true } } })
  await flushPromises()
  await w.find('button').trigger('click')
}
const listed = () => w.findAll('.overflow-y-auto button').map((b) => b.text())
async function type(text) {
  await w.find('input').setValue(text)
  await vi.advanceTimersByTimeAsync(250)
}

beforeEach(() => {
  vi.useFakeTimers()
  vi.spyOn(console, 'error').mockImplementation(() => {})
  api.list.mockReset().mockImplementation(({ keyword }) =>
    ok({ records: keyword ? [zoe, zack].filter((u) => u.username.includes(keyword)) : [alice], total: 900 }))
  api.get.mockReset().mockImplementation(() => ok(zoe))
})
afterEach(() => { w.unmount(); vi.useRealTimers(); vi.restoreAllMocks() })

describe('UserPicker', () => {
  it('finds a user outside the first page and keeps their name after picking', async () => {
    await open()
    expect(listed()).toEqual(['Alice (alice)'])
    await type('zo')
    expect(api.list).toHaveBeenLastCalledWith({ page: 1, size: 500, keyword: 'zo' })
    expect(listed()).toEqual(['Zoe (zoe)'])

    await w.find('.overflow-y-auto button').trigger('click')
    expect(w.emitted('update:modelValue')).toEqual([['u900']])
    await w.setProps({ modelValue: 'u900' })
    expect(w.find('button').text()).toBe('Zoe (zoe)')
    expect(api.get).not.toHaveBeenCalled()
  })

  it('sends one request per pause in typing', async () => {
    await open()
    await w.find('input').setValue('z')
    await w.find('input').setValue('za')
    await type('zac')
    expect(api.list.mock.calls.map(([p]) => p.keyword)).toEqual([undefined, 'zac'])
  })

  it('shows only matches for the current text when an older answer comes late', async () => {
    await open()
    let answerOld
    api.list.mockImplementationOnce(() => new Promise((resolve) => { answerOld = () => resolve(ok({ records: [zoe] })) }))
    await type('zo')
    await type('zac')
    answerOld()
    await flushPromises()
    expect(listed()).toEqual(['zack'])
  })

  it('shows the name of a selected user who is not in the first page, also when it changes', async () => {
    await open({ modelValue: 'u900' })
    expect(api.get).toHaveBeenCalledWith('u900')
    expect(w.find('button').text()).toBe('Zoe (zoe)')
    api.get.mockImplementation(() => ok(zack))
    await w.setProps({ modelValue: 'u901' })
    await flushPromises()
    expect(w.find('button').text()).toBe('zack')
  })

  it('does not fetch a selected user it already has', async () => {
    await open({ modelValue: 'u1' })
    expect(w.find('button').text()).toBe('Alice (alice)')
    expect(api.get).not.toHaveBeenCalled()
  })

  it('stays empty and quiet for a caller without user:read', async () => {
    const refused = () => Promise.reject(new Error('403'))
    api.list.mockImplementation(refused)
    api.get.mockImplementation(refused)
    await open({ modelValue: 'u900' })
    await type('zo')
    expect(listed()).toEqual([])
    expect(w.find('button').text()).toBe('common.placeholder.pleaseSelect')
  })
})
