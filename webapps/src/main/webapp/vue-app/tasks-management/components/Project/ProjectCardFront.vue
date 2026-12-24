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
  <v-card
    :id="`project-${project.id}`"
    class="projectCardItem d-flex flex-column"
    flat
    outlined
    hover
    @mouseenter="retrieveManagers"
    @focusin="retrieveManagers">
    <!-- Left accent bar carrying the project color -->
    <div
      :class="project.color || 'projectMonogramDefault'"
      class="projectCardColorBar"></div>
    <!-- Header: project name/space + favorite & actions (identity carried by the left color bar) -->
    <div class="d-flex align-start px-3 pt-3">
      <div
        class="projectCardHeading flex-grow-1 text-truncate pointer"
        @click="showProjectTasksDetails(project)">
        <div class="projectCardTitle text-truncate">{{ project.name }}</div>
        <div
          v-if="!isInSpace && space && space.displayName"
          class="d-flex align-center text-truncate mt-1">
          <exo-space-avatar
            :space="space"
            :size="18"
            link-style />
        </div>
      </div>
      <div class="d-flex align-center flex-shrink-0">
        <favorite-button
          v-if="objectId"
          :id="objectId"
          :favorite="isFavorite"
          :space-id="favoriteSpaceId"
          type="project"
          type-label="project" />
        <v-btn
          v-if="project.canManage"
          class="px-0 ms-1"
          icon
          small
          @click="displayActionMenu = true">
          <v-icon size="18">fa-ellipsis-v</v-icon>
        </v-btn>
        <v-menu
          v-model="displayActionMenu"
          :attach="`#project-${project.id}`"
          transition="slide-x-reverse-transition"
          content-class="projectActionMenu"
          offset-y>
          <v-list class="pa-0" dense>
            <v-list-item class="menu-list" @click="openEditDrawer()">
              <v-list-item-title class="subtitle-2">
                <i class="uiIcon uiIconEdit pe-1"></i>
                <span>{{ $t('label.edit') }}</span>
              </v-list-item-title>
            </v-list-item>
            <extension-registry-components
              :params="{
                project,
              }"
              name="TaskProjectMenu"
              type="task-project-menu"
              parent-element="div"
              element="div" />
            <v-list-item class="draftButton" @click="confirmDeleteProject()">
              <v-list-item-title class="subtitle-2">
                <i class="uiIcon uiIconTrash pe-1"></i>
                <span>{{ $t('label.delete') }}</span>
              </v-list-item-title>
            </v-list-item>
            <v-list-item class="clone" @click="confirmCloneProject()">
              <v-list-item-title class="subtitle-2">
                <i class="uiIcon uiIconCloneNode pe-1"></i>
                <span>{{ $t('label.clone') }}</span>
              </v-list-item-title>
            </v-list-item>
            <v-list-item class="px-2 noColorLabel">
              <v-list-item-title class="noColorLabel caption text-center text--secondary">
                <span @click="changeColorProject(project,'')">{{ $t('label.noColor') }}</span>
              </v-list-item-title>
            </v-list-item>
            <v-list-item>
              <v-list-item-title class="subtitle-2 row projectColorPicker mx-auto my-2">
                <span
                  v-for="(color, i) in projectColors"
                  :key="i"
                  :class="[ color.class , color.class === project.color ? 'isSelected' : '']"
                  class="projectColorCell"
                  @click="changeColorProject(project,color.class)"></span>
              </v-list-item-title>
            </v-list-item>
          </v-list>
        </v-menu>
      </div>
    </div>

    <!-- Description -->
    <div
      class="px-3 mt-3 projectCardDescription pointer"
      @click="showProjectTasksDetails(project)">
      <span v-if="hasDescription">{{ getDescription() }}</span>
      <span v-else class="text-light-color font-italic">{{ $t('label.noDescription') }}</span>
    </div>

    <v-spacer />

    <!-- Footer: member avatars + task count -->
    <div class="px-3 pt-3 pb-2 mt-3 d-flex align-center projectCardFooter">
      <exo-user-avatars-list
        v-if="avatarToDisplay.length"
        :users="managerUsers"
        :max="maxDisplayedManagers"
        :icon-size="28"
        :margin-left="avatarToDisplay.length > 1 && 'ml-n3' || ''"
        :compact="avatarToDisplay.length > 1"
        @open-detail="$root.$emit('displayProjectManagers', avatarToDisplay)" />
      <span v-else class="caption text-light-color">{{ $t('message.noManager') }}</span>
      <v-spacer />
      <div
        v-if="tasksCount"
        class="projectCardProgress d-flex align-center flex-shrink-0">
        <span class="caption text-light-color me-2">{{ tasksCount }}</span>
        <!-- keyed on the segments' order: tooltips already rendered are not reordered -->
        <div :key="segmentsOrder" class="projectCardProgressBar d-flex">
          <v-tooltip
            v-for="segment in statusSegments"
            :key="segment.name"
            bottom>
            <template #activator="{ on, attrs }">
              <div
                class="projectCardProgressSegment"
                :style="{ width: `${segment.pct}%`, backgroundColor: segment.color }"
                v-bind="attrs"
                v-on="on"></div>
            </template>
            <span>{{ segment.value }} - {{ segment.name }}</span>
          </v-tooltip>
        </div>
      </div>
      <span
        v-else-if="tasksCount === 0"
        class="caption text-light-color flex-shrink-0">
        {{ $t('label.project.card.tasksCount', {0: 0}) }}
      </span>
    </div>

    <exo-confirm-dialog
      ref="CancelSavingChangesDialog"
      :message="$t('popup.msg.delete', {0: project.name})"
      :title="$t('popup.confirm')"
      :ok-label="$t('popup.delete')"
      :cancel-label="$t('popup.cancel')"
      @ok="deleteProject()" />
    <exo-confirm-dialog
      ref="CancelSavingChangesCloneDialog"
      :message="$t('popup.msg.clone', {0: project.name})"
      :title="$t('popup.confirm')"
      :ok-label="$t('popup.clone')"
      :cancel-label="$t('popup.cancel')"
      @ok="cloneProject()" />
  </v-card>
