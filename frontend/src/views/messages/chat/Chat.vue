<template>
  <div class="messages-page p-4">
    <!-- Header -->
    <div class="mb-6">
      <div class="flex justify-between items-center">
        <div>
          <p class="uppercase text-xs text-gray-700 dark:text-gray-300 font-semibold">{{ $t('messages.overview') }}</p>
          <h1 class="text-2xl text-gray-900 dark:text-gray-200 font-medium">
            {{ $t('messages.title') }}
          </h1>
        </div>
        <div class="flex gap-2">
          <button
            @click="refreshConversations"
            :disabled="loading"
            class="bg-white dark:bg-gray-800 hover:border-gray-200 dark:hover:bg-gray-700 dark:text-white dark:border-gray-700 border rounded py-2 px-5 flex items-center gap-2"
          >
            <Icon v-if="loading" icon="mdi:loading" class="animate-spin" />
            <Icon v-else icon="mdi:refresh" />
            {{ $t('common.refresh') }}
          </button>
          <button
            @click="showSearchModal = true"
            class="bg-primary border flex gap-2 text-white hover:bg-primary/80 dark:border-gray-700 rounded py-3 px-5"
          >
            <Icon icon="mdi:magnify" />
            {{ $t('common.search') }}
          </button>
        </div>
      </div>
    </div>

    <!-- Main Content -->
    <div class="flex gap-4" style="min-height: 600px;">
      <!-- Conversations List -->
      <div class="w-full lg:w-1/3 bg-white dark:bg-gray-800 rounded-lg border dark:border-gray-700">
        <div class="p-4 border-b dark:border-gray-700">
          <div class="flex items-center justify-between mb-4">
            <h2 class="text-lg font-semibold text-gray-900 dark:text-gray-200">{{ $t('messages.conversations') }}</h2>
            <div class="flex flex-wrap items-center justify-end gap-2">
              <!-- SLA Metrics Button -->
              <button
                @click="showSLAMetrics = true"
                class="text-sm border rounded px-2 py-1 dark:bg-gray-700 dark:border-gray-600 dark:text-white hover:bg-gray-100 dark:hover:bg-gray-600 flex items-center gap-1"
              >
                <Icon icon="mdi:chart-line" />
                SLA Metrics
              </button>
              <!-- Inbox Type Filter -->
              <select v-model="inboxType" @change="applyInboxFilters"
                class="text-sm border rounded px-2 py-1 dark:bg-gray-700 dark:border-gray-600 dark:text-white">
                <option value="all">{{ $t('messages.filters.allInboxes') }}</option>
                <option value="bot">{{ $t('messages.filters.botInbox') }}</option>
                <option value="agent">{{ $t('messages.filters.agentInbox') }}</option>
              </select>
              <!-- Filter Controls -->
              <select v-model="filterBot"
                class="text-sm border rounded px-2 py-1 dark:bg-gray-700 dark:border-gray-600 dark:text-white">
                <option value="all">{{ $t('messages.allBots') }}</option>
                <option v-for="bot in pennyBotStore.activeBots" :key="bot.id" :value="bot.id">
                  {{ bot.name || bot.botName || `Bot ${bot.id}` }}
                </option>
              </select>
              <select v-model="filterConnection"
                class="text-sm border rounded px-2 py-1 dark:bg-gray-700 dark:border-gray-600 dark:text-white">
                <option value="all">{{ $t('messages.allConnections') }}</option>
                <option v-for="connection in pennyConnectionStore.activeConnections" :key="connection.id" :value="connection.id">
                  {{ connection.name || connection.connectionName || `${connection.connectionType} - ${connection.id}` }}
                </option>
              </select>
              <select v-model="filterStatus" @change="applyInboxFilters"
                class="text-sm border rounded px-2 py-1 dark:bg-gray-700 dark:border-gray-600 dark:text-white">
                <option value="all">{{ $t('messages.filters.allStatuses') }}</option>
                <option value="OPEN">{{ $t('messages.filters.open') }}</option>
                <option value="QUEUED">{{ $t('messages.filters.queued') }}</option>
                <option value="ACTIVE_AGENT">{{ $t('messages.filters.activeAgent') }}</option>
                <option value="CLOSED">{{ $t('messages.filters.closed') }}</option>
              </select>
              <select v-model="filterAssignee" @change="applyInboxFilters"
                class="text-sm border rounded px-2 py-1 dark:bg-gray-700 dark:border-gray-600 dark:text-white">
                <option value="all">{{ $t('messages.filters.allAssignees') }}</option>
                <option value="unassigned">{{ $t('messages.filters.unassigned') }}</option>
                <option v-for="agent in agents" :key="agent.id" :value="String(agent.id)">
                  {{ agent.name || agent.fullName || agent.email }}
                </option>
              </select>
              <select v-model="filterUnread" @change="applyInboxFilters"
                class="text-sm border rounded px-2 py-1 dark:bg-gray-700 dark:border-gray-600 dark:text-white">
                <option value="all">{{ $t('messages.filters.allReadStates') }}</option>
                <option value="unread">{{ $t('messages.filters.unread') }}</option>
                <option value="read">{{ $t('messages.filters.read') }}</option>
              </select>
              <select v-model="filterSla" @change="applyInboxFilters"
                class="text-sm border rounded px-2 py-1 dark:bg-gray-700 dark:border-gray-600 dark:text-white">
                <option value="all">{{ $t('messages.filters.allSlaStates') }}</option>
                <option value="breached">{{ $t('messages.filters.slaBreached') }}</option>
                <option value="compliant">{{ $t('messages.filters.slaCompliant') }}</option>
              </select>
              <select v-model="filterConnectionStatus" @change="applyInboxFilters"
                class="text-sm border rounded px-2 py-1 dark:bg-gray-700 dark:border-gray-600 dark:text-white">
                <option value="all">{{ $t('messages.filters.allChannelStatuses') }}</option>
                <option value="ACTIVE">{{ $t('messages.filters.channelActive') }}</option>
                <option value="INACTIVE">{{ $t('messages.filters.channelInactive') }}</option>
                <option value="DELETED">{{ $t('messages.filters.channelDeleted') }}</option>
              </select>
            </div>
          </div>
          
          <!-- Selection Controls -->
          <div v-if="conversations.length > 0" class="flex items-center justify-between">
            <!-- Select All -->
            <div class="flex items-center gap-2">
              <input
                type="checkbox"
                :checked="allSelected"
                @change="toggleSelectAll"
                class="rounded border-gray-300 text-blue-600 focus:ring-blue-500"
              />
              <label 
                @click="toggleSelectAll"
                class="text-sm text-gray-600 dark:text-gray-400 cursor-pointer hover:text-gray-800 dark:hover:text-gray-200"
              >
                select all
              </label>
            </div>
            
            <!-- Delete with Count -->
            <div v-if="selectedConversations.size > 0" class="flex items-center gap-2">
              <button
                @click="deleteSelectedConversations"
                class="text-sm bg-red-600 hover:bg-red-700 text-white px-3 py-1 rounded flex items-center gap-1"
              >
                <Icon icon="mdi:delete" />
                delete
              </button>
              <span class="text-sm text-gray-600 dark:text-gray-400">
                - {{ selectedConversations.size }} conversations selected
              </span>
            </div>
          </div>
        </div>
        
        <!-- Conversations List -->
        <div class="overflow-y-auto" style="max-height: 600px;">
          <div v-if="loadingConversations" class="p-8 text-center">
            <Icon icon="mdi:loading" class="animate-spin text-2xl text-gray-400" />
            <p class="mt-2 text-gray-500">{{ $t('messages.loadingConversations') }}</p>
          </div>
          
          <div v-else-if="conversations.length === 0" class="p-8 text-center">
            <Icon icon="mdi:chat-off" class="text-4xl text-gray-300" />
            <p class="mt-2 text-gray-500">{{ $t('messages.noConversationsFound') }}</p>
          </div>
          
          <div v-else>
            <ConversationItem
              v-for="conversation in conversations"
              :key="conversation.id"
              :conversation="conversation"
              :is-selected="selectedConversation?.id === conversation.id"
              :is-selected-for-deletion="isConversationSelected(conversation.id)"
              @select="selectConversation(conversation)"
              @toggle-select="toggleConversationSelection(conversation.id)"
            />
          </div>
          
          <!-- Pagination -->
          <div v-if="totalPages > 1" class="p-4 border-t dark:border-gray-700 bg-gray-50 dark:bg-gray-700">
            <div class="flex items-center justify-between">
              <div class="text-sm text-gray-600 dark:text-gray-400">
                Showing {{ conversations.length }} of {{ totalElements }} conversations
              </div>
              <div class="flex items-center gap-2">
                <!-- First Page -->
                <button
                  @click="firstPage"
                  :disabled="currentPage === 0"
                  class="p-1 rounded hover:bg-gray-200 dark:hover:bg-gray-600 disabled:opacity-50 disabled:cursor-not-allowed"
                  title="First page"
                >
                  <Icon icon="mdi:page-first" class="text-gray-600 dark:text-gray-400" />
                </button>
                
                <!-- Previous Page -->
                <button
                  @click="prevPage"
                  :disabled="currentPage === 0"
                  class="p-1 rounded hover:bg-gray-200 dark:hover:bg-gray-600 disabled:opacity-50 disabled:cursor-not-allowed"
                  title="Previous page"
                >
                  <Icon icon="mdi:chevron-left" class="text-gray-600 dark:text-gray-400" />
                </button>
                
                <!-- Page Info -->
                <span class="text-sm text-gray-600 dark:text-gray-400 px-2">
                  Page {{ currentPage + 1 }} of {{ totalPages }}
                </span>
                
                <!-- Next Page -->
                <button
                  @click="nextPage"
                  :disabled="currentPage >= totalPages - 1"
                  class="p-1 rounded hover:bg-gray-200 dark:hover:bg-gray-600 disabled:opacity-50 disabled:cursor-not-allowed"
                  title="Next page"
                >
                  <Icon icon="mdi:chevron-right" class="text-gray-600 dark:text-gray-400" />
                </button>
                
                <!-- Last Page -->
                <button
                  @click="lastPage"
                  :disabled="currentPage >= totalPages - 1"
                  class="p-1 rounded hover:bg-gray-200 dark:hover:bg-gray-600 disabled:opacity-50 disabled:cursor-not-allowed"
                  title="Last page"
                >
                  <Icon icon="mdi:page-last" class="text-gray-600 dark:text-gray-400" />
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- Chat Area -->
      <div class="flex-1 bg-white dark:bg-gray-800 rounded-lg border dark:border-gray-700 flex" style="min-height: 600px;">
        <div v-if="!selectedConversation" class="h-full flex-1 flex items-center justify-center">
          <div class="text-center">
            <Icon icon="mdi:chat" class="text-6xl text-gray-300" />
            <p class="mt-4 text-gray-500">Select a conversation to start messaging</p>
          </div>
        </div>
        
        <div v-else class="h-full flex-1 flex flex-col min-w-0">
          <!-- Chat Header -->
          <div class="p-4 border-b dark:border-gray-700 flex items-center justify-between">
            <div class="flex items-center gap-3">
              <!-- User Avatar -->
              <div class="flex-shrink-0">
                <img 
                  v-if="selectedConversation.userAvatar"
                  :src="selectedConversation.userAvatar" 
                  :alt="selectedConversation.userName || selectedConversation.externalUserId"
                  class="w-12 h-12 rounded-full object-cover"
                  @error="handleImageError"
                />
                <div 
                  v-else
                  class="w-12 h-12 rounded-full bg-gray-300 dark:bg-gray-600 flex items-center justify-center"
                >
                  <Icon icon="mdi:account" class="text-gray-600 dark:text-gray-300 text-2xl" />
                </div>
              </div>
              
              <div>
                <h3 class="font-semibold text-gray-900 dark:text-gray-200">
                  {{ selectedConversation.userName || selectedConversation.externalUserId || 'Unknown User' }}
                </h3>
                <p class="text-sm text-gray-500">
                  {{ selectedConversation.channel }} • {{ getRelativeTime(selectedConversation.lastMessageAt) }}
                </p>
              </div>
            </div>
            
            <div class="flex items-center gap-2">
              <button
                @click="showAiPanel = !showAiPanel"
                :class="showAiPanel ? 'bg-purple-600 text-white' : 'bg-gray-100 text-gray-700 dark:bg-gray-700 dark:text-gray-200'"
                class="px-3 py-2 rounded-lg flex items-center gap-1 text-sm hover:opacity-90"
                title="AI Assistant"
              >
                <Icon icon="mdi:robot-outline" />
                AI
              </button>
              <span v-if="selectedConversation.isTakenOver" 
                class="bg-green-100 text-green-800 text-sm px-3 py-1 rounded-full">
                <Icon icon="mdi:hand-right" class="inline mr-1" />
                You are in control
              </span>
              
              <!-- Agent Assignment Dropdown (for Admin/Owner) -->
              <div v-if="isAdminOrOwner" class="flex items-center gap-2">
                <select
                  v-model="selectedAgentId"
                  @change="assignToAgent"
                  :disabled="assigningAgent || loadingAgents"
                  class="text-sm border rounded px-2 py-1 dark:bg-gray-700 dark:border-gray-600 dark:text-white disabled:opacity-50"
                >
                  <option value="">Assign to Agent...</option>
                  <option v-if="loadingAgents" value="" disabled>Loading agents...</option>
                  <option v-for="agent in agents" :key="agent.id" :value="agent.id">
                    {{ agent.name || agent.fullName || agent.email }} 
                    <span v-if="agent.currentLoad !== undefined">({{ agent.currentLoad }}/{{ agent.maxConcurrentConversations || 5 }})</span>
                  </option>
                </select>
              </div>
              
              <button
                v-if="!selectedConversation.isTakenOver"
                @click="takeOverConversation"
                :disabled="takingOver"
                class="bg-blue-600 hover:bg-blue-700 text-white px-4 py-2 rounded-lg flex items-center gap-2 disabled:opacity-50"
              >
                <Icon v-if="takingOver" icon="mdi:loading" class="animate-spin" />
                <Icon v-else icon="mdi:hand-right" />
                Take Over
              </button>
              
              <button
                v-else
                @click="releaseConversation"
                :disabled="releasing"
                class="bg-gray-600 hover:bg-gray-700 text-white px-4 py-2 rounded-lg flex items-center gap-2 disabled:opacity-50"
              >
                <Icon v-if="releasing" icon="mdi:loading" class="animate-spin" />
                <Icon v-else icon="mdi:hand-left" />
                Release
              </button>
            </div>
          </div>
          
          <!-- Messages Area -->
          <div ref="messagesContainer" @scroll="handleScroll" class="messages-area flex-1 overflow-y-auto p-4 bg-white dark:bg-gray-800 flex flex-col">
            <!-- Loading Older Messages Indicator -->
            <div v-if="loadingOlderMessages" class="text-center py-2 flex-shrink-0">
              <Icon icon="mdi:loading" class="animate-spin text-lg text-gray-400" />
            </div>
            
            <!-- Real-time Message Indicator -->
            <RealTimeMessageIndicator
              v-if="selectedConversation"
              :conversation-id="String(selectedConversation.id)"
            />
            
            <div v-if="loadingMessages" class="text-center py-8">
              <Icon icon="mdi:loading" class="animate-spin text-2xl text-gray-400" />
              <p class="mt-2 text-gray-500">Loading messages...</p>
            </div>
            
            <div v-else-if="messages.length === 0" class="text-center py-8">
              <Icon icon="mdi:message-text" class="text-4xl text-gray-300" />
              <p class="mt-2 text-gray-500">No messages in this conversation</p>
            </div>
            
            <div v-else class="flex-1 flex flex-col justify-end">
              <!-- Render all messages with RealTimeMessageBubble for consistency -->
              <RealTimeMessageBubble
                v-for="message in sortedMessages"
                :key="message.id || `${message.timestamp}-${message.content}`"
                :message="message"
              />
            </div>
          </div>
          
          <!-- Message Input -->
          <div v-if="selectedConversation.isTakenOver" class="p-4 border-t dark:border-gray-700">
            <!-- Deleted channel read-only notice -->
            <div v-if="isSelectedChannelDeleted" class="mb-3 p-2 bg-red-50 dark:bg-red-900/20 border border-red-200 dark:border-red-800 rounded-lg">
              <p class="text-sm text-red-800 dark:text-red-200 flex items-center gap-2">
                <Icon icon="mdi:link-off" class="text-red-600 dark:text-red-400" />
                <span>{{ $t('messages.channelDeletedReadOnly') }}</span>
              </p>
            </div>
            <!-- WebSocket Connection Warning -->
            <div v-if="connectionStatus !== 'connected'" class="mb-3 p-2 bg-yellow-50 dark:bg-yellow-900/20 border border-yellow-200 dark:border-yellow-800 rounded-lg">
              <p class="text-sm text-yellow-800 dark:text-yellow-200 flex items-center gap-2">
                <Icon icon="mdi:wifi-off" class="text-yellow-600 dark:text-yellow-400" />
                <span>
                  {{ connectionStatus === 'connecting' ? 'Connecting to real-time service...' : 'Real-time connection lost. Messages may not be delivered.' }}
                </span>
              </p>
            </div>
            
            <!-- Quick reply picker -->
            <div v-if="qrOpen" class="mb-2 border border-gray-200 dark:border-gray-600 rounded-lg bg-white dark:bg-gray-800 shadow-sm">
              <div class="p-2 border-b dark:border-gray-600">
                <input
                  v-model="qrQuery"
                  @input="onQrQueryInput"
                  type="text"
                  placeholder="Tìm quick reply..."
                  class="w-full px-2 py-1 text-sm border border-gray-300 dark:border-gray-600 rounded dark:bg-gray-700 dark:text-white"
                />
              </div>
              <div class="max-h-48 overflow-y-auto">
                <div v-if="qrLoading" class="p-3 text-center text-sm text-gray-400">
                  <Icon icon="mdi:loading" class="animate-spin inline mr-1" /> Đang tải...
                </div>
                <div v-else-if="qrItems.length === 0" class="p-3 text-center text-sm text-gray-400">
                  Không có quick reply nào
                </div>
                <button
                  v-for="item in qrItems"
                  :key="item.templateId"
                  @click="insertQuickReply(item)"
                  class="w-full text-left px-3 py-2 hover:bg-gray-50 dark:hover:bg-gray-700 border-b dark:border-gray-700 last:border-b-0"
                >
                  <div class="flex items-center gap-2">
                    <span class="text-sm font-medium text-gray-900 dark:text-white">{{ item.name }}</span>
                    <span v-if="item.shortcut" class="text-[10px] px-1.5 py-0.5 bg-blue-100 text-blue-700 dark:bg-blue-900/40 dark:text-blue-300 rounded">{{ item.shortcut }}</span>
                    <span v-if="item.category" class="text-[10px] px-1.5 py-0.5 bg-gray-100 text-gray-600 dark:bg-gray-700 dark:text-gray-300 rounded">{{ item.category }}</span>
                  </div>
                  <p class="text-xs text-gray-500 dark:text-gray-400 truncate mt-0.5">{{ item.templateText }}</p>
                </button>
              </div>
            </div>

            <div class="flex items-center gap-2">
              <button
                @click="toggleQuickReplies"
                :title="qrOpen ? 'Đóng quick reply' : 'Quick reply'"
                class="px-3 py-2 border border-gray-300 dark:border-gray-600 rounded-lg text-gray-600 dark:text-gray-300 hover:bg-gray-50 dark:hover:bg-gray-700"
              >
                <Icon icon="mdi:lightning-bolt" />
              </button>
              <input
                v-model="newMessage"
                @input="startTyping"
                @keydown.enter.prevent="sendMessage"
                @blur="stopTyping"
                type="text"
                :placeholder="isSelectedChannelDeleted ? $t('messages.channelDeletedReadOnly') : (connectionStatus !== 'connected' ? 'Connection lost - waiting for reconnection...' : 'Type your message...')"
                :disabled="sendingMessage || isSelectedChannelDeleted || connectionStatus !== 'connected'"
                class="flex-1 px-4 py-2 border rounded-lg dark:bg-gray-700 dark:border-gray-600 dark:text-white disabled:opacity-50"
              />
              <button
                @click="sendMessage"
                :disabled="sendingMessage || isSelectedChannelDeleted || !newMessage.trim() || connectionStatus !== 'connected'"
                class="bg-blue-600 hover:bg-blue-700 disabled:bg-gray-400 text-white px-4 py-2 rounded-lg flex items-center gap-2"
              >
                <Icon v-if="sendingMessage" icon="mdi:loading" class="animate-spin" />
                <Icon v-else icon="mdi:send" />
                Send
              </button>
            </div>
          </div>
          
          <div v-else class="p-4 border-t dark:border-gray-700 bg-gray-50 dark:bg-gray-900">
            <p class="text-center text-gray-500 text-sm">
              <Icon icon="mdi:information" class="inline mr-1" />
              Take over this conversation to send messages
            </p>
          </div>
        </div>

        <!-- AI Assistant side panel -->
        <AiAssistantPanel
          v-if="showAiPanel && selectedConversation"
          :conversation-id="selectedConversation.id"
          class="w-80 flex-shrink-0"
          @close="showAiPanel = false"
        />
      </div>
    </div>

    <!-- Search Modal -->
    <div v-if="showSearchModal" class="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center z-50">
      <div class="bg-white dark:bg-gray-800 rounded-lg p-6 w-full max-w-md">
        <h3 class="text-lg font-semibold mb-4">Search Conversations</h3>
        <div class="space-y-4">
          <div>
            <label class="block text-sm font-medium mb-1">Search Query</label>
            <input
              v-model="searchModal.query"
              type="text"
              placeholder="Enter search terms..."
              class="w-full px-3 py-2 border rounded-lg dark:bg-gray-700 dark:border-gray-600 dark:text-white"
            />
          </div>
          <div>
            <label class="block text-sm font-medium mb-1">Channel</label>
            <select v-model="searchModal.channel" 
              class="w-full px-3 py-2 border rounded-lg dark:bg-gray-700 dark:border-gray-600 dark:text-white">
              <option value="">All Channels</option>
              <option value="FACEBOOK">Facebook</option>
              <option value="WEB">Web Chat</option>
              <option value="INSTAGRAM">Instagram</option>
              <option value="ZALO">Zalo</option>
              <option value="WHATSAPP">WhatsApp</option>
            </select>
          </div>
          <div>
            <label class="block text-sm font-medium mb-1">Date Range</label>
            <input
              v-model="searchModal.dateRange"
              type="date"
              class="w-full px-3 py-2 border rounded-lg dark:bg-gray-700 dark:border-gray-600 dark:text-white"
            />
          </div>
        </div>
        <div class="flex justify-end gap-2 mt-6">
          <button
            @click="showSearchModal = false"
            class="px-4 py-2 border rounded-lg dark:border-gray-600 dark:text-white"
          >
            Cancel
          </button>
          <button
            @click="performSearch"
            class="px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white rounded-lg"
          >
            Search
          </button>
        </div>
      </div>
    </div>

    <!-- SLA Metrics Modal -->
    <div v-if="showSLAMetrics" class="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center z-50">
      <div class="bg-white dark:bg-gray-800 rounded-lg p-6 w-full max-w-2xl">
        <div class="flex justify-between items-center mb-4">
          <h3 class="text-lg font-semibold">SLA Metrics</h3>
          <button @click="showSLAMetrics = false" class="text-gray-500 hover:text-gray-700">
            <Icon icon="mdi:close" class="text-xl" />
          </button>
        </div>
        <div v-if="loadingSLAMetrics" class="text-center py-8">
          <Icon icon="mdi:loading" class="animate-spin text-2xl text-gray-400" />
          <p class="mt-2 text-gray-500">Loading SLA metrics...</p>
        </div>
        <div v-else class="grid grid-cols-2 gap-4">
          <div class="bg-gray-50 dark:bg-gray-700 p-4 rounded-lg">
            <p class="text-sm text-gray-600 dark:text-gray-400">Total Conversations</p>
            <p class="text-2xl font-bold text-gray-900 dark:text-white">{{ slaMetrics.totalConversations }}</p>
          </div>
          <div class="bg-gray-50 dark:bg-gray-700 p-4 rounded-lg">
            <p class="text-sm text-gray-600 dark:text-gray-400">Open Conversations</p>
            <p class="text-2xl font-bold text-gray-900 dark:text-white">{{ slaMetrics.openConversations }}</p>
          </div>
          <div class="bg-gray-50 dark:bg-gray-700 p-4 rounded-lg">
            <p class="text-sm text-gray-600 dark:text-gray-400">SLA Breaches</p>
            <p class="text-2xl font-bold text-red-600">{{ slaMetrics.slaBreachCount }}</p>
          </div>
          <div class="bg-gray-50 dark:bg-gray-700 p-4 rounded-lg">
            <p class="text-sm text-gray-600 dark:text-gray-400">Avg Response Time</p>
            <p class="text-2xl font-bold text-gray-900 dark:text-white">{{ Math.round(slaMetrics.averageResponseTime) }}s</p>
          </div>
          <div class="bg-gray-50 dark:bg-gray-700 p-4 rounded-lg col-span-2">
            <p class="text-sm text-gray-600 dark:text-gray-400">SLA Compliance Rate</p>
            <div class="flex items-center gap-2">
              <p class="text-3xl font-bold" :class="slaMetrics.slaComplianceRate >= 80 ? 'text-green-600' : 'text-yellow-600'">
                {{ slaMetrics.slaComplianceRate.toFixed(1) }}%
              </p>
              <div class="flex-1 bg-gray-200 dark:bg-gray-600 rounded-full h-2">
                <div
                  class="h-2 rounded-full"
                  :class="slaMetrics.slaComplianceRate >= 80 ? 'bg-green-600' : 'bg-yellow-600'"
                  :style="{ width: slaMetrics.slaComplianceRate + '%' }"
                ></div>
              </div>
            </div>
          </div>
        </div>
        <div class="flex justify-end mt-6">
          <button
            @click="showSLAMetrics = false"
            class="px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white rounded-lg"
          >
            Close
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, nextTick, computed, watch, onUnmounted } from 'vue'
import { Icon } from '@iconify/vue'
import { appApi as takeoverApi } from '@/api/takeoverApi'
import agentApi from '@/api/agentApi'
import { usePennyBotStore } from '@/stores/pennyBotStore'
import { usePennyConnectionStore } from '@/stores/pennyConnectionStore'
import { useNotificationStore } from '@/stores/notification/notificationStore'
import { useAuthStore } from '@/stores/authStore'
import { useToast } from '@/composables/useToast'
import { getRelativeTime } from '@/utils/dateUtils'
import takeoverWebSocketService from '@/services/takeoverWebSocketService'
import quickReplyApi from '@/api/quickReplyApi'
import ConversationItem from '../conversations/components/ConversationItem.vue'
import RealTimeMessageIndicator from './components/RealTimeMessageIndicator.vue'
import RealTimeMessageBubble from './components/RealTimeMessageBubble.vue'
import AiAssistantPanel from '@/components/chat/AiAssistantPanel.vue'

