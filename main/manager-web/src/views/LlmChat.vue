<template>
  <div class="welcome">
    <HeaderBar />
    <div class="main-wrapper">
      <div class="content-panel">
        <div class="content-area">
          <div class="chat-shell">
            <aside class="conversation-pane">
              <div class="list-head">
                <span class="list-title">{{ $t('aiChat.conversations') }}</span>
                <el-button
                  size="mini"
                  class="new-chat-btn"
                  icon="el-icon-plus"
                  :disabled="sending || creating || listLoading"
                  @click="createConversation"
                >{{ $t('aiChat.newConversation') }}</el-button>
              </div>
              <div class="session-list">
                <div
                  v-for="item in conversations"
                  :key="item.id"
                  class="session-item"
                  :class="{ active: item.id === currentId }"
                  @click="selectConversation(item)"
                >
                  <div class="list-avatar" :style="{ background: avatarColor(item.id) }">
                    {{ avatarText(item) }}
                  </div>
                  <div class="session-info">
                    <div class="session-time">{{ item.title || $t('aiChat.untitled') }}</div>
                    <div class="session-sub">{{ item.updatedAtText }}</div>
                    <div class="message-count">{{ item.messageCount || 0 }}</div>
                  </div>
                  <button
                    type="button"
                    class="delete-chat"
                    :title="$t('aiChat.deleteConfirm')"
                    @click.stop="removeConversation(item)"
                  >
                    <i class="el-icon-delete"></i>
                  </button>
                </div>
                <div v-if="listLoading" class="list-hint">{{ $t('chatHistory.loading') }}</div>
                <div v-else-if="conversations.length === 0" class="list-hint">{{ $t('aiChat.noConversations') }}</div>
              </div>
            </aside>
            <div class="chat-main">
            <div class="chat-top">
              <div class="title-block">
                <h2 class="page-title">{{ $t('header.llmChat') }}</h2>
                <span class="page-desc">{{ $t('aiChat.desc') }}</span>
              </div>
              <div class="top-actions">
                <span class="model-chip" :class="{ off: !model.available }">
                  {{ $t('aiChat.modelLabel') }}：{{ modelLabel }}
                </span>
                <el-button size="mini" plain :disabled="sending || messages.length === 0" @click="clearChat">
                  {{ $t('aiChat.clear') }}
                </el-button>
              </div>
            </div>

            <el-alert
              v-if="modelLoaded && !model.available"
              class="model-alert"
              type="warning"
              :closable="false"
              show-icon
              :title="$t('aiChat.modelUnavailable')"
            />

            <div ref="thread" class="thread">
              <div v-if="detailLoading" class="empty">
                <p>{{ $t('chatHistory.loading') }}</p>
              </div>
              <div v-else-if="messages.length === 0 && !sending" class="empty">
                <div class="empty-mark">AI</div>
                <h3>{{ $t('aiChat.emptyTitle') }}</h3>
                <p>{{ $t('aiChat.emptyDesc') }}</p>
                <div class="suggestions">
                  <button
                    v-for="item in suggestions"
                    :key="item"
                    type="button"
                    class="suggestion"
                    :disabled="!model.available"
                    @click="ask(item)"
                  >{{ item }}</button>
                </div>
              </div>

              <div
                v-for="(item, index) in messages"
                :key="item.id || index"
                class="row"
                :class="item.role"
              >
                <div class="avatar">{{ item.role === 'user' ? $t('aiChat.you') : 'AI' }}</div>
                <div class="bubble-wrap" :class="{ 'has-chart': chartsOf(item).length }">
                  <div v-if="item.sources && item.sources.length" class="sources">
                    <span class="source-label">{{ $t('aiChat.readPrefix') }}</span>
                    <span v-for="source in item.sources" :key="source.domain" class="source-chip">
                      {{ source.label }} · {{ source.detail }}
                    </span>
                    <button type="button" class="evidence-btn" @click="openEvidence(item)">
                      {{ $t('aiChat.viewEvidence') }}
                    </button>
                  </div>
                  <llm-chat-chart
                    v-for="(chart, chartIndex) in chartsOf(item)"
                    :key="'chart-' + index + '-' + chartIndex"
                    :chart="chart"
                  />
                  <div
                    v-if="item.role === 'assistant'"
                    class="bubble markdown"
                    v-html="renderMarkdown(item.content)"
                  ></div>
                  <div v-else class="bubble">{{ item.content }}</div>
                </div>
              </div>

              <div v-if="sending" class="row assistant">
                <div class="avatar">AI</div>
                <div class="bubble thinking">
                  <span></span><span></span><span></span>
                  {{ $t('aiChat.thinking') }}
                </div>
              </div>
            </div>

            <div class="composer">
              <el-input
                v-model="draft"
                type="textarea"
                resize="none"
                :autosize="{ minRows: 2, maxRows: 6 }"
                :placeholder="$t('aiChat.placeholder')"
                @keydown.enter.native="onEnter"
              />
              <el-button
                type="primary"
                class="send-btn"
                :loading="sending"
                :disabled="!canSend"
                @mousedown.native.prevent
                @click="send"
              >{{ $t('aiChat.send') }}</el-button>
            </div>
            </div>
          </div>
        </div>
      </div>
    </div>
    <el-dialog
      :title="$t('aiChat.evidenceTitle')"
      :visible.sync="evidenceVisible"
      width="760px"
      append-to-body
      custom-class="llm-evidence-dialog"
    >
      <div v-if="evidenceSources.length === 0" class="evidence-empty">{{ $t('aiChat.evidenceEmpty') }}</div>
      <div v-for="(source, index) in evidenceSources" :key="(source.domain || 'src') + index" class="evidence-block">
        <div class="evidence-head">{{ source.label }} · {{ source.detail }}</div>
        <div
          v-if="source.evidence"
          class="evidence-body markdown"
          v-html="renderMarkdown(source.evidence)"
        ></div>
        <div v-else class="evidence-body">{{ $t('aiChat.evidenceEmpty') }}</div>
      </div>
    </el-dialog>
  </div>