</template>
<script>
const MAX_DISPLAYED_MANAGERS = 4;

// Cards share managers: each one is requested once for the page
const sharedRequests = new Map();

function requestOnce(key, request) {
  if (!sharedRequests.has(key)) {
    sharedRequests.set(key, request().catch(e => {
      sharedRequests.delete(key);
      throw e;
    }));
  }
  return sharedRequests.get(key);
}

export default {
  props: {
    project: {
      type: Object,
      default: null,
    }
  },
  data () {
    return {
      displayActionMenu: false,
      waitTimeUntilCloseMenu: 200,
      // Palette for the per-status progress segments, indexed by the status
      // column rank so a given status keeps the same colour on every card:
      // ToDo (slate) -> InProgress (blue) -> WaitingOn (amber) -> Done (green).
      statusPalette: ['#94a3b8', '#60a5fa', '#fbbf24', '#34d399', '#a78bfa', '#f87171'],
      projectColors: [
        { class: 'asparagus' },
        { class: 'munsell_blue' },
        { class: 'navy_blue' },
        { class: 'purple' },
        { class: 'red' },
        { class: 'brown' },
        { class: 'laurel_green' },
        { class: 'sky_blue' },
        { class: 'blue_gray' },
        { class: 'light_purple' },
        { class: 'hot_pink' },
        { class: 'light_brown' },
        { class: 'moss_green' },
        { class: 'powder_blue' },
        { class: 'light_blue' },
        { class: 'pink' },
        { class: 'Orange' },
        { class: 'gray' },
        { class: 'green' },
        { class: 'baby_blue' },
        { class: 'light_gray' },
        { class: 'beige' },
        { class: 'yellow' },
        { class: 'plum' },
      ],
      maxDisplayedManagers: MAX_DISPLAYED_MANAGERS,
      managerUsers: [],
    };
  },
  computed: {
    hasDescription() {
      return !!(this.project && this.project.description && this.getDescription().trim().length);
    },
    objectId() {
      return this.project && this.project.id && String(this.project.id);
    },
    isFavorite() {
      return !!(this.project && this.project.favorite);
    },
    favoriteSpaceId() {
      return this.project && this.project.spaceDetails && this.project.spaceDetails.id
        && String(this.project.spaceDetails.id);
    },
    managerIdentities() {
      return this.project && this.project.managerIdentities;
    },
    avatarToDisplay () {
      const projectManagersList = [];
      if ( this.managerIdentities && this.managerIdentities.length ) {
        this.managerIdentities.forEach((manager) => {
          manager.ariaLabel=`${this.$t('project.card.managerAvatar.ariaLabel')}`;
          projectManagersList.push({'userName': manager.username, 'ariaLabel': manager.ariaLabel});
        });
      }
      return projectManagersList;
    },
    // What the list gives to draw the managers: a reload that gives the same
    // keeps their avatars, with the details already retrieved
    listedManagersKey() {
      return JSON.stringify((this.managerIdentities || []).map(({username, displayName, avatar, enable, deleted}) =>
        [username, displayName, avatar, enable, deleted]));
    },
    space() {
      return this.project && this.project.spaceCard;
    },
    tasksCount() {
      return this.project && this.project.statistics ? this.project.statistics.totalNumberTasks : null;
    },
    isInSpace() {
      // When the portlet is displayed inside a space, every project belongs to
      // that space, so the per-card space chip is redundant.
      return !!(eXo.env.portal.spaceId);
    },
    statusSegments() {
      if (!this.tasksCount) {
        return [];
      }
      return this.project.statistics.statusStats
        .filter(stat => stat.value > 0)
        .map(stat => {
          const rank = stat.rank || 0;
          return {
            name: stat.name,
            value: stat.value,
            rank,
            pct: Math.round((stat.value / this.tasksCount) * 100),
            color: this.statusPalette[rank % this.statusPalette.length],
          };
        })
        .sort((a, b) => a.rank - b.rank);
    },
    segmentsOrder() {
      return this.statusSegments.map(segment => segment.name).join();
    },
  },
  watch: {
    listedManagersKey: {
      immediate: true,
      handler() {
        // The list's fields draw the avatars. Every field the avatar checks is
        // set, so that it sends no request of its own. The objects are completed
        // in place once retrieved: replacing them would re-create the avatars
        this.managerUsers = this.avatarToDisplay.map(({userName, ariaLabel}) => {
          const manager = this.managerIdentities.find(identity => identity.username === userName);
          return {
            id: userName,
            username: userName,
            // the name of a deleted user comes from its profile
            fullname: manager.deleted ? '' : manager.displayName,
            avatar: manager.avatar,
            enabled: manager.enable !== false,
            deleted: !!manager.deleted,
            external: false,
            primaryProperty: '',
            ariaLabel,
          };
        });
      },
    },
  },
  created() {
    $(document).on('mousedown', () => {
      if (this.displayActionMenu) {
        window.setTimeout(() => {
          this.displayActionMenu = false;
        }, this.waitTimeUntilCloseMenu);
      }
    });
  },
  methods: {
    showProjectTasksDetails(project) {
      document.dispatchEvent(new CustomEvent('showProjectTasks', {detail: project}));
    },
    openEditDrawer() {
      this.$emit('openDrawer');
    },
    onCloseDrawer: function (drawer) {
      this.drawer = drawer;
    },
    confirmDeleteProject: function () {
      this.$refs.CancelSavingChangesDialog.open();
    },
    confirmCloneProject: function () {
      this.$refs.CancelSavingChangesCloneDialog.open();
    },
    deleteProject() {
      this.$projectService.deleteProjectInfo(this.project)
        .then(() => this.$emit('refreshProjects'))
        .then(this.$root.$emit('show-alert',{type: 'success',message: this.$t('alert.success.project.deleted')} ))
        .catch(e => {
          console.error('Error updating project', e);
          this.$root.$emit('show-alert',{type: 'error',message: this.$t('alert.error')} );
        });
    },
    cloneProject() {
      this.$projectService.cloneProject(this.project)
        .then(() => this.$emit('refreshProjects'))
        .then(this.$root.$emit('show-alert',{type: 'success',message: this.$t('alert.success.project.cloned')} ))
        .catch(e => {
          console.error('Error updating project', e);
          this.$root.$emit('show-alert',{type: 'error',message: this.$t('alert.error')} );
        });
    },
    changeColorProject(project,color) {
      this.$projectService.updateProjectColor(project, color)
        .then(() => this.$emit('projectChangeColor'))
        .then(this.project.color = color);
    },
    getDescription(){
      // Entities are decoded one by one: htmlToText on the whole text would change its spaces
      return this.project.description
        .replace(/<[^>]*>/g, '')
        .replace(/&#?\w+;/g, entity => this.$utils.htmlToText(entity) || '\u00a0');
    },
    retrieveManagers() {
      // The hover card shows fields the list lacks, as the external mark
      this.managerUsers.slice(0, MAX_DISPLAYED_MANAGERS).forEach(manager => {
        requestOnce(`user-${manager.username}`, () => this.$userService.getUser(manager.username, 'settings'))
          .then(user => Object.keys(user).forEach(key => this.$set(manager, key, user[key])))
          // the avatar stays drawn from the list's fields
          .catch(e => console.error('Error retrieving project manager', e));
      });
    },
  },
};
</script>
