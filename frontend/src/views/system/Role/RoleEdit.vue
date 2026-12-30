<script setup>
import { ref, reactive, watch, computed } from 'vue'
import { useI18n } from 'vue-i18n'
import Drawer from '@/components/ui/Drawer.vue'
import Input from '@/components/ui/Input.vue'
import Select from '@/components/ui/Select.vue'
import Switch from '@/components/ui/Switch.vue'
import Checkbox from '@/components/ui/Checkbox.vue'
import Tabs from '@/components/ui/Tabs.vue'
import { TabsContent } from 'radix-vue'
import { ChevronRight, ChevronDown } from 'lucide-vue-next'
import DeptScopeTree from '@/components/shared/DeptScopeTree.vue'
import LucideIcon from '@/components/shared/LucideIcon.vue'
import { toast } from '@/composables/useToast'
import { useLatestRequest } from '@/composables/useLatestRequest'
import { useMenuTitle } from '@/composables/useMenuTitle'
import { useDict } from '@/composables/useDict'
import { usePermission } from '@/composables/usePermission'
import { isForbidden } from '@/lib/forbidden'
import {
  addRoleApi, updateRoleApi,
  getRolePermissionsApi, bindRolePermissionsApi,
  getRoleMenusApi, bindRoleMenusApi,
  getRoleDeptsApi, bindRoleDeptsApi
} from '@/services/role'
import { getPermissionsByModuleApi } from '@/services/permission'
import { getMenuIndexApi } from '@/services/menu'
import { getDeptTreeApi } from '@/services/dept'

const { t } = useI18n()
const { translate: translateMenu } = useMenuTitle()

const props = defineProps({
  open: Boolean,
  role: { type: Object, default: null }
})
const emit = defineEmits(['update:open', 'saved', 'conflict'])

/**
 * The role being saved; `id` is null until a new one has been created. `updateTime` is the
 * version the form was loaded with, then the one its own save wrote. A new object per
 * opening, so a save still running from an earlier one cannot change this form's.
 */
const target = ref({ id: null })
const isEdit = computed(() => !!target.value.id)
const { hasRole, hasPermission } = usePermission()
const isBuiltIn = computed(() => props.role?.isBuiltIn === 1)
// Mirrors the backend's GrantCeiling: nobody but the tenant super admin edits a role they hold.
const isOwnRole = computed(() => isEdit.value && hasRole(target.value.id) && !hasPermission('tenant:*'))
const isLocked = computed(() => isBuiltIn.value || isOwnRole.value)
const tab = ref('basic')

// Tenant-wide super wildcards — reserved for the built-in Super Administrator
// role. Custom roles must never hold them (would mint a second super admin),
// so we hide them from the picker; the backend rejects binding them too.
const RESERVED_SUPER_PERM_CODES = new Set(['tenant:*', '*:*'])

const form = reactive({
  name: '',
  description: '',
  dataScope: 4,
  sortOrder: 0,
  status: 1
})

const dataScope = useDict('data_scope')
const commonStatus = useDict('common_status')

const permsByModule = ref({})
const selectedPermIds = ref([])
/** What the role already carried when the drawer opened. */
const originalPermIds = ref(new Set())
const activePermModule = ref(null)

const flatMenus = ref([])
const selectedMenuIds = ref([])
const expandedMenuIds = ref(new Set())

const deptTree = ref([])
const selectedDeptIds = ref([])

const saving = ref(false)

/**
 * True when this drawer could NOT load the role's current selections.
 *
 * save() binds `selectedPermIds` / `selectedMenuIds` / `selectedDeptIds` as the
 * role's complete new set — a full replace, not a diff. Those refs are cleared
 * to [] on open and only refilled when their GET succeeds, so a transient
 * failure on `getRolePermissionsApi` (a 500, a dropped connection) is
 * indistinguishable in the UI from "this role genuinely has no permissions":
 * allSettled swallows it, nothing is surfaced, every checkbox renders unchecked.
 * Editing just the description and hitting Save would then bind the EMPTY set
 * and silently strip every permission the role had.
 *
 * So we remember the failure and refuse to save — fail-closed, same instinct as
 * the HIBP check and the data-scope resolver. Reopening the drawer retries.
 */
