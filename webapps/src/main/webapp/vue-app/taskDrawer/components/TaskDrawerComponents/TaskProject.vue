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
  <div>
    <v-container
      class="full-width"
      pa-0
      fluid
      d-flex>
      <v-combobox
        ref="select"
        :filter="filterProjects"
        v-model="projectModel"
        :items="projects"
        :label="projectLabel"
        @keydown.delete="handleRemove($event)"
        attach
        class="pt-0 mb-0 inputTaskProjectName taskInputArea"
        solo
        prepend-icon
        @click="$emit('projectsListOpened')"
        @blur="$emit('blur')">
        <template #selection="{ attrs, item, parent, selected }">
          <v-chip
            v-if="item === Object(item)"
            v-bind="attrs"
            :color="`${item.color} lighten-3`"
            :input-value="selected"
            :title="$t('tooltip.clickToEdit')"
            class="projectName"
            small
            text-color="white"
            @click="$emit('projectsListOpened')">
            <span 
              class="body-2 text-truncate"
              @click="parent.selectItem(item)">
              {{ item.name }}
            </span>
          </v-chip>
        </template>
        <template #item="{ item }">
          <v-list-item @click="updateTaskProject(item)">
            <v-chip
              :color="`${item.color} lighten-3`"
              dark
              text-color="white"
              small>
              <span class="text-truncate">
                {{ item.name }}
              </span>
            </v-chip>
          </v-list-item>
        </template>
      </v-combobox>
    </v-container>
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
    }
  },
  data() {
    return {
      projects: [],
      projectModel: null,
      search: null,
      projectLabel: '',
      menuId: `ProjectMenu${parseInt(Math.random() * 10000)
        .toString()
        .toString()}`,
    };
  },
  watch: {
    projectModel () {
      if (this.$refs.select && this.$refs.select.isMenuActive) {
        setTimeout(() => {
          this.$refs.select.isMenuActive = false;
        }, 50);
      }
    },
    task() {
      if (this.task && this.task.status && this.task.status.project && !this.task.status.name) {
        this.$taskDrawerApi.getDefaultStatusByProjectId(this.task.status.project.id).then((status) => {
          this.task.status = status;
        });
      }
    }
  },
  created() {
    this.getProjects();
    // The list is attached inside this component: a press inside it is not an
    // outside press, and closing on it would hide the item before its click
    $(document).on('mousedown', event => {
      if (this.$refs.select?.isMenuActive && !this.$el.contains(event.target)) {
        window.setTimeout(() => {
          this.$refs.select.isMenuActive = false;
        }, 200);
      }
    });
    document.addEventListener('closeProjectList',()=> {
      setTimeout(() => {
        if (typeof this.$refs.select !== 'undefined') {
          this.$refs.select.isMenuActive = false;
        }
      }, 100);
    });
  },
  methods: {
    /**
     * Shows the project of the task its drawer opens. Only the drawer that
     * holds this field calls it.
     *
     * @param {object} task the task the drawer opens
     * @returns {void}
     */
    load(task) {
      if (!task) {
        return;
      }
      if (task.status && task.status.project) {
        this.projectModel = this.task.status.project;
      } else {
        this.projectModel = null;
        this.projectLabel = this.$t('label.noProject');
      }
    },
    getProjects() {
      this.$taskDrawerApi.getProjects().then((projects) => {
        this.projects = projects.projects;
      });
    },
    filterProjects(item, queryText) {
      return ( item.name.toLocaleLowerCase().indexOf(queryText.toLocaleLowerCase()) >-1 || item.name.toLocaleLowerCase().indexOf(queryText.toLocaleLowerCase()) > -1 );},
    updateTask() {
      this.$taskDrawerApi.updateTask(this.task.id, this.task)
        .then( () => {
          this.$root.$emit('update-task-widget-list', this.task);
          this.$root.$emit('show-alert', { type: 'success', message: this.$t('alert.success.task.project') });})
        .catch(e => {
          console.error('Error when updating task\'s title', e);
          this.$root.$emit('show-alert',{type: 'error',message: this.$t('alert.error')} );
        });
    },
    updateTaskProject(project) {
      // A pick closes the list, as a single-choice select does: the projectModel
      // watcher does not fire when the project picked is the current one
      if (this.$refs.select) {
        this.$refs.select.isMenuActive = false;
      }
      this.$taskDrawerApi.getDefaultStatusByProjectId(project.id).then((status) => {
        this.task.status = status;
        this.updateTask();
        this.projectModel = project;
      }).then( () => {
        this.$root.$emit('update-task-project', this.task);
      });
    },
    /**
     * Gives the focus to the project field and opens its list of projects.
     *
     * @returns {void}
     */
    openProjectsList() {
      if (this.$refs.select) {
        this.$refs.select.focus();
        this.$refs.select.isMenuActive = true;
      }
    },
    handleRemove() {
      const project = this.projectModel;
      window.setTimeout(() => {
        this.projectModel = project;
      }, 5);
    },
  }
};
</script>