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
    :id="'projectTask-'+project.id"
    :class="taskViewTabName === 'board' && !filterProjectActive && 'projectTaskBoardContainer'"
    class="projectTasksDashboard">
    <exo-confirm-dialog
      ref="deleteConfirmDialog"
      :message="deleteConfirmMessage"
      :title="$t('popup.deleteStatus')"
      :ok-label="$t('label.ok')"
      :cancel-label="$t('popup.cancel')"
      @ok="deleteConfirm()" />
    <tasks-view-toolbar
      :project="project"
      :status-list="statusList"
      :show-completed-tasks="showCompletedTasks"
      @keyword-changed="filterByKeyword"
      @taskViewChangeTab="getChangeTabValue"
      @filter-task-dashboard="filterTaskDashboard"
      @reset-filter-task-dashboard="resetFiltertaskDashboard">
      <template #left>
        <div class="taskViewBreadcrumb d-flex align-center text-truncate">
          <a
            :title="project.name"
            class="text-color text-truncate flex-shrink-1 flex-grow-0"
            @click="hideProjectDetails()">
            <i class="uiIcon uiBackIcon"></i>
            <span>{{ project.name }}</span>
          </a>
        </div>
      </template>
    </tasks-view-toolbar>
    <div v-if="filterProjectActive && groupName && groupName.projectName" class="px-0 ">
      <div 
        v-for="(projectItem,i) in groupName.projectName" 
        :key="groupItemKey(projectItem)" 
        :class="isExtensionGroup(projectItem) && 'tasksExtensionGroup'"
        class="pt-5">
        <div
          v-if="!isExtensionGroup(projectItem) && projectItem.value && projectItem.value.displayName && projectItem.name!==''"
          class="d-flex align-center mr-3 assigneeFilter pointer">
          <a
            class="toggle-collapse-group"
            href="#"
            @click="showDetailsTask(projectItem.rank)">
            <i
              :id="'uiIconMiniArrowDown'+projectItem.rank"
              class="uiIcon uiIconMiniArrowDown"
              style="display: block">
            </i>
            <i
              :id="'uiIconMiniArrowRight'+projectItem.rank"
              class="uiIcon  uiIconMiniArrowRight"
              style="display: none">
            </i>
          </a>
          <exo-user-avatar
            v-if="projectItem.value.avatar"
            :profile-id="projectItem.value.username"
            :size="26"
            class="pe-2" 
            popover />
          <span class="amount-item">({{ tasksList[i] && tasksList[i].length || 0 }})</span>

          <hr
            role="separator"
            aria-orientation="horizontal"
            class="my-0 v-divider theme--light">
          <i
            v-if="taskViewTabName==='list'"
            icon
            small
            class="uiIconSocSimplePlus d-flex"
            @click="openTaskDrawer()">
          </i>
        </div>
        <div
          v-else
          class="d-flex align-center mr-3 assigneeFilter pointer">
          <a
            :id="'iconTask'+projectItem.rank"
            class="toggle-collapse-group"
            href="#"
            @click="showDetailsTask(projectItem.rank)">
            <i
              :id="'uiIconMiniArrowDown'+projectItem.rank"
              class="uiIcon uiIconMiniArrowDown"
              style="display: block">
            </i>
            <i
              :id="'uiIconMiniArrowRight'+projectItem.rank"
              class="uiIcon  uiIconMiniArrowRight"
              style="display: none">
            </i>
          </a>
          <div v-if="!isExtensionGroup(projectItem) && (projectItem.name==='Unassigned' || projectItem.name==='')" class="defaultAvatar">
            <img :src="defaultAvatar">
          </div>

          <span :class="isExtensionGroup(projectItem) && 'tasksExtensionGroupHeader'" class="nameGroup">{{ groupHeader(projectItem) }}</span>
          <span class="amount-item">({{ tasksList[i] && tasksList[i].length || 0 }})</span>
          <hr
            role="separator"
            aria-orientation="horizontal"
            class="my-0 v-divider theme--light">
          <i
            v-if="taskViewTabName==='list'"
            icon
            small
            class="uiIconSocSimplePlus d-flex"
            @click="openTaskDrawer()">
          </i>
        </div>
        <div :id="'taskView'+projectItem.rank" class="view-project-group-sort">
          <div
            v-show="taskViewTabName == 'board'"
            style="display: block"
            eager>
            <tasks-view-board
              :project="project"
              :status-list="statusList"
              :tasks-list="tasksList[i]"
              :show-completed-tasks="showCompletedTasks"
              @update-status="updateStatus"
              @create-status="createStatus"
              @move-status="moveStatus"
              @delete-status="deleteStatus" />
          </div>
          <div
            v-show="taskViewTabName == 'list'"
            eager>
            <tasks-view-list
              :project="project"
              :status-list="statusList"
              :tasks-list="tasksList[i]"
              :show-completed-tasks="showCompletedTasks" />
          </div>
        </div>
      </div>
    </div>
    <v-tabs-items
      v-show="!filterProjectActive"
      v-if="!loadingTasks">
      <div
        v-show="taskViewTabName == 'board'"
        style="display: block"
        eager>
        <tasks-view-board
          :project="project" 
          :status-list="statusList"
          :tasks-list="tasksList"
          :show-completed-tasks="showCompletedTasks"
          :filter-no-active="true"
          @update-status="updateStatus"
          @create-status="createStatus"
          @move-status="moveStatus"
          @delete-status="deleteStatus" />
      </div>
      <div
        v-show="taskViewTabName == 'list'"
        eager>
        <tasks-view-list
          :project="project"
          :status-list="statusList"
          :tasks-list="tasksList"
          :show-completed-tasks="showCompletedTasks"
          :filter-by-status="filterByStatus=true"
          @update-status="updateStatus" />
      </div>
      <div
        v-show="taskViewTabName == 'gantt'"
        eager>
        <tasks-view-gantt :tasks-list="allProjectTasks" />
      </div>
    </v-tabs-items>

    <div class="ma-0 border-box-sizing">
      <v-btn
        v-if="loadingTasks"
        :loading="loadingTasks"
        :disabled="loadingTasks"
        class="loadMoreButton ma-auto mt-4 btn"
        block
        @click="loadNextPage">
        {{ $t('spacesList.button.showMore') }}
      </v-btn>
    </div>
    <tasks-unscheduled-drawer 
      :project="project"
      :show-completed-tasks="showCompletedTasks" />
  </div>
