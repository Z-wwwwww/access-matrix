<script setup>
import { ref, reactive, watch, computed } from 'vue'
import { useI18n } from 'vue-i18n'
import Drawer from '@/components/ui/Drawer.vue'
import Input from '@/components/ui/Input.vue'
import Select from '@/components/ui/Select.vue'
import Switch from '@/components/ui/Switch.vue'
import DeptScopeTree from '@/components/shared/DeptScopeTree.vue'
import DeptTreeDialog from '@/components/shared/DeptTreeDialog.vue'
import { Check } from 'lucide-vue-next'
import { useLatestRequest } from '@/composables/useLatestRequest'
import { toast } from '@/composables/useToast'
import { useDict } from '@/composables/useDict'
import { isForbidden } from '@/lib/forbidden'
import { isValidEmail } from '@/lib/validators'
import { addUserApi, updateUserApi, getUserRolesApi, assignUserRolesApi } from '@/services/user'
import { getRoleListApi } from '@/services/role'
import { getDeptTreeApi } from '@/services/dept'

const { t } = useI18n()
const commonStatus = useDict('common_status')
const dataScope = useDict('data_scope')

const props = defineProps({
  open: Boolean,
  user: { type: Object, default: null }
})
const emit = defineEmits(['update:open', 'saved', 'conflict'])

/** The user being saved; `id` is null until a new one has been created. `updateTime` is the
 * version the form was loaded with, then the one its own save wrote. A new object per
 * opening, so a save still running from an earlier one cannot change this form's. */
const target = ref({ id: null })
const isEdit = computed(() => !!target.value.id)
// Protected admins (built-in admin / tenant SUPER_ADMIN) never reach this
// drawer — the list disables their edit button, and the backend refuses
// every mutation on them anyway. No special-casing needed here.

const form = reactive({
  username: '',
  password: '',
  email: '',
  userNo: '',
  displayName: '',
  deptId: '',
  status: 1,
  // 'INVITE' = メール経由でユーザー本人がパスワード設定（推奨）
  // 'DIRECT' = 管理者が初期パスワードを設定（パスワード必須）
  mode: 'INVITE'
})

const allRoles = ref([])
const selectedRoleIds = ref([])

/** Select value for "follow the role's default scope" — sent to the API as null. */
const SCOPE_INHERIT = 0
const SCOPE_CUSTOM = 5
/** roleId → { dataScope, deptIds }: the rows each role applies to, for this user only. */
const scopeByRole = ref({})
const deptTree = ref([])
const saving = ref(false)

/**
 * True when this drawer could NOT read the user's current roles.
 *
 * save() calls assignUserRolesApi with `selectedRoleIds` as the COMPLETE new set
 * — the backend soft-deletes every existing link and re-inserts, it does not
 * merge. So an unread selection must never reach it: a failed load renders as
 * "no roles checked", indistinguishable from a user who genuinely has none, and
 * an admin editing only the email would strip every role the user had — i.e.
 * revoke their access entirely.
 *
 * Fail-closed, matching RoleEdit's selectionLoadFailed and the backend's own
 * instincts (HIBP unreachable refuses the write; an empty data scope resolves
 * to 1=0). Reopening the drawer retries.
 */
const roleLoadFailed = ref(false)
/** True until the edited user's roles have been read: saving earlier would assign the empty set too. */
const rolesLoading = ref(false)

// The built-in Super Administrator role is singular & locked to the tenant
// owner (the user invited at tenant creation). Hide it from the picker for
// anyone who doesn't already hold it, and render it non-toggleable for the
// one who does — the backend enforces both (assignRoles rejects granting it
// to a second user / stripping it from the sole holder).
function roleLocked(r) {
  return r.isBuiltIn === 1
}
const visibleRoles = computed(() =>
  allRoles.value.filter((r) => !roleLocked(r) || selectedRoleIds.value.includes(r.id))
)

const selectedRoles = computed(() =>
  visibleRoles.value.filter((r) => selectedRoleIds.value.includes(r.id) && scopeByRole.value[r.id])
)

function scopeOptions(role) {
  return [
    { value: SCOPE_INHERIT, label: t('user.edit.scope.inherit', { scope: dataScope.label(role.dataScope) }) },
    ...dataScope.options.value
  ]
}

function applyAssignments(assignments) {
  selectedRoleIds.value = assignments.map((a) => a.roleId)
  scopeByRole.value = Object.fromEntries(assignments.map((a) => [
    a.roleId, { dataScope: a.dataScope ?? SCOPE_INHERIT, deptIds: a.deptIds || [] }
  ]))
}

