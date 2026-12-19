<template>
  <div class="p-6">
    <div class="flex items-center justify-between mb-6">
      <div>
        <h1 class="text-2xl font-bold text-gray-900 dark:text-white">Instagram & Zalo Accounts</h1>
        <p class="text-sm text-gray-500 mt-1">Credential foundation — provider adapter will be enabled after official credentials are available.</p>
      </div>
      <button v-if="canManage" @click="showCreate = true"
        class="px-4 py-2 bg-primary text-white rounded-md text-sm">Add account</button>
    </div>

    <div v-if="loading" class="text-center py-10 text-gray-400">Loading...</div>
    <div v-else-if="accounts.length === 0" class="bg-white dark:bg-gray-800 rounded-lg border dark:border-gray-700 p-8 text-center text-gray-400">
      No social channel accounts configured.
    </div>
    <div v-else class="space-y-3">
      <div v-for="account in accounts" :key="account.id"
        class="bg-white dark:bg-gray-800 rounded-lg border dark:border-gray-700 p-4 flex items-center justify-between gap-4">
        <div>
          <div class="flex items-center gap-2">
            <span class="font-semibold text-gray-900 dark:text-white">{{ account.channel }}</span>
            <span class="text-xs px-2 py-0.5 rounded" :class="account.active ? 'bg-green-100 text-green-700' : 'bg-gray-100 text-gray-600'">
              {{ account.active ? 'Active' : 'Revoked' }}
            </span>
          </div>
          <p class="text-sm text-gray-500 mt-1">{{ account.externalAccountId }}</p>
          <p class="text-xs text-gray-400 mt-1">
            Access {{ account.accessTokenConfigured ? 'configured' : 'missing' }}
            · Refresh {{ account.refreshTokenConfigured ? 'configured' : 'missing' }}
            · Webhook {{ account.webhookSecretConfigured ? 'configured' : 'missing' }}
          </p>
        </div>
        <div v-if="canManage" class="flex gap-2">
          <button @click="openRotate(account)" class="px-3 py-1.5 border rounded text-sm">Rotate</button>
          <button @click="revoke(account)" :disabled="!account.active"
            class="px-3 py-1.5 border border-red-300 text-red-600 rounded text-sm disabled:opacity-50">Revoke</button>
        </div>
      </div>
    </div>

    <div v-if="showCreate" class="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
      <div class="bg-white dark:bg-gray-800 rounded-lg w-full max-w-lg p-5">
        <h2 class="text-lg font-semibold mb-4">Add social account</h2>
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <select v-model="form.channel" class="border rounded px-3 py-2 dark:bg-gray-700">
            <option value="INSTAGRAM">Instagram</option>
            <option value="ZALO">Zalo</option>
          </select>
          <input v-model="form.externalAccountId" class="border rounded px-3 py-2 dark:bg-gray-700" placeholder="External account ID" />
          <input v-model="form.botId" class="border rounded px-3 py-2 dark:bg-gray-700 sm:col-span-2" placeholder="Penny bot ID (optional)" />
          <input v-model="form.accessToken" type="password" class="border rounded px-3 py-2 dark:bg-gray-700 sm:col-span-2" placeholder="Access token" />
          <input v-model="form.refreshToken" type="password" class="border rounded px-3 py-2 dark:bg-gray-700 sm:col-span-2" placeholder="Refresh token (optional)" />
          <input v-model="form.webhookSecret" type="password" class="border rounded px-3 py-2 dark:bg-gray-700 sm:col-span-2" placeholder="Webhook secret (optional)" />
        </div>
        <div class="flex justify-end gap-2 mt-5">
          <button @click="closeModal" class="px-4 py-2 border rounded">Cancel</button>
          <button @click="create" :disabled="saving" class="px-4 py-2 bg-primary text-white rounded disabled:opacity-50">Save</button>
        </div>
      </div>
    </div>

    <div v-if="rotateAccount" class="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
      <div class="bg-white dark:bg-gray-800 rounded-lg w-full max-w-lg p-5">
        <h2 class="text-lg font-semibold mb-4">Rotate credentials</h2>
        <div class="space-y-3">
          <input v-model="rotateForm.accessToken" type="password" class="w-full border rounded px-3 py-2 dark:bg-gray-700" placeholder="New access token" />
          <input v-model="rotateForm.refreshToken" type="password" class="w-full border rounded px-3 py-2 dark:bg-gray-700" placeholder="New refresh token (optional)" />
          <input v-model="rotateForm.webhookSecret" type="password" class="w-full border rounded px-3 py-2 dark:bg-gray-700" placeholder="New webhook secret (optional)" />
        </div>
        <div class="flex justify-end gap-2 mt-5">
          <button @click="rotateAccount = null" class="px-4 py-2 border rounded">Cancel</button>
          <button @click="rotate" :disabled="saving" class="px-4 py-2 bg-primary text-white rounded disabled:opacity-50">Rotate</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { pennyApi } from '@/api/pennyApi'
