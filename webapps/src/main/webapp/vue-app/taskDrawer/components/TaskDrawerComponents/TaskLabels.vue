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
  <div @click.stop>
    <v-combobox
      id="labelInput"
      ref="selectLabel"
      :value="model"
      :filter="filter"
      :hide-no-data="!search"
      :items="items"
      :search-input.sync="search"
      :label="$t('label.tapLabel.name')"
      attach
      class="pt-0 inputTaskLabel"
      hide-selected
      multiple
      small-chips
      prepend-icon
      solo
      @click="openLabelsList()"
      @input="updateLabels"
      @change="search = ''">
      <template #prepend>
        <i class="uiIconTag uiIconBlue"></i>
      </template>
      <template #no-data>
        <v-list-item>
          <span class="subheading">{{ $t('label.createLabel') }}</span>
          <v-chip
            label
            small>
            {{ search }}
          </v-chip>
        </v-list-item>
      </template>
      <template #selection="{ attrs, item, selected }">
        <v-chip
          v-if="item === Object(item)"
          v-bind="attrs"
          :color="`${item.color} lighten-3`"
          :input-value="selected"
          class="pe-1 font-weight-bold"
          label
          :outlined="!item.color"
          small>
          <span class="pe-2">
            {{ item.text }}
          </span>
          <v-icon
            v-if="item.canEdit"
            x-small
            class="pe-0"
            @click="removeChip(item)">
            close
          </v-icon>
        </v-chip>
      </template>
      <template #item="{ item }">
        <v-list-item @click="pickLabel(item)">
          <v-chip
            :color="`${item.color} lighten-3`"
            :outlined="!item.color"
            label
            small>
            {{ item.text }}
          </v-chip>
        </v-list-item>
      </template>
    </v-combobox>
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
  },
  data() {
    return {
      index: -1,
      items: [],
      nonce: 1,
      model: [],
      labelsLoad: 0,
      labelsTaskId: null,
      changesSaving: 0,
      x: 0,
      search: null,
      y: 0,
      currentUserName: eXo.env.portal.userName,
    };
  },
  watch: {
    model(val, prev) {
      if (val.length === prev.length) {
        this.search = null;
        return;
      }
      this.model = val.map(v => {
        if (typeof v === 'string') {
          v = {
            text: v,
            name: v,
            canEdit: this.task.createdBy===this.currentUserName||this.task.status.project.canManage
          };
          this.items.push(v);
          this.nonce++;
          this.addTaskToLabel(v);
          document.getElementById('labelInput').focus();
        }
        return v;
      });
    },

  },
  created() {
    $(document).on('mousedown', () => {
      if (this.$refs.selectLabel && this.$refs.selectLabel.isMenuActive) {
        window.setTimeout(() => {
          this.$refs.selectLabel.isMenuActive = false;
        }, 200);
      }
    });
    document.addEventListener('closeLabelsList',()=> {
      setTimeout(() => {
        if (this.$refs?.selectLabel) {
          this.$refs.selectLabel.isMenuActive = false;
        }
      }, 100);
    });
    document.addEventListener('loadProjectLabels', event => {
      if (event && event.detail) {
        const task = event.detail;
        this.model = [];
        if (task?.status?.project?.id) {
          this.getProjectLabels(task.status.project.id);
        }
      }
    });
    document.addEventListener('loadTaskLabels', event => {
      if (event && event.detail) {
        const task = event.detail;
        this.resetLabels();
        if (task?.id) {
          this.loadLabels(task.id);
        }
      }
    });
  },
  methods: {
    filter(item, queryText, itemText) {
      if (item.header) {
        return false;
      }
      const hasValue = function (val) {
        return val?.length ? val : '';
      };
      const text = hasValue(itemText);
      const query = hasValue(queryText);
      return text.toString().toLowerCase().indexOf(query.toString().toLowerCase()) > -1;
    },
    getMyAllLabels() {
      this.$taskDrawerApi.getMyAllLabels().then((labels) => {
        this.items = labels.map(function (el) {
          const o = Object.assign({}, el);
          o.text = o.name;
          return o;
        });
      });
    },
    getProjectLabels(projectId) {
      this.$taskDrawerApi.getProjectLabels(projectId).then((labels) => {
        this.items = labels.map(function (el) {
          const o = Object.assign({}, el);
          o.text = o.name;
          return o;
        });
      });
    },
    /**
     * Empties the field when the drawer shows another task, or none. A load
     * still running for the task shown before no longer applies.
     *
     * @returns {void}
     */
    resetLabels() {
      this.labelsLoad++;
      this.labelsTaskId = null;
      this.model = [];
      this.unselectChip();
    },

    /**
     * Shows the labels stored on a task. Only the latest load applies: one
     * started before the field was reset, or before a change of its labels
     * was sent (saveChange), no longer does. Labels the field already shows
     * are left as they are, and so is the chip a Backspace selected: a held
     * Backspace goes on taking out the next chip.
     *
     * @param {number} taskId the task whose labels to show
     * @returns {void}
     */
    loadLabels(taskId) {
      const load = ++this.labelsLoad;
      this.labelsTaskId = taskId;
      this.$taskDrawerApi.getTaskLabels(taskId).then((labels) => {
        if (load === this.labelsLoad && !this.showsLabels(labels)) {
          this.model = labels.map(label => ({...label, text: label.name}));
          this.unselectChip();
        }
      }).catch(e => console.error('Error when getting task\'s labels', e));
    },

    showsLabels(labels) {
      return labels.length === this.model.length
          && labels.every((label, index) => ['id', 'name', 'color', 'canEdit'].every(key => label[key] === this.model[index][key]));
    },

    /**
     * Sends a change of the task's labels, then, once no other change is
     * being sent, shows the labels stored on the task: a label created from
     * its typed name gets its stored id, and a change that failed is undone
     * in the field. A load started before the change no longer applies, as
     * it may not include it.
     *
     * @param {Promise} change the request that adds or removes a label
     * @returns {void}
     */
    saveChange(change) {
      this.labelsLoad++;
      this.changesSaving++;
      change.finally(() => {
        this.changesSaving--;
        if (!this.changesSaving && this.labelsTaskId) {
          this.loadLabels(this.labelsTaskId);
        }
      });
    },

    /**
     * Applies a change the user made in the field: a label removed by its ×
     * or by the Backspace or Delete key, held or not. The field emits it only
     * for the user's own changes, never when the labels are loaded or reset.
     * The labels are compared as objects: two labels with the same name stay
     * distinct. A typed label is still text here; the model watcher turns it
     * into a label and adds it.
     *
     * Typing the name of a label the field shows, then Enter, Tab or leaving
     * the field, makes the field take that label out, as it matches labels
     * by their names: the label is kept, and the typed text is dropped. The
     * field tells it from a × by the text still typed when it reports the
     * removal; the × drops that text before taking its label out.
     *
     * @param {Array} labels the labels the field now holds
     * @returns {void}
     */
    updateLabels(labels) {
      const removedLabels = this.model.filter(label => label === Object(label) && !labels.includes(label));
      const typedText = this.$refs.selectLabel?.internalSearch;
      if (removedLabels.length === 1 && labels.length === this.model.length - 1 && typedText && removedLabels[0].text === typedText) {
        // A new array makes the field show the labels it held again
        this.model = [...this.model];
        return;
      }
      this.model = labels;
      removedLabels.forEach(label => this.removeTaskFromLabel(label));
    },

    /**
     * Takes the label of a chip's × out of the field. The field's own
     * selectItem matches a label by its name, and would take out the first
     * of two labels with the same name: the chip's label is matched as the
     * object the field holds. The text typed in the field is dropped first,
     * since a label taken out while its name is typed there is kept
     * (updateLabels). The selected chip is reset too, as the field's own chip
     * removal does: a Backspace selects the last chip, and once a chip is
     * gone the next Backspace would otherwise find no chip at that position
     * and empty the field. The field reports the change through its input
     * event, and updateLabels removes the label from the task from there.
     *
     * @param {object} label the label of the chip whose × was clicked
     * @returns {void}
     */
    removeChip(label) {
      const combobox = this.$refs.selectLabel;
      combobox.internalSearch = null;
      combobox.selectedIndex = -1;
      combobox.setValue(combobox.internalValue.filter(item => item !== label));
    },

    /**
     * Unselects the chip that a Backspace or the arrow keys selected in the
     * field; the selection does not show. When a Backspace takes a chip out,
     * the field keeps the selection on a chip still in the list, the next
     * one, or the previous one when it took out the last, and drops it when
     * no chip is left. A chip that leaves the field another way, or a list
     * that is replaced, would leave the selection on another chip or past
     * the last one, and the next Backspace would take out a label the user
     * did not select, or every label.
     *
     * @returns {void}
     */
    unselectChip() {
      if (this.$refs.selectLabel) {
        this.$refs.selectLabel.selectedIndex = -1;
      }
    },

    pickLabel(label) {
      this.model = [...this.model, label];
      this.addTaskToLabel(label);
      document.getElementById('labelInput').focus();
    },

    /**
     * Adds a label the field shows to the task, creating it when it was
     * typed. Before the task is created, the drawer keeps it, to add it
     * once the task is created.
     *
     * @param {object} label the label added in the field
     * @returns {void}
     */
    addTaskToLabel(label) {
      if (this.task?.id) {
        const taskId = this.task.id;
        this.saveChange(this.$taskDrawerApi.addTaskToLabel(taskId, label).then( () => {
          this.$root.$emit('show-alert', {
            type: 'success',
            message: this.$t('alert.success.task.label')
          });
          this.$root.$emit('update-task-labels', label, taskId);
        }).catch(e => {
          console.error('Error when updating task\'s labels', e);
          this.$root.$emit('show-alert', {
            type: 'error',
            message: this.$t('alert.error')
          });
        }));
      } else {
        document.dispatchEvent(new CustomEvent('labelListChanged', {detail: label}));
      }
    },

    /**
     * Removes a label that left the field from the task. Before the task is
     * created, the drawer forgets it instead. A label typed for the task has
     * no id until it is created: it stays on the task, and the field shows
     * it again once it is created (saveChange).
     *
     * @param {object} label the label that left the field
     * @returns {void}
     */
    removeTaskFromLabel(label) {
      if (!this.task?.id) {
        this.$emit('label-removed', label);
        return;
      }
      if (!label.id) {
        return;
      }
      const taskId = this.task.id;
      this.saveChange(this.$taskDrawerApi.removeTaskFromLabel(taskId, label.id).then( () => {
        this.$root.$emit('show-alert', {
          type: 'success',
          message: this.$t('alert.success.task.label')
        });
        this.$root.$emit('update-remove-task-labels', label.id, taskId);
      }).catch(e => {
        console.error('Error when updating task\'s labels', e);
        this.$root.$emit('show-alert', {
          type: 'error',
          message: this.$t('alert.error')
        });
      }));
    },
    openLabelsList() {
      this.$emit('labelsListOpened');
    },
  }
};
</script>