/** The payload assignUserRolesApi expects — the user's COMPLETE new set. */
function toAssignments() {
  return selectedRoleIds.value.map((roleId) => {
    const scope = scopeByRole.value[roleId]
    return {
      roleId,
      dataScope: scope.dataScope === SCOPE_INHERIT ? null : scope.dataScope,
      deptIds: scope.dataScope === SCOPE_CUSTOM ? scope.deptIds : []
    }
  })
}

const startLoad = useLatestRequest()
watch(() => props.open, async (open) => {
  const isLatest = startLoad()
  if (!open) return
  target.value = { id: props.user?.id ?? null, updateTime: props.user?.updateTime }
  Object.assign(form, {
    username: props.user?.username || '',
    password: '',
    email: props.user?.email || '',
    userNo: props.user?.userNo || '',
    displayName: props.user?.displayName || '',
    deptId: props.user?.deptId || '',
    status: props.user?.status ?? 1,
    mode: 'INVITE'
  })
  // Clear BEFORE loading: on a business-code failure the assignment below simply
  // doesn't fire, and without this the ref would still hold the PREVIOUSLY opened
  // user's roles — saving would then copy that user's roles onto this one.
  selectedRoleIds.value = []
  scopeByRole.value = {}
  roleLoadFailed.value = false
  rolesLoading.value = !!props.user
  // Not being allowed to read a list is how the administrator set it up, not a failure.
  try {
    const r = await getRoleListApi({ page: 1, size: 100 })
    if (!isLatest()) return
    if (r.data.code === 0) allRoles.value = r.data.data.records || []
    else if (!isForbidden(r)) toast.error(r.data.msg || t('common.message.loadFailed'))
  } catch (e) { if (isLatest() && !isForbidden(e)) toast.error(e.message) }
  try {
    const r = await getDeptTreeApi()
    if (!isLatest()) return
    if (r.data.code === 0) deptTree.value = r.data.data || []
    else if (!isForbidden(r)) toast.error(r.data.msg || t('common.message.loadFailed'))
  } catch (e) { if (isLatest() && !isForbidden(e)) toast.error(e.message) }   // already-selected departments are kept as they are
  if (isLatest() && props.user) {
    try {
      const r = await getUserRolesApi(props.user.id)
      if (!isLatest()) return
      if (r.data.code === 0) applyAssignments(r.data.data || [])
      else roleLoadFailed.value = true
    } catch {
      if (!isLatest()) return
      roleLoadFailed.value = true
    }
    if (roleLoadFailed.value) toast.error(t('user.edit.message.loadRolesFailed'))
    rolesLoading.value = false
  }
})

function toggleRole(r) {
  if (roleLocked(r)) return
  const idx = selectedRoleIds.value.indexOf(r.id)
  if (idx >= 0) selectedRoleIds.value.splice(idx, 1)
  else {
    selectedRoleIds.value.push(r.id)
    scopeByRole.value[r.id] ??= { dataScope: SCOPE_INHERIT, deptIds: [] }
  }
}

function isRoleSelected(id) {
  return selectedRoleIds.value.includes(id)
}