// Stores & Composables
const toast = useToast()
const pennyBotStore = usePennyBotStore()

// Quick replies (Epic 2.4)
const qrOpen = ref(false)
const qrQuery = ref('')
const qrItems = ref([])
const qrLoading = ref(false)
let qrDebounce = null

const qrBotId = computed(() => {
  const bots = pennyBotStore.activeBots || []
  const id = pennyBotStore.currentBotId || (bots[0] && (bots[0].id || bots[0].botId))
  return id || null
})

async function loadQuickReplies() {
  const botId = qrBotId.value
  if (!botId) {
    qrItems.value = []
    return
  }
  qrLoading.value = true
  try {
    const res = await quickReplyApi.search(botId, { q: qrQuery.value || undefined })
    qrItems.value = Array.isArray(res) ? res : []
  } catch (err) {
    console.error('Load quick replies error:', err)
    qrItems.value = []
  } finally {
    qrLoading.value = false
  }
}

function toggleQuickReplies() {
  qrOpen.value = !qrOpen.value
  if (qrOpen.value) loadQuickReplies()
}

function onQrQueryInput() {
  clearTimeout(qrDebounce)
  qrDebounce = setTimeout(loadQuickReplies, 300)
}

function insertQuickReply(item) {
  // Chèn templateText thô — agent tự điền {{variables}} nếu cần
  newMessage.value = item.templateText || ''
  qrOpen.value = false
  qrQuery.value = ''
}
const pennyConnectionStore = usePennyConnectionStore()
const notificationStore = useNotificationStore()
const authStore = useAuthStore()