const selectionLoadFailed = ref(false)
/** True until the edited role's selections have been read: saving earlier would bind the empty set too. */
const selectionLoading = ref(false)
// 基本情報（name / description / dataScope / status）は tab の外で常に編集可。
// tab には「割当て系」だけを残す：perms / menus / (dataScope=CUSTOM のとき) depts。
const tabItems = computed(() => [
  { value: 'perms',  label: t('role.edit.tab.permissions') },
  { value: 'menus',  label: t('role.edit.tab.menus') },
  ...(form.dataScope === 5 ? [{ value: 'depts', label: t('role.edit.tab.depts') }] : [])
])

const startLoad = useLatestRequest()
watch(() => props.open, async (open) => {
  const isLatest = startLoad()
  if (!open) return
  target.value = { id: props.role?.id ?? null, updateTime: props.role?.updateTime }
  tab.value = 'perms'
  Object.assign(form, {
    name: props.role?.name || '',
    description: props.role?.description || '',
    dataScope: props.role?.dataScope ?? 4,
    sortOrder: props.role?.sortOrder ?? 0,
    status: props.role?.status ?? 1
  })
  selectedPermIds.value = []
  originalPermIds.value = new Set()
  selectedMenuIds.value = []
  selectedDeptIds.value = []
  selectionLoadFailed.value = false
  selectionLoading.value = !!props.role

  // Load reference data
  // Promise.allSettled: 3 つの呼び出しの一つが 403/失敗してももう 2 つは生かす。
  // 以前は Promise.all + try/catch だったため、たとえば dept tree が落ちただけで
  // permission/menu 一覧まで空に見えていた。
  const [pRes, mRes, dRes] = await Promise.allSettled([
    getPermissionsByModuleApi(),
    getMenuIndexApi(),
    getDeptTreeApi()
  ])
  if (!isLatest()) return
  if (pRes.status === 'fulfilled' && pRes.value.data.code === 0) {
    let byModule = pRes.value.data.data || {}
    // 自定义角色（非内置）不能持有租户级超级通配权限——从选择器中剔除 tenant:* / *:*。
    // 内置超管角色则保留可见但只读，正常展示其 tenant:* 权限。
    if (!isBuiltIn.value) {
      byModule = Object.fromEntries(
        Object.entries(byModule)
          .map(([m, perms]) => [m, perms.filter((p) => !RESERVED_SUPER_PERM_CODES.has(p.code))])
          .filter(([, perms]) => perms.length)
      )
    }
    permsByModule.value = byModule
    // 左ペインのデフォルト選択を最初の module に
    const modules = Object.keys(permsByModule.value)
    activePermModule.value = modules[0] || null
  } else {
    console.warn('[RoleEdit] 権限一覧の取得に失敗:', pRes.reason || pRes.value?.data?.msg)
  }
  if (mRes.status === 'fulfilled' && mRes.value.data.code === 0) {
    flatMenus.value = mRes.value.data.data || []
    // ルートメニューを既定で展開（Menu.vue の挙動と合わせる）
    expandedMenuIds.value = new Set(flatMenus.value.filter((m) => !m.parentId).map((m) => m.id))
  } else {
    console.warn('[RoleEdit] メニュー一覧の取得に失敗:', mRes.reason || mRes.value?.data?.msg)
  }
  if (dRes.status === 'fulfilled' && dRes.value.data.code === 0) {
    deptTree.value = dRes.value.data.data || []
  } else {
    console.warn('[RoleEdit] 部署ツリーの取得に失敗:', dRes.reason || dRes.value?.data?.msg)
  }
  // Not being allowed to read a list is how the administrator set it up, not a failure.
  const failed = [pRes, mRes, dRes].map((r) => r.reason || r.value).find((r) => r.data?.code !== 0 && !isForbidden(r))
  if (failed) toast.error(failed.message || failed.data?.msg || t('common.message.loadFailed'))

  if (props.role) {
    const [p, m, d] = await Promise.allSettled([
      getRolePermissionsApi(props.role.id),
      getRoleMenusApi(props.role.id),
      getRoleDeptsApi(props.role.id)
    ])
    if (!isLatest()) return
    const pOk = p.status === 'fulfilled' && p.value.data.code === 0
    const mOk = m.status === 'fulfilled' && m.value.data.code === 0
    const dOk = d.status === 'fulfilled' && d.value.data.code === 0
    if (pOk) {
      selectedPermIds.value = p.value.data.data || []
      originalPermIds.value = new Set(selectedPermIds.value)
    }
    if (mOk) selectedMenuIds.value = m.value.data.data || []
    if (dOk) selectedDeptIds.value = d.value.data.data || []
    // A dimension that failed to load must not be saved back as "empty" —
    // see selectionLoadFailed. That includes the depts of a role without CUSTOM
    // scope: the scope can be switched to CUSTOM in this form.
    if (!pOk || !mOk || !dOk) {
      selectionLoadFailed.value = true
      toast.error(t('role.edit.message.loadSelectionsFailed'))
    }
    selectionLoading.value = false
  }
})

