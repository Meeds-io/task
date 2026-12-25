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
  <div class="taskDrawerDates">
    <task-drawer-field
      :label="$t('taskDrawer.field.startDate')"
      name="startDate"
      icon="fa-calendar-alt"
      class="taskPlanDateCalender"
      :editable="!readOnly">
      <date-format v-if="readOnly" :value="Number(startDate)" />
      <date-picker
        v-else
        ref="taskStartDate"
        v-model="startDate"
        :default-value="false"
        :placeholder="$t('taskDrawer.field.add')"
        :max-value="maximumStartDate"
        width="100%"
        class="flex-grow-1 my-auto"
        @input="emitStartDate(startDate)">
        <template slot="footer">
          <div class="dateFooter">
            <v-btn-toggle
              class="d-flex flex-wrap justify-space-between"
              tile
              color="primary"
              background-color="primary"
              group>
              <v-btn
                value="left"
                class="my-0"
                small
                @click="addBtnStartDate()">
                {{ $t('label.today') }}
              </v-btn>

              <v-btn
                value="center"
                class="my-0"
                small
                @click="addBtnStartDate(1)">
                {{ $t('label.tomorrow') }}
              </v-btn>

              <v-btn
                value="right"
                class="my-0"
                small
                @click="addBtnStartDate(7)">
                {{ $t('label.nextweek') }}
              </v-btn>

              <v-btn
                value="right"
                class="my-0"
                small
                @click="resetStartDate()">
                {{ $t('label.none') }}
              </v-btn>
            </v-btn-toggle>
          </div>
        </template>
      </date-picker>
    </task-drawer-field>
    <task-drawer-field
      :label="$t('taskDrawer.field.dueDate')"
      name="dueDate"
      icon="fa-calendar-check"
      class="taskDueDateCalender"
      :editable="!readOnly">
      <date-format v-if="readOnly" :value="Number(dueDate)" />
      <date-picker
        v-else
        ref="taskDueDate"
        v-model="dueDate"
        :default-value="false"
        :placeholder="$t('taskDrawer.field.add')"
        :min-value="minimumEndDate"
        width="100%"
        class="flex-grow-1 my-auto"
        @input="emitDueDate(dueDate)">
        <template slot="footer">
          <div class="dateFooter">
            <v-btn-toggle
              class="d-flex flex-wrap justify-space-between"
              tile
              color="primary"
              background-color="primary"
              group>
              <v-btn
                value="left"
                class="my-0"
                small
                :disabled="startDate > checkDate()"                
                @click="addBtnDate()">
                {{ $t('label.today') }}
              </v-btn>

              <v-btn
                value="center"
                class="my-0"
                small
                :disabled="startDate > checkDate(1)"                
                @click="addBtnDate(1)">
                {{ $t('label.tomorrow') }}
              </v-btn>

              <v-btn
                value="right"
                class="my-0"
                small
                :disabled="startDate > checkDate(7)"                
                @click="addBtnDate(7)">
                {{ $t('label.nextweek') }}
              </v-btn>

              <v-btn
                value="right"
                class="my-0"
                small
                @click="resetDueDate()">
                {{ $t('label.none') }}
              </v-btn>
            </v-btn-toggle>
          </div>
        </template>
      </date-picker>
    </task-drawer-field>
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
    readOnly: {
      type: Boolean,
      default: false,
    },
    taskDueDate: {
      type: String,
      default: () => 'endDate',
    },
    datePickerTop: {
      type: Boolean,
      default: false,
    },
  },
  data () {
    return {
      startDate: null,
      dueDate: null,
      actualDueDate: {},
      actualTask: {},
      dateShortCutItems: [
        {key: 'today',value: this.$t('label.today')},
        {key: 'tomorrow',value: this.$t('label.tomorrow')},
        {key: 'nextweek',value: this.$t('label.nextweek')},
        {key: 'datePicker',value: this.$t('label.pickDate')}
      ],
      dateItem: ''
    };
  },
  computed: {
    minimumEndDate() {
      if (!this.startDate) {
        return null;
      }
      return new Date(this.startDate);
    },
    maximumStartDate() {
      if (!this.dueDate) {
        return null;
      }
      return new Date(this.dueDate);
    },
  },
  watch: {
    task(newVal) {
      if (JSON.stringify(newVal) !== '{}') {
        this.actualTask = this.task;
        this.reset();
      }
    },
  },
  mounted() {
    this.actualTask = this.task;
    this.reset();
    document.addEventListener('closeDates',()=> {
      if (this.$refs.taskStartDate && this.$refs.taskStartDate.menu) {
        this.$refs.taskStartDate.menu = false;
      }
      if (this.$refs.taskDueDate && this.$refs.taskDueDate.menu) {
        this.$refs.taskDueDate.menu = false;
      }
    });

    $('.taskAssignItem').off('click').on('click', () => {
      if (this.$refs.taskStartDate && this.$refs.taskStartDate.menu) {
        this.$refs.taskStartDate.menu = false;
      }
      if (this.$refs.taskDueDate && this.$refs.taskDueDate.menu) {
        this.$refs.taskDueDate.menu = false;
      }
    });
  },
  methods: {
    checkDate(days) {
      if (!days) {
        days=0;
      }
      const date = new Date();
      date.setDate(date.getDate() + days);
      return date;
    },  
    reset() {
      if (this.actualTask.id!=null) {
        this.startDate = null;
        this.dueDate = null;
        if (this.actualTask.startDate != null) {
          this.$nextTick().then(() => {
            this.startDate = this.toDate(this.actualTask.startDate);
          });
        }
        if (this.actualTask.dueDate != null) {
          this.$nextTick().then(() => {
            this.dueDate = this.toDate(this.actualTask.dueDate);
          });
        }
      } else {
        this.startDate = null;
        this.dueDate = null;
      }
    },
    toDate(date) {
      if (!date) {
        return null;
      } else if (typeof date === 'number') {
        return new Date(date);
      } else if (typeof date === 'string') {
        if (date.indexOf('T') === 10 && date.length > 19) {
          date = date.substring(0, 19);
        }
        return new Date(date);
      } else if (typeof date === 'object') {
        const formattedDate = `${date.year + 1900}/${date.month + 1}/${date.date}`;
        return new Date(formattedDate);
      }
    },
    toDateObject(date) {
      date = this.toDate(date);
      if (!date) {
        return null;
      } else {
        const newDateObject ={
          time: '',
          nanos: '',
          year: '',
          month: '',
          day: '',
          hours: '',
          minutes: '',
          seconds: '',
          timezoneOffset: '',
          date: ''
        };
        newDateObject.time = date.getTime();
        newDateObject.year = date.getUTCFullYear() - 1900;
        newDateObject.month = date.getMonth();
        newDateObject.day = date.getDay();
        newDateObject.hours = date.getHours();
        newDateObject.minutes = date.getMinutes();
        newDateObject.seconds = date.getSeconds();
        newDateObject.timezoneOffset = date.getTimezoneOffset();
        newDateObject.date = date.getDate();
        return newDateObject;
      }
    },
    addBtnDate(days) {
      if (days) {
        const date = new Date();
        date.setDate(date.getDate() + days);
        this.dueDate = date;
      } else {
        this.dueDate = new Date();
      }
      if (this.$refs.taskDueDate && this.$refs.taskDueDate.menu) {
        this.$refs.taskDueDate.menu = false;
      }
    },
    addBtnStartDate(days) {
      if (days) {
        const date = new Date();
        date.setDate(date.getDate() + days);
        this.startDate = date;
      } else {
        this.startDate = new Date();
      }
      if (this.$refs.taskStartDate && this.$refs.taskStartDate.menu) {
        this.$refs.taskStartDate.menu = false;
      }
    },
    resetDueDate() {
      this.dueDate = null;
      this.$emit('dueDateChanged','none');
      if (this.$refs.taskDueDate && this.$refs.taskDueDate.menu) {
        this.$refs.taskDueDate.menu = false;
      }
    },
    resetStartDate() {
      this.startDate = null;
      this.$emit('startDateChanged','none');
      if (this.$refs.taskStartDate && this.$refs.taskStartDate.menu) {
        this.$refs.taskStartDate.menu = false;
      }
    },
    emitStartDate(date) {
      const newDate = this.toDateObject(date);
      if ((!date && this.actualTask.startDate) || (date && !this.actualTask.startDate) || (this.actualTask.startDate && !this.datesEquals(newDate,this.actualTask.startDate))) {
        this.$emit('startDateChanged',newDate);
      }
    },
    emitDueDate(date) {
      const newDate = this.toDateObject(date);
      if ((!date && this.actualTask.dueDate) || (date && !this.actualTask.dueDate) || (this.actualTask.dueDate && !this.datesEquals(newDate,this.actualTask.dueDate))) {
        this.$emit('dueDateChanged',newDate);
      }
    },
    datesEquals(date1,date2){
      if (date1.month===date2.month&&date1.year===date2.year&&date1.date===date2.date){
        return true;
      }
      return false;
    }
  }
};
</script>