</template>

<script>
import HeaderBar from '@/components/HeaderBar.vue'
import LlmChatChart from '@/components/LlmChatChart.vue'
import llmChat from '@/apis/module/llmChat.js'
import { renderMarkdown } from '@/utils/renderMarkdown'

const AVATAR_COLORS = ['#eb6800', '#d97706', '#0f766e', '#2563eb', '#7c3aed']

function formatNow() {
  const date = new Date()
  const pad = (value) => String(value).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

export default {
  name: 'LlmChat',
  components: { HeaderBar, LlmChatChart },
  data() {
    return {
      draft: '',
      sending: false,
      creating: false,
      listLoading: false,
      detailLoading: false,
      modelLoaded: false,
      model: { available: false, modelName: '', apiModel: '' },
      conversations: [],
      currentId: '',
      messages: [],
      evidenceVisible: false,
      evidenceSources: [],
    }
  },
  computed: {
    suggestions() {
      return [
        this.$t('aiChat.suggest1'),
        this.$t('aiChat.suggest2'),
        this.$t('aiChat.suggest3'),
      ]
    },
    modelLabel() {
      const name = this.model.modelName || this.model.modelCode || ''
      const api = this.model.apiModel || ''
      if (name && api && name !== api) return `${name} · ${api}`
      return name || api || this.$t('aiChat.modelUnknown')
    },
    canSend() {
      return this.model.available && !this.sending && !this.detailLoading
        && !!this.currentId && this.draft.trim().length > 0
    },
  },
  created() {
    this.loadConversations()
    this.loadModel()
  },
  methods: {
    renderMarkdown,
    loadModel() {
      llmChat.model((res) => {
        this.modelLoaded = true
        const body = res && res.data
        if (body && body.code === 0 && body.data) {
          this.model = Object.assign({ available: false }, body.data)
        } else {
          this.model = { available: false }
        }
      })
    },
    loadConversations() {
      this.listLoading = true
      llmChat.list((res) => {
        this.listLoading = false
        const body = res && res.data
        if (!(body && body.code === 0 && Array.isArray(body.data))) {
          this.$message.error((body && body.msg) || this.$t('aiChat.loadFail'))
          return
        }
        this.conversations = body.data
        if (body.data.length === 0) {
          this.createConversation()
          return
        }
        const current = body.data.find((item) => item.id === this.currentId) || body.data[0]
        this.selectConversation(current, true)
      })
    },
    createConversation() {
      if (this.sending || this.creating || this.listLoading) return
      this.creating = true
      llmChat.create((res) => {
        this.creating = false
        const body = res && res.data
        if (!(body && body.code === 0 && body.data && body.data.id)) {
          this.$message.error((body && body.msg) || this.$t('aiChat.loadFail'))
          return
        }
        const row = Object.assign({ messageCount: 0, title: '' }, body.data)
        this.conversations.unshift(row)
        this.currentId = row.id
        this.messages = []
        this.draft = ''
        this.detailLoading = false
      })
    },
    selectConversation(item, force) {
      if (!item || this.sending) return
      if (!force && item.id === this.currentId) return
      const requested = item.id
      this.currentId = requested
      this.messages = []
      this.detailLoading = true
      llmChat.detail(requested, (res) => {
        if (this.currentId !== requested) return
        this.detailLoading = false
        const body = res && res.data
        if (!(body && body.code === 0 && body.data)) {
          this.$message.error((body && body.msg) || this.$t('aiChat.loadFail'))
          return
        }
        const list = Array.isArray(body.data.messages) ? body.data.messages : []
        this.messages = list.filter((message) =>
          message && (message.role === 'user' || message.role === 'assistant') && message.content
        )
        this.scrollToBottom()
      })
    },
    removeConversation(item) {
      if (!item || this.sending) return
      this.$confirm(this.$t('aiChat.deleteConfirm'), this.$t('aiChat.floatTitle'), {
        confirmButtonText: this.$t('common.confirm'),
        cancelButtonText: this.$t('common.cancel'),
        type: 'warning',
      }).then(() => {
        llmChat.remove(item.id, (res) => {
          const body = res && res.data
          if (!(body && body.code === 0)) {
            this.$message.error((body && body.msg) || this.$t('aiChat.deleteFail'))
            return
          }
          this.conversations = this.conversations.filter((row) => row.id !== item.id)
          if (this.currentId !== item.id) return
          this.messages = []
          this.currentId = ''
          if (this.conversations.length > 0) {
            this.selectConversation(this.conversations[0], true)
          } else {
            this.createConversation()
          }
        })
      }).catch(() => {})
    },
    touchConversation(id, extra) {
      const index = this.conversations.findIndex((item) => item.id === id)
      const previous = index >= 0 ? this.conversations[index] : { id, title: '', messageCount: 0 }
      const row = Object.assign({}, previous, extra || {}, {
        id,
        messageCount: (previous.messageCount || 0) + 2,
        updatedAtText: formatNow(),
      })
      if (index >= 0) this.conversations.splice(index, 1)
      this.conversations.unshift(row)
    },
    avatarColor(id) {
      const numbers = String(id || '').match(/\d+/g)
      const sum = numbers ? numbers.reduce((total, num) => total + parseInt(num, 10), 0) : 0
      return AVATAR_COLORS[sum % AVATAR_COLORS.length]
    },
    avatarText(item) {
      const title = (item && item.title) || this.$t('aiChat.untitled')
      return String(title).trim().slice(0, 1) || '新'
    },
    scrollToBottom() {
      this.$nextTick(() => {
        const el = this.$refs.thread
        if (el) el.scrollTop = el.scrollHeight
      })
    },
    openEvidence(item) {
      this.evidenceSources = (item && item.sources) || []
      this.evidenceVisible = true
    },
    chartsOf(item) {
      const charts = []
      const sources = (item && item.sources) || []
      sources.forEach((source) => {
        if (source && Array.isArray(source.charts)) charts.push(...source.charts)
      })
      return charts
    },
    onEnter(event) {
      if (this.sending) {
        event.preventDefault()
        return
      }
      if (event.shiftKey) return
      event.preventDefault()
      this.send()
    },
    ask(text) {
      if (this.sending || this.detailLoading || !this.model.available || !this.currentId) return
      this.draft = text
      this.send()
    },
    send() {
      const text = (this.draft || '').trim()
      if (!text || this.sending || this.detailLoading) return
      if (!this.model.available) {
        this.$message.warning(this.$t('aiChat.modelUnavailable'))
        return
      }
      if (!this.currentId) {
        this.$message.error(this.$t('aiChat.loadFail'))
        return
      }
      const history = this.messages.concat([{ role: 'user', content: text }])
      const conversationId = this.currentId
      this.messages.push({ role: 'user', content: text, id: 'local-' + Date.now() })
      this.draft = ''
      this.sending = true
      this.scrollToBottom()

      llmChat.completions({
        conversationId,
        messages: history.map((item) => ({ role: item.role, content: item.content })),
      }, (res) => {
        this.sending = false
        const body = res && res.data
        if (body && body.code === 0 && body.data && body.data.content) {
          this.messages.push({
            role: 'assistant',
            content: body.data.content,
            sources: Array.isArray(body.data.sources) ? body.data.sources : [],
          })
          if (body.data.modelName) this.model.modelName = body.data.modelName
          if (body.data.apiModel) this.model.apiModel = body.data.apiModel
          const savedId = body.data.conversationId || conversationId
          if (this.currentId === conversationId) this.currentId = savedId
          this.touchConversation(savedId, body.data.title ? { title: body.data.title } : null)
        } else {
          this.messages.pop()
          if (!this.draft.trim()) this.draft = text
          this.$message.error((body && body.msg) || this.$t('aiChat.sendFail'))
        }
        this.scrollToBottom()
      })
    },
    clearChat() {
      if (!this.currentId || this.sending) return
      const conversationId = this.currentId
      this.$confirm(this.$t('aiChat.clearConfirm'), this.$t('aiChat.floatTitle'), {
        confirmButtonText: this.$t('common.confirm'),
        cancelButtonText: this.$t('common.cancel'),
        type: 'warning',
      }).then(() => {
        llmChat.clear(conversationId, (res) => {
          const body = res && res.data
          if (!(body && body.code === 0)) {
            this.$message.error((body && body.msg) || this.$t('aiChat.sendFail'))
            return
          }
          const row = this.conversations.find((item) => item.id === conversationId)
          if (row) {
            row.title = ''
            row.messageCount = 0
            row.updatedAtText = formatNow()
          }
          if (this.currentId !== conversationId) return
          this.messages = []
          this.draft = ''
        })
      }).catch(() => {})
    },
  },
}
</script>

<style lang="scss" scoped>
.welcome {
  min-width: 1080px;
  min-height: 506px;
  height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--sys-surface, #f6f7fb);
  overflow: hidden;
}

.main-wrapper {
  flex: 1;
  min-height: 0;
  margin: 16px 22px 18px;
  display: flex;
}

.content-panel,
.content-area,
.chat-shell {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.content-panel {
  border-radius: 15px;
  border: 1px solid #fff;
  overflow: hidden;
  background: #fff;
}

.chat-shell {
  flex-direction: row;
  padding: 0;
}

.conversation-pane {
  width: 270px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  min-height: 0;
  border-right: 1px solid #eee;
  background: #fafafa;
}

.list-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 14px 12px 8px;
}

.list-title {
  font-size: 15px;
  font-weight: 650;
  color: #1f2937;
}

.new-chat-btn {
  color: var(--sys-primary, #eb6800);
  border-color: var(--sys-primary-border, #f9d5b8);
  background: #fff;
}

.session-list {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 6px 10px 12px;
}

.session-item {
  position: relative;
  display: flex;
  align-items: center;
  padding: 10px;
  cursor: pointer;
  border-radius: 8px;
  margin-bottom: 8px;
}

.session-item:hover {
  background: #f3f4f6;
}

.session-item.active {
  background: var(--sys-primary-bg-soft, #fdf0e6);
}

.list-avatar {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  margin-right: 10px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  font-size: 14px;
  font-weight: 650;
}

.session-info {
  flex: 1;
  min-width: 0;
  position: relative;
  padding-right: 28px;
  text-align: left;
}

.session-time {
  font-size: 14px;
  color: #272727;
  line-height: 1.4;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.session-sub {
  font-size: 11px;
  color: #98a4b3;
  margin-top: 4px;
  line-height: 1.4;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.message-count {
  position: absolute;
  right: 0;
  top: 50%;
  transform: translateY(-50%);
  min-width: 20px;
  height: 20px;
  padding: 0 5px;
  box-sizing: border-box;
  border-radius: 20px;
  background: #b4b4b4;
  color: #fff;
  font-size: 12px;
  line-height: 20px;
  text-align: center;
}

.delete-chat {
  display: none;
  position: absolute;
  right: 8px;
  top: 50%;
  transform: translateY(-50%);
  width: 24px;
  height: 24px;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: #9ca3af;
  cursor: pointer;
}

.session-item:hover .delete-chat {
  display: flex;
  align-items: center;
  justify-content: center;
}

.session-item:hover .message-count {
  display: none;
}

.delete-chat:hover {
  color: #b91c1c;
  background: #fee2e2;
}

.list-hint {
  padding: 16px 8px;
  color: #9ca3af;
  font-size: 12px;
  text-align: center;
}

.chat-main {
  flex: 1;
  min-width: 0;
  min-height: 0;
  display: flex;
  flex-direction: column;
  padding: 18px 22px 16px;
}

.chat-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.title-block {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 4px;
  text-align: left;
}

.page-title {
  margin: 0;
  font-size: 20px;
  font-weight: 650;
  color: #1f2937;
}

.page-desc {
  color: #6b7280;
  font-size: 13px;
}

.top-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.model-chip {
  max-width: 420px;
  padding: 6px 12px;
  border-radius: 999px;
  background: #fff7ed;
  color: #c2410c;
  font-size: 12px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.model-chip.off {
  background: #f3f4f6;
  color: #6b7280;
}

.model-alert {
  margin-top: 12px;
  text-align: left;
}

.thread {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  margin: 14px 0;
  padding: 8px 8px 4px;
}

.empty {
  height: 100%;
  min-height: 280px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: #374151;
}

.empty-mark {
  width: 64px;
  height: 64px;
  border-radius: 20px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  font-weight: 700;
  background: linear-gradient(145deg, var(--sys-primary, #ff7d00), #fb923c);
  margin-bottom: 14px;
}

.empty h3 {
  margin: 0 0 6px;
  font-size: 22px;
  font-weight: 650;
}

.empty p {
  margin: 0 0 18px;
  color: #6b7280;
  font-size: 13px;
}

.suggestions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 10px;
  max-width: 720px;
}

.suggestion {
  border: 1px solid #fed7aa;
  background: #fff;
  color: #9a3412;
  border-radius: 999px;
  padding: 8px 14px;
  cursor: pointer;
  font-size: 13px;
}

.suggestion:hover:not(:disabled) {
  background: #fff7ed;
}

.suggestion:disabled {
  cursor: not-allowed;
  opacity: 0.5;
}

.row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  margin-bottom: 16px;
  text-align: left;
}

.row.user {
  flex-direction: row-reverse;
}

.avatar {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  font-weight: 650;
  color: #fff;
  background: #9ca3af;
}

.row.assistant .avatar {
  background: var(--sys-primary, #ff7d00);
}

.row.user .avatar {
  background: #111827;
}

.bubble-wrap {
  max-width: min(720px, 78%);
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.bubble-wrap.has-chart {
  max-width: min(880px, 94%);
}

.sources {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  align-items: center;
}

.source-label {
  font-size: 12px;
  color: #9a3412;
}

.source-chip {
  font-size: 12px;
  color: #9a3412;
  background: #fff7ed;
  border: 1px solid #fed7aa;
  border-radius: 999px;
  padding: 2px 8px;
}

.evidence-btn {
  border: none;
  background: transparent;
  color: #c2410c;
  font-size: 12px;
  cursor: pointer;
  padding: 0 4px;
  text-decoration: underline;
}

.bubble {
  padding: 10px 14px;
  border-radius: 14px;
  line-height: 1.65;
  font-size: 14px;
  white-space: pre-wrap;
  word-break: break-word;
  background: #f3f4f6;
  color: #111827;
}

.row.user .bubble-wrap {
  align-items: flex-end;
}

.row.user .bubble {
  background: #fff7ed;
  border: 1px solid #ffedd5;
}

.bubble.markdown {
  white-space: normal;
  text-align: left;
}

.bubble.markdown ::v-deep p,
.bubble.markdown ::v-deep ul,
.bubble.markdown ::v-deep ol,
.bubble.markdown ::v-deep pre,
.bubble.markdown ::v-deep blockquote,
.bubble.markdown ::v-deep h1,
.bubble.markdown ::v-deep h2,
.bubble.markdown ::v-deep h3,
.bubble.markdown ::v-deep h4 {
  margin: 0 0 8px;
}

.bubble.markdown ::v-deep p:last-child,
.bubble.markdown ::v-deep ul:last-child,
.bubble.markdown ::v-deep ol:last-child,
.bubble.markdown ::v-deep pre:last-child,
.bubble.markdown ::v-deep blockquote:last-child,
.bubble.markdown ::v-deep h1:last-child,
.bubble.markdown ::v-deep h2:last-child,
.bubble.markdown ::v-deep h3:last-child,
.bubble.markdown ::v-deep h4:last-child {
  margin-bottom: 0;
}

.bubble.markdown ::v-deep ul,
.bubble.markdown ::v-deep ol {
  padding-left: 1.25em;
}

.bubble.markdown ::v-deep li + li {
  margin-top: 4px;
}

.bubble.markdown ::v-deep strong {
  font-weight: 700;
}

.bubble.markdown ::v-deep h1,
.bubble.markdown ::v-deep h2,
.bubble.markdown ::v-deep h3,
.bubble.markdown ::v-deep h4 {
  font-weight: 700;
  line-height: 1.4;
}

.bubble.markdown ::v-deep h1 { font-size: 18px; }
.bubble.markdown ::v-deep h2 { font-size: 16px; }
.bubble.markdown ::v-deep h3,
.bubble.markdown ::v-deep h4 { font-size: 15px; }

.bubble.markdown ::v-deep code {
  padding: 1px 4px;
  border-radius: 4px;
  background: rgba(17, 24, 39, 0.06);
  font-family: Menlo, Monaco, Consolas, "Courier New", monospace;
  font-size: 12px;
}

.bubble.markdown ::v-deep pre {
  padding: 10px 12px;
  border-radius: 8px;
  background: #111827;
  color: #f9fafb;
  overflow-x: auto;
  white-space: pre-wrap;
}

.bubble.markdown ::v-deep pre code {
  padding: 0;
  background: transparent;
  color: inherit;
}

.bubble.markdown ::v-deep a {
  color: #c2410c;
}

.bubble.markdown ::v-deep blockquote {
  padding-left: 10px;
  border-left: 3px solid #fed7aa;
  color: #4b5563;
}

.bubble.markdown ::v-deep table {
  width: 100%;
  margin: 0 0 8px;
  border-collapse: collapse;
  font-size: 13px;
}

.bubble.markdown ::v-deep th,
.bubble.markdown ::v-deep td {
  padding: 6px 8px;
  border: 1px solid #e5e7eb;
  text-align: left;
  vertical-align: top;
}

.bubble.markdown ::v-deep th {
  background: #f9fafb;
  font-weight: 650;
}

.bubble.markdown ::v-deep table:last-child {
  margin-bottom: 0;
}

.thinking {
  display: flex;
  align-items: center;
  gap: 4px;
  color: #6b7280;
}

.thinking span {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #fb923c;
  animation: blink 1.2s infinite ease-in-out;
}

.thinking span:nth-child(2) { animation-delay: 0.15s; }
.thinking span:nth-child(3) { animation-delay: 0.3s; margin-right: 6px; }

@keyframes blink {
  0%, 80%, 100% { opacity: 0.25; }
  40% { opacity: 1; }
}

.composer {
  display: flex;
  align-items: flex-end;
  gap: 12px;
  padding-top: 8px;
  border-top: 1px solid #f3f4f6;
}

.composer ::v-deep .el-textarea {
  flex: 1;
}

.send-btn {
  height: 40px;
  min-width: 88px;
  background: var(--sys-primary, #ff7d00);
  border-color: var(--sys-primary, #ff7d00);
}
</style>

<style lang="scss">
.llm-evidence-dialog {
  text-align: left;
}

.llm-evidence-dialog .evidence-empty {
  color: #6b7280;
  font-size: 13px;
}

.llm-evidence-dialog .evidence-block + .evidence-block {
  margin-top: 16px;
}

.llm-evidence-dialog .evidence-head {
  font-size: 13px;
  font-weight: 650;
  color: #9a3412;
  margin-bottom: 8px;
}

.llm-evidence-dialog .evidence-body {
  margin: 0;
  max-height: 360px;
  overflow: auto;
  padding: 12px 14px;
  border-radius: 10px;
  background: #f8fafc;
  color: #111827;
  font-size: 13px;
  line-height: 1.6;
  word-break: break-word;
  font-family: inherit;
}

.llm-evidence-dialog .evidence-body.markdown p,
.llm-evidence-dialog .evidence-body.markdown ul,
.llm-evidence-dialog .evidence-body.markdown ol,
.llm-evidence-dialog .evidence-body.markdown pre,
.llm-evidence-dialog .evidence-body.markdown table {
  margin: 0 0 8px;
}

.llm-evidence-dialog .evidence-body.markdown p:last-child,
.llm-evidence-dialog .evidence-body.markdown ul:last-child,
.llm-evidence-dialog .evidence-body.markdown ol:last-child,
.llm-evidence-dialog .evidence-body.markdown pre:last-child,
.llm-evidence-dialog .evidence-body.markdown table:last-child {
  margin-bottom: 0;
}

.llm-evidence-dialog .evidence-body.markdown ul,
.llm-evidence-dialog .evidence-body.markdown ol {
  padding-left: 1.25em;
}

.llm-evidence-dialog .evidence-body.markdown li + li {
  margin-top: 4px;
}

.llm-evidence-dialog .evidence-body.markdown strong {
  font-weight: 700;
}

.llm-evidence-dialog .evidence-body.markdown code {
  padding: 1px 4px;
  border-radius: 4px;
  background: rgba(17, 24, 39, 0.06);
  font-family: Menlo, Monaco, Consolas, "Courier New", monospace;
  font-size: 12px;
}

.llm-evidence-dialog .evidence-body.markdown table {
  width: 100%;
  border-collapse: collapse;
}

.llm-evidence-dialog .evidence-body.markdown th,
.llm-evidence-dialog .evidence-body.markdown td {
  padding: 6px 8px;
  border: 1px solid #e5e7eb;
  text-align: left;
  vertical-align: top;
}

.llm-evidence-dialog .evidence-body.markdown th {
  background: #fff;
  font-weight: 650;
}
</style>