import { useGatewayTenantStore } from '@/stores/tenant/gateway/myTenantStore'
import { useToast } from '@/composables/useToast'

const tenantStore = useGatewayTenantStore()
const toast = useToast()
const canManage = computed(() => ['OWNER', 'EDITOR'].includes(tenantStore.currentTenant?.role))
const accounts = ref([])
const loading = ref(false)
const saving = ref(false)
const showCreate = ref(false)
const rotateAccount = ref(null)
const form = reactive({ channel: 'INSTAGRAM', externalAccountId: '', botId: '', accessToken: '', refreshToken: '', webhookSecret: '' })
const rotateForm = reactive({ accessToken: '', refreshToken: '', webhookSecret: '' })

async function load() {
  loading.value = true
  try {
    const res = await pennyApi.listSocialAccounts()
    accounts.value = res.data?.data ?? res.data ?? []
  } catch (e) {
    toast.error(e?.response?.data?.message || 'Could not load social accounts')
  } finally {
    loading.value = false
  }
}

async function create() {
  if (!form.externalAccountId || !form.accessToken) {
    toast.error('Channel, account ID and access token are required')
    return
  }
  saving.value = true
  try {
    await pennyApi.createSocialAccount({
      ...form,
      botId: form.botId || null,
      refreshToken: form.refreshToken || null,
      webhookSecret: form.webhookSecret || null
    })
    closeModal()
    await load()
  } catch (e) {
    toast.error(e?.response?.data?.message || 'Could not create account')
  } finally {
    saving.value = false
  }
}

function closeModal() {
  showCreate.value = false
  Object.assign(form, { channel: 'INSTAGRAM', externalAccountId: '', botId: '', accessToken: '', refreshToken: '', webhookSecret: '' })
}

function openRotate(account) {
  rotateAccount.value = account
  Object.assign(rotateForm, { accessToken: '', refreshToken: '', webhookSecret: '' })
}

async function rotate() {
  if (!rotateForm.accessToken) {
    toast.error('New access token is required')
    return
  }
  saving.value = true
  try {
    await pennyApi.rotateSocialAccount(rotateAccount.value.id, {
      ...rotateForm,
      refreshToken: rotateForm.refreshToken || null,
      webhookSecret: rotateForm.webhookSecret || null
    })
    rotateAccount.value = null
    await load()
  } catch (e) {
    toast.error(e?.response?.data?.message || 'Could not rotate credentials')
  } finally {
    saving.value = false
  }
}

async function revoke(account) {
  if (!confirm(`Revoke ${account.channel} account ${account.externalAccountId}?`)) return
  try {
    await pennyApi.revokeSocialAccount(account.id)
    await load()
  } catch (e) {
    toast.error(e?.response?.data?.message || 'Could not revoke account')
  }
}

onMounted(load)
</script>