// ---- Permissions two-pane: module ごとのカウント + 全選択トグル ----
const selectedPermSet = computed(() => new Set(selectedPermIds.value.map(String)))

/** module → { selected, total } */
const moduleCounts = computed(() => {
  const out = {}
  for (const [m, perms] of Object.entries(permsByModule.value)) {
    let selected = 0
    for (const p of perms) if (selectedPermSet.value.has(String(p.id))) selected++
    out[m] = { selected, total: perms.length }
  }
  return out
})

const activeModulePerms = computed(() =>
  activePermModule.value ? permsByModule.value[activePermModule.value] || [] : []
)

const activeModuleAllChecked = computed(() => {
  const perms = activeModulePerms.value
  if (!perms.length) return false
  return perms.every((p) => selectedPermSet.value.has(String(p.id)))
})

const activeModuleIndeterminate = computed(() => {
  const perms = activeModulePerms.value
  if (!perms.length) return false
  const checked = perms.filter((p) => selectedPermSet.value.has(String(p.id))).length
  return checked > 0 && checked < perms.length
})

function isPermChecked(id) {
  return selectedPermSet.value.has(String(id))
}

/**
 * The backend refuses to ADD a permission the caller does not hold. One the role
 * already carries can be taken away, and put back before saving.
 */
function isPermDisabled(p) {
  return isLocked.value || (!hasPermission(p.code) && !originalPermIds.value.has(p.id))
}

function togglePerm(p) {
  if (isPermDisabled(p)) return
  const id = p.id
  const sel = new Set(selectedPermIds.value)
  if (sel.has(id)) sel.delete(id)
  else sel.add(id)
  selectedPermIds.value = [...sel]
}

function toggleAllInActiveModule() {
  if (isLocked.value) return
  const perms = activeModulePerms.value.filter((p) => !isPermDisabled(p))
  if (!perms.length) return
  const sel = new Set(selectedPermIds.value)
  const allOn = perms.every((p) => sel.has(p.id))
  if (allOn) {
    for (const p of perms) sel.delete(p.id)
  } else {
    for (const p of perms) sel.add(p.id)
  }
  selectedPermIds.value = [...sel]
}

// module → ルートメニュー（code 一致）。サイドバーと同じ翻訳パスを使う。
const moduleRootMenuMap = computed(() => {
  const map = new Map()
  for (const m of flatMenus.value) {
    if (!m.parentId && m.code) map.set(m.code, m)
  }
  return map
})

function moduleLabel(key) {
  if (!key) return ''
  const rootMenu = moduleRootMenuMap.value.get(key)
  if (rootMenu) return translateMenu(rootMenu)
  return key.charAt(0).toUpperCase() + key.slice(1)
}

// ---- Menu tree: 親子カスケード + indeterminate 表示（Menu.vue と同じ tree 形） ----
const menuTree = computed(() => buildMenuTree(flatMenus.value))

function buildMenuTree(flat) {
  const byParent = new Map()
  for (const m of flat) {
    const k = m.parentId || ''
    if (!byParent.has(k)) byParent.set(k, [])
    byParent.get(k).push(m)
  }
  function walk(parentId, level) {
    return (byParent.get(parentId || '') || [])
      .sort((a, b) => (a.sortOrder ?? 0) - (b.sortOrder ?? 0))
      .map((m) => ({ ...m, level, children: walk(m.id, level + 1) }))
  }
  return walk(null, 0)
}

/** expanded 状態を考慮したフラット列（描画用） */
const flatMenuTree = computed(() => {
  const out = []
  function walk(nodes) {
    for (const n of nodes) {
      out.push(n)
      if (expandedMenuIds.value.has(n.id) && n.children?.length) walk(n.children)
    }
  }
  walk(menuTree.value)
  return out
})

/** id → 全子孫 id（自分を含まない） */
const menuDescendantsMap = computed(() => {
  const map = new Map()
  function visit(nodes) {
    for (const n of nodes) {
      const ids = []
      ;(function collect(children) {
        for (const c of children) {
          ids.push(c.id)
          if (c.children?.length) collect(c.children)
        }
      })(n.children || [])
      map.set(n.id, ids)
      if (n.children?.length) visit(n.children)
    }
  }
  visit(menuTree.value)
  return map
})