</template>
<script>
import { CHANGED_EVENT, UPDATED_EVENT, getProviderIds, getTaskIds, loadIndicators } from '../../../../js/taskCardIndicators.js';
import { countFilterExtensions } from '../../../../js/taskFilterExtensions';

export default {
  provide() {
    return {
      taskCardIndicators: this.cardIndicators,
    };
  },
  props: {
    project: {
      type: Number,
      default: 0
    },
  },
  data () {
    return {
      defaultAvatar: '/portal/rest/v1/social/users/default-image/avatar',
      searchedLabels: [],
      keyword: null,
      loadingTasks: false,
      tasksFilter: {},
      filterReadGeneration: 0,
      // Moves at every load, clear and refresh of the view: an answer is applied only while it holds
      // the value its request took, so the request that started last wins
      groupedRefreshSeq: 0,
      // The labels the grouped view was loaded with, which its refresh sends again
      loadedLabels: '',
      // The groupBy of the request whose answer the groups on screen come from
      loadedGroupBy: '',
      taskViewTabName: 'board',
      deleteConfirmMessage: null,
      statusList: [],
      tasksList: [],
      allProjectTasks: [],
      appliedLabels: false,
      groupName: null,
      filterProjectActive: true,
      filterByStatus: false,
      status: null,
      showCompletedTasks: false,
      cardIndicators: {byTask: {}},
      indicatorsGeneration: 0,
      indicatorsTimeout: null,
      indicatorsKey: null,
      indicatorsForced: false,
    };
  },
  watch: {
    tasksList() {
      this.scheduleIndicators();
    },
    allProjectTasks() {
      this.scheduleIndicators();
    },
    project() {
      if (localStorage.getItem(`filterStorage${this.project.id}+${this.taskViewTabName}`)) {
        const projectFilter = JSON.parse(localStorage.getItem(`filterStorage${this.project.id}+${this.taskViewTabName}`));
        this.showCompletedTasks = projectFilter.showCompletedTasks;
        this.tasksFilter = {
          groupBy: projectFilter.groupBy,
          orderBy: projectFilter.orderBy,
          offset: 0,
          limit: 0,
          showCompletedTasks: projectFilter.showCompletedTasks,
          // The filter drawer persists and restores "Favorites only" for a project too, so the
          // fetch must carry it back; otherwise the toggle reads ON while the list is unfiltered.
          favorite: !!projectFilter.favorite,
        };
      } else {
        this.tasksFilter = {
          groupBy: '',
          orderBy: '',
          offset: 0,
          limit: 0,
          showCompletedTasks: false,
          favorite: false,
        };
      }
      
      this.getStatusByProject(this.project.id);
      this.tasksList=[];
      this.groupedRefreshSeq++;
      this.getTasksByProject(this.project.id,'');
      this.getAllProjectTasks(this.project.id);
    }
  },
  created() {
    this.$root.$on('task-filter-extensions-updated', this.refreshForFilterExtensions);
    document.addEventListener('task-filter-extensions-cleared', this.onFilterExtensionsCleared);
    this.$root.$on('task-added', task => {
      if (this.isGroupedView()) {
        this.refreshGroupedView();
        return;
      }
      const flatView = this.flatViewState();
      this.$tasksService.filterTasksList(this.tasksFilter, '', '', '', this.project.id).then(data => {
        if (!this.isFlatViewCurrent(flatView)) {
          return;
        }
        const taskIndex = data.tasks.findIndex(t => t.id === task.id);
        this.tasksList.splice(taskIndex, 0, data.tasks[taskIndex]);
      });
    });

    this.$root.$on('task-isCompleted-updated', () => {
      if (this.isGroupedView()) {
        this.refreshGroupedView();
        return;
      }
      const flatView = this.flatViewState();
      this.$tasksService.filterTasksList(this.tasksFilter, '', '', this.searchedLabels, this.project.id).then(data => {
        if (this.isFlatViewCurrent(flatView)) {
          this.tasksList = data.tasks;
        }
      });
    });

    this.$root.$on('task-description-updated', task => {
      this.updateModifiedTask(task);
    });

    this.$root.$on('task-assignee-coworker-updated', task => {
      this.updateModifiedTask(task);
    });

    this.$root.$on('task-priority-updated', task => {
      this.updateModifiedTask(task);
    });
    this.$root.$on('task-start-date-updated', task => {
      this.updateModifiedTask(task);
    });
    this.$root.$on('task-due-date-updated', task => {
      this.updateModifiedTask(task);
    });
    this.$root.$on('task-status-updated', task => {
      this.updateModifiedTask(task);
    });
    
    this.$root.$on('deleteTask', (event) => {
      if (event && event.detail) {
        const taskId = event.detail;
        if (this.isGroupedView()) {
          this.refreshGroupedView();
        } else {
          this.tasksList = this.tasksList.filter(t => t.id !== taskId);
        }
      }
    });

    document.addEventListener('metadata.favorite.updated', this.onFavoriteUpdated);
    document.addEventListener(CHANGED_EVENT, this.onIndicatorsChanged);
    document.addEventListener(UPDATED_EVENT, this.scheduleIndicators);
  },
  beforeDestroy() {
    document.removeEventListener('metadata.favorite.updated', this.onFavoriteUpdated);
    document.removeEventListener(CHANGED_EVENT, this.onIndicatorsChanged);
    document.removeEventListener(UPDATED_EVENT, this.scheduleIndicators);
    window.clearTimeout(this.indicatorsTimeout);
    this.$root.$off('task-filter-extensions-updated', this.refreshForFilterExtensions);
    document.removeEventListener('task-filter-extensions-cleared', this.onFilterExtensionsCleared);
  },
  methods: {
    scheduleIndicators(force) {
      // Every list change of one tick (the board's, the Gantt's, a provider arriving) makes one request,
      // forced when any of them was: a card's change is never absorbed by a list change landing after it
      this.indicatorsForced = this.indicatorsForced || force === true;
      window.clearTimeout(this.indicatorsTimeout);
      this.indicatorsTimeout = window.setTimeout(() => {
        const forced = this.indicatorsForced;
        this.indicatorsForced = false;
        this.refreshIndicators(forced);
      });
    },
    refreshIndicators(force) {
      const projectId = this.project && this.project.id;
      const taskIds = getTaskIds([...this.tasksList.flat(), ...this.allProjectTasks]);
      // A list change that leaves the same cards, with the same providers, asks nothing again
      const key = `${projectId}|${getProviderIds().join(',')}|${[...taskIds].sort((a, b) => a - b).join(',')}`;
      if (!force && key === this.indicatorsKey) {
        return Promise.resolve();
      }
      this.indicatorsKey = key;
      const generation = ++this.indicatorsGeneration;
      return loadIndicators(projectId, taskIds).then(({byTask, failed}) => {
        if (generation === this.indicatorsGeneration && projectId === (this.project && this.project.id)) {
          this.cardIndicators.byTask = byTask;
          if (failed) {
            // A read a provider failed is never the current answer: the next list change asks again
            this.indicatorsKey = null;
          }
        }
      });
    },
    onIndicatorsChanged() {
      // The whole board is read again, the read a list change makes: a later read always wins, so no
      // answer started before the change can overwrite the changed card
      this.scheduleIndicators(true);
      // A view grouped by a contributed grouping may group by the value that changed
      if (this.isGroupedView() && String(this.tasksFilter && this.tasksFilter.groupBy || '').startsWith('ext:')) {
        this.refreshGroupedView();
      }
    },
    /**
     * Tells whether the view shows groups: set only from the answer that loaded
     * it, never inferred from the shape of a list, since a grouped view with no
     * group holds an empty one.
     * @returns {boolean} true on a grouped view
     */
    isGroupedView() {
      return !!(this.filterProjectActive && this.groupName);
    },
    /**
     * Reads the whole grouped view again with the filter and labels it was
     * loaded with, and replaces its groups and their cards together. The
     * answer is dropped when the board, the tab, the stored filter or the view
     * moved since the request.
     * @returns {Promise} resolved once the answer is applied or dropped
     */
    refreshGroupedView() {
      const projectId = this.project && this.project.id;
      const tab = this.taskViewTabName;
      const generation = this.filterReadGeneration;
      const seq = ++this.groupedRefreshSeq;
      const groupBy = this.tasksFilter && this.tasksFilter.groupBy;
      return this.$tasksService.filterTasksList(this.tasksFilter, '', '', this.loadedLabels, projectId).then(data => {
        if (seq !== this.groupedRefreshSeq
            || generation !== this.filterReadGeneration
            || !this.project || projectId !== this.project.id
            || tab !== this.taskViewTabName) {
          return;
        }
        this.applyFilterAnswer(data, groupBy);
      }).catch(e => console.error('Error refreshing the grouped tasks', e));
    },
    /**
     * Shows an answer of the filter endpoint: its groups when it is grouped,
     * its list otherwise.
     * @param {Object} data the answer
     * @param {string} groupBy the groupBy its request was sent with, which
     *   tells how its groups are rendered
     * @returns {void}
     */
    applyFilterAnswer(data, groupBy) {
      if (data && data.projectName) {
        this.filterProjectActive = true;
        this.tasksList = data.tasks || [];
        this.loadedGroupBy = groupBy || '';
        this.groupName = data;
      } else {
        this.filterProjectActive = false;
        this.groupName = null;
        this.loadedGroupBy = '';
        this.tasksList = data && data.tasks || [];
      }
    },
    /**
     * @returns {Object} what a flat listener's answer must still match to be
     *   applied: the board, the tab and the view counter
     */
    flatViewState() {
      return {
        projectId: this.project && this.project.id,
        tab: this.taskViewTabName,
        seq: this.groupedRefreshSeq,
      };
    },
    /**
     * @param {Object} state what flatViewState took before the request
     * @returns {boolean} true while the view is still flat, on the same board
     *   and tab, and no load, clear or refresh started since
     */
    isFlatViewCurrent(state) {
      return !this.isGroupedView()
        && !!this.project && state.projectId === this.project.id
        && state.tab === this.taskViewTabName
        && state.seq === this.groupedRefreshSeq;
    },
    onFavoriteUpdated(event) {
      const detail = event && event.detail;
      // React only to a task being un-bookmarked while the "Favorites only" filter is active:
      // the task no longer matches the filter and must be dropped from the list (flat or grouped).
      if (!detail || detail.objectType !== 'task' || detail.favorite || !this.tasksFilter.favorite) {
        return;
      }
      const objectId = String(detail.objectId);
      if (this.isGroupedView()) {
        this.refreshGroupedView();
      } else {
        this.tasksList = this.tasksList.filter(t => String(t.id) !== objectId);
      }
    },
    hideProjectDetails() {
      this.$root.$emit('set-url', {type: 'myProjects',id: ''});
      this.$root.$emit('close-quick-task-form');
      document.dispatchEvent(new CustomEvent('hideProjectTasks'));
      this.taskViewTabName = 'board';
      this.$root.$emit('hide-tasks-project');
    },
    getChangeTabValue(value) {
      this.taskViewTabName = value;
      this.getTasksByProject(this.project.id,'');
      if ( value === 'gantt' ) {
        this.getAllProjectTasks(this.project.id);
      }
    },
    onFilterExtensionsCleared(event) {
      // The fetch dropped a refused add-on filter and ran again: the board applies one filter less
      if (this.project && Number(event.detail) === Number(this.project.id)) {
        this.reportAppliedFilterNumber(this.project.id, this.appliedLabels);
      }
    },
    refreshForFilterExtensions(projectId) {
      if (!this.project || Number(projectId) !== Number(this.project.id)) {
        return;
      }
      if (this.taskViewTabName === 'gantt') {
        this.getAllProjectTasks(this.project.id);
      } else {
        this.getTasksByProject(this.project.id, '');
      }
    },
    /**
     * Tells the toolbar how many filters a fetch of the board applies, from
     * what the fetch sends: the board's add-on filters and, outside the
     * Gantt, the usual criteria, « Favorites only », « Show completed tasks »
     * and the labels when it sends them; a keyword shows on the search field
     * instead.
     *
     * @param {Number} projectId the board's project id
     * @param {boolean} withLabels whether the fetch sends labels
     * @returns {void}
     */
    reportAppliedFilterNumber(projectId, withLabels) {
      this.appliedLabels = withLabels;
      let count = countFilterExtensions(projectId);
      if (this.taskViewTabName !== 'gantt') {
        const filter = this.tasksFilter || {};
        count += ['assignee', 'statusId', 'dueDate', 'priority', 'favorite', 'showCompletedTasks']
          .filter(key => filter[key]).length;
        count += withLabels ? 1 : 0;
      }
      this.$root.$emit('task-filter-number', {projectId, count});
    },
    getAllProjectTasks(projectId) {
      if (this.taskViewTabName === 'gantt') {
        this.reportAppliedFilterNumber(projectId, false);
      }
      return this.$tasksService.getTasksByProjectId(projectId).then(data => {
        this.allProjectTasks = [];
        this.allProjectTasks = data ? data : [];
        this.$root.$emit('gantt-displayed', this.allProjectTasks);
      });
    },
    getStatusByProject(ProjectId) {
      return this.$tasksService.getStatusesByProjectId(ProjectId).then(data => {
        this.statusList = data;
      });
    },
    filterByKeyword(keyword,searchonkeyChange){
      if (searchonkeyChange){
        this.getTasksByProject(this.project.id,keyword);
      }
    },
    getTasksByProject(ProjectId, query) {
      const currentTab = this.taskViewTabName;
      this.tasksList = [];
      this.filterProjectActive = false;
      this.groupName = null;
      this.groupedRefreshSeq++;
      if (localStorage.getItem(`filterStorage${ProjectId}+${currentTab}`)) {
        const projectFilter = JSON.parse(localStorage.getItem(`filterStorage${ProjectId}+${currentTab}`));
        if (projectFilter.projectId && projectFilter.projectId === ProjectId && projectFilter.tabView && projectFilter.tabView === currentTab) {
          this.tasksFilter = {
            query: query,
            groupBy: projectFilter.groupBy,
            orderBy: projectFilter.orderBy,
            offset: 0,
            limit: 0,
            showCompletedTasks: projectFilter.showCompletedTasks,
            // Same as the project watcher: the persisted "Favorites only" toggle must reach the
            // request, else a reload shows the filter as set while listing every task.
            favorite: !!projectFilter.favorite,
          };
          this.showCompletedTasks = this.tasksFilter.showCompletedTasks;
          return this.getFilter(this.tasksFilter, ProjectId);
        }
      } else {
        const filterRead = this.getFilterProject(ProjectId, currentTab);
        const generation = this.filterReadGeneration;
        filterRead.then(filterStored => {
          if (generation !== this.filterReadGeneration
              || ProjectId !== this.project.id
              || currentTab !== this.taskViewTabName) {
            return;
          }
          this.tasksFilter = {
            query: query,
            groupBy: this.tasksFilter.groupBy,
            orderBy: this.tasksFilter.orderBy,
            offset: 0,
            limit: 0,
            showCompletedTasks: false,
            favorite: false,
          };

          if (this.tasksFilter.groupBy === 'completed') {
            this.tasksFilter.showCompletedTasks = true;
          }
          this.showCompletedTasks = this.tasksFilter.showCompletedTasks;
          if (filterStored) {
            const jsonToSave = {
              groupBy: this.tasksFilter.groupBy,
              orderBy: this.tasksFilter.orderBy,
              projectId: ProjectId,
              tabView: currentTab,
              showCompletedTasks: this.tasksFilter.showCompletedTasks,
              favorite: false,
            };
            localStorage.setItem(`filterStorage${ProjectId}+${currentTab}`, JSON.stringify(jsonToSave));
          }
          return this.getFilter(this.tasksFilter, ProjectId);
        });
      }
    },
    resetFiltertaskDashboard(){
      this.getTasksByProject(this.project.id,'');
      this.filterByStatus=false;
    },
    filterTaskDashboard(e) {
      this.filterReadGeneration++;
      this.searchedLabels = e.filterLabels.labels;  
      localStorage.setItem('searchedLabels', this.searchedLabels);
      this.loadingTasks = true;
      this.tasksFilter = e.tasks;
      this.showCompletedTasks = e.showCompletedTasks;
      this.tasksFilter.showCompletedTasks = e.showCompletedTasks;
      if (this.tasksFilter.groupBy === 'completed') {
        this.tasksFilter.showCompletedTasks = true;
      }
      if (this.tasksFilter.groupBy === 'none') {
        this.filterByStatus = false;
      }
      this.reportAppliedFilterNumber(this.project.id, !!(e.filterLabels.labels && e.filterLabels.labels.length));
      if (this.tasksFilter.groupBy === 'status') {
        this.tasksFilter.groupBy = '';
        this.filterProjectActive = false;
        this.filterByStatus = true;
        const statusSeq = ++this.groupedRefreshSeq;
        return this.$tasksService.filterTasksList(this.tasksFilter, '', '', e.filterLabels.labels, this.project.id).then(data => {
          if (statusSeq !== this.groupedRefreshSeq) {
            return;
          }
          this.filterProjectActive = false;
          this.groupName = null;
          this.filterByStatus = true;
          this.tasksList = data && data.tasks || [];

        }).finally(() => this.loadingTasks = false);
      } else {
        this.filterByStatus = false;
        this.loadedLabels = e.filterLabels.labels;
        const seq = ++this.groupedRefreshSeq;
        const groupBy = e.tasks && e.tasks.groupBy;
        return this.$tasksService.filterTasksList(e.tasks, '', '', e.filterLabels.labels, this.project.id).then(data => {
          if (seq === this.groupedRefreshSeq) {
            this.applyFilterAnswer(data, groupBy);
          }
        })
          .finally(() => this.loadingTasks = false);
      }
    },
    /**
     * @param {Object} group a group key of a grouped answer
     * @returns {boolean} true for a group of a contributed grouping: the
     *   groups on screen were loaded by a contributed key, and the group is
     *   told by its value, never by its name
     */
    isExtensionGroup(group) {
      return String(this.loadedGroupBy || '').startsWith('ext:')
        && typeof (group && group.value) === 'string' && group.value.startsWith('ext:');
    },
    /**
     * @param {Object} group a group key of a grouped answer
     * @returns {string} the loop key: a contributed group's value, unique
     *   even when two groups share a label
     */
    groupItemKey(group) {
      return this.isExtensionGroup(group) ? group.value : group.name;
    },
    /**
     * @param {Object} group a group key of a grouped answer
     * @returns {string} the header: « No value » for a contributed grouping's
     *   empty group, a contributed group's label verbatim, a built-in group's
     *   label otherwise
     */
    groupHeader(group) {
      if (!this.isExtensionGroup(group)) {
        return this.$t(this.getNameGroup(group.name));
      }
      // « No value » is told by its value; its name is that same message key
      return group.value === 'ext:none' ? this.$t('label.task.group.noValue') : group.name;
    },
    getNameGroup(name){
      if (name==='Unassigned' || name===''){
        return 'label.unassigned';
      } else if (name==='No Label'){
        return 'label.noLabel';
      } else if (name==='No due date'){
        return 'label.noDueDate';
      } else if (name==='Completed'){
        return 'label.task.completed';
      } else if (name==='Uncompleted'){
        return 'label.task.uncompleted';
      } else
      {return name;}

    },
    showDetailsTask(id){
      const uiIconMiniArrowDown = document.querySelector(`#${`uiIconMiniArrowDown${id}`}`);
      const uiIconMiniArrowRight = document.querySelector(`#${`uiIconMiniArrowRight${id}`}`);

      const detailsTask = document.querySelector(`#${`taskView${id}`}`);
      if (detailsTask.style.display !== 'none') {
        detailsTask.style.display = 'none';
        uiIconMiniArrowDown.style.display = 'none';
        uiIconMiniArrowRight.style.display = 'block';
      }
      else {detailsTask.style.display = 'block';
        uiIconMiniArrowDown.style.display = 'block';
        uiIconMiniArrowRight.style.display = 'none';}
    },
    deleteStatus(status) {
      this.deleteConfirmMessage = `${this.$t('popup.msg.deleteStatus')} : ${status.name}? `;
      this.status=status;
      this.$refs.deleteConfirmDialog.open();
    },
    deleteConfirm() {
      return this.$statusService.deleteStatus(this.status.id).then( () => {
        this.$root.$emit('show-alert',{type: 'success',message: this.$t('alert.success.status.deleted')} );
        this.getStatusByProject(this.project.id);
      }).catch(e => {
        console.error('Error when deleting status', e);
        this.$root.$emit('show-alert',{type: 'error',message: this.$t('alert.error')} );
      });
    },
    updateStatus(status) {
      if (status!=null){
        return this.$statusService.updateStatus(status).then( () => {
          this.$root.$emit('show-alert',{type: 'success',message: this.$t('alert.success.status.update')} );
          this.getStatusByProject(this.project.id);
        }).then( () => {
          this.getTasksByProject(this.project.id,'');
        }).catch(e => {
          console.error('Error when updating status', e);
          this.$root.$emit('show-alert',{type: 'error',message: this.$t('alert.error')} );
        });
      } else {
        this.getStatusByProject(this.project.id);
        this.getTasksByProject(this.project.id,'');
      }

    },
    createStatus() {
      this.statusList.forEach(function (element, index) {
        if (!element.project){
          element.project=this.project;
        }
        element.rank=index;
      },  this);
      return this.$statusService.createStatus(this.statusList).then( () => {
        this.$root.$emit('show-alert',{type: 'success',message: this.$t('alert.success.status.created')} );
        this.getStatusByProject(this.project.id);
      }).catch(e => {
        console.error('Error when creating status', e);
        this.$root.$emit('show-alert',{type: 'error',message: this.$t('alert.error')} );
      });
    },
    moveStatus() {
      this.statusList.forEach(function (element, index) {
        if (!element.project){
          element.project=this.project;
        }
        element.rank=index;
      },  this);
      return this.$statusService.moveStatus(this.statusList).then( () => {
        this.$root.$emit('show-alert',{type: 'success',message: this.$t('alert.success.status.moved')} );
        this.getStatusByProject(this.project.id);
      }).catch(e => {
        console.error('Error when moving status', e);
        this.$root.$emit('show-alert',{type: 'error',message: this.$t('alert.error')} );
      });
    },
    getFilter(tasksFilter, ProjectId) {
      if (tasksFilter.groupBy === 'status') {
        tasksFilter.groupBy = '';
        this.filterProjectActive = false;
        this.filterByStatus = true;
        this.reportAppliedFilterNumber(ProjectId, false);
        this.loadedLabels = '';
        const statusSeq = ++this.groupedRefreshSeq;
        this.$tasksService.filterTasksList(this.tasksFilter, '', '', '', ProjectId).then(data => {
          if (statusSeq !== this.groupedRefreshSeq) {
            return;
          }
          this.filterProjectActive = false;
          this.groupName = null;
          this.tasksList = data && data.tasks || [];
        }).finally(() => this.loadingTasks = false);
      } else {
        this.searchedLabels = localStorage.getItem('searchedLabels');   
        const projectStorage = localStorage.getItem('projectStorage');
        const labelsToUse =  Number(projectStorage) === this.project.id ? this.searchedLabels : '';
        if (labelsToUse === '') {
          localStorage.removeItem('searchedLabels');
          localStorage.removeItem('filtersNumber');
          localStorage.removeItem('labelsStorage');
        }      
        this.reportAppliedFilterNumber(ProjectId, !!labelsToUse);
        this.loadedLabels = labelsToUse;
        const seq = ++this.groupedRefreshSeq;
        const groupBy = this.tasksFilter && this.tasksFilter.groupBy;
        this.$tasksService.filterTasksList(this.tasksFilter, '', '', labelsToUse, ProjectId).then(data => {
          if (seq !== this.groupedRefreshSeq) {
            return;
          }
          this.filterByStatus = false;
          this.applyFilterAnswer(data, groupBy);
        }).finally(() => this.loadingTasks = false);
      }
      
    },
    getFilterProject(ProjectId, currentTab) {
      const generation = ++this.filterReadGeneration;
      return this.$projectService.getFilterSettings(ProjectId, currentTab).then((resp) => {
        if (generation !== this.filterReadGeneration
            || ProjectId !== this.project.id
            || currentTab !== this.taskViewTabName) {
          return false;
        }
        this.tasksFilter.groupBy = resp && resp.groupBy || 'none';
        this.tasksFilter.orderBy = resp && resp.orderBy || '';
        return !!resp;
      }).catch(e => {
        console.error('Error reading the tasks filter', e);
        if (generation === this.filterReadGeneration
            && ProjectId === this.project.id
            && currentTab === this.taskViewTabName) {
          this.tasksFilter.groupBy = 'none';
          this.tasksFilter.orderBy = '';
        }
        return false;
      });
    },
    openTaskDrawer() {
      const defaultTask= {id: null,
        status: {project: this.project},
        priority: 'NONE',
        description: '',
        title: ''};
      this.$root.$emit('open-task-drawer', defaultTask);
    },
    /**
     * Refreshes the view after a card was edited: the whole view when it is
     * grouped, the card's place otherwise.
     * @param {Object} task the edited card
     * @returns {void}
     */
    updateModifiedTask(task) {
      if (this.isGroupedView()) {
        this.refreshGroupedView();
        if (this.taskViewTabName === 'gantt') {
          this.$tasksService.getTasksByProjectId(this.project.id).then(tasks => {
            this.allProjectTasks = tasks ? tasks : [];
            this.$root.$emit('refresh-gantt', this.allProjectTasks);
          });
        }
        return;
      }
      const flatView = this.flatViewState();
      this.$tasksService.filterTasksList(this.tasksFilter, '', '', '', this.project.id).then(data => {
        if (!this.isFlatViewCurrent(flatView)) {
          return;
        }
        const taskOldIndex = this.tasksList.findIndex(t => t.id === task.id);
        const taskNewIndex = data.tasks.findIndex(t => t.id === task.id);

        this.tasksList.splice(taskOldIndex, 1);
        this.tasksList.splice(taskNewIndex, 0, data.tasks[taskNewIndex]);
      });
    }
  }
};
</script>
