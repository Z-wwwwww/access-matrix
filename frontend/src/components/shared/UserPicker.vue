<script setup>
import { ref, watch, onMounted, onBeforeUnmount } from 'vue'
import Select from '@/components/ui/Select.vue'
import { getUserListApi, getUserApi } from '@/services/user'

defineOptions({ name: 'UserPicker' })

/**
 * Generic active-user dropdown.
 *
 * Backend: paginated /admin/user/list (returns { records, total }), at most 500
 * records per request (PaginationInnerInterceptor). The first page is loaded up
 * front; what the user types is also searched on the server, and the selected
 * user is fetched by id when no page contained them. Every answer only ADDS to
 * `options` and Select filters them by the typed text, so a late one is harmless.
 *
 * NOTE: The legacy PMS UserPicker also took a `companyId` prop that filtered
 * by company. In access-matrix tenancy is enforced at the request layer
 * (X-Tenant-Id header / JWT tid claim) and the backend list endpoint already
 * scopes to the current tenant, so no equivalent prop is exposed here.
 */
const props = defineProps({
  modelValue: {
    type: [String, Number],
    default: ''
  },
  placeholder: {
    type: String,
    default: ''
  },
  disabled: {
    type: Boolean,
    default: false
  },
  error: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits(['update:modelValue', 'change'])

const options = ref([])

function addOptions(users) {
  const known = new Set(options.value.map((o) => o.value))
  options.value.push(...users.filter((u) => !known.has(u.id)).map((u) => ({
    value: u.id,
    label: u.displayName ? `${u.displayName} (${u.username})` : u.username
  })))
}

async function loadPage(keyword) {
  try {
    const res = await getUserListApi({ page: 1, size: 500, keyword })
    if (res.data.code === 0) addOptions(res.data.data?.records || [])
  } catch (e) {
    console.error('ユーザーリスト取得失敗:', e)
  }
}

async function loadSelected() {
  const id = props.modelValue
  if (!id || options.value.some((o) => o.value === id)) return
  try {
    const res = await getUserApi(id)
    if (res.data.code === 0) addOptions([res.data.data])
  } catch (e) {
    console.error('ユーザー取得失敗:', e)
  }
}

onMounted(async () => {
  await loadPage()
  loadSelected()
})
watch(() => props.modelValue, loadSelected)

let searchTimer = null
function onSearch(text) {
  clearTimeout(searchTimer)
  const keyword = text.trim()
  if (keyword) searchTimer = setTimeout(() => loadPage(keyword), 250)
}
onBeforeUnmount(() => clearTimeout(searchTimer))

function onChange(val) {
  emit('update:modelValue', val)
  const opt = options.value.find((o) => String(o.value) === String(val))
  emit('change', opt || { value: val, label: '' })
}
</script>

<template>
  <Select
    :model-value="modelValue"
    :options="options"
    :placeholder="placeholder"
    :disabled="disabled"
    :error="error"
    :searchable="true"
    clearable
    @update:model-value="onChange"
    @search="onSearch"
  />
</template>
