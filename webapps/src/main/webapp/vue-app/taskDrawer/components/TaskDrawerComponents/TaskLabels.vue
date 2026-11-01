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
      :label="readOnly ? '' : $t('taskDrawer.field.add')"
      :item-value="labelValue"
      :readonly="readOnly"
      :append-icon="readOnly ? '' : '$dropdown'"
      attach
      class="pt-0 inputTaskLabel"
      hide-selected
      multiple
      small-chips
      solo
      @click="!readOnly && openLabelsList()"
      @input="updateLabels"
      @change="search = ''">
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
      <template #selection="{ attrs, item, selected, index }">
        <v-btn
          v-if="hiddenCount && index === limit"
          class="taskLabelsMore text-none px-1"
          color="primary"
          text
          @mousedown.stop
          @click.stop="showAll = true">
          {{ $t('taskDrawer.labels.more', {0: hiddenCount}) }}
        </v-btn>
        <v-chip
          v-else-if="item === Object(item) && (!limit || showAll || index < limit)"
          v-bind="attrs"
          :color="`${item.color} lighten-3`"
          :class="[attrs.class, item.color && 'coloredTaskLabel']"
          :input-value="selected"
          class="pe-1 font-weight-bold"
          label
          :outlined="!item.color"
          small>
          <span class="pe-2">
            {{ item.text }}
          </span>
          <v-icon
            v-if="item.canEdit && removable(item) && !readOnly"
            x-small
            class="pe-0"
            @click="removeChip(item)">
            close
          </v-icon>
        </v-chip>
        <v-btn
          v-if="limit && showAll && model.length > limit && index === model.length - 1"
          class="taskLabelsLess text-none px-1"
          color="primary"
          text
          @mousedown.stop
          @click.stop="showAll = false">
          {{ $t('taskDrawer.labels.less') }}
        </v-btn>
      </template>
      <template #item="{ item }">
        <v-list-item @click="pickLabel(item)">
          <v-chip
            :color="`${item.color} lighten-3`"
            :class="item.color && 'coloredTaskLabel'"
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
    limit: {
      type: Number,
      default: 0,
    },
    readOnly: {
      type: Boolean,
      default: false,
    },
  },
  data() {
    return {
      showAll: false,
      index: -1,
      items: [],
      model: [],
      labelsLoad: 0,
      labelsReset: 0,
      storedLabelIds: [],
      labelChanges: {},
      changesSaving: 0,
      x: 0,
      search: null,
      y: 0,
      currentUserName: eXo.env.portal.userName,
    };
  },
  computed: {
    /**
     * The labels left out of the first ones shown, which « See more » shows.
     *
     * @returns {number} the count of hidden labels, 0 when all show
     */
    hiddenCount() {
      return this.limit && !this.showAll && this.model.length > this.limit ? this.model.length - this.limit : 0;
    },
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
          this.addTaskToLabel(v);
          this.$refs.selectLabel?.focus();
        }
        return v;
      });
    },

  },
  created() {
    // The list is attached inside this component: a press inside it is not an
    // outside press, and closing on it would hide the label before its click
    $(document).on('mousedown', event => {
      if (this.$refs.selectLabel?.isMenuActive && !this.$el.contains(event.target)) {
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
  },
  methods: {
    /**
     * Shows the labels of the task its drawer opens, and offers its project's
     * labels. Only the drawer that holds this field calls it; a task with no
     * id, as the drawer closing gives, empties the field.
     *
     * @param {object} task the task the drawer opens
     * @returns {void}
     */
    load(task) {
      if (!task) {
        return;
      }
      this.resetLabels();
      if (task.status?.project?.id) {
        this.getProjectLabels(task.status.project.id);
      }
      if (task.id) {
        this.loadLabels(task.id);
      }
    },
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
    /**
     * Offers the labels of a project in the list, while the drawer's task is
     * in that project.
     *
     * @param {number} projectId the project whose labels to offer
     * @returns {void}
     */
    getProjectLabels(projectId) {
      this.$taskDrawerApi.getProjectLabels(projectId).then((labels) => {
        if (this.task?.status?.project?.id === projectId) {
          this.items = labels.map(function (el) {
            const o = Object.assign({}, el);
            o.text = o.name;
            return o;
          });
        }
      });
    },

    /**
     * Tells the labels apart for the field (item-value): a stored label by
     * its id, a label not stored yet as the object itself, so that text typed
     * in the field never matches a label by its name.
     *
     * @param {object} label a label of the field or of its list
     * @returns {number|object} what the field compares the label by
     */
    labelValue(label) {
      return label.id || label;
    },

    /**
     * Empties the field when the drawer shows another task, or none. A load
     * still running for the task shown before no longer applies, nor does a
     * change sent for it (saveChange).
     *
     * @returns {void}
     */
    resetLabels() {
      this.labelsLoad++;
      this.labelsReset++;
      this.storedLabelIds = [];
      this.labelChanges = {};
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
      this.$taskDrawerApi.getTaskLabels(taskId).then((labels) => {
        if (load !== this.labelsLoad || this.task?.id !== taskId) {
          return;
        }
        this.storedLabelIds = labels.map(label => label.id);
        if (!this.showsLabels(labels)) {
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
     * Sends a change of the task's labels. The ids of the labels stored on
     * the task are kept from the last load and from each change saved, so
     * that a label whose change failed is shown as stored, even when the
     * labels cannot be read again (showStoredLabel). The changes of a label
     * are followed together (labelChanges): it is shown as stored once none
     * of them is waiting for its answer, since a change still being sent
     * may yet change what is stored, and only when one of them failed, the
     * field showing what the others saved. A change sent for the task the
     * field showed before it was reset updates neither the kept ids nor the
     * field. Once no other change is being sent, the labels stored on the
     * drawer's task are shown: a label created from its typed name gets its
     * stored id. A load started before the change no longer applies, as it
     * may not include it.
     *
     * @param {object} label the label added or removed
     * @param {boolean} adding whether the label is added to the task
     * @param {Promise} request the request that adds or removes it
     * @param {Function} onSaved called once the change is saved
     * @returns {void}
     */
    saveChange(label, adding, request, onSaved) {
      const reset = this.labelsReset;
      const changes = (label.id && this.labelChanges[label.id]) || {sending: 0, failed: false};
      if (label.id) {
        this.labelChanges[label.id] = changes;
      }
      changes.sending++;
      changes.label = label;
      this.labelsLoad++;
      this.changesSaving++;
      request.then(() => {
        this.$root.$emit('show-alert', {
          type: 'success',
          message: this.$t('alert.success.task.label')
        });
        if (label.id && reset === this.labelsReset) {
          this.storedLabelIds = this.storedLabelIds.filter(id => id !== label.id);
          if (adding) {
            this.storedLabelIds.push(label.id);
          }
        }
        onSaved();
      }).catch(e => {
        console.error('Error when updating task\'s labels', e);
        this.$root.$emit('show-alert', {
          type: 'error',
          message: this.$t('alert.error')
        });
        changes.failed = true;
      }).finally(() => {
        changes.sending--;
        if (!changes.sending) {
          if (this.labelChanges[label.id] === changes) {
            delete this.labelChanges[label.id];
          }
          if (changes.failed && reset === this.labelsReset) {
            this.showStoredLabel(changes.label);
          }
        }
        this.changesSaving--;
        if (!this.changesSaving && this.task?.id) {
          this.loadLabels(this.task.id);
        }
      });
    },

    /**
     * Shows a label whose change failed as it is stored on the task: in the
     * field when the task has it, out of it otherwise. A label not stored
     * yet has no id, and the task does not have it. The field holds a label
     * as the object its latest change was sent with: no load replaces the
     * field's labels while a change is being sent, and a label it shows is
     * not offered in the list.
     *
     * @param {object} label the label of the latest change that was sent
     * @returns {void}
     */
    showStoredLabel(label) {
      const stored = !!label.id && this.storedLabelIds.includes(label.id);
      if (stored === this.model.includes(label)) {
        return;
      }
      this.model = stored ? [...this.model, label] : this.model.filter(item => item !== label);
      this.unselectChip();
    },

    /**
     * Applies a change the user made in the field: a label removed by its ×
     * or by the Backspace or Delete key, held or not, and a label typed in
     * it. The field emits it only for the user's own changes, never when the
     * labels are loaded or reset. It tells the labels apart by their ids, and
     * a label not stored yet as the object itself (labelValue), so two labels
     * with the same name stay distinct; the removed labels are found as the
     * objects the field held.
     *
     * A label that cannot be taken off the task yet (removable) stays in
     * its place in the field. A held Backspace goes on past it when it is
     * the last chip; on another chip, the selection stays on it until the
     * field unselects it, as a read-back or a failed change does when it
     * changes the labels shown (unselectChip).
     *
     * A typed label is still text here; the model watcher turns it into a
     * label and adds it, unless it is the name of a label the field shows:
     * that label is kept, and the typed text is dropped. The field adds no
     * other label: a label picked in the list is added by pickLabel.
     *
     * @param {Array} labels the labels the field now holds
     * @returns {void}
     */
    updateLabels(labels) {
      const removedLabels = this.model.filter(label => !labels.includes(label) && this.removable(label));
      this.model = [
        ...this.model.filter(label => !removedLabels.includes(label)),
        ...labels.filter(label => label !== Object(label) && !this.model.some(shown => shown.text === label)),
      ];
      removedLabels.forEach(label => this.removeTaskFromLabel(label));
    },

    /**
     * Tells whether a label can leave the field. A label typed for a task
     * gets its id only once the field reads the task's labels back, as the
     * request that creates it answers without it: until then it cannot be
     * taken off the task, and its chip shows no ×. Before the task is
     * created, any label can leave the field.
     *
     * @param {object} label a label the field shows
     * @returns {boolean} whether the label can leave the field
     */
    removable(label) {
      return !!label.id || !this.task?.id;
    },

    /**
     * Takes the label of a chip's × out of the field, as the object the
     * field holds. The click then reaches the field, which unselects the
     * chip a Backspace selected. The field reports the change through its
     * input event, and updateLabels removes the label from the task from
     * there.
     *
     * @param {object} label the label of the chip whose × was clicked
     * @returns {void}
     */
    removeChip(label) {
      const combobox = this.$refs.selectLabel;
      combobox.setValue(combobox.internalValue.filter(item => item !== label));
    },

    /**
     * Unselects the chip that a Backspace or the arrow keys selected in the
     * field. When a Backspace takes a chip out,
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
      this.$refs.selectLabel?.focus();
    },

    /**
     * Adds a label the field shows to the task, creating it when it was
     * typed; the project's labels are then loaded again, so that the list
     * offers the created label with its id. Before the task is created, the
     * drawer keeps it, to add it once the task is created.
     *
     * @param {object} label the label added in the field
     * @returns {void}
     */
    addTaskToLabel(label) {
      if (this.task?.id) {
        const taskId = this.task.id;
        const projectId = this.task.status.project.id;
        this.saveChange(label, true, this.$taskDrawerApi.addTaskToLabel(taskId, label), () => {
          this.$root.$emit('update-task-labels', label, taskId);
          if (!label.id) {
            this.getProjectLabels(projectId);
          }
        });
      } else {
        this.$emit('labelAdded', label);
      }
    },

    /**
     * Removes a label that left the field from the task. Before the task is
     * created, the drawer forgets it instead.
     *
     * @param {object} label the label that left the field
     * @returns {void}
     */
    removeTaskFromLabel(label) {
      if (!this.task?.id) {
        this.$emit('label-removed', label);
        return;
      }
      const taskId = this.task.id;
      this.saveChange(label, false, this.$taskDrawerApi.removeTaskFromLabel(taskId, label.id), () => {
        this.$root.$emit('update-remove-task-labels', label.id, taskId);
      });
    },
    openLabelsList() {
      this.$emit('labelsListOpened');
    },
  }
};
</script>