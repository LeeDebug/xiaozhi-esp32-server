<template>
  <div class="welcome">
    <HeaderBar />
    <div class="main-wrapper">
      <div class="content-panel">
        <div class="content-area">
          <div class="chat-shell">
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
              <div v-if="messages.length === 0 && !sending" class="empty">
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
                :key="index"
                class="row"
                :class="item.role"
              >
                <div class="avatar">{{ item.role === 'user' ? $t('aiChat.you') : 'AI' }}</div>
                <div class="bubble-wrap">
                  <div v-if="item.sources && item.sources.length" class="sources">
                    <span class="source-label">{{ $t('aiChat.readPrefix') }}</span>
                    <span v-for="source in item.sources" :key="source.domain" class="source-chip">
                      {{ source.label }} · {{ source.detail }}
                    </span>
                    <button type="button" class="evidence-btn" @click="openEvidence(item)">
                      {{ $t('aiChat.viewEvidence') }}
                    </button>
                  </div>
                  <div class="bubble">{{ item.content }}</div>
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
                :disabled="sending || !model.available"
                @keydown.enter.native="onEnter"
              />
              <el-button
                type="primary"
                class="send-btn"
                :loading="sending"
                :disabled="!canSend"
                @click="send"
              >{{ $t('aiChat.send') }}</el-button>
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
        <pre class="evidence-body">{{ source.evidence || $t('aiChat.evidenceEmpty') }}</pre>
      </div>
    </el-dialog>
  </div>
</template>

<script>
import HeaderBar from '@/components/HeaderBar.vue'
import llmChat from '@/apis/module/llmChat.js'

const STORAGE_KEY = 'xz-llm-chat'

export default {
  name: 'LlmChat',
  components: { HeaderBar },
  data() {
    return {
      draft: '',
      sending: false,
      modelLoaded: false,
      model: { available: false, modelName: '', apiModel: '' },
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
      return this.model.available && !this.sending && this.draft.trim().length > 0
    },
  },
  created() {
    this.restore()
    this.loadModel()
  },
  methods: {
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
    restore() {
      try {
        const raw = sessionStorage.getItem(STORAGE_KEY)
        const list = raw ? JSON.parse(raw) : []
        if (Array.isArray(list)) {
          this.messages = list.filter((item) =>
            item && (item.role === 'user' || item.role === 'assistant') && item.content
          )
        }
      } catch (e) {
        this.messages = []
      }
      this.scrollToBottom()
    },
    persist() {
      sessionStorage.setItem(STORAGE_KEY, JSON.stringify(this.messages))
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
    onEnter(event) {
      if (event.shiftKey) return
      event.preventDefault()
      this.send()
    },
    ask(text) {
      if (this.sending || !this.model.available) return
      this.draft = text
      this.send()
    },
    send() {
      const text = (this.draft || '').trim()
      if (!text || this.sending) return
      if (!this.model.available) {
        this.$message.warning(this.$t('aiChat.modelUnavailable'))
        return
      }
      const history = this.messages.concat([{ role: 'user', content: text }])
      this.messages.push({ role: 'user', content: text })
      this.draft = ''
      this.sending = true
      this.persist()
      this.scrollToBottom()

      llmChat.completions({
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
          this.persist()
        } else {
          this.messages.pop()
          this.draft = text
          this.persist()
          this.$message.error((body && body.msg) || this.$t('aiChat.sendFail'))
        }
        this.scrollToBottom()
      })
    },
    clearChat() {
      this.$confirm(this.$t('aiChat.clearConfirm'), this.$t('aiChat.floatTitle'), {
        confirmButtonText: this.$t('common.confirm'),
        cancelButtonText: this.$t('common.cancel'),
        type: 'warning',
      }).then(() => {
        this.messages = []
        this.draft = ''
        sessionStorage.removeItem(STORAGE_KEY)
      }).catch(() => {})
    },
  },
}
</script>

<style lang="scss" scoped>
.welcome {
  min-width: 900px;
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
  white-space: pre-wrap;
  word-break: break-word;
  font-family: inherit;
}
</style>