// Real-time state
const realTimeNotifications = ref([])
const isRealTimeConnected = ref(false)

// Listen for real-time events (excluding conversation messages to avoid duplicates)
const setupRealTimeListeners = () => {
  // Listen for system alerts
  window.addEventListener('systemAlert', (event) => {
    const notification = {
      id: Date.now() + Math.random(),
      type: 'system_alert',
      title: 'System Alert',
      message: event.detail.message,
      timestamp: new Date(),
      read: false
    }
    
    notificationStore.addNotification(notification)
  })
  
  // Listen for takeover events
  window.addEventListener('agentJoined', (event) => {
    const notification = {
      id: Date.now() + Math.random(),
      type: 'info',
      title: 'Agent Takeover',
      message: `Agent ${event.detail.agentName} joined conversation ${event.detail.conversationId}`,
      timestamp: new Date(),
      read: false,
      data: event.detail
    }
    
    notificationStore.addNotification(notification)
  })
  
  // Listen for new conversations
  window.addEventListener('newConversation', (event) => {
    const notification = {
      id: Date.now() + Math.random(),
      type: 'info',
      title: 'New Conversation',
      message: `New conversation from ${event.detail.source || 'Unknown'}`,
      timestamp: new Date(),
      read: false,
      data: event.detail
    }
    
    notificationStore.addNotification(notification)
  })
}