const selectedMenuSet = computed(() => new Set(selectedMenuIds.value.map(String)))

function isMenuChecked(id) {
  return selectedMenuSet.value.has(String(id))
}

function menuIndeterminate(id) {
  const descendants = menuDescendantsMap.value.get(id) || []
  if (!descendants.length) return false
  const selfChecked = selectedMenuSet.value.has(String(id))
  const anyDesc = descendants.some((d) => selectedMenuSet.value.has(String(d)))
  const allDesc = descendants.every((d) => selectedMenuSet.value.has(String(d)))
  if (!selfChecked && !anyDesc) return false
  if (selfChecked && allDesc) return false
  return true
}

function toggleMenuNode(id) {
  if (isLocked.value) return
  const descendants = menuDescendantsMap.value.get(id) || []
  const allIds = [id, ...descendants]
  const sel = new Set(selectedMenuIds.value)
  const allOn = allIds.every((i) => sel.has(i))
  if (allOn) {
    for (const i of allIds) sel.delete(i)
  } else {
    for (const i of allIds) sel.add(i)
  }
  selectedMenuIds.value = [...sel]
}

function toggleMenuExpand(id) {
  if (expandedMenuIds.value.has(id)) expandedMenuIds.value.delete(id)
  else expandedMenuIds.value.add(id)
}

async function save() {
  // Refuse rather than persist a selection we never managed to read — the bind
  // calls below are a full replace, so saving here would strip the role's real
  // permissions / menus / depts. See selectionLoadFailed.
  if (selectionLoadFailed.value) {
    toast.error(t('role.edit.message.loadSelectionsFailed'))
    return
  }
  if (selectionLoading.value) return
  // Read before the first await: the drawer can be reopened for another role meanwhile.
  const role = target.value
  const body = { ...form }
  const permIds = selectedPermIds.value
  const menuIds = selectedMenuIds.value
  const deptIds = selectedDeptIds.value
  saving.value = true
  try {
    if (role.id) {
      const r = await updateRoleApi(role.id, { ...body, updateTime: role.updateTime })
      if (r.data.code !== 0) {
        toast.error(r.data.msg || t('role.edit.message.updateFailed'))
        if (r.data.code === 702) emit('conflict')
        return
      }
      role.updateTime = r.data.data
    } else {
      const r = await addRoleApi(body)
      if (r.data.code !== 0) { toast.error(r.data.msg || t('role.edit.message.createFailed')); return }
      // If a bind below fails, the drawer stays open and saving again updates this role.
      role.id = r.data.data
    }
    // Before the binds: if one fails, the list must hold what was just written.
    emit('saved')
    // The three bind calls' response codes MUST be checked. request.js only
    // rejects on code 401 and 700 — every other business code RESOLVES, so a
    // NOT_FOUND (404, e.g. the role was deleted while this drawer was open),
    // VALIDATION_FAILED (701) or IN_USE (703) from a bind endpoint used to sail
    // through and the user was told "saved" while nothing was bound. The
    // create/update calls above already check `code !== 0`; these didn't.
    const bindResults = await Promise.all([
      bindRolePermissionsApi(role.id, permIds),
      bindRoleMenusApi(role.id, menuIds),
      body.dataScope === 5
        ? bindRoleDeptsApi(role.id, deptIds)
        : Promise.resolve(null)
    ])
    const failed = bindResults.find((r) => r && r.data?.code !== 0)
    if (failed) {
      // msg is already localized by request.js's localizeError.
      toast.error(failed.data?.msg || t('common.message.saveFailed'))
      return
    }
    toast.success(t('common.message.saveSuccessful'))
    emit('saved')
    // Not when the drawer shows another role by now.
    if (target.value === role) emit('update:open', false)
  } catch (e) { toast.error(e.message) }
  finally { saving.value = false }
}
</script>