async function save() {
  // Same minimum as Keycloak. Creation only: an existing shorter name stays editable.
  if (!isEdit.value && form.username.trim().length < 3) {
    toast.error(t('user.edit.message.usernameTooShort'))
    return
  }
  if (!isValidEmail(form.email)) {
    toast.error(t('common.message.invalidEmail'))
    return
  }
  // Never persist a role set we failed to read — assignUserRolesApi replaces,
  // so saving here would revoke the user's roles. See roleLoadFailed.
  if (roleLoadFailed.value) {
    toast.error(t('user.edit.message.loadRolesFailed'))
    return
  }
  if (rolesLoading.value) return
  // Read before the first await: the drawer can be reopened for another user meanwhile.
  const user = target.value
  const assignments = toAssignments()
  // Checked up front: roles are assigned AFTER the user row is saved, so letting
  // the backend refuse this would leave a half-finished save behind.
  const noDept = assignments.find((a) => a.dataScope === SCOPE_CUSTOM && !a.deptIds.length)
  if (noDept) {
    const role = allRoles.value.find((r) => r.id === noDept.roleId)
    toast.error(t('user.edit.message.scopeDeptRequired', { role: role?.name || noDept.roleId }))
    return
  }
  saving.value = true
  try {
    if (user.id) {
      // userNo は採番（read-only）なので update body に含めない。
      const body = {
        email: form.email, displayName: form.displayName, deptId: form.deptId, status: form.status,
        updateTime: user.updateTime
      }
      const r = await updateUserApi(user.id, body)
      if (r.data.code !== 0) {
        toast.error(r.data.msg || t('user.edit.message.updateFailed'))
        if (r.data.code === 702) emit('conflict')
        return
      }
      user.updateTime = r.data.data
    } else {
      // 新規時も userNo は送らない（送っても backend が無視するが、明示的に DTO 合わせ）。
      // INVITE モードでは password は無視されるが念のため空文字を送る（DTO 上 optional）。
      const body = {
        username: form.username,
        password: form.mode === 'DIRECT' ? form.password : '',
        email: form.email,
        displayName: form.displayName,
        deptId: form.deptId,
        status: form.status,
        mode: form.mode
      }
      const r = await addUserApi(body)
      if (r.data.code !== 0) { toast.error(r.data.msg || t('user.edit.message.createFailed')); return }
      // If the role assignment below fails, the drawer stays open and saving again updates this user.
      user.id = r.data.data
    }
    // Before the roles: if assigning them fails, the list must hold what was just written.
    emit('saved')
    const r2 = await assignUserRolesApi(user.id, assignments)
    if (r2.data.code !== 0) { toast.error(r2.data.msg || t('user.edit.message.assignRolesFailed')); return }
    toast.success(t('common.message.saveSuccessful'))
    emit('saved')
    // Not when the drawer shows another user by now.
    if (target.value === user) emit('update:open', false)
  } catch (e) { toast.error(e.message) }
  finally { saving.value = false }
}
</script>

