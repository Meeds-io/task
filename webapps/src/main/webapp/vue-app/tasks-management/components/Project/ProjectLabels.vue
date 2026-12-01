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
      <template #selection="{ item, parent }">
        <editable-labels
          :item="item"
          :parent="parent"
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
    $(document).on('mousedown', () => {
      if (this.$refs.selectLabel && this.$refs.selectLabel.isMenuActive) {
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
      if (event && event.detail) {
        const project = event.detail;
        this.model = [];
        this.getProjectLabels(project.id);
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
     * Shows the stored labels of a project. Only the latest load applies,
     * and only while the panel shows that project. A label added while the
     * labels were loading is still being created, and stays in the field.
     *
     * @param {number} projectId the project whose labels to show
     * @returns {void}
     */
    getProjectLabels(projectId) {
      const load = ++this.labelsLoad;
      this.$taskDrawerApi.getProjectLabels(projectId).then((labels) => {
        if (load !== this.labelsLoad || this.project.id !== projectId) {
          return;
        }
        const labelsBeingCreated = this.model.filter(label => label === Object(label) && !label.id);
        this.model = [...labels.map(label => this.toFieldLabel(label)), ...labelsBeingCreated];
      });
    },

    toFieldLabel(label) {
      const fieldLabel = Object.assign({}, label);
      fieldLabel.text = fieldLabel.name;
      fieldLabel.editMenu = false;
      return fieldLabel;
    },

    /**
     * Applies a change the user made in the field: a label removed by its ×,
     * by the Backspace key or by typing its name again, and a label picked
     * from the list. The field emits it only for the user's own changes,
     * never when the labels are loaded or reset. The labels are compared as
     * objects: two labels with the same name stay distinct. A typed label is
     * still text here; the model watcher turns it into a label.
     *
     * @param {Array} labels the labels the field now holds
     * @returns {void}
     */
    updateLabels(labels) {
      const removedLabels = this.model.filter(label => label === Object(label) && !labels.includes(label));
      const pickedLabels = labels.filter(label => label === Object(label) && !this.model.includes(label));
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
     * the stored label in its place. A label removed from the field while it
     * was being created is deleted once created; one renamed or recoloured
     * meanwhile is updated with the name and colour the field shows. A label
     * that could not be created leaves the field.
     *
     * @param {object} fieldLabel the label the field shows
     * @returns {void}
     */
    createLabel(fieldLabel) {
      const projectId = this.project.id;
      const sentLabel = {
        name: fieldLabel.name,
        color: fieldLabel.color,
        project: this.project,
      };
      this.$taskDrawerApi.addLabel(sentLabel).then(label => {
        this.$root.$emit('show-alert', {
          type: 'success',
          message: this.$t('alert.success.label.created')
        });
        const storedLabel = this.toFieldLabel(label);
        const removedIndex = this.labelsRemovedWhileCreated.indexOf(fieldLabel);
        if (removedIndex >= 0) {
          this.labelsRemovedWhileCreated.splice(removedIndex, 1);
          this.deleteLabel(storedLabel, projectId);
          return;
        }
        const changed = fieldLabel.name !== sentLabel.name || fieldLabel.color !== sentLabel.color;
        if (changed) {
          storedLabel.name = fieldLabel.name;
          storedLabel.text = fieldLabel.name;
          storedLabel.color = fieldLabel.color;
        }
        this.model = this.model.map(item => (item === fieldLabel ? storedLabel : item));
        if (changed) {
          this.updateLabel(storedLabel, label);
        }
      }).catch(e => {
        console.error('Error when adding labels', e);
        this.$root.$emit('show-alert', {
          type: 'error',
          message: this.$t('alert.error')
        });
        this.labelsRemovedWhileCreated = this.labelsRemovedWhileCreated.filter(item => item !== fieldLabel);
        this.model = this.model.filter(item => item !== fieldLabel);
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
     * Stores the name and colour a label got while it was being created. A
     * change that could not be saved leaves the field with the stored ones.
     *
     * @param {object} fieldLabel the label the field shows, with its new name and colour
     * @param {object} label the label as stored
     * @returns {void}
     */
    updateLabel(fieldLabel, label) {
      this.$taskDrawerApi.editLabel(fieldLabel).catch(e => {
        console.error('Error when updating labels', e);
        this.$root.$emit('show-alert', {
          type: 'error',
          message: this.$t('alert.error')
        });
        fieldLabel.name = label.name;
        fieldLabel.text = label.name;
        fieldLabel.color = label.color;
      });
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