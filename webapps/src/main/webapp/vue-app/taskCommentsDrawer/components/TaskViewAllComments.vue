<template>
  <div class="taskComments">
    <div v-if="comments && comments.length" class="taskCommentNumber d-flex pb-3">
      <span class="ViewAllCommentLabel" @click="$root.$emit('displayTaskComment')">{{ $t('comment.message.viewAllComment') }} ({{ comments.length }})</span>
      <div
        v-if="!readOnly"
        :title="$t('comment.message.addYourComment')"
        class="addCommentBtn ps-3"
        @click="openCommentDrawer">
        <i class="uiIcon uiIconTaskAddComment"></i>
      </div>
    </div>
    <div v-else class="taskCommentEmpty align-center pt-6 pb-3">
      <i class="uiIcon uiIconComment"></i>
      <span class="noCommentLabel">{{ $t('comment.message.noComment') }}</span>
      <button
        v-if="!readOnly"
        type="button"
        class="ViewAllCommentText"
        @click="$root.$emit('displayTaskComment')">
        {{ $t('comment.message.addYourComment') }}
      </button>
    </div>
    <div v-if="comments && comments.length" class="pe-0 ps-0 TaskCommentItem">
      <task-last-comment
        :task="task"
        :comment="comments[comments.length-1]" />
    </div>
  </div>
</template>

<script>
export default {
  props: {
    comments: {
      type: Array,
      default: () => {
        return [];
      }
    },
    task: {
      type: Object,
      default: null,
    }
  },
  computed: {
    /**
     * Whether the comments are shown read-only: those of a saved task stay so
     * until the read that brought it says its reader may comment on it, which
     * a requester outside the space of its project may do without editing it.
     *
     * @returns {boolean} true unless the reader may comment on the task
     */
    readOnly() {
      return !!this.task && !!this.task.id && this.task.commentable !== true;
    },
  },
  methods: {
    openCommentDrawer() {
      this.$root.$emit('displayTaskComment', this.comments[this.comments.length - 1].comment.id, true);
    },
  }
};
</script>