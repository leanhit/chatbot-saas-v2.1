<template>
  <div class="p-6">
    <div class="mb-6 flex items-center">
      <Icon icon="mdi:bank" class="mr-3 text-2xl text-blue-600 dark:text-blue-400" />
      <h1 class="text-2xl font-bold text-gray-800 dark:text-white">
        {{ $t('admin.bank.title') }}
      </h1>
    </div>

    <p class="mb-6 text-sm text-gray-600 dark:text-gray-400">
      {{ $t('admin.bank.configDescription') }}
    </p>

    <div v-if="loading" class="py-8 text-center">
      <Icon icon="eos-icons:loading" class="mb-4 animate-spin text-4xl text-blue-600 dark:text-blue-400" />
      <p class="text-gray-600 dark:text-gray-400">{{ $t('admin.bank.loading') }}</p>
    </div>

    <div v-else-if="loadError" class="rounded-lg border border-red-200 bg-red-50 p-6 dark:border-red-800 dark:bg-red-900/20">
      <p class="mb-4 text-red-700 dark:text-red-300">{{ $t('admin.bank.loadFailed') }}</p>
      <button
        type="button"
        class="rounded bg-blue-600 px-4 py-2 text-white hover:bg-blue-700"
        @click="loadBankInfo"
      >
        {{ $t('admin.bank.retry') }}
      </button>
    </div>

    <section v-else class="rounded-lg bg-white p-6 shadow dark:bg-gray-900">
      <h2 class="mb-4 text-lg font-semibold text-gray-800 dark:text-white">
        {{ $t('admin.bank.bankAccountInfoTitle') }}
      </h2>
      <dl class="divide-y divide-gray-200 dark:divide-gray-700">
        <div
          v-for="field in bankFields"
          :key="field.key"
          class="grid grid-cols-1 gap-1 py-4 sm:grid-cols-3"
        >
          <dt class="text-sm text-gray-600 dark:text-gray-400">{{ $t(field.label) }}</dt>
          <dd class="font-medium text-gray-900 dark:text-white sm:col-span-2">
            {{ bankInfo[field.key] || '-' }}
          </dd>
        </div>
      </dl>
    </section>
  </div>
</template>

<script>
import { Icon } from '@iconify/vue'
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import paymentAPI from '@/api/paymentApi'
import { useToast } from '@/composables/useToast'

export default {
  name: 'BankAccountManagement',
  components: { Icon },
  setup() {
    const { t } = useI18n()
    const toast = useToast()
    const loading = ref(false)
    const loadError = ref(false)
    const bankInfo = ref({})
    const bankFields = [
      { key: 'bankName', label: 'admin.bank.bankName' },
      { key: 'accountNumber', label: 'admin.bank.accountNumber' },
      { key: 'accountName', label: 'admin.bank.accountName' },
      { key: 'branch', label: 'admin.bank.branch' }
    ]

    const loadBankInfo = async () => {
      loading.value = true
      loadError.value = false
      try {
        const response = await paymentAPI.getBankInfo()
        bankInfo.value = response.data
      } catch (error) {
        loadError.value = true
        toast.error(error, t('admin.bank.loadFailed'))
      } finally {
        loading.value = false
      }
    }

    onMounted(loadBankInfo)

    return { loading, loadError, bankInfo, bankFields, loadBankInfo }
  }
}
</script>
