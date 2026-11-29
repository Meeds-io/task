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
  <exo-drawer
    ref="filterTasksDrawer"
    class="filterTasksDrawer"
    body-classes="hide-scroll decrease-z-index-more"
    right>
    <template slot="title">
      {{ $t('label.sortAndFilter') }}
    </template>
    <template slot="content">
      <div class="VuetifyApp">
        <template>
          <v-card class="taskFilter" flat>
            <v-toolbar dense>
              <v-tabs
                v-model="tab">
                <v-tab class="text-capitalize">{{ $t('label.filter.groupandsort') }}</v-tab>
                <v-tab v-if="taskViewTabName != 'gantt' || project" class="text-capitalize">{{ $t('label.filter.filter') }}</v-tab>
                <v-tab v-if="taskViewTabName != 'gantt'" class="text-capitalize">{{ $t('label.filter.label') }}</v-tab>
              </v-tabs>
            </v-toolbar>

            <v-tabs-items v-model="tab">
              <v-tab-item v-if="!project">
                <v-card flat>
                  <tasks-group-drawer
                    ref="filterGroupTasksDrawer"
                    v-model="groupBy" />
                  <tasks-sort-by-drawer
                    ref="filterSortTasksDrawer"
                    v-model="orderBy" />
                </v-card>
              </v-tab-item>

              <v-tab-item v-if="project">
                <v-card flat>
                  <tasks-group-project-drawer
                    ref="filterGroupTasksDrawer"
                    v-model="groupBy"
                    :project-id="project"
                    :task-view-tab-name="taskViewTabName"
                    @scale-changed="changeScale" />
                  <tasks-sort-by-project-drawer
                    v-if="taskViewTabName != 'gantt'"
                    ref="filterSortTasksDrawer"
                    v-model="orderBy" />
                </v-card>
              </v-tab-item>

              <v-tab-item>
                <v-card flat>
                  <form
                    v-if="taskViewTabName !== 'gantt'"
                    ref="form1"
                    class="mt-4">
                    <v-label for="name">
                      <span class="font-weight-bold body-2">{{ $t('filter.task.contains') }}</span>
                    </v-label>
                    <input
                      ref="autoFocusInput1"
                      v-model="query"
                      :placeholder="$t('filter.task.contains')"
                      type="text"
                      name="name"
                      class="input-block-level ignore-vuetify-classes my-3"
                      required>

                    <v-label v-if="project" for="status">
                      <span class="font-weight-bold body-2">{{ $t('filter.task.status') }}</span>
                    </v-label>
                    <select
                      v-if="project"
                      v-model="statusSelected"
                      name="status"
                      class="input-block-level ignore-vuetify-classes my-3">
                      <option value="">{{ $t('label.priority.') }}</option>
                      <option
                        v-for="item in statusList"
                        :key="item.id"
                        :value="item.id"
                        class="text-capitalize">
                        {{ statusFilterLabel(item.name) }}
                      </option>
                    </select>

                    <v-label for="assignee">
                      <span class="font-weight-bold body-2">{{ $t('label.assignee') }}</span>
                    </v-label>
                    <exo-identity-suggester
                      ref="autoFocusInput3"
                      :labels="suggesterLabels"
                      v-model="assignee"
                      :search-options="searchOptions"
                      name="assignee"
                      type-of-relations="user_to_invite"
                      height="40"
                      include-users />
                    <v-label for="taskDueDate">
                      <span class="font-weight-bold body-2">{{ $t('filter.task.due') }}</span>
                    </v-label>
                    <select
                      v-model="dueDateSelected"
                      name="taskDueDate"
                      class="input-block-level ignore-vuetify-classes my-3">
                      <option
                        v-for="item in dueDate"
                        :key="item.name"
                        :value="item.name">
                        {{ $t('label.dueDate.'+item.name.toLowerCase()) }}
                      </option>
                    </select>

                    <v-label for="priority">
                      <span class="font-weight-bold body-2">{{ $t('label.priority') }}</span>
                    </v-label>
                    <select
                      v-model="prioritySelected"
                      name="priority"
                      class="input-block-level ignore-vuetify-classes my-3">
                      <option
                        v-for="item in priority"
                        :key="item.name"
                        :value="item.name">
                        {{ $t('label.priority.'+item.name.toLowerCase()) }}
                      </option>
                    </select>


                    <div class="favoritesOnly d-flex align-center pt-2">
                      <label for="tasksFilterFavoritesOnly" class="flex-grow-1 text-start mb-0">
                        {{ $t('label.filter.favoritesOnly') }}
                      </label>
                      <v-switch
                        id="tasksFilterFavoritesOnly"
                        v-model="favoritesOnly"
                        :aria-label="$t('label.filter.favoritesOnly')"
                        color="primary"
                        class="pa-0 my-auto"
                        hide-details />
                    </div>

                    <div class="showCompleteTasks d-flex align-center pt-2">
                      <label for="tasksFilterShowCompleted" class="flex-grow-1 text-start mb-0">
                        {{ $t('filter.task.showCompleted') }}
                      </label>
                      <v-switch
                        id="tasksFilterShowCompleted"
                        v-model="showCompletedTasks"
                        :aria-label="$t('filter.task.showCompleted')"
                        color="primary"
                        class="pa-0 my-auto"
                        hide-details />
                    </div>
                  </form>
                  <extension-registry-components
                    v-if="project"
                    id="taskFilterSwitches"
                    :key="`task-filter-switches-${project}-${extensionFiltersVersion}`"
                    :params="{
                      projectId: project,
                      filters: extensionFilters,
                      update: updateExtensionFilter,
                    }"
                    name="TasksFilterDrawer"
                    type="task-filter-switch"
                    element="div"
                    strict-type />
                  <extension-registry-components
                    v-if="project"
                    id="taskFilterSections"
                    :key="`task-filter-sections-${project}-${extensionFiltersVersion}`"
                    :params="{
                      projectId: project,
                      filters: extensionFilters,
                      update: updateExtensionFilter,
                    }"
                    name="TasksFilterDrawer"
                    type="task-filter-section"
                    element="div"
                    strict-type />
                </v-card>
              </v-tab-item>

              <v-tab-item>
                <v-card flat>
                  <tasks-labels-drawer
                    ref="filterLabelsTasksDrawer"
                    :project-id="projectId"
                    :labels="labels" />
                </v-card>
              </v-tab-item>
            </v-tabs-items>
          </v-card>
        </template>
      </div>
    </template>
    <template slot="footer">
      <div class="VuetifyApp flex d-flex">
        <v-btn
          class="reset"
          @click="reset">
          <template>
            <i class="fas fa-redo"></i>
            {{ $t('popup.reset') }}
          </template>
        </v-btn>
        <v-spacer />
        <div class="d-btn">
          <v-btn
            class="btn me-2"
            @click="cancel">
            <template>
              {{ $t('popup.cancel') }}
            </template>
          </v-btn>

          <v-btn
            :loading="postProject"
            class="btn btn-primary"
            @click="filterTasks">
            <template>
              {{ $t('label.confirm') }}
            </template>
          </v-btn>
        </div>
      </div>
    </template>
  </exo-drawer>
