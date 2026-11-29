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
  <div
    ref="filterGroupTasksDrawer"
    class="filterGroupTasksDrawer mt-4"
    body-classes="hide-scroll decrease-z-index-more"
    right>
    <div v-if="taskViewTabName === 'gantt'">
      <span id="group-1" class="font-weight-bold body-2">{{ $t('label.gantt.scale') }} </span>
      <v-radio-group
        v-model="scaleBy"
        mandatory>
        <v-radio
          :label="$t('label.gantt.scale.day')"
          value="Day" />
        <v-radio
          :label="$t('label.gantt.scale.week')"
          role="radio"
          value="Week" />
        <v-radio
          :label="$t('label.gantt.scale.month')"
          value="Month" />
      </v-radio-group>
    </div>
    <div v-else>
      <span id="group-1" class="font-weight-bold body-2">{{ $t('label.task.groupBy') }}</span>
      <v-radio-group
        v-model="groupBy"
        mandatory>
        <v-radio
          v-if="taskViewTabName !== 'list'"
          :label="$t('label.task.none')"
          value="none" />
        <v-radio
          v-if="taskViewTabName === 'list'"
          :label="$t('label.task.status')"
          value="status" />
        <v-radio
          :label="$t('label.task.assignee')"
          value="assignee" />
        <v-radio
          :label="$t('label.task.labels')"
          value="label" />
        <v-radio
          :label="$t('label.task.dueDate')"
          value="dueDate" />
        <v-radio
          :label="$t('label.task.completed')"
          value="completed" />
        <v-radio
          v-for="option in extensionOptions"
          :key="option.key"
          :label="option.label"
          :value="option.key"
          class="tasksGroupExtensionOption" />
        <v-radio
          v-if="storedExtensionKeyMissing"
          :label="storedExtensionLabel"
          :value="groupBy"
          class="tasksGroupExtensionOption tasksGroupExtensionStoredOption" />
      </v-radio-group>
    </div>
  </div>
</template>
<script>
export default {
  props: {
    value: {
      type: String,
      default: ''
    },
    taskViewTabName: {
      type: String,
      default: ''
    },
    projectId: {
      type: [String, Number],
      default: ''
    },
  },
  data() {
    return {
      groupBy: this.value,
      scaleBy: 'Week',
      extensionOptions: [],
      // Whether the last options read answered 200: only then is a stored
      // contributed grouping it lacks shown as not available
      extensionOptionsLoaded: false,
      extensionOptionsRead: 0,
    };
  },
  computed: {
    /**
     * A stored contributed grouping the options do not hold (not read yet,
     * read failed, or no more offered) keeps a radio of its own, so the
     * mandatory radio group always holds the bound value.
     * @returns {boolean} true when that radio is shown
     */
    storedExtensionKeyMissing() {
      return !!this.groupBy && this.groupBy.startsWith('ext:')
        && !this.extensionOptions.some(option => option.key === this.groupBy);
    },
    storedExtensionLabel() {
      return this.extensionOptionsLoaded ? this.$t('label.task.group.unavailable') : this.$t('label.task.group.extension');
    },
  },
  watch: {
    value(val) {
      if (val !== this.groupBy) {
        this.groupBy = val;
      }
    },
    projectId() {
      // Another board's options are read at the next opening of the drawer;
      // until then the previous board's are dropped, and so is a read in flight
      this.extensionOptionsRead++;
      this.extensionOptions = [];
      this.extensionOptionsLoaded = false;
    },
    groupBy(val) {
      this.$emit('input', val);
    },
    scaleBy(val) {
      this.$emit('scale-changed', val);
    }
  },
  created() {
    this.$root.$on('reset-filter-task-group-sort',groupBy =>{
      this.groupBy = groupBy;
    });
  },
  methods: {
    /**
     * Reads the groupings other add-ons offer on the board. A failed read
     * keeps a stored contributed grouping labelled as pending, since the
     * board may still be grouped by it.
     * @returns {Promise} resolved once the answer is applied or dropped
     */
    loadOptions() {
      const projectId = Number(this.projectId) || 0;
      const read = ++this.extensionOptionsRead;
      if (projectId <= 0 || this.taskViewTabName === 'gantt') {
        this.extensionOptions = [];
        this.extensionOptionsLoaded = false;
        return Promise.resolve();
      }
      return this.$projectService.getGroupOptions(projectId).then(options => {
        if (read === this.extensionOptionsRead) {
          this.extensionOptions = options || [];
          this.extensionOptionsLoaded = true;
        }
      }).catch(e => {
        console.error('Error reading the board groupings', e);
        if (read === this.extensionOptionsRead) {
          this.extensionOptions = [];
          this.extensionOptionsLoaded = false;
        }
      });
    },
  },
  mounted() {
    // The drawer content is mounted at its first opening, which reads the options;
    // the parent's open() reads them again at each later opening
    this.loadOptions();
    this.$nextTick(() => {
      const radiogroup = this.$el.querySelector('[role="radiogroup"]');
      if (radiogroup) {
        radiogroup.setAttribute('aria-labelledby', 'group-1');
      }
    });
  }
};
</script>