// WebSocket Service
const wsService = takeoverWebSocketService

// State
const conversations = ref([])
const selectedConversation = ref(null)
const selectedConversations = ref(new Set()) // For multi-selection
const messages = ref([])
const loading = ref(false)
const loadingConversations = ref(false)
const loadingMessages = ref(false)
const takingOver = ref(false)
const releasing = ref(false)
const sendingMessage = ref(false)
const showAiPanel = ref(false)
const inboxType = ref('all')
const filterBot = ref('all')
const filterConnection = ref('all')
const filterStatus = ref('all')
const filterAssignee = ref('all')
const filterUnread = ref('all')
const filterSla = ref('all')
const filterConnectionStatus = ref('all')

// Message pagination state
const currentMessagePage = ref(0)
const hasMoreMessages = ref(true)
const loadingOlderMessages = ref(false)
const pageSizeMessage = ref(30)

// Pagination
const currentPage = ref(0)
const totalPages = ref(0)
const pageSize = ref(20)
const totalElements = ref(0)

// Computed properties for selection
const allSelected = computed(() => {
  return conversations.value.length > 0 && selectedConversations.value.size === conversations.value.length
})

const isSelectedChannelDeleted = computed(() => {
  return selectedConversation.value?.connectionStatus === 'DELETED'
})

