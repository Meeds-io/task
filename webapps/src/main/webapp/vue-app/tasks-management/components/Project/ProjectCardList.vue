<!--

  This file is part of the Meeds project (https://meeds.io/).

  Copyright (C) 2020 -2024 Meeds Association contact@meeds.io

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
  <div id="ProjectCardList" class="tasksListContainer">
    <div
      v-if="showPlaceholder"
      class="noTasksProject">
      <v-icon size="60" class="primary--text mb-3">fas fa-tasks</v-icon>
      <p class="text-title font-weight-regular mb-3">{{ showPlaceholderResetSearch && $t('label.task.noResultWithFilter1') || $t('label.tasks.welcome') }}</p>
      <p class="text-title font-weight-regular">{{ showPlaceholderResetSearch && $t('label.task.noResultWithFilter2') || $t('label.noTask.today') }}</p>
      <v-btn
        class="btn btn-primary my-4"
        v-on="{
          click: showPlaceholderResetSearch && resetFilter || openProjectDrawer,
        }">
        <span class="mx-2 text-capitalize-first-letter subtitle-1">
          {{ showPlaceholderResetSearch && $t('label.task.resetFilter') || $t('label.add.newProject') }}
        </span>
      </v-btn>
    </div>
    <div v-else-if="showSkeleton">
      <v-card flat class="transparent">
        <v-container class="full-width pa-0 py-4">
          <v-row class="mx-n2 my-0 border-box-sizing">
            <v-col
              v-for="n in skeletonCount"
              :key="`project-skeleton-${n}`"
              cols="12"
              md="6"
              lg="4"
              xl="4"
              class="px-2 py-0 projectItem">
              <div class="py-3">
                <v-skeleton-loader
                  type="article"
                  class="projectCardSkeleton" />
              </div>
            </v-col>
          </v-row>
        </v-container>
      </v-card>
    </div>
    <div v-else>
      <v-card flat class="transparent">
        <v-item-group class="py-4">
          <v-container class="full-width pa-0">
            <v-row class="mx-n2 my-0 border-box-sizing">
              <v-col
                v-for="project in displayedProjects"
                :key="project.id"
                :id="`project-${project.id}`"
                cols="12"
                md="6"
                lg="4"
                xl="4"
                class="px-2 py-0 projectItem">
                <project-card
                  :project="project"
                  @refreshProjects="searchProjects" />
              </v-col>
            </v-row>
            <v-row class="ma-0 border-box-sizing">
              <v-btn
                v-if="canShowMore"
                :loading="loadingProjects"
                :disabled="loadingProjects"
                class="loadMoreButton ma-auto mt-4 btn"
                block
                @click="loadNextPage">
                {{ $t('spacesList.button.showMore') }}
              </v-btn>
            </v-row>
          </v-container>
        </v-item-group>
      </v-card>
    </div>
  </div>
</template>
<script>
export default {
  props: {
    spaceName: {
      type: String,
      default: '',
    },
    keyword: {
      type: String,
      default: null,
    },
    projectFilterSelected: {
      type: String,
      default: 'ALL',
    },
    loadingProjects: {
      type: Boolean,
      default: false,
    },
  },
  data() {
    return {
      maxTasksSize: 10,
      projects: [],
      offset: 0,
      projectSize: 0,
      pageSize: 20,
      limit: 20,
      limitToFetch: 0,
      originalLimitToFetch: 0,
      disableBtn: false,
      startSearchAfterInMilliseconds: 600,
      endTypingKeywordTimeout: 50,
      startTypingKeywordTimeout: 0,
      typing: false,
      lastSearch: 0,
    };
  },
  computed: {
    displayedProjects() {
      // The backend has no "favorites" filter, so filter the loaded list by the
      // favorite flag client-side when that option is selected.
      if (this.projectFilterSelected === 'FAVORITES') {
        return this.projects.filter(project => project.favorite);
      }
      return this.projects;
    },
    canShowMore() {
      return this.loadingProjects || this.projects.length >= this.limitToFetch;
    },
    showPlaceholder() {
      return !this.projects?.length && !this.loadingProjects;
    },
    showSkeleton() {
      // Initial load: show placeholder cards until the first page arrives.
      return this.loadingProjects && !this.projects?.length;
    },
    skeletonCount() {
      return Math.min(this.limit, 6);
    },
    showPlaceholderResetSearch() {
      return this.projectFilterSelected !== 'ALL' || this.keyword?.length;
    },
  },
  watch: {
    keyword() {
      if (!this.keyword) {
        this.typing = false;
        this.resetSearch();
        this.searchProjects();
        return;
      }
      this.startTypingKeywordTimeout = Date.now();
      this.loadingProjects = true;
      if (!this.typing) {
        this.typing = true;
        this.waitForEndTyping();
      }
    },
    limitToFetch() {
      this.searchProjects();
    },
    projectFilterSelected() {
      this.searchProjects();
    },

  },
  created() {
    this.originalLimitToFetch = this.limitToFetch = this.limit;
    this.$root.$on('update-projects-list', () => {
      this.searchProjects();
    });
    // Tasks changed on a board change its card: the list is read again
    document.addEventListener('hideProjectTasks', () => this.searchProjects());
  },
  methods: {
    searchProjects() {
      this.loadingProjects = true;
      // Only the answer of the latest request is displayed, whatever the order of the answers
      const search = ++this.lastSearch;
      return this.$projectService.getProjectsList(this.spaceName,this.keyword,this.projectFilterSelected,this.offset, this.limitToFetch, false, true).then(data => {
        if (search !== this.lastSearch) {
          return;
        }
        //this.projects.push(...data.projects);
        this.projects = data && data.projects || [];
        this.projectSize = data && data.projectNumber || 0;
        return this.$nextTick();
      }).then(() => {
        if (search === this.lastSearch && this.keyword && this.projects.length >= this.limitToFetch) {
          this.limitToFetch += this.pageSize;
        }
      })
        .finally(() => {
          if (search !== this.lastSearch) {
            return;
          }
          this.loadingProjects = this.typing;
          this.$root.$applicationLoaded();
          this.$emit('display-projects-toolbar', this.projects.length > 0 );
        });
    },
    resetSearch() {
      if (this.limitToFetch !== this.originalLimitToFetch) {
        this.limitToFetch = this.originalLimitToFetch;
      }
    },
    loadNextPage() {
      this.originalLimitToFetch = this.limitToFetch += this.pageSize;
    },
    waitForEndTyping() {
      window.setTimeout(() => {
        if (!this.typing) {
          return;
        }
        if (Date.now() - this.startTypingKeywordTimeout > this.startSearchAfterInMilliseconds) {
          this.typing = false;
          this.searchProjects();
        } else {
          this.waitForEndTyping();
        }
      }, this.endTypingKeywordTimeout);
    },
    openProjectDrawer() {
      this.$root.$emit('open-project-drawer', {});
    },
    resetFilter() {
      this.$emit('reset-filter');
    },
  }
};
</script>
