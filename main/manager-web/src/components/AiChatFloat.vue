<template>
  <button type="button" class="ai-chat-float" :title="$t('header.llmChat')" @click="confirmJump">
    <i class="el-icon-chat-dot-round"></i>
  </button>
</template>

<script>
export default {
  name: 'AiChatFloat',
  methods: {
    confirmJump() {
      this.$confirm(this.$t('aiChat.floatConfirm'), this.$t('aiChat.floatTitle'), {
        confirmButtonText: this.$t('common.confirm'),
        cancelButtonText: this.$t('common.cancel'),
        type: 'info',
        closeOnClickModal: false,
      }).then(() => {
        if (this.$route.path !== '/llm-chat') {
          this.$router.push('/llm-chat');
        }
      }).catch(() => {});
    },
  },
};
</script>

<style lang="scss" scoped>
.ai-chat-float {
  position: fixed;
  right: 28px;
  bottom: 36px;
  z-index: 1600;
  width: 56px;
  height: 56px;
  border: none;
  border-radius: 50%;
  cursor: pointer;
  color: #fff;
  background: var(--sys-primary, #ff7d00);
  box-shadow: 0 10px 24px -8px rgba(255, 125, 0, 0.75);
  display: flex;
  align-items: center;
  justify-content: center;
  transition: transform 0.15s ease, box-shadow 0.15s ease;
}

.ai-chat-float i {
  font-size: 26px;
}

.ai-chat-float:hover {
  transform: translateY(-2px);
  box-shadow: 0 14px 28px -8px rgba(255, 125, 0, 0.85);
}

.ai-chat-float:active {
  transform: translateY(0);
}
</style>