// Check if current user is Admin or Owner (can assign to others)
const isAdminOrOwner = computed(() => {
  const user = authStore.user
  if (!user) return false
  return user.systemRole === 'ADMIN' || user.tenantRole === 'OWNER'
})

// Selection methods
const toggleSelectAll = () => {
  if (allSelected.value) {
    selectedConversations.value.clear()
  } else {
    conversations.value.forEach(conv => selectedConversations.value.add(conv.id))
  }
}

const toggleConversationSelection = (conversationId) => {
  if (selectedConversations.value.has(conversationId)) {
    selectedConversations.value.delete(conversationId)
  } else {
    selectedConversations.value.add(conversationId)
  }
}

const isConversationSelected = (conversationId) => {
  return selectedConversations.value.has(conversationId)
}

const deleteSelectedConversations = async () => {
  if (selectedConversations.value.size === 0) return
  
  if (!confirm(`Are you sure you want to delete ${selectedConversations.value.size} conversation(s)?`)) {
    return
  }
  
  try {
    loading.value = true
    
    // Store current selected conversation ID before clearing
    const currentSelectedId = selectedConversation.value?.id
    const deletedIds = Array.from(selectedConversations.value)
    
    // Delete each selected conversation
    for (const conversationId of selectedConversations.value) {
      await takeoverApi.deleteConversation(conversationId)
    }
    
    // Clear selection and reload
    selectedConversations.value.clear()
    toast.success('Conversations deleted successfully')
    await loadConversations()
    
    // Clear selected conversation if it was deleted
    if (currentSelectedId && deletedIds.includes(currentSelectedId)) {
      selectedConversation.value = null
      messages.value = []
    }
    
  } catch (error) {
    console.error('Error deleting conversations:', error)
    toast.error(error, 'Failed to delete conversations. Please try again.')
  } finally {
    loading.value = false
  }
}
const newMessage = ref('')
const showSearchModal = ref(false)
const messagesContainer = ref(null)

// Real-time state
const connectionStatus = ref('disconnected')
const activeAgents = ref([])
const typingAgents = ref([])
const newMessageCount = ref(0)
const isTyping = ref(false)
const typingTimeout = ref(null)

