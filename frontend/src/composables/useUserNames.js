import { reactive, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { usePermission } from '@/composables/usePermission'
import { getUserListApi, getUserApi } from '@/services/user'

/** Audit columns hold this instead of a user id when no user was acting. */
const SYSTEM = 'system'
const DELETED = 'deleted'
const UNAVAILABLE = 'unavailable'

/**
 * Names for table columns that only carry a user id. `ids` is a getter for the ids the
 * table shows. The user list covers the newest 500 users (the server's page limit); ids
 * outside it are asked for one by one, each of them once.
 */
export function useUserNames(ids) {
  const { t } = useI18n()
  const { hasPermission } = usePermission()

  /** id → the user, DELETED or UNAVAILABLE; no entry while the answer is pending. */
  const users = reactive(new Map())
  const requested = new Set()

  async function loadList() {
    try {
      const { data } = await getUserListApi({ page: 1, size: 500 })
      if (data.code === 0) for (const u of data.data?.records || []) users.set(u.id, u)
    } catch { /* every id is asked for on its own then */ }
  }

  async function loadUser(id) {
    try {
      const { data } = await getUserApi(id)
      users.set(id, data.code === 0 ? data.data : data.code === 404 ? DELETED : UNAVAILABLE)
    } catch {
      users.set(id, UNAVAILABLE)
    }
  }

  // Without this permission the server refuses both calls.
  const canRead = hasPermission('user:read')
  if (canRead) {
    const listLoaded = loadList()
    watch(ids, async (shown) => {
      await listLoaded
      for (const id of shown) {
        if (!id || id === SYSTEM || users.has(id) || requested.has(id)) continue
        requested.add(id)
        loadUser(id)
      }
    }, { immediate: true })
  }

  function userLabel(id) {
    if (!id) return '-'
    if (id === SYSTEM) return id
    const user = canRead ? users.get(id) : UNAVAILABLE
    if (!user) return '…'
    if (user === DELETED) return `${id} ${t('common.message.userDeleted')}`
    if (user === UNAVAILABLE) return t('common.message.userNameUnavailable')
    return user.displayName ? `${user.displayName} (${user.username})` : user.username
  }

  return { userLabel }
}
