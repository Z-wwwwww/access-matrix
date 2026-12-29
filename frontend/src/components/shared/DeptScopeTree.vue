<script setup>
import { ref, computed, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { ChevronRight, ChevronDown, X } from 'lucide-vue-next'
import Checkbox from '@/components/ui/Checkbox.vue'
import { deptIconFor as deptIcon } from '@/utils/dept-icons'

defineOptions({ name: 'DeptScopeTree' })

/**
 * CUSTOM データ範囲の部署を複数選択するツリー（RoleEdit のロール既定範囲 /
 * UserEdit の割当て個別範囲で共用）。v-model は選択中の部署 id 配列。
 *
 * 部署の選択はカスケードしない：backend が path-based に部分木展開する
 * （DataScopeQueryService）ので、UI で子孫を自動勾選すると重複・冗長。
 * 代わりに「祖先が勾選されている」子孫は disabled + 半透明で「自動包含」を可視化する。
 */
const props = defineProps({
  modelValue: { type: Array, default: () => [] },
  /** /dept/tree のレスポンスそのまま（有効な部署のみ） */
  tree: { type: Array, default: () => [] },
  disabled: { type: Boolean, default: false }
})
const emit = defineEmits(['update:modelValue'])

const { t } = useI18n()

const expandedIds = ref(new Set())
// ルート部署をデフォルトで展開
watch(() => props.tree, (tree) => { expandedIds.value = new Set(tree.map((d) => d.id)) }, { immediate: true })

/** 展開状態を考慮した描画用フラット列 */
const flatTree = computed(() => {
  const out = []
  ;(function walk(nodes, level) {
    for (const n of nodes) {
      out.push({ ...n, level })
      if (expandedIds.value.has(n.id) && n.children?.length) walk(n.children, level + 1)
    }
  })(props.tree, 0)
  return out
})

/** id → 全子孫 id（自分を含まない）。キーの集合 = ツリーに存在する部署。 */
const descendantsMap = computed(() => {
  const map = new Map()
  ;(function visit(nodes) {
    const all = []
    for (const n of nodes) {
      const below = visit(n.children || [])
      map.set(String(n.id), below)
      all.push(String(n.id), ...below)
    }
    return all
  })(props.tree)
  return map
})

const selectedSet = computed(() => new Set(props.modelValue.map(String)))

/** 祖先勾選で暗黙的に包含されている dept id 集合（backend の subtree expansion を UI で可視化）。 */
const impliedIds = computed(() => {
  const implied = new Set()
  for (const id of selectedSet.value) {
    for (const d of descendantsMap.value.get(id) || []) implied.add(d)
  }
  return implied
})

const isChecked = (id) => selectedSet.value.has(String(id))
const isImplied = (id) => impliedIds.value.has(String(id))

function toggle(id) {
  if (props.disabled) return
  if (isImplied(id)) return // 祖先勾選由来の自動包含 — 解除には祖先側を外す必要がある
  emit('update:modelValue', isChecked(id)
    ? props.modelValue.filter((v) => String(v) !== String(id))
    : [...props.modelValue, id])
}

function toggleExpand(id) {
  if (expandedIds.value.has(id)) expandedIds.value.delete(id)
  else expandedIds.value.add(id)
}

// ---- 失効バインド（幽霊選択）の可視化 ----
// 部署ツリー（findAllForTenant）は status=1 のみ返すので、「バインド済みなのに
// ツリーに存在しない」dept id = 停用 or 削除済み。ツリーに描画されない＝画面では
// 見えないのに保存のたび原様に書き戻される幽霊選択になるため、明示的に列挙して
// 外せるようにする。ツリー取得失敗時（tree 空）は誤判定するので出さない。
const invalidIds = computed(() =>
  props.tree.length ? props.modelValue.filter((id) => !descendantsMap.value.has(String(id))) : []
)

function removeInvalid(ids) {
  const drop = new Set(ids.map(String))
  emit('update:modelValue', props.modelValue.filter((v) => !drop.has(String(v))))
}
</script>

<template>
  <div>
    <!-- 失効バインド（停用/削除済みの部署がまだバインドされている）警告 -->
    <div v-if="invalidIds.length"
         class="mb-2 p-3 rounded-lg border border-amber-500/40 bg-amber-500/10 text-sm space-y-2">
      <div class="flex items-center justify-between gap-2">
        <span class="font-medium text-amber-700 dark:text-amber-400">{{ t('role.edit.invalidDepts.title') }}</span>
        <button v-if="!disabled" type="button"
                class="text-xs px-2 py-1 rounded border border-amber-500/40 text-amber-700 dark:text-amber-400 hover:bg-amber-500/10"
                @click="removeInvalid(invalidIds)">
          {{ t('role.edit.invalidDepts.clear') }}
        </button>
      </div>
      <p class="text-xs text-muted-foreground">{{ t('role.edit.invalidDepts.hint') }}</p>
      <div class="flex flex-wrap gap-1.5">
        <span v-for="id in invalidIds" :key="id"
              class="inline-flex items-center gap-1 px-2 py-0.5 rounded bg-muted font-mono text-xs">
          {{ id }}
          <button v-if="!disabled" type="button" class="text-muted-foreground hover:text-destructive"
                  :title="t('role.edit.invalidDepts.remove')" @click="removeInvalid([id])">
            <X class="size-3" />
          </button>
        </span>
      </div>
    </div>

    <div v-if="flatTree.length" class="space-y-0.5">
      <div
        v-for="d in flatTree"
        :key="d.id"
        :class="[
          'flex items-center gap-2 px-2 py-2 text-sm rounded-md transition',
          isImplied(d.id)
            ? 'bg-primary/5 opacity-60 cursor-not-allowed'
            : isChecked(d.id)
              ? 'bg-primary/10 cursor-pointer'
              : 'hover:bg-muted/40 cursor-pointer'
        ]"
        :style="{ paddingLeft: 8 + d.level * 20 + 'px' }"
        :title="isImplied(d.id) ? t('role.edit.dept.impliedTooltip') : ''"
        @click="toggle(d.id)"
      >
        <button
          v-if="d.children?.length"
          type="button"
          class="size-4 inline-flex items-center justify-center text-muted-foreground hover:text-foreground shrink-0"
          @click.stop="toggleExpand(d.id)"
        >
          <ChevronDown v-if="expandedIds.has(d.id)" class="size-4" />
          <ChevronRight v-else class="size-4" />
        </button>
        <span v-else class="inline-block size-4 shrink-0"></span>
        <Checkbox
          :model-value="isChecked(d.id) || isImplied(d.id)"
          :disabled="disabled || isImplied(d.id)"
          @change="toggle(d.id)"
        />
        <component :is="deptIcon(d.level)" :size="14" class="text-muted-foreground shrink-0" />
        <span class="font-medium truncate min-w-0"
              :class="isChecked(d.id) ? 'text-foreground' : 'text-foreground/90'">
          {{ d.name }}
        </span>
        <span class="text-[11px] text-muted-foreground font-mono px-1.5 py-0.5 rounded bg-muted shrink-0">
          {{ d.code }}
        </span>
        <span v-if="isImplied(d.id) && !isChecked(d.id)"
              class="ml-auto text-[10px] text-muted-foreground italic shrink-0">
          {{ t('role.edit.dept.impliedTag') }}
        </span>
      </div>
    </div>
    <div v-else class="text-sm text-muted-foreground p-6 text-center">
      {{ t('role.edit.message.noDepts') }}
    </div>
  </div>
</template>