// Agent assignment state
const agents = ref([])
const loadingAgents = ref(false)
const selectedAgentId = ref(null)
const assigningAgent = ref(false)

// Search modal state
const searchModal = ref({
  query: '',
  channel: '',
  dateRange: ''
})

// SLA Metrics state
const showSLAMetrics = ref(false)
const slaMetrics = ref({
  totalConversations: 0,
  openConversations: 0,
  slaBreachCount: 0,
  averageResponseTime: 0,
  slaComplianceRate: 0,
  respondedConversations: 0
})
const loadingSLAMetrics = ref(false)

// Statistics
const stats = ref({
  totalConversations: 0,
  activeTakeovers: 0,
  pendingMessages: 0,
  todayMessages: 0
})

// Helper functions
const isDuplicateMessage = (newMessage, existingMessages) => {
  return existingMessages.some(existing => {
    // Check by ID if available
    if (existing.id && newMessage.id && existing.id === newMessage.id) {
      return true
    }
    
    // Check by timestamp and content as fallback
    const timeMatch = existing.timestamp === newMessage.timestamp || 
                     existing.createdAt === newMessage.createdAt
    const contentMatch = existing.content === newMessage.content
    const senderMatch = existing.sender === newMessage.sender
    
    return timeMatch && contentMatch && senderMatch
  })
}

// Computed properties
const sortedMessages = computed(() => {
  if (!messages.value) return []
  
  return [...messages.value].sort((a, b) => {
    // Sort by timestamp (oldest first, newest last)
    const timeA = new Date(a.timestamp || a.createdAt)
    const timeB = new Date(b.timestamp || b.createdAt)
    return timeA - timeB
  })
})

// Methods
const loadConversations = async () => {
  try {
    loadingConversations.value = true

    const params = {
      page: currentPage.value,
      size: pageSize.value,
      isTakenOverByAgent: inboxType.value === 'all' ? null : inboxType.value === 'agent',
      ownerId: filterBot.value === 'all' ? null : filterBot.value,
      connectionId: filterConnection.value === 'all' ? null : filterConnection.value,
      status: filterStatus.value === 'all' ? null : filterStatus.value,
      agentAssignedId: filterAssignee.value === 'all' || filterAssignee.value === 'unassigned'
        ? null
        : Number(filterAssignee.value),
      unassigned: filterAssignee.value === 'unassigned' ? true : null,
      unread: filterUnread.value === 'all' ? null : filterUnread.value === 'unread',
      slaBreached: filterSla.value === 'all' ? null : filterSla.value === 'breached',
      connectionStatus: filterConnectionStatus.value === 'all' ? null : filterConnectionStatus.value
    }
    const response = await takeoverApi.getInboxConversations(params)

    conversations.value = response.data.content || response.data || []

    // Update pagination info
    if (response.data.totalElements !== undefined) {
      totalElements.value = response.data.totalElements
      totalPages.value = Math.ceil(totalElements.value / pageSize.value)
    } else {
      // Fallback for non-paginated responses
      totalElements.value = conversations.value.length
      totalPages.value = 1
    }

    // Auto-select first conversation if none selected and conversations exist
    if (!selectedConversation.value && conversations.value.length > 0) {
      await selectConversation(conversations.value[0])
    }

  } catch (error) {
    console.error('Error loading conversations:', error)
    conversations.value = []
  } finally {
    loadingConversations.value = false
  }
}

const loadMessages = async (conversationId) => {
  try {
    loadingMessages.value = true
    currentMessagePage.value = 0
    hasMoreMessages.value = true
    
    const response = await takeoverApi.getMessagesByConversationId(conversationId, {
      page: 0,
      size: pageSizeMessage.value
    })
    const newMessages = response.data.content || response.data || []
    
    if (response.data && response.data.last !== undefined) {
      hasMoreMessages.value = !response.data.last
    } else {
      hasMoreMessages.value = newMessages.length === pageSizeMessage.value
    }
    
    // Clear and reload messages for fresh conversation
    messages.value = newMessages
    
    // Scroll to bottom
    await nextTick()
    scrollToBottom()
  } catch (error) {
    console.error('Error loading messages:', error)
    messages.value = []
  } finally {
    loadingMessages.value = false
  }
}

const loadOlderMessages = async () => {
  if (loadingOlderMessages.value || !hasMoreMessages.value || loadingMessages.value || !selectedConversation.value) return
  
  try {
    loadingOlderMessages.value = true
    
    // Save current scroll height to preserve scroll position after load
    const previousScrollHeight = messagesContainer.value ? messagesContainer.value.scrollHeight : 0
    
    const conversationId = selectedConversation.value.id
    const nextPage = currentMessagePage.value + 1
    
    const response = await takeoverApi.getMessagesByConversationId(conversationId, {
      page: nextPage,
      size: pageSizeMessage.value
    })
    
    const olderMessages = response.data.content || response.data || []
    
    if (olderMessages.length > 0) {
      currentMessagePage.value = nextPage
      
      // Filter out duplicate messages and add to the list
      olderMessages.forEach(msg => {
        const isDuplicate = messages.value.some(existing => 
          existing.id === msg.id || 
          (existing.content === msg.content && 
           existing.sender === msg.sender && 
           Math.abs(new Date(existing.timestamp || existing.createdAt) - new Date(msg.timestamp || msg.createdAt)) < 2000)
        )
        if (!isDuplicate) {
          messages.value.push(msg)
        }
      })
      
      if (response.data && response.data.last !== undefined) {
        hasMoreMessages.value = !response.data.last
      } else {
        hasMoreMessages.value = olderMessages.length === pageSizeMessage.value
      }
      
      // Keep scroll position relative to previous top message
      await nextTick()
      if (messagesContainer.value) {
        messagesContainer.value.scrollTop = messagesContainer.value.scrollHeight - previousScrollHeight
      }
    } else {
      hasMoreMessages.value = false
    }
  } catch (error) {
    console.error('Error loading older messages:', error)
  } finally {
    loadingOlderMessages.value = false
  }
}

const handleScroll = () => {
  if (!messagesContainer.value) return
  // If the user scrolls to/near the top (scrollTop <= 5)
  if (messagesContainer.value.scrollTop <= 5) {
    loadOlderMessages()
  }
}

const selectConversation = async (conversation) => {
  selectedConversation.value = conversation
  
  // Clear current messages when switching conversations
  messages.value = []
  
  // Disconnect from previous conversation if any
  if (wsService.currentConversationId.value) {
    wsService.disconnect()
  }
  
  // Connect to WebSocket for real-time updates
  await wsService.connect(conversation.id)
  
  // Load messages
  await loadMessages(conversation.id)
}