</template>
<script>
import { getFilterExtensions, saveFilterExtensions } from '../../../../js/taskFilterExtensions';

export default {
  props: {
    task: {
      type: Object,
      default: () => ({}),
    },
    groupBy: {
      type: String,
      default: ''
    },
    orderBy: {
      type: String,
      default: ''
    },
    project: {
      type: String,
      default: ''
    },
    query: {
      type: String,
      default: ''
    },
    taskViewTabName: {
      type: String,
      default: ''
    },
    statusList: {
      type: Array,
      default: () =>[],
    },
    showCompletedTasks: {
      type: Boolean,
      default: false,
    },
  },
  data () {
    return {
      tab: null,
      favoritesOnly: false,
      dueDateSelected: '',
      prioritySelected: '',
      statusSelected: '',
      projectId: 0,
      assignee: '',
      assigneeTask: '',
      dueDate: [
        {name: ''},{name: 'OVERDUE'},{name: 'TODAY'},{name: 'TOMORROW'},{name: 'UPCOMING'}
      ],
      priority: [
        {name: ''},{name: 'NONE'},{name: 'LOW'},{name: 'NORMAL'},{name: 'HIGH'}
      ],
      labels: [],
      extensionFilters: {},
      extensionFiltersVersion: 0,
    };
  },
  computed: {
    suggesterLabels() {
      return {
        placeholder: this.$t('label.assignee'),
        noDataLabel: this.$t('label.noDataLabel'),
      };
    },
    searchOptions() {
      if (this.project) {
        const options = {
          includeCurrentUser: true,
        };
        return {
          searchUrl: '/portal/rest/projects/projectParticipants/'.concat(this.project).concat('/'),
          options: options
        };
      }
      return {};
    },
  },
  created() {
    this.$root.$on('filter-task-labels',labels =>{
      this.labels = labels;
    });
  },
  methods: {
    open() {
      const urlPath = document.location.pathname;
      this.getTabView();
      const projectId = urlPath.includes('projectDetail') && urlPath.split('projectDetail/')[1].split(/[^0-9]/)[0] ?
        Number(urlPath.split('projectDetail/')[1].split(/[^0-9]/)[0]) : 0;
      if (projectId > 0) {
        window.setTimeout(() => {
          document.dispatchEvent(new CustomEvent('loadFilterProjectLabels', {
            detail: projectId
          }));
        }, 200);

      }
      const filterStorageProperty = projectId > 0 ? `filterStorage${projectId}+${this.taskViewTabName}` : 'filterStorageNone+list';

      const localStorageSaveFilter = localStorage.getItem(filterStorageProperty) ?
        JSON.parse(localStorage.getItem(filterStorageProperty)) : null;

      this.groupBy = projectId > 0 && localStorageSaveFilter && localStorageSaveFilter.projectId === projectId && localStorageSaveFilter.groupBy ||
      localStorageSaveFilter && localStorageSaveFilter.projectId === 'None' && localStorageSaveFilter.groupBy ? localStorageSaveFilter.groupBy : '';

      this.orderBy = projectId > 0 && localStorageSaveFilter && localStorageSaveFilter.projectId === projectId && localStorageSaveFilter.orderBy ||
      localStorageSaveFilter && localStorageSaveFilter.projectId === 'None' && localStorageSaveFilter.orderBy ? localStorageSaveFilter.orderBy : '';

      this.favoritesOnly = !!(localStorageSaveFilter && localStorageSaveFilter.favorite);
      this.restoreExtensionFilters();

      this.$root.$emit('reset-filter-task-sort', this.orderBy);
      // Each opening of a board's drawer reads the groupings other add-ons offer there
      if (this.project && this.$refs.filterGroupTasksDrawer && this.$refs.filterGroupTasksDrawer.loadOptions) {
        this.$refs.filterGroupTasksDrawer.loadOptions();
      }
      this.$refs.filterTasksDrawer.open();
    },
    cancel() {
      this.$refs.filterTasksDrawer.close();
      this.query=this.task.query;
      this.assignee=this.task.assignee;
      this.dueDateSelected='';
      this.prioritySelected='';
      this.statusSelected='';
      if (this.taskViewTabName === 'list'){
        this.groupBy='status';
      } else {
        this.groupBy='none';
      }
      this.orderBy='';
      this.labels='';
      this.showCompletedTasks=false;
      this.favoritesOnly=false;
      this.restoreExtensionFilters();
      this.getFilterNumber();
      this.$root.$emit('reset-filter-task-group-sort',this.groupBy);
    },
    reset() {
      this.query = this.task.query;
      this.assignee = this.task.assignee;
      this.dueDateSelected = '';
      this.prioritySelected = '';
      this.statusSelected = '';
      if (this.taskViewTabName === 'list') {
        this.groupBy = 'status';
      } else {
        this.groupBy = '';
      }
      this.orderBy = '';
      this.labels = '';
      this.showCompletedTasks = false;
      this.favoritesOnly = false;
      this.clearExtensionFilters();
      this.getFilterNumber();
      const jsonToSave = {
        groupBy: this.groupBy,
        orderBy: this.orderBy,
        projectId: this.project || 'None',
        tabView: this.taskViewTabName !== '' ? this.taskViewTabName : 'list',
      };
      const project = this.project;
      const ganttTab = this.taskViewTabName === 'gantt';
      this.$root.$emit('reset-filter-task-group-sort', this.groupBy);
      // The reload reads the browser copy: it runs only once the save has
      // written it, or removed it on a failure so that the reload reads the server's.
      return this.saveValueFilterInStorage(jsonToSave).then(saved => {
        if (!saved) {
          localStorage.removeItem(this.filterStorageKey(jsonToSave));
        }
        this.$emit('reset-filter-task');
        if (ganttTab) {
          this.$root.$emit('task-filter-extensions-updated', project);
        }
      });
    },
    resetFields(source) {
      this.query='';
      this.assignee='';
      this.dueDateSelected='';
      this.prioritySelected='';
      this.statusSelected='';
      this.groupBy='';
      this.orderBy='';
      this.labels='';
      this.showCompletedTasks=false;
      this.favoritesOnly=false;
      this.clearExtensionFilters();
      this.$root.$emit('reset-filter-task-group-sort',this.groupBy);
      this.getFilterNumber(source);
      this.$root.$emit('task-filter-extensions-updated', this.project);
    },
    filterTasks() {
      if (this.taskViewTabName === 'gantt') {
        this.saveExtensionFilters();
        this.$root.$emit('task-filter-extensions-updated', this.project);
        this.$refs.filterTasksDrawer.close();
      } else {
        if (this.groupBy === 'completed') {
          this.showCompletedTasks = true;
        }
        const tasks = {
          query: this.query,
          assignee: '',
          statusId: this.statusSelected,
          dueDate: this.dueDateSelected,
          priority: this.prioritySelected,
          showCompletedTasks: this.showCompletedTasks,
          favorite: this.favoritesOnly,
          groupBy: this.groupBy,
          orderBy: this.orderBy,
        };
        const filterGroupSort = {
          groupBy: this.groupBy,
          orderBy: this.orderBy,
        };
        const filterLabels = {
          labels: [],
        };
        if (this.labels) {
          this.labels.forEach(user => {
            filterLabels.labels.push(user.id);
          });
        }
        if (this.assignee) {
          tasks.assignee = this.assignee.remoteId;
        }
        const jsonToSave = {
          groupBy: this.groupBy,
          orderBy: this.orderBy,
          projectId: this.project || 'None',
          tabView: (this.taskViewTabName !== '' ? this.taskViewTabName : 'list'),
        };
        this.saveValueFilterInStorage(jsonToSave);
        this.saveExtensionFilters();
        if (this.project) {
          this.$emit('filter-task', {tasks, filterLabels, showCompletedTasks: this.showCompletedTasks});
          this.getFilterNumber();
          if (this.$refs.filterTasksDrawer) {
            this.$refs.filterTasksDrawer.close();
          }
        } else {
          this.$emit('filter-task-query', tasks, filterGroupSort, filterLabels);

          this.getFilterNumber();
          this.$refs.filterTasksDrawer.close();
        }
      }
    },
    getFilterNumber(source){
      let filtersnumber = 0;
      if (this.query){
        filtersnumber++;
      }
      if (this.assignee){
        filtersnumber++;
      }
      if (this.dueDateSelected){
        filtersnumber++;
      }
      if (this.prioritySelected){
        filtersnumber++;
      }
      if (this.statusSelected){
        filtersnumber++;
      }
      if (this.labels&&this.labels.length>0){
        filtersnumber++;
      }
      if (this.showCompletedTasks){
        filtersnumber++;
      }
      if (this.favoritesOnly){
        filtersnumber++;
      }
      Object.values(this.extensionFilters).forEach(filter => filtersnumber += Number(filter && filter.count) || 0);
      localStorage.setItem('filtersNumber', JSON.stringify(filtersnumber));
      this.$emit('filter-num-changed',filtersnumber,source);
    },
    updateExtensionFilter(id, payload, count, state) {
      this.extensionFilters = {
        ...this.extensionFilters,
        [id]: {payload, count: Number(count) || 0, state},
      };
    },
    restoreExtensionFilters() {
      this.extensionFilters = this.project ? getFilterExtensions(this.project) : {};
      this.extensionFiltersVersion++;
    },
    saveExtensionFilters() {
      if (this.project) {
        saveFilterExtensions(this.project, this.extensionFilters);
      }
    },
    clearExtensionFilters() {
      this.extensionFilters = {};
      this.saveExtensionFilters();
      this.extensionFiltersVersion++;
    },
    /**
     * Saves the group and sort terms on the server, then writes the browser
     * copy of what was saved.
     * @param {Object} value the terms, with the projectId ('None' for My tasks) and
     *   the tabView they belong to
     * @returns {Promise<boolean>} true once the browser copy is written,
     *   false when the server refused or failed (no copy written)
     */
    saveValueFilterInStorage(value) {
      localStorage.setItem('projectStorage', JSON.stringify(this.project));
      const showCompletedTasks = this.showCompletedTasks;
      const favoritesOnly = this.favoritesOnly;
      return this.$projectService.saveFilterSettings(value).then((response) => {
        if (!response) {
          return false;
        }
        value.showCompletedTasks = showCompletedTasks;
        value.favorite = favoritesOnly;
        localStorage.setItem(this.filterStorageKey(value), JSON.stringify(value));
        return true;
      }).catch(e => {
        console.error('Error saving the tasks filter', e);
        this.$root.$emit('show-alert', {type: 'error', message: this.$t('alert.error')});
        return false;
      });
    },
    /**
     * @param {Object} value terms carrying the projectId ('None' for My tasks) and
     *   the tabView they were saved for
     * @returns {string} the browser key of their copy
     */
    filterStorageKey(value) {
      return value.projectId && value.projectId !== 'None'
        ? `filterStorage${value.projectId}+${value.tabView}`
        : 'filterStorageNone+list';
    },
    statusFilterLabel(item) {
      if (this.$t(`label.status.${item.toLowerCase()}`).includes('label.status')) {
        return item;
      } else {
        return this.$t(`label.status.${item.toLowerCase()}`);
      }
    },
    getTabView(){
      const urlPath=document.location.pathname;
      if (document.getElementsByClassName('taskTabList')[0] && urlPath.includes('projectDetail')) {
        if (document.getElementsByClassName('taskTabList')[0].getAttribute('aria-selected')==='true'){
          this.taskViewTabName='list';
        } else if (document.getElementsByClassName('taskTabBoard')[0].getAttribute('aria-selected')==='true'){
          this.taskViewTabName='board';
        } else if (document.getElementsByClassName('taskTabGantt')[0].getAttribute('aria-selected')==='true'){
          this.taskViewTabName='gantt';
        }
      }
      return this.taskViewTabName;
    },
    changeScale(value) {
      this.$root.$emit('scale-value-changed', value);
    }
  }
};
</script>
