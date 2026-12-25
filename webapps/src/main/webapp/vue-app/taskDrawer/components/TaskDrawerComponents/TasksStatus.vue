<!--
  This file is part of the Meeds project (https://meeds.io/).
  Copyright (C) 2022 Meeds Association
  contact@meeds.io
  This program is free software; you can redistribute it and/or
  modify it under the terms of the GNU Lesser General Public
  License as published by the Free Software Foundation; either
  version 3 of the License, or (at your option) any later version.
  This program is distributed in the hope that it will be useful,
  but WITHOUT ANY WARRANTY; without even the implied warranty of
  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
  Lesser General Public License for more details.
  You should have received a copy of the GNU Lesser General Public License
  along with this program; if not, write to the Free Software Foundation,
  Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
-->
<template>
  <div class="taskStatus">
    <div v-if="task.status && task.status.project">
      <v-select
        id="selectStatus"
        ref="selectStatus"
        v-model="taskStatus"
        :items="projectStatuses"
        item-value="key"
        item-text="value"
        class="pt-0 selectFont"
        attach
        :readonly="readOnly"
        :append-icon="readOnly ? '' : '$dropdown'"
        dense
        solo
        @change="updateTaskStatus()"
        @click="$emit('statusListOpened')" />
    </div>
  </div>
</template>
<script>
export default {
  props: {
    task: {
      type: Object,
      default: () => {
        return {};
      }
    },
    readOnly: {
      type: Boolean,
      default: false,
    },
  },
  data () {
    return {
      taskStatus: 'ToDo',
      projectStatuses: [],
    };
  },
  watch: {
    /**
     * Reads the project's statuses once the reader turns out to be allowed to
     * edit the task: the drawer shows it read-only until its rights are read.
     *
     * @returns {void}
     */
    readOnly() {
      if (!this.readOnly && this.task?.status?.project) {
        this.getStatusesByProjectId(this.task);
      }
    },
  },
  created() {
    // The list is attached inside this component: a press inside it is not an
    // outside press, and closing on it would hide the item before its click
    $(document).on('mousedown', event => {
      if (this.$refs.selectStatus?.isMenuActive && !this.$el.contains(event.target)) {
        window.setTimeout(() => {
          this.$refs.selectStatus.isMenuActive = false;
        }, 200);
      }
    });
    document.addEventListener('closeStatus',()=> {
      if (this.$refs.selectStatus && this.$refs.selectStatus.isMenuActive) {
        window.setTimeout(() => {
          this.$refs.selectStatus.isMenuActive = false;
        }, 100);
      }
    });
  },
  methods: {
    getI18nStatus(status) {
      return this.$te(`tasks.status.${status}`) ? this.$t(`tasks.status.${status}`) : this.$te(`tasks.status.${status.toLowerCase()}`)
                                                && this.$t(`tasks.status.${status.toLowerCase()}`)
                                                || status;
    },
    updateTaskStatus() {
      if (this.taskStatus != null) {
        this.$taskDrawerApi.getStatusesByProjectId(this.task.status.project.id).then(
          (projectStatuses) => {
            const status = projectStatuses.find(s => s.name === this.taskStatus);
            this.$emit('updateTaskStatus',status);
          });
      }
    },
    getStatusesByProjectId(task) {
      this.$taskDrawerApi.getStatusesByProjectId(task.status.project.id).then(
        (data) => {
          if (this.task?.status?.project?.id !== task.status.project.id) {
            // The drawer shows a task of another project since
            return;
          }
          this.projectStatuses = data;
          for (let i = 0; i < data.length; i++) {
            this.projectStatuses[i] = {key: data[i].name, value: this.getI18nStatus(data[i].name)};
          }
        });
    },
    /**
     * Shows the status of the task its drawer opens, among its project's
     * statuses, or alone when the task is read-only: its reader may be outside
     * the project, whose statuses are then refused. Only the drawer that holds
     * this field calls it.
     *
     * @param {object} task the task the drawer opens
     * @returns {void}
     */
    load(task) {
      if (!task) {
        return;
      }
      if (task.status != null && task.status.project) {
        const statusName = task.status.name;
        if (statusName) {
          this.taskStatus = statusName;
        }
        this.projectStatuses = statusName ? [{key: statusName, value: this.getI18nStatus(statusName)}] : [];
        if (!this.readOnly) {
          this.getStatusesByProjectId(task);
        }
      } else {
        this.projectStatuses.push({key: 'ToDo', value: this.$t('exo.tasks.status.todo')});
        this.projectStatuses.push({key: 'InProgress', value: this.$t('exo.tasks.status.inprogress')});
        this.projectStatuses.push({key: 'WaitingOn', value: this.$t('exo.tasks.status.waitingon')});
        this.projectStatuses.push({key: 'Done', value: this.$t('exo.tasks.status.done')});
        this.taskStatus = 'ToDo';
      }
    },
  }
};
</script>