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
  <div @click.stop @keydown.capture="ignoreHeldRemoval">
    <v-combobox
      id="labelInput"
      ref="selectLabel"
      :value="model"
      :filter="filter"
      :hide-no-data="!search"
      :items="items"
      :search-input.sync="search"
      :label="$t('label.tapLabel.name')"
      :readonly="labelsLoading"
      attach
      class="pt-0 inputProjectLabel"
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
      <template #selection="{ item }">
        <editable-labels
          :item="item"
          :editable="project.id == null || !!item.id"
          @remove-label="removeChip"
          @edit-label-on-create="editLabelBeforeCreate" />
      </template>
    </v-combobox>
  </div>
</template>

<script>
export default {
  props: {
    project: {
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
      labelsRemovedWhileCreated: [],
      labelsLoad: 0,
      labelsLoading: false,
      x: 0,
      search: null,
      y: 0,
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
          };
          this.items.push(v);
          this.nonce++;
          this.addLabel(v);
        }
        return v;
      });
    },

  },
  created() {
    // The list is attached inside this component: a press inside it is not an
    // outside press, and closing on it would hide the item before its click
    $(document).on('mousedown', event => {
      if (this.$refs.selectLabel?.isMenuActive && !this.$el.contains(event.target)) {
        window.setTimeout(() => {
          this.$refs.selectLabel.isMenuActive = false;
        }, 200);
      }
    });
    document.addEventListener('closeLabelsList',()=> {
      setTimeout(() => {
        if (typeof this.$refs.selectLabel !== 'undefined') {
          this.$refs.selectLabel.isMenuActive = false;
        }
      }, 100);
    });
    document.addEventListener('loadAllProjectLabels', event => {
      this.model = [];
      this.unselectChip();
      if (event && event.detail) {
        const project = event.detail;
        this.model = [];
        this.getProjectLabels(project.id);
      } else {
        // A new project is offered no label typed for another one
        this.items = [];
      }
    });
  },
  methods: {
    filter(item, queryText, itemText) {
      if (item.header) {
        return false;
      }
      const hasValue = function (val) {
        return val != null ? val : '';
      };
      const text = hasValue(itemText);
      const query = hasValue(queryText);
      return text.toString().toLowerCase().indexOf(query.toString().toLowerCase()) > -1;
    },

    /**
     * Shows the stored labels of a project. The field is read-only until
     * they are shown, so that no label is added or removed meanwhile. Only
     * the latest load applies, and only while the panel shows that project.
     *
     * @param {number} projectId the project whose labels to show
     * @returns {void}
     */
    getProjectLabels(projectId) {
      const load = ++this.labelsLoad;
      this.labelsLoading = true;
      this.$taskDrawerApi.getProjectLabels(projectId).then((labels) => {
        if (load === this.labelsLoad && this.project.id === projectId) {
          this.model = labels.map(label => this.toFieldLabel(label));
          this.unselectChip();
        }
      }).finally(() => {
        if (load === this.labelsLoad) {
          this.labelsLoading = false;
        }
      });
    },

    /**
     * Stops an auto-repeated Backspace or Delete before it reaches the
     * field's input while no text is typed in it: each repeat would take a
     * chip out, and for an existing project delete its label and take it off
     * its tasks. Only a fresh press takes a chip out; holding the key still
     * erases typed text.
     *
     * @param {KeyboardEvent} event a key pressed in the field
     * @returns {void}
     */
    ignoreHeldRemoval(event) {
      const combobox = this.$refs.selectLabel;
      if (event.repeat
          && (event.key === 'Backspace' || event.key === 'Delete')
          && event.target === combobox?.$refs.input
          && !combobox.internalSearch) {
        event.stopPropagation();
      }
    },

    /**
     * Takes the label of a chip's × out of the field. The field's own
     * selectItem matches a label by its name, and would take out the first
     * of two labels with the same name: a stored label is matched by its id,
     * since a saved rename or colour gives its chip the stored label as a
     * new object, and a label not stored yet as the object the field holds.
     * The text typed in the field is dropped first, since a label taken out
     * while its name is typed there is kept (updateLabels). The selected
     * chip is reset too, as the field's own chip removal does: a Backspace
     * selects the last chip, and once a chip is gone the next Backspace
     * would otherwise find no chip at that position and empty the field.
     * The field reports the change through its input event, and
     * updateLabels deletes or forgets the label from there.
     *
     * @param {object} label the label of the chip whose × was clicked
     * @returns {void}
     */
    removeChip(label) {
      const combobox = this.$refs.selectLabel;
      combobox.internalSearch = null;
      combobox.selectedIndex = -1;
      combobox.setValue(combobox.internalValue.filter(item => (label.id ? item.id !== label.id : item !== label)));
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

    toFieldLabel(label) {
      const fieldLabel = { ...label };
      fieldLabel.text = fieldLabel.name;
      fieldLabel.editMenu = false;
      return fieldLabel;
    },

    /**
     * Applies a change the user made in the field: a label removed by its ×
     * or by the Backspace key, and a label picked from the list. The field
     * emits it only for the user's own changes, never when the labels are
     * loaded or reset. The labels are compared as objects: two labels with
     * the same name stay distinct. A typed label is still text here; the
     * model watcher turns it into a label.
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
      const pickedLabels = labels.filter(label => label === Object(label) && !this.model.includes(label));
      const typedText = this.$refs.selectLabel?.internalSearch;
      if (removedLabels.length === 1 && !pickedLabels.length && typedText && removedLabels[0].text === typedText) {
        // A new array makes the field show the labels it held again
        this.model = [...this.model];
        return;
      }
      this.model = labels;
      removedLabels.forEach(label => this.removeLabel(label));
      pickedLabels.forEach(label => {
        if (this.project.id != null) {
          this.createLabel(label);
        } else {
          this.$emit('add-label', label);
        }
      });
    },

    addLabel(label) {
      if ( this.project.id!= null ) {
        this.createLabel(label);
      } else {
        this.$emit('add-label', label);
      }
      this.model.push(label);
      document.getElementById('labelInput').focus();
    },

    /**
     * Creates, for an existing project, a label the field shows, then shows
     * the stored label in its place; until then, the label's menu stays
     * closed, so it keeps the name and colour it is created with. A label
     * removed from the field while it was being created is deleted once
     * created. A label that could not be created leaves the field.
     *
     * @param {object} fieldLabel the label the field shows
     * @returns {void}
     */
    createLabel(fieldLabel) {
      const projectId = this.project.id;
      this.$taskDrawerApi.addLabel({
        name: fieldLabel.name,
        color: fieldLabel.color,
        project: this.project,
      }).then(label => {
        this.$root.$emit('show-alert', {
          type: 'success',
          message: this.$t('alert.success.label.created')
        });
        const storedLabel = this.toFieldLabel(label);
        const removedIndex = this.labelsRemovedWhileCreated.indexOf(fieldLabel);
        if (removedIndex >= 0) {
          this.labelsRemovedWhileCreated.splice(removedIndex, 1);
          this.deleteLabel(storedLabel, projectId);
        } else {
          this.model = this.model.map(item => (item === fieldLabel ? storedLabel : item));
        }
      }).catch(e => {
        console.error('Error when adding labels', e);
        this.$root.$emit('show-alert', {
          type: 'error',
          message: this.$t('alert.error')
        });
        this.labelsRemovedWhileCreated = this.labelsRemovedWhileCreated.filter(item => item !== fieldLabel);
        this.model = this.model.filter(item => item !== fieldLabel);
        this.unselectChip();
      });
    },

    /**
     * Removes a label that left the field: an existing project's label is
     * deleted, or, while it is still being created, deleted once created;
     * before the project exists, the drawer forgets it.
     *
     * @param {object} item the label that left the field
     * @returns {void}
     */
    removeLabel(item) {
      if (this.project.id == null) {
        this.$emit('label-removed', item);
      } else if (item.id) {
        this.deleteLabel(item, this.project.id);
      } else {
        this.labelsRemovedWhileCreated.push(item);
      }
    },

    /**
     * Deletes a label of a project. A label that could not be deleted is
     * still stored: the field shows it again, unless the panel shows another
     * project by then.
     *
     * @param {object} label the label to delete, as the field shows it
     * @param {number} projectId the project the label belongs to
     * @returns {void}
     */
    deleteLabel(label, projectId) {
      this.$taskDrawerApi.removeLabel(label.id).then( () => {
        this.$root.$emit('show-alert', {
          type: 'success',
          message: this.$t('alert.success.label.deleted')
        });
      }).catch(e => {
        console.error('Error when removibg labels', e);
        this.$root.$emit('show-alert', {
          type: 'error',
          message: this.$t('alert.error')
        });
        if (this.project.id === projectId && !this.model.includes(label)) {
          this.model = [...this.model, label];
        }
      });
    },
    openLabelsList() {
      this.$emit('labelsListOpened');
    },
    editLabelBeforeCreate(label) {
      this.$emit('edit-label-on-create', label);
    }
  }
};
</script>