<template>
  <Drawer
    :open="open"
    :title="isEdit ? t('role.edit.titleEdit') : t('role.edit.titleCreate')"
    width="max-w-2xl"
    @update:open="(v) => emit('update:open', v)"
  >
    <div v-if="isLocked"
         class="mb-3 text-xs px-3 py-2 rounded bg-amber-100 border border-amber-300 text-amber-900">
      {{ isBuiltIn ? t('role.edit.lockedHint') : t('role.edit.ownRoleHint') }}
    </div>

    <!-- 基本情報：常時編集可（tab 外）。分割線なし、下の tab 領域の背景色で視覚分離。 -->
    <div class="space-y-4 mb-4">
      <div>
        <label class="text-xs text-muted-foreground block mb-1">{{ t('role.edit.label.name') }} <span class="text-destructive">*</span></label>
        <Input v-model="form.name" :disabled="isLocked" />
      </div>
      <div>
        <label class="text-xs text-muted-foreground block mb-1">{{ t('role.edit.label.description') }}</label>
        <Input v-model="form.description" :disabled="isLocked" />
      </div>
      <div class="grid grid-cols-2 gap-3">
        <div>
          <label class="text-xs text-muted-foreground block mb-1">{{ t('role.edit.label.dataScope') }}</label>
          <Select v-model="form.dataScope" :options="dataScope.options.value" :disabled="isLocked" :clearable="false" />
          <p class="text-xs text-muted-foreground mt-1">{{ t('role.edit.dataScopeHint') }}</p>
        </div>
        <div>
          <label class="text-xs text-muted-foreground block mb-1">{{ t('role.edit.label.status') }}</label>
          <div class="h-9 flex items-center gap-2">
            <Switch v-model="form.status" :checked-value="1" :unchecked-value="0" :disabled="isLocked" />
            <span class="text-sm">{{ commonStatus.label(form.status) }}</span>
          </div>
        </div>
      </div>
    </div>

    <!-- 割当て tab 領域：outlined card + 内容区 muted bg で基本情報と視覚分離 -->
    <div class="rounded-xl border border-border overflow-hidden">
      <Tabs v-model="tab" :items="tabItems">
      <TabsContent value="perms" force-mount>
        <div class="p-4 bg-muted/20" :class="isLocked && 'opacity-60 pointer-events-none'">
          <!-- 連体カード：rounded + overflow-hidden だけ、bg は parent の muted/20 を継承。
               左 pane だけ muted/50 をかぶせて暗くし、右側＋選択中 tab は muted/20 で同色融合。 -->
          <div v-if="Object.keys(permsByModule).length"
               class="flex max-h-96 min-h-[20rem] rounded-lg overflow-hidden">
            <!-- 左ペイン: 暗めの「ツールパレット」
                 pr-0 にして active button が自然に右端へ届くようにする
                 （calc width だと overflow-y-auto が overflow-x も auto 化されて横スクロールが出る） -->
            <div class="w-48 shrink-0 overflow-y-auto pl-1 py-1 pr-0 bg-muted/50 space-y-0.5">
              <button
                v-for="(perms, m) in permsByModule"
                :key="m"
                type="button"
                :class="[
                  'w-full text-left px-3 py-2 text-sm transition flex items-center justify-between gap-2',
                  m === activePermModule
                    ? 'bg-card text-foreground font-medium rounded-l-md'
                    : 'text-muted-foreground hover:bg-card/60 hover:text-foreground rounded-l-md'
                ]"
                @click="activePermModule = m"
              >
                <span class="truncate">{{ moduleLabel(m) }}</span>
                <span
                  :class="[
                    'text-[11px] tabular-nums shrink-0 px-1.5 py-0.5 rounded-full font-medium leading-none',
                    m === activePermModule
                      ? 'bg-primary text-primary-foreground'
                      : ((moduleCounts[m]?.selected ?? 0) > 0
                          ? 'bg-primary/15 text-primary'
                          : 'bg-card/70 text-muted-foreground')
                  ]"
                >
                  {{ moduleCounts[m]?.selected ?? 0 }}/{{ moduleCounts[m]?.total ?? 0 }}
                </span>
              </button>
            </div>
            <!-- 右ペイン: 主内容（白い content card、選中 tab と同色で融合） -->
            <div class="flex-1 overflow-y-auto p-4 bg-card">
              <div class="flex items-center justify-between mb-3">
                <h3 class="text-base font-semibold truncate min-w-0">{{ moduleLabel(activePermModule) }}</h3>
                <Checkbox
                  :model-value="activeModuleAllChecked"
                  :indeterminate="activeModuleIndeterminate"
                  :disabled="activeModulePerms.every(isPermDisabled)"
                  @change="toggleAllInActiveModule"
                >
                  <span class="text-xs text-muted-foreground">
                    {{ t('common.button.selectAll') }}
                  </span>
                </Checkbox>
              </div>
              <div class="space-y-0.5">
                <div
                  v-for="p in activeModulePerms"
                  :key="p.id"
                  :class="[
                    'flex items-center justify-between gap-3 px-3 py-2 rounded-md text-sm transition',
                    isPermDisabled(p) ? 'cursor-not-allowed opacity-60' : 'cursor-pointer',
                    isPermChecked(p.id) ? 'bg-primary/10' : 'hover:bg-muted/40'
                  ]"
                  :title="isPermDisabled(p) && !isLocked ? t('role.edit.tooltip.notHeld') : ''"
                  @click="togglePerm(p)"
                >
                  <div class="flex items-center gap-2.5 min-w-0">
                    <Checkbox
                      :model-value="isPermChecked(p.id)"
                      :disabled="isPermDisabled(p)"
                      @change="togglePerm(p)"
                    />
                    <span class="truncate" :class="isPermChecked(p.id) && 'font-medium'">
                      {{ t(`permission.${p.code}`, p.code) }}
                    </span>
                  </div>
                  <span class="text-[11px] text-muted-foreground font-mono px-1.5 py-0.5 rounded bg-muted shrink-0">
                    {{ p.code }}
                  </span>
                </div>
                <div v-if="!activeModulePerms.length"
                     class="text-xs text-muted-foreground p-4 text-center">
                  {{ t('role.edit.message.noPermissions') }}
                </div>
              </div>
            </div>
          </div>
          <div v-else class="text-sm text-muted-foreground p-6 text-center">
            {{ t('role.edit.message.noPermissions') }}
          </div>
        </div>
      </TabsContent>

      <TabsContent value="menus" force-mount>
        <div class="p-4 max-h-96 overflow-y-auto bg-muted/20"
             :class="isLocked && 'opacity-60 pointer-events-none'">
          <div v-if="flatMenuTree.length" class="py-1">
            <div
              v-for="m in flatMenuTree"
              :key="m.id"
              class="flex items-center gap-1.5 px-2 py-1 text-sm cursor-pointer hover:bg-muted"
              :style="{ paddingLeft: 8 + m.level * 18 + 'px' }"
              @click="toggleMenuNode(m.id)"
            >
              <button
                v-if="m.children?.length"
                type="button"
                class="size-4 inline-flex items-center justify-center text-muted-foreground hover:text-foreground"
                @click.stop="toggleMenuExpand(m.id)"
              >
                <ChevronDown v-if="expandedMenuIds.has(m.id)" class="size-4" />
                <ChevronRight v-else class="size-4" />
              </button>
              <span v-else class="inline-block size-4 shrink-0"></span>
              <Checkbox
                :model-value="isMenuChecked(m.id)"
                :indeterminate="menuIndeterminate(m.id)"
                :disabled="isLocked"
                @change="toggleMenuNode(m.id)"
              />
              <LucideIcon v-if="m.icon" :name="m.icon" :size="14" class="text-muted-foreground shrink-0" />
              <span class="font-medium truncate">{{ translateMenu(m) }}</span>
              <span class="text-muted-foreground font-mono text-xs truncate">{{ m.code }}</span>
            </div>
          </div>
          <div v-else class="text-sm text-muted-foreground p-4">
            {{ t('role.edit.message.noMenus') }}
          </div>
        </div>
      </TabsContent>

      <TabsContent v-if="form.dataScope === 5" value="depts" force-mount>
        <div class="p-4 max-h-96 overflow-y-auto bg-muted/20" :class="isLocked && 'opacity-60 pointer-events-none'">
          <DeptScopeTree v-model="selectedDeptIds" :tree="deptTree" :disabled="isLocked" />
        </div>
      </TabsContent>
      </Tabs>
    </div>

    <template #footer>
      <div class="flex justify-end gap-2">
        <button class="h-9 px-3 rounded border border-border text-sm"
                @click="emit('update:open', false)">
{{ t('common.button.cancel') }}
</button>
        <button class="h-9 px-3 rounded bg-primary text-primary-foreground text-sm disabled:opacity-50 disabled:cursor-not-allowed"
                :disabled="saving || isLocked || selectionLoading || selectionLoadFailed"
                :title="isBuiltIn ? t('role.edit.tooltip.locked') : isOwnRole ? t('role.edit.ownRoleHint') : ''"
                @click="save">
          {{ saving ? t('role.edit.message.saving') : t('common.button.save') }}
        </button>
      </div>
    </template>
  </Drawer>
</template>
