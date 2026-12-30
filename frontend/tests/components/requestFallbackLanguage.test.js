import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest'

function memoryStorage() {
  const map = new Map()
  return {
    getItem: (k) => (map.has(k) ? map.get(k) : null),
    setItem: (k, v) => map.set(k, String(v)),
    removeItem: (k) => map.delete(k),
    clear: () => map.clear()
  }
}
vi.stubGlobal('localStorage', memoryStorage())
vi.stubGlobal('sessionStorage', memoryStorage())
vi.mock('@/router', () => ({
  default: { currentRoute: { value: { fullPath: '/system/user' } }, push: vi.fn(), replace: vi.fn() }
}))
vi.mock('@/utils/tenant', () => ({ currentTenant: () => 'demo', clearTenantCache: vi.fn() }))

const { default: request } = await import('@/services/request')
const { default: i18n } = await import('@/lang')

/** What the user reads when the server sent no message of its own: always the UI language. */
const EXPECTED = {
  ja_JP: ['サーバーエラー', '操作に失敗しました', 'ネットワークエラー', 'セッションが切れました'],
  zh_CN: ['服务器错误', '操作失败', '网络错误', '会话已过期'],
  zh_TW: ['伺服器錯誤', '操作失敗', '網路錯誤', '工作階段已過期'],
  en: ['Server error', 'Operation failed', 'Network error', 'Session expired'],
  ko_KR: ['서버 오류', '작업에 실패했습니다', '네트워크 오류', '세션이 만료되었습니다']
}

const fail = (extra) => {
  request.defaults.adapter = async (config) => { throw Object.assign(new Error('axios text'), { config }, extra) }
}
const answer = (code) => {
  request.defaults.adapter = async (config) => ({ data: { code }, status: 200, statusText: 'OK', headers: {}, config })
}
const message = () => request.get('/admin/user/list').then(() => null, (e) => e.message)

describe.each(Object.entries(EXPECTED))('error without a server message, UI in %s', (locale, texts) => {
  const [server, failed, network, session] = texts

  beforeEach(() => { i18n.global.locale.value = locale })
  afterEach(() => { i18n.global.locale.value = 'ja_JP' })

  it('reads in that language', async () => {
    fail({ response: { status: 500, data: null } })
    expect(await message()).toBe(server)
    fail({ response: { status: 503, data: null } })
    expect(await message()).toBe(failed)
    fail({ request: {} })
    expect(await message()).toBe(network)
    answer(700)
    expect(await message()).toBe(failed)
    answer(401)
    expect(await message()).toBe(session)
  })
})
