/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
 */
package org.exoplatform.task.dao.condition;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;

public class Conditions {
  public static String ID = "id";
  public static String TASK_TITLE = "title";
  public static String TASK_DES = "description";
  public static String TASK_PRIORITY = "priority";
  public static String TASK_ASSIGNEE = "assignee";
  public static String TASK_COWORKER = "coworker";
  public static String TASK_WATCHER = "watcher";
  public static String TASK_CREATOR = "createdBy";
  public static String TASK_STATUS = "status";
  public static String TASK_STATUS_NAME = "status.name";
  public static final String TASK_STATUS_ID = "status.id";
  public static final String TASK_CREATED_TIME = "createdTime";
  public static String TASK_DUEDATE = "dueDate";
  public static String TASK_PROJECT = "status.project.id";
  public static String TASK_LABEL_USERNAME = "labels.label.username";
  public static String TASK_LABEL_ID = "labels.label.id";
  public static String TASK_COMPLETED = "completed";
  public static String TASK_START_DATE = "startDate";
  public static String TASK_END_DATE = "endDate";
  public static String TASK_MANAGER = "status.project.manager";
  public static String TASK_PARTICIPATOR = "status.project.participator";
  public static String TASK_MENTIONED_USERS = "mentionedUsers";
  public static final String TASK_LOGS = "logs";

  public static final String MANAGER = "manager";
  public static final String PARTICIPATOR = "participator";
  public static final String NAME = "name";
  public static final String PARENT = "parent";
  public static final String PARENT_ID = "parent.id";
  public static final String USERNAME = "username";  
  public static final String LABEL_TASK_ID = "tasks.task.id";

  public static <T> SingleCondition<T> eq(String fieldName, T value) {
    return new SingleCondition<T>(SingleCondition.EQ, fieldName, value);
  }
  /**
   * @param fieldName the field
   * @param value the value the field differs from
   * @param <T> the value's type
   * @return the condition that the field differs from the value; as in SQL,
   *         a null field matches neither this condition nor {@link #eq}, so
   *         a caller that wants it adds {@link #isNull} in an
   *         {@link #or(Condition...)}
   */
  public static <T> SingleCondition<T> notEq(String fieldName, T value) {
    return new SingleCondition<T>(SingleCondition.NOT_EQ, fieldName, value);
  }
  public static <T> SingleCondition<T> like(String fieldName, T value) {
    return new SingleCondition<T>(SingleCondition.LIKE, fieldName, value);
  }
  /**
   * @param fieldName a text field
   * @param value the text the field contains, taken literally: its {@code %}
   *          and {@code _} are characters, not wildcards
   * @return the condition that the field contains the text, ignoring case
   */
  public static SingleCondition<String> contains(String fieldName, String value) {
    return new SingleCondition<>(SingleCondition.CONTAINS, fieldName, value);
  }
  public static <T> SingleCondition<T> gt(String fieldName, T value) {
    return new SingleCondition<T>(SingleCondition.GT, fieldName, value);
  }
  public static <T> SingleCondition<T> lt(String fieldName, T value) {
    return new SingleCondition<T>(SingleCondition.LT, fieldName, value);
  }
  public static <T> SingleCondition<T> gte(String fieldName, T value) {
    return new SingleCondition<T>(SingleCondition.GTE, fieldName, value);
  }
  public static <T> SingleCondition<T> lte(String fieldName, T value) {
    return new SingleCondition<T>(SingleCondition.LTE, fieldName, value);
  }
  public static <T> SingleCondition<T> isNull(String fieldName) {
    return new SingleCondition<T>(SingleCondition.IS_NULL, fieldName, null);
  }
  public static <T> SingleCondition<T> isEmpty(String fieldName) {
    return new SingleCondition<T>(SingleCondition.IS_EMPTY, fieldName, null);
  }
  public static <T> SingleCondition<T> notNull(String fieldName) {
    return new SingleCondition<T>(SingleCondition.NOT_NULL, fieldName, null);
  }
  public static <T> SingleCondition<List<T>> in(String fieldName, List<T> values) {
    return new SingleCondition<List<T>>(SingleCondition.IN, fieldName, values);
  }
  public static <T> SingleCondition<T> isTrue(String fieldName) {
    return new SingleCondition<T>(SingleCondition.IS_TRUE, fieldName, null);
  }
  public static <T> SingleCondition<T> isFalse(String fieldName) {
    return new SingleCondition<T>(SingleCondition.IS_FALSE, fieldName, null);
  }

  /**
   * Selects the tasks with a change log entry of one of the given actions at
   * or after the given date, the same entry meeting both.
   *
   * @param actionNames the change log action names, such as
   *          {@code edit_status}
   * @param since the earliest date of the entry, included
   * @return the condition
   */
  public static SingleCondition<LoggedSince> loggedSince(List<String> actionNames, Date since) {
    return new SingleCondition<>(SingleCondition.LOGGED_SINCE, TASK_LOGS, new LoggedSince(actionNames, since));
  }

  /**
   * Selects the tasks {@link #loggedSince(List, Date)} leaves out: those with
   * no change log entry of any of the given actions at or after the given
   * date.
   *
   * @param actionNames the change log action names, such as
   *          {@code edit_status}
   * @param since the earliest date of the entries looked for, included
   * @return the condition
   */
  public static SingleCondition<LoggedSince> notLoggedSince(List<String> actionNames, Date since) {
    return new SingleCondition<>(SingleCondition.NOT_LOGGED_SINCE, TASK_LOGS, new LoggedSince(actionNames, since));
  }

  public static AggregateCondition and(Condition... cond) {
    return new AggregateCondition(AggregateCondition.AND, new ArrayList<Condition>(Arrays.asList(cond)));
  }
  public static AggregateCondition or(Condition... cond) {
    return new AggregateCondition(AggregateCondition.OR, new ArrayList<Condition>(Arrays.asList(cond)));
  }
}
