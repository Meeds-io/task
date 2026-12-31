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
    :class="charsCount > 0 ? '' : 'emptyEditor'"
    class="projectDescription richEditor" 
    style="position: relative">
    <div
      v-if="editorFailed"
      role="alert"
      class="d-flex flex-wrap align-center">
      <span class="me-4">{{ $t('popup.msg.editorLoadError') }}</span>
      <v-btn
        class="btn"
        small
        @click="loadEditor">
        {{ $t('label.retry') }}
      </v-btn>
    </div>
    <v-progress-linear
      v-else-if="!editorReady"
      color="primary"
      indeterminate />
    <!-- Not shown until the editor is ready, without display: none, which it could not measure -->
    <div :style="editorReady ? null : 'position: absolute; visibility: hidden; width: 100%'">
      <textarea
        ref="editor"
        :id="descriptionTaskContent"
        v-model="inputVal"
        :placeholder="placeholder"
        cols="30"
        rows="10"
        class="textarea"></textarea>
      <div
        v-show="editorReady"
        :class="charsCount > maxLength ? 'tooManyChars' : ''"
        class="activityCharsCount"
        style="">
        {{ charsCount }}{{ maxLength > -1 ? ' / ' + maxLength : '' }}
        <i class="uiIconMessageLength"></i>
      </div>
    </div>
  </div>
</template>

<script>
const EDITOR_MODULE = 'SHARED/commons-editor';

export default {
  props: {
    value: {
      type: String,
      default: ''
    },
    reset: {
      type: Boolean,
      default: false
    },
    placeholder: {
      type: String,
      default: ''
    },
    id: {
      type: String,
      default: ''
    },
    maxLength: {
      type: Number,
      default: -1
    },
  },
  data() {
    return {
      SMARTPHONE_LANDSCAPE_WIDTH: 768,
      descriptionTaskContent: '',
      inputVal: this.value,
      editorReady: false,
      editorFailed: false,
    };
  },
  computed: {
    charsCount() {
      const pureText = this.$utils.htmlToText(this.inputVal);
      return pureText.length;
    },
  },
  watch: {
    inputVal(val) {
      this.$emit('input', val);
    },
    value(val) {
      // Until the editor is ready, its text box holds what the parent sets
      if (!this.editorReady) {
        this.inputVal = val;
      }
      for (const instances in window.CKEDITOR?.instances){
        if (CKEDITOR.instances[instances].element.$.id === this.descriptionTaskContent) {
          const editorData = CKEDITOR.instances[instances].getData();
          // watch value to reset the editor value if the value has been updated by the component parent
          if (editorData != null && val !== editorData) {
            if (val === '') {
              // Destroyed while still counted as ready, which empties its text box, then built as the first time
              CKEDITOR.instances[instances].destroy(true);
              this.editorReady = false;
              this.editorPromise = null;
              this.loadEditor();
            } else {
              CKEDITOR.instances[instances].setData(val);
              CKEDITOR.instances[instances].setData(val);
            }
          }
        }
      }
    },
    reset() {
      if (this.editorReady) {
        CKEDITOR.instances[this.descriptionTaskContent].destroy(true);
        this.initCKEditor();
      }
    },
  },
  mounted() {
    if (this.id !== '' || this.id !== null){
      this.descriptionTaskContent = 'descriptionTaskContent'.concat(this.id);
    } else {
      this.descriptionTaskContent = 'descriptionTaskContent';
    }
    this.loadEditor();
  },
  methods: {
    // Downloads the editor and builds it. After a failure, the next call tries again
    loadEditor() {
      if (!this.editorPromise) {
        this.editorFailed = false;
        this.editorPromise = new Promise((resolve, reject) => window.require([EDITOR_MODULE], resolve, error => {
          // The loader keeps what it could not load until it is forgotten: the next request then tries again
          [EDITOR_MODULE, ...(error.requireModules || [])].forEach(name => window.require.undef(name));
          reject(error);
        }))
          .then(() => this.buildEditor())
          .catch(error => {
            this.editorPromise = null;
            this.editorFailed = true;
            console.error('Could not load the description editor', error);
          });
      }
      return this.editorPromise;
    },
    async buildEditor() {
      // The text box then holds the current value, which may have changed while downloading
      await this.$nextTick();
      if (!this._isDestroyed) {
        // An editor left by a build that failed is replaced
        this.initCKEditor(this.descriptionTaskContent);
      }
    },
    initCKEditor: function (instances) {
      CKEDITOR.plugins.addExternal('/commons-extension/eXoPlugins/embedsemantic/','plugin.js');
      if (typeof CKEDITOR.instances[instances] !== 'undefined') {
        CKEDITOR.instances[instances].destroy(true);
      }
      const toolbar = [
        ['formatOption', 'Bold', 'Italic', 'BulletedList', 'NumberedList', 'Blockquote', 'emoji'],
      ];
      let extraPlugins = 'simpleLink,widget,formatOption,emoji';

      const windowWidth = $(window).width();
      const windowHeight = $(window).height();
      if (windowWidth > windowHeight && windowWidth < this.SMARTPHONE_LANDSCAPE_WIDTH) {
        // Disable suggester on smart-phone landscape
        extraPlugins = 'simpleLink';
      }
      // this line is mandatory when a custom skin is defined
      CKEDITOR.basePath = '/commons-extension/ckeditor/';
      const self = this;
      // The adapter remembers an editor which never got ready, and then builds no other one here
      $(this.$refs.editor).removeData('ckeditorInstance').removeData('_ckeditorInstanceLock');
      $(this.$refs.editor).ckeditor({
        customConfig: `${eXo.env.portal.context}/${eXo.env.portal.rest}/richeditor/configuration?type=project-description&v=${eXo.env.client.assetsVersion}`,
        extraPlugins: extraPlugins,
        allowedContent: true,
        removePlugins: 'image,confirmBeforeReload,maximize,resize',
        toolbar,
        typeOfRelation: 'mention_activity_stream',
        autoGrow_onStartup: true,
        //autoGrow_maxHeight: 300,
        on: {
          instanceReady: function() {
            self.editorReady = true;
          },
          change: function(evt) {
            const newData = evt.editor.getData();
            self.inputVal = newData;
          },
          destroy: function () {
            // An editor that never became ready holds nothing to clear
            if (self.editorReady) {
              self.inputVal = '';
            }
          }
        }
      });
    },
    setFocus: function() {
      CKEDITOR.instances[this.descriptionTaskContent].focus();
    },
    getMessage: function() {
      const newData = CKEDITOR.instances[this.descriptionTaskContent].getData();
      return newData ? newData : '';
    },
  }
};
</script>