const takeOverConversation = async () => {
  if (!selectedConversation.value) return
  
  try {
    takingOver.value = true
    await takeoverApi.takeOverConversation(selectedConversation.value.id)
    
    // Update local state
    selectedConversation.value.isTakenOver = true
    
    // Update in conversations list
    const index = conversations.value.findIndex(c => c.id === selectedConversation.value.id)
    if (index !== -1) {
      conversations.value[index].isTakenOver = true
    }
    
    // Reload stats
    loadStats()
  } catch (error) {
    console.error('Error taking over conversation:', error)
  } finally {
    takingOver.value = false
  }
}

const releaseConversation = async () => {
  if (!selectedConversation.value) return
  
  try {
    releasing.value = true
    await takeoverApi.releaseConversation(selectedConversation.value.id)
    
    // Update local state
    selectedConversation.value.isTakenOver = false
    
    // Update in conversations list
    const index = conversations.value.findIndex(c => c.id === selectedConversation.value.id)
    if (index !== -1) {
      conversations.value[index].isTakenOver = false
    }
    
    // Reload stats
    loadStats()
  } catch (error) {
    console.error('Error releasing conversation:', error)
  } finally {
    releasing.value = false
  }
}

const sendMessage = async () => {
  if (!newMessage.value.trim() || !selectedConversation.value) return
  if (selectedConversation.value.connectionStatus === 'DELETED') {
    toast.error('Kênh đã ngắt kết nối — không thể gửi tin nhắn')
    return
  }
  
  try {
    sendingMessage.value = true
    
    const payload = {
      conversationId: selectedConversation.value.id,
      content: newMessage.value,
      sender: 'agent'
    }
    
    // Send to backend - message will be rendered only after backend confirms via WebSocket
    const response = await takeoverApi.sendMessage(payload)
    // Clear input immediately but don't add to messages yet
    newMessage.value = ''
    
    // Show temporary "sending..." indicator if needed
    // Message will be rendered when backend sends it back via WebSocket
    
  } catch (error) {
    console.error('Error sending message:', error)
    // Show error to user
    toast.error(error, 'Failed to send message: ' + (error.response?.data?.error || error.message))
  } finally {
    sendingMessage.value = false
  }
}

const loadStats = async () => {
  try {
    const response = await takeoverApi.getConversationStatistics()
    stats.value = response.data || {
      totalConversations: 0,
      activeTakeovers: 0,
      pendingMessages: 0,
      todayMessages: 0
    }
  } catch (error) {
    console.error('Error loading stats:', error)
  }
}

const loadAgents = async () => {
  try {
    loadingAgents.value = true
    const response = await agentApi.getAgents()
    agents.value = response.data || []
  } catch (error) {
    console.error('Error loading agents:', error)
    agents.value = []
  } finally {
    loadingAgents.value = false
  }
}

const assignToAgent = async () => {
  if (!selectedConversation.value || !selectedAgentId.value) return
  
  try {
    assigningAgent.value = true
    await takeoverApi.assignConversation(selectedConversation.value.id, selectedAgentId.value)
    
    // Update local state
    selectedConversation.value.agentAssignedId = selectedAgentId.value
    selectedConversation.value.isTakenOver = true
    
    // Update in conversations list
    const index = conversations.value.findIndex(c => c.id === selectedConversation.value.id)
    if (index !== -1) {
      conversations.value[index].agentAssignedId = selectedAgentId.value
      conversations.value[index].isTakenOver = true
    }
    
    toast.success('Conversation assigned successfully')
    selectedAgentId.value = null
  } catch (error) {
    console.error('Error assigning conversation:', error)
    toast.error(error, 'Failed to assign conversation')
  } finally {
    assigningAgent.value = false
  }
}

// Pagination methods
const goToPage = (page) => {
  if (page >= 0 && page < totalPages.value) {
    currentPage.value = page
    loadConversations()
  }
}

const applyInboxFilters = () => {
  currentPage.value = 0
  loadConversations()
}

const nextPage = () => {
  if (currentPage.value < totalPages.value - 1) {
    currentPage.value++
    loadConversations()
  }
}

const prevPage = () => {
  if (currentPage.value > 0) {
    currentPage.value--
    loadConversations()
  }
}

const firstPage = () => {
  if (currentPage.value !== 0) {
    currentPage.value = 0
    loadConversations()
  }
}

const lastPage = () => {
  if (currentPage.value !== totalPages.value - 1) {
    currentPage.value = totalPages.value - 1
    loadConversations()
  }
}

const refreshConversations = async () => {
  loading.value = true
  await Promise.all([
    loadConversations(),
    loadStats()
  ])
  loading.value = false
}

const loadSLAMetrics = async () => {
  try {
    loadingSLAMetrics.value = true
    const response = await takeoverApi.getSLAMetrics()
    slaMetrics.value = response.data
  } catch (error) {
    console.error('Error loading SLA metrics:', error)
  } finally {
    loadingSLAMetrics.value = false
  }
}

// Watch for SLA metrics modal open
watch(showSLAMetrics, (newVal) => {
  if (newVal) {
    loadSLAMetrics()
  }
})

const performSearch = async () => {
  try {
    const searchParams = {
      query: searchModal.value.query,
      channel: searchModal.value.channel,
      dateRange: searchModal.value.dateRange
    }
    
    const response = await takeoverApi.searchConversations(searchParams)
    conversations.value = response.data.content || response.data || []
    showSearchModal.value = false
  } catch (error) {
    console.error('Error searching conversations:', error)
  }
}

const scrollToBottom = () => {
  if (messagesContainer.value) {
    setTimeout(() => {
      messagesContainer.value.scrollTop = messagesContainer.value.scrollHeight
    }, 100)
  }
}

const getChannelIcon = (channel) => {
  switch (channel) {
    case 'FACEBOOK':
      return 'mdi:facebook'
    case 'WEB':
    case 'WEBSITE':
      return 'mdi:web'
    case 'INSTAGRAM':
      return 'mdi:instagram'
    case 'ZALO':
      return 'mdi:message-text'
    case 'WHATSAPP':
      return 'mdi:whatsapp'
    default:
      return 'mdi:chat'
  }
}

const handleImageError = (event) => {
  // Fallback to default avatar if image fails to load
  event.target.style.display = 'none'
  const parent = event.target.parentElement
  if (parent) {
    const fallback = parent.querySelector('.bg-gray-300, .dark\\:bg-gray-600')
    if (fallback) {
      fallback.style.display = 'flex'
    }
  }
}

// Watchers
watch(filterBot, async (newBotId) => {
  // Reset connection filter when bot changes
  filterConnection.value = 'all'
  
  // Fetch connections for the selected bot
  if (newBotId !== 'all') {
    try {
      await pennyConnectionStore.fetchConnections(newBotId)
    } catch (error) {
      console.warn('Failed to fetch connections for bot:', newBotId, error)
    }
  } else {
    // If "all bots" selected, try to fetch connections for first active bot
    const activeBots = pennyBotStore.activeBots
    if (activeBots.length > 0) {
      try {
        await pennyConnectionStore.fetchConnections(activeBots[0].id)
      } catch (error) {
        console.warn('Failed to fetch connections:', error)
      }
    }
  }
  
  // Reload conversations with new filters
  applyInboxFilters()
})

