<script setup>
// Диалог подтверждения (подключается один раз в App.vue).
import { inject } from 'vue';
import { confirmBox, answerConfirm } from './confirm.js';

const ctx = inject('yashik');
</script>

<template>
  <div v-if="confirmBox.open" class="modal-backdrop" @click.self="answerConfirm(false)">
    <div class="modal-card" role="dialog" aria-modal="true">
      <p class="modal-text">{{ confirmBox.text }}</p>
      <div class="modal-actions">
        <button class="btn grow" type="button" @click="answerConfirm(false)">
          {{ ctx.t('common.cancel') }}
        </button>
        <button class="btn danger grow" type="button" @click="answerConfirm(true)">
          {{ confirmBox.ok || ctx.t('common.delete') }}
        </button>
      </div>
    </div>
  </div>
</template>