<template>
  <Drawer
    :open="open"
    :title="isEdit ? t('user.edit.titleEdit') : t('user.edit.titleCreate')"
    width="max-w-lg"
    @update:open="(v) => emit('update:open', v)"
  >
    <div class="space-y-4">
      <div>
        <label class="text-xs text-muted-foreground block mb-1">{{ t('user.edit.label.username') }} <span class="text-destructive">*</span></label>
        <Input v-model="form.username" :disabled="isEdit" />
      </div>
      <!-- Provision mode (only on create) — INVITE sends a magic link, DIRECT lets the admin pick the password. -->
      <div v-if="!isEdit">
        <label class="text-xs text-muted-foreground block mb-1">{{ t('user.edit.label.mode') }}</label>
        <div class="flex gap-2">
          <button type="button"
                  :class="[
                    'flex-1 px-3 py-2 rounded-lg border text-sm transition text-left',
                    form.mode === 'INVITE'
                      ? 'border-primary bg-primary/10 text-primary'
                      : 'border-border bg-card text-foreground hover:bg-muted'
                  ]"
                  @click="form.mode = 'INVITE'">
            <div class="font-medium">{{ t('user.edit.mode.invite.title') }}</div>
            <div class="text-xs text-muted-foreground mt-0.5">{{ t('user.edit.mode.invite.hint') }}</div>
          </button>
          <button type="button"
                  :class="[
                    'flex-1 px-3 py-2 rounded-lg border text-sm transition text-left',
                    form.mode === 'DIRECT'
                      ? 'border-primary bg-primary/10 text-primary'
                      : 'border-border bg-card text-foreground hover:bg-muted'
                  ]"
                  @click="form.mode = 'DIRECT'">
            <div class="font-medium">{{ t('user.edit.mode.direct.title') }}</div>
            <div class="text-xs text-muted-foreground mt-0.5">{{ t('user.edit.mode.direct.hint') }}</div>
          </button>
        </div>
      </div>
      <div v-if="!isEdit && form.mode === 'DIRECT'">
        <label class="text-xs text-muted-foreground block mb-1">{{ t('user.edit.label.password') }} <span class="text-destructive">*</span></label>
        <Input v-model="form.password" type="password" :placeholder="t('user.edit.placeholder.password')" />
      </div>
      <div v-else-if="!isEdit && form.mode === 'INVITE'"
           class="text-xs text-muted-foreground p-2 rounded bg-muted/40 border border-border">
        {{ t('user.edit.mode.invite.willEmail', { email: form.email || '—' }) }}
      </div>
      <div>
        <label class="text-xs text-muted-foreground block mb-1">{{ t('user.edit.label.displayName') }}</label>
        <Input v-model="form.displayName" />
      </div>
      <div class="grid grid-cols-2 gap-3">
        <div>
          <label class="text-xs text-muted-foreground block mb-1">{{ t('user.edit.label.email') }}</label>
          <Input v-model="form.email" type="email" />
        </div>
        <!-- userNo は採番。フォームに番号が無い新規時（作成直後の再保存を含む）は非表示、編集時のみ read-only 表示。 -->
        <div v-if="form.userNo">
          <label class="text-xs text-muted-foreground block mb-1">{{ t('user.edit.label.userNo') }}</label>
          <Input v-model="form.userNo" disabled />
        </div>
      </div>
      <div class="grid grid-cols-2 gap-3">
        <div>
          <label class="text-xs text-muted-foreground block mb-1">{{ t('user.edit.label.deptId') }}</label>
          <DeptTreeDialog v-model="form.deptId" :placeholder="t('common.placeholder.deptId')" />
        </div>
        <div>
          <label class="text-xs text-muted-foreground block mb-1">{{ t('user.edit.label.status') }}</label>
          <div class="h-9 flex items-center gap-2">
            <Switch v-model="form.status" :checked-value="1" :unchecked-value="0" />
            <span class="text-sm">{{ commonStatus.label(form.status) }}</span>
          </div>
        </div>
      </div>

      <div>
        <div class="flex items-center justify-between mb-1">
          <label class="text-xs text-muted-foreground">{{ t('user.edit.label.roles') }}</label>
          <span v-if="visibleRoles.length" class="text-xs text-muted-foreground">
            {{ t('user.edit.label.rolesSelected', { selected: selectedRoleIds.length, total: visibleRoles.length }) }}
          </span>
        </div>
        <div class="border border-border rounded-lg p-2 max-h-56 overflow-y-auto bg-muted/20">
          <div v-if="visibleRoles.length" class="flex flex-wrap gap-1.5">
            <button v-for="r in visibleRoles" :key="r.id"
                    type="button"
                    :disabled="roleLocked(r)"
                    :title="r.description || r.name"
                    :class="[
                      'inline-flex items-center gap-2 px-3 py-1.5 rounded-lg border text-sm transition cursor-pointer disabled:cursor-not-allowed',
                      isRoleSelected(r.id)
                        ? 'border-primary bg-primary/10 text-primary shadow-sm'
                        : 'border-border bg-card hover:border-primary/40 hover:bg-muted text-foreground'
                    ]"
                    @click="toggleRole(r)">
              <Check v-if="isRoleSelected(r.id)" :size="14" class="shrink-0" />
              <span class="font-medium whitespace-nowrap">{{ r.name }}</span>
            </button>
          </div>
          <div v-else class="text-xs text-muted-foreground p-2">{{ t('user.edit.message.noRoles') }}</div>
        </div>
      </div>

      <!-- ロールごとのデータ範囲：既定はロール側の設定に従い、このユーザーだけ上書きできる -->
      <div v-if="selectedRoles.length">
        <label class="text-xs text-muted-foreground block mb-1">{{ t('user.edit.scope.title') }}</label>
        <div class="border border-border rounded-lg divide-y divide-border">
          <div v-for="r in selectedRoles" :key="r.id" class="p-2 space-y-2">
            <div class="grid grid-cols-2 gap-3 items-center">
              <span class="text-sm font-medium truncate" :title="r.name">{{ r.name }}</span>
              <Select v-model="scopeByRole[r.id].dataScope" :options="scopeOptions(r)" :clearable="false" />
            </div>
            <div v-if="scopeByRole[r.id].dataScope === SCOPE_CUSTOM"
                 class="max-h-56 overflow-y-auto rounded-md bg-muted/20 p-2">
              <DeptScopeTree v-model="scopeByRole[r.id].deptIds" :tree="deptTree" />
            </div>
          </div>
        </div>
        <p class="text-xs text-muted-foreground mt-1">{{ t('user.edit.scope.hint') }}</p>
      </div>
    </div>

    <template #footer>
      <div class="flex justify-end gap-2">
        <button class="h-9 px-3 rounded border border-border text-sm"
                @click="emit('update:open', false)">
{{ t('common.button.cancel') }}
</button>
        <button class="h-9 px-3 rounded bg-primary text-primary-foreground text-sm disabled:opacity-50 disabled:cursor-not-allowed"
                :disabled="saving || rolesLoading || roleLoadFailed"
                @click="save">
          {{ saving ? t('user.edit.message.saving') : t('common.button.save') }}
        </button>
      </div>
    </template>
  </Drawer>
</template>