watch(filterConnection, () => {
  // Reload conversations when connection filter changes
  applyInboxFilters()
})

// Real-time WebSocket event handlers
const setupWebSocketHandlers = () => {
  // Handle real-time messages
  wsService.onMessageReceived = (message) => {
    if (String(message.conversationId) === String(selectedConversation.value?.id)) {
      // Only render messages that have proper backend ID (confirmed by backend)
      if (!message.id || message.id.startsWith('ws-')) {
        return
      }
      
      // Format message for RealTimeMessageBubble component
      const formattedMessage = {
        id: message.id,
        content: message.content || message.text || message.message || '',
        sender: message.sender || 'bot',
        timestamp: message.timestamp || new Date(),
        isRealtime: true, // Mark as real-time
        read: false,
        confirmed: true // Mark as backend-confirmed
      }
      
      // Check for duplicates by ID (most reliable)
      const isDuplicate = messages.value.some(existing => 
        existing.id === formattedMessage.id
      )
      
      // Additional check for content+timestamp within 2 seconds (fallback)
      const isContentDuplicate = messages.value.some(existing => 
        existing.content === formattedMessage.content && 
        existing.sender === formattedMessage.sender &&
        Math.abs(new Date(existing.timestamp) - new Date(formattedMessage.timestamp)) < 2000
      )
      
      if (!isDuplicate && !isContentDuplicate) {
        messages.value.push(formattedMessage)
        
        // Scroll to bottom
        nextTick(() => {
          scrollToBottom()
        })
        
        // Mark message as read
        wsService.markMessageRead(formattedMessage.id)
      } else {
        }
    } else {
      }
    
    // Update conversation in list
    const conversationIndex = conversations.value.findIndex(c => String(c.id) === String(message.conversationId))
    if (conversationIndex !== -1) {
      conversations.value[conversationIndex].lastMessageAt = message.timestamp
      conversations.value[conversationIndex].lastMessage = message.content || message.message
    }
    
    // Update stats
    loadStats()
  }
  
  // Handle connection status changes
  wsService.onConnectionStatusChanged = (status) => {
    connectionStatus.value = status
  }
  
  // Handle agent joining/leaving
  wsService.onAgentJoined = (conversationId, agent) => {
    if (conversationId === selectedConversation.value?.id) {
      activeAgents.value = wsService.getActiveAgents(conversationId)
    }
  }
  
  wsService.onAgentLeft = (conversationId, agent) => {
    if (conversationId === selectedConversation.value?.id) {
      activeAgents.value = wsService.getActiveAgents(conversationId)
    }
  }
  
  // Handle typing indicators
  wsService.onTypingStarted = (conversationId, agent) => {
    if (conversationId === selectedConversation.value?.id) {
      typingAgents.value = wsService.getTypingAgents(conversationId)
    }
  }
  
  wsService.onTypingStopped = (conversationId, agent) => {
    if (conversationId === selectedConversation.value?.id) {
      typingAgents.value = wsService.getTypingAgents(conversationId)
    }
  }
}

// Typing indicator handlers
const startTyping = () => {
  if (!isTyping.value && selectedConversation.value) {
    isTyping.value = true
    wsService.sendTypingStart(selectedConversation.value.id)
  }
  
  // Clear existing timeout
  if (typingTimeout.value) {
    clearTimeout(typingTimeout.value)
  }
  
  // Set new timeout to stop typing after 3 seconds
  typingTimeout.value = setTimeout(() => {
    stopTyping()
  }, 3000)
}

const stopTyping = () => {
  if (isTyping.value && selectedConversation.value) {
    isTyping.value = false
    wsService.sendTypingStop(selectedConversation.value.id)
  }
  
  if (typingTimeout.value) {
    clearTimeout(typingTimeout.value)
    typingTimeout.value = null
  }
}


// Lifecycle
onMounted(async () => {
  // Setup WebSocket handlers
  setupWebSocketHandlers()
  
  // Setup real-time listeners
  setupRealTimeListeners()
  
  // Fetch bots data first
  await pennyBotStore.fetchPennyBots()
  // Fetch connections data (we'll fetch for all bots or first available bot)
  try {
    const activeBots = pennyBotStore.activeBots
    if (activeBots.length > 0) {
      await pennyConnectionStore.fetchConnections(activeBots[0].id)
    }
  } catch (error) {
    console.warn('Failed to fetch connections:', error)
  }
  // Load conversations with initial filters
  loadConversations()
  // Load agents for assignment dropdown
  loadAgents()
})

onUnmounted(() => {
  // Cleanup WebSocket connection
  wsService.disconnect()
})
</script>

<style scoped>
/* Messages container */
.messages-container {
  @apply flex-1 flex flex-col h-full;
}

/* Message area with proper scrolling and height constraints */
.messages-area {
  @apply flex-1 overflow-y-auto p-4 flex flex-col;
  max-height: 600px; /* Fixed max height */
  overscroll-behavior-y: contain; /* Prevent page scroll */
  scroll-behavior: smooth; /* Smooth scrolling */
  background-color: #ffffff; /* Light mode */
}

.dark .messages-area {
  background-color: #1f2937; /* Dark mode - gray-800 */
}

/* Custom scrollbar styling */
.messages-area::-webkit-scrollbar {
  width: 6px;
}

.messages-area::-webkit-scrollbar-track {
  background: #f1f5f9; /* Light mode track */
  border-radius: 3px;
}

.dark .messages-area::-webkit-scrollbar-track {
  background: #374151; /* Dark mode track - gray-700 */
}

.messages-area::-webkit-scrollbar-thumb {
  background: #cbd5e1; /* Light mode thumb */
  border-radius: 3px;
}

.messages-area::-webkit-scrollbar-thumb:hover {
  background: #94a3b8; /* Light mode thumb hover */
}

.dark .messages-area::-webkit-scrollbar-thumb {
  background: #4b5563; /* Dark mode thumb - gray-600 */
}

.dark .messages-area::-webkit-scrollbar-thumb:hover {
  background: #6b7280; /* Dark mode thumb hover - gray-500 */
}

.animate-spin {
  animation: spin 1s linear infinite;
}

@keyframes spin {
  from { transform: rotate(0deg); }
  to { transform: rotate(360deg); }
}

/* Global override for all message indicators */
.message-bubble.unread::after,
.message-bubble.realtime::before,
.realtime-badge {
  display: none !important;
  content: none !important;
  visibility: hidden !important;
  opacity: 0 !important;
}
</style>
