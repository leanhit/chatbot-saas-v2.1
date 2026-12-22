<template>
  <div class="bg-white dark:bg-gray-800 shadow rounded-lg">
    <div class="px-4 py-5 sm:px-6 flex items-center justify-between">
      <div>
        <h3 class="text-lg leading-6 font-medium text-gray-900 dark:text-white">
          {{ $t('penny.connections.otherChannels.title') }}
        </h3>
        <p class="mt-1 text-sm text-gray-500 dark:text-gray-400">
          {{ $t('penny.connections.otherChannels.subtitle') }}
        </p>
      </div>
      <button
        v-if="canManage"
        @click="openCreateModal"
        class="inline-flex items-center px-3 py-2 border border-transparent text-sm font-medium rounded-md text-white bg-blue-600 hover:bg-blue-700 transition-colors"
      >
        <Icon icon="mdi:plus" class="mr-1" />
        {{ $t('penny.connections.otherChannels.addChannel') }}
      </button>
    </div>

    <div class="border-t border-gray-200 dark:border-gray-700">
      <div v-if="loading" class="px-4 py-8 text-center text-gray-500 dark:text-gray-400">
        <Icon icon="mdi:loading" class="inline animate-spin mr-2" />
        {{ $t('penny.connections.loading') }}
      </div>

      <div v-else-if="items.length === 0" class="px-4 py-8 text-center">
        <Icon icon="mdi:link-variant-off" class="h-12 w-12 text-gray-400 mx-auto mb-4" />
        <p class="text-gray-500 dark:text-gray-400">
          {{ $t('penny.connections.otherChannels.empty') }}
        </p>
      </div>

      <div v-else class="divide-y divide-gray-200 dark:divide-gray-700">
        <div
          v-for="item in items"
          :key="item.key"
          class="px-4 py-4 sm:px-6 flex items-center justify-between"
        >
          <div class="flex items-center min-w-0">
            <div class="flex-shrink-0 h-10 w-10">
              <div class="h-10 w-10 rounded-full bg-gray-100 dark:bg-gray-700 flex items-center justify-center">
                <Icon :icon="item.icon" class="h-6 w-6 text-gray-600 dark:text-gray-300" />
              </div>
            </div>
            <div class="ml-4 min-w-0">
              <div class="flex items-center flex-wrap">
                <h4 class="text-base font-medium text-gray-900 dark:text-white truncate">
                  {{ item.title }}
                </h4>
                <span class="ml-2 inline-flex items-center px-2 py-1 text-xs font-medium rounded-full bg-gray-100 text-gray-700 dark:bg-gray-700 dark:text-gray-200">
                  {{ item.channelLabel }}
                </span>
                <span
                  :class="[
                    'ml-2 inline-flex px-2 py-1 text-xs font-semibold rounded-full',
                    item.active
                      ? 'bg-green-100 text-green-800 dark:bg-green-800 dark:text-green-100'
                      : 'bg-red-100 text-red-800 dark:bg-red-800 dark:text-red-100'
                  ]"
                >
                  {{ item.active ? $t('penny.connections.active') : $t('penny.connections.inactive') }}
                </span>
              </div>
              <p class="text-sm text-gray-500 dark:text-gray-400 truncate">
                {{ item.subtitle }}
              </p>
              <div class="flex items-center mt-1 text-sm text-gray-500 dark:text-gray-400">
                <span v-if="item.createdAt">
                  <Icon icon="mdi:calendar" class="h-4 w-4 mr-1 inline" />
                  {{ formatDate(item.createdAt) }}
                </span>
                <span v-if="item.tokenExpiresAt" class="ml-4">
                  <Icon icon="mdi:key-clock" class="h-4 w-4 mr-1 inline" />
                  {{ $t('penny.connections.otherChannels.tokenExpires') }}: {{ formatDate(item.tokenExpiresAt) }}
                </span>
              </div>
            </div>
          </div>

          <div v-if="canManage" class="flex items-center space-x-2 flex-shrink-0">
            <button
              v-if="item.kind === 'web'"
              @click="toggleWebWidget(item)"
              class="text-sm font-medium"
              :class="item.active
                ? 'text-red-600 dark:text-red-400 hover:text-red-700'
                : 'text-green-600 dark:text-green-400 hover:text-green-700'"
            >
              {{ item.active ? $t('penny.connections.disable') : $t('penny.connections.enable') }}
            </button>
            <button
              @click="removeItem(item)"
              class="text-red-600 dark:text-red-400 hover:text-red-700 dark:hover:text-red-300 text-sm font-medium"
            >
              {{ item.kind === 'web' ? $t('penny.connections.delete') : $t('penny.connections.otherChannels.revoke') }}
            </button>
          </div>
        </div>
      </div>
    </div>

    <!-- Create Channel Modal -->
    <div v-if="showCreateModal" class="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center z-50">
      <div class="bg-white dark:bg-gray-800 rounded-xl shadow-2xl p-6 max-w-lg w-full mx-4 max-h-[90vh] overflow-y-auto">
        <h3 class="text-lg font-semibold text-gray-900 dark:text-white mb-4">
          {{ $t('penny.connections.otherChannels.addChannel') }}
        </h3>

        <div class="mb-4">
          <label class="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">
            {{ $t('penny.connections.otherChannels.channelType') }}
          </label>
          <select
            v-model="form.kind"
            class="w-full px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-md bg-white dark:bg-gray-700 text-gray-900 dark:text-white"
          >
            <option
              v-for="opt in channelOptions"
              :key="opt.value"
              :value="opt.value"
              :disabled="!opt.canCreate"
            >
              {{ opt.label }}{{ opt.canCreate ? '' : ` (${$t('penny.connections.connectionLimitReached')})` }}
            </option>
          </select>
        </div>

        <!-- Social account form (Zalo / Instagram) -->
        <template v-if="form.kind !== 'web'">
          <div class="mb-3">
            <label class="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">
              {{ $t('penny.connections.otherChannels.externalAccountId') }}
            </label>
            <input
              v-model="form.externalAccountId"
              type="text"
              class="w-full px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-md bg-white dark:bg-gray-700 text-gray-900 dark:text-white"
              :placeholder="$t('penny.connections.otherChannels.externalAccountIdPlaceholder')"
            />
          </div>
          <div class="mb-3">
            <label class="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">
              {{ $t('penny.connections.otherChannels.accessToken') }} <span class="text-red-500">*</span>
            </label>
            <input
              v-model="form.accessToken"
              type="password"
              class="w-full px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-md bg-white dark:bg-gray-700 text-gray-900 dark:text-white"
            />
          </div>
          <div class="mb-3">
            <label class="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">
              {{ $t('penny.connections.otherChannels.refreshToken') }}
            </label>
            <input
              v-model="form.refreshToken"
              type="password"
              class="w-full px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-md bg-white dark:bg-gray-700 text-gray-900 dark:text-white"
            />
          </div>
          <div class="mb-3">
            <label class="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">
              {{ $t('penny.connections.otherChannels.webhookSecret') }}
            </label>
            <input
              v-model="form.webhookSecret"
              type="password"
              class="w-full px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-md bg-white dark:bg-gray-700 text-gray-900 dark:text-white"
            />
          </div>
          <div class="mb-3">
            <label class="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">
              {{ $t('penny.connections.otherChannels.tokenExpiresAt') }}
            </label>
            <input
              v-model="form.tokenExpiresAt"
              type="datetime-local"
              class="w-full px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-md bg-white dark:bg-gray-700 text-gray-900 dark:text-white"
            />
          </div>
        </template>

        <!-- Web widget form -->
        <template v-else>
          <div class="mb-3">
            <label class="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">
              {{ $t('penny.connections.otherChannels.widgetName') }} <span class="text-red-500">*</span>
            </label>
            <input
              v-model="form.name"
              type="text"
              class="w-full px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-md bg-white dark:bg-gray-700 text-gray-900 dark:text-white"
            />
          </div>
          <div class="mb-3">
            <label class="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">
              {{ $t('penny.connections.otherChannels.allowedDomains') }}
            </label>
            <input
              v-model="form.allowedDomains"
              type="text"
              class="w-full px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-md bg-white dark:bg-gray-700 text-gray-900 dark:text-white"
              placeholder="example.com, *.example.com"
            />
          </div>
          <div class="mb-3">
            <label class="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">
              {{ $t('penny.connections.otherChannels.welcomeMessage') }}
            </label>
            <textarea
              v-model="form.welcomeMessage"
              rows="2"
              class="w-full px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-md bg-white dark:bg-gray-700 text-gray-900 dark:text-white"
            />
          </div>
        </template>

        <div class="flex justify-end space-x-3 mt-6">
          <button
            @click="showCreateModal = false"
            class="px-4 py-2 text-sm font-medium text-gray-700 dark:text-gray-200 bg-white dark:bg-gray-700 border border-gray-300 dark:border-gray-600 rounded-lg hover:bg-gray-50 transition-colors"
          >
            {{ $t('common.cancel') || 'Cancel' }}
          </button>
          <button
            @click="submitForm"
            :disabled="submitting"
            class="px-4 py-2 text-sm font-medium text-white bg-blue-600 rounded-lg hover:bg-blue-700 transition-colors disabled:opacity-50"
          >
            {{ submitting ? $t('common.saving') || 'Saving...' : $t('common.save') || 'Save' }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script>
import { ref, computed, watch } from 'vue'
import { Icon } from '@iconify/vue'
import { useI18n } from 'vue-i18n'
import { channelAccountsApi } from '@/api/channelAccountsApi'
import { tenantApi } from '@/api/tenantApi'
import { formatDate } from '@/utils/dateUtils'
import { useToast } from '@/composables/useToast'

export default {
  name: 'PennyOtherChannels',
  components: { Icon },
  props: {
    bot: { type: Object, default: null },
    canManage: { type: Boolean, default: false }
  },
  emits: ['changed'],
  setup(props, { emit }) {
    const { t } = useI18n()
    const toast = useToast()

    const socialAccounts = ref([])
    const webWidgets = ref([])
    const loading = ref(false)
    const submitting = ref(false)
    const showCreateModal = ref(false)
    const channelLimitInfo = ref(null)

    const channelKeyFor = (kind) => kind === 'web' ? 'WEB' : kind.toUpperCase()

    const channelSlot = (kind) => {
      const key = channelKeyFor(kind)
      return channelLimitInfo.value?.channels?.[key] || null
    }

    const canCreateOn = (kind) => {
      const slot = channelSlot(kind)
      if (!slot || slot.isUnlimited) return true
      return (slot.remainingSlots ?? 0) > 0
    }

    const channelOptions = computed(() => [
      { value: 'zalo', label: 'Zalo', canCreate: canCreateOn('zalo') },
      { value: 'instagram', label: 'Instagram', canCreate: canCreateOn('instagram') },
      { value: 'web', label: t('penny.connections.otherChannels.webWidget'), canCreate: canCreateOn('web') }
    ])

    const fetchChannelLimit = async () => {
      try {
        channelLimitInfo.value = await tenantApi.getChannelLimitInfo()
      } catch (error) {
        console.warn('Failed to load channel limit info:', error)
        channelLimitInfo.value = null
      }
    }

    const emptyForm = () => ({
      kind: 'zalo',
      externalAccountId: '',
      accessToken: '',
      refreshToken: '',
      webhookSecret: '',
      tokenExpiresAt: '',
      name: '',
      allowedDomains: '',
      welcomeMessage: ''
    })
    const form = ref(emptyForm())

    const channelLabel = (channel) => {
      const map = { ZALO: 'Zalo', INSTAGRAM: 'Instagram', WEB: 'Web' }
      return map[channel] || channel
    }

    const items = computed(() => {
      const social = socialAccounts.value.map(acc => ({
        key: `social-${acc.id}`,
        kind: 'social',
        raw: acc,
        title: acc.externalAccountId,
        subtitle: acc.botId ? `Bot: ${acc.botId}` : '',
        channelLabel: channelLabel(acc.channel),
        icon: acc.channel === 'ZALO' ? 'mdi:message-text' : 'mdi:instagram',
        active: acc.active && !acc.revokedAt,
        createdAt: acc.createdAt,
        tokenExpiresAt: acc.tokenExpiresAt
      }))
      const widgets = webWidgets.value.map(w => ({
        key: `web-${w.id}`,
        kind: 'web',
        raw: w,
        title: w.name,
        subtitle: w.publicKey || '',
        channelLabel: 'Web',
        icon: 'mdi:web',
        active: Boolean(w.isEnabled),
        createdAt: w.createdAt,
        tokenExpiresAt: null
      }))
      return [...social, ...widgets]
    })

    const fetchAll = async () => {
      loading.value = true
      try {
        const [socialRes, widgetRes] = await Promise.all([
          channelAccountsApi.listSocialAccounts(),
          channelAccountsApi.listWebWidgets()
        ])
        socialAccounts.value = socialRes.data || []
        webWidgets.value = widgetRes.data || []
      } catch (error) {
        console.error('Failed to load channel accounts:', error)
      } finally {
        loading.value = false
      }
    }

    const openCreateModal = () => {
      form.value = emptyForm()
      if (!canCreateOn(form.value.kind)) {
        const firstAvailable = channelOptions.value.find(o => o.canCreate)
        if (firstAvailable) form.value.kind = firstAvailable.value
      }
      showCreateModal.value = true
    }

    const submitForm = async () => {
      submitting.value = true
      try {
        if (form.value.kind === 'web') {
          if (!form.value.name?.trim()) {
            toast.warning(t('penny.connections.otherChannels.widgetNameRequired'))
            return
          }
          await channelAccountsApi.createWebWidget({
            name: form.value.name.trim(),
            botId: props.bot?.id || props.bot?.botId || null,
            allowedDomains: form.value.allowedDomains || null,
            welcomeMessage: form.value.welcomeMessage || null
          })
        } else {
          if (!form.value.externalAccountId?.trim() || !form.value.accessToken?.trim()) {
            toast.warning(t('penny.connections.otherChannels.requiredFields'))
            return
          }
          await channelAccountsApi.createSocialAccount({
            channel: form.value.kind.toUpperCase(),
            externalAccountId: form.value.externalAccountId.trim(),
            botId: props.bot?.id || null,
            accessToken: form.value.accessToken,
            refreshToken: form.value.refreshToken || null,
            webhookSecret: form.value.webhookSecret || null,
            tokenExpiresAt: form.value.tokenExpiresAt
              ? new Date(form.value.tokenExpiresAt).toISOString()
              : null
          })
        }
        toast.success(t('penny.connections.otherChannels.createSuccess'))
        showCreateModal.value = false
        await fetchAll()
        fetchChannelLimit()
        emit('changed')
      } catch (error) {
        toast.error(error, t('penny.connections.otherChannels.createFailed'))
      } finally {
        submitting.value = false
      }
    }

    const toggleWebWidget = async (item) => {
      try {
        await channelAccountsApi.toggleWebWidget(item.raw.id)
        await fetchAll()
        emit('changed')
      } catch (error) {
        toast.error(error, t('penny.connections.otherChannels.actionFailed'))
      }
    }

    const removeItem = async (item) => {
      try {
        if (item.kind === 'web') {
          await channelAccountsApi.deleteWebWidget(item.raw.id)
        } else {
          await channelAccountsApi.revokeSocialAccount(item.raw.id)
        }
        toast.success(t('penny.connections.otherChannels.actionSuccess'))
        await fetchAll()
        fetchChannelLimit()
        emit('changed')
      } catch (error) {
        toast.error(error, t('penny.connections.otherChannels.actionFailed'))
      }
    }

    watch(() => props.bot?.id, () => { fetchAll(); fetchChannelLimit() }, { immediate: true })

    return {
      items,
      loading,
      submitting,
      showCreateModal,
      form,
      channelOptions,
      openCreateModal,
      submitForm,
      toggleWebWidget,
      removeItem,
      formatDate
    }
  }
}
</script>
