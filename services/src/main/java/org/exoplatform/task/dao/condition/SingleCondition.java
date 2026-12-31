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

public class SingleCondition<T> extends Condition implements Cloneable {

  public static final String EQ = "eq";
  /** The field differs from the value; a null field never matches it. */
  public static final String NOT_EQ = "not_eq";
  public static final String LT = "lt";
  public static final String GT = "gt";
  public static final String LTE = "lte";
  public static final String GTE = "gte";
  public static final String IS_NULL = "null";
  public static final String IS_EMPTY = "empty";
  public static final String NOT_NULL = "not_null";
  public static final String LIKE = "like";
  public static final String CONTAINS = "contains";
  public static final String IN = "in";
  public static final String IS_TRUE = "is_true";
  public static final String IS_FALSE = "is_false";

  /**
   * A task has a change log entry of one of some actions at or after a date;
   * the value is a {@link LoggedSince}, the field {@link Conditions#TASK_LOGS}.
   */
  public static final String LOGGED_SINCE = "logged_since";

  /**
   * A task has no change log entry of any of some actions at or after a date,
   * a task without entries included; the value and the field are those of
   * {@link #LOGGED_SINCE}.
   */
  public static final String NOT_LOGGED_SINCE = "not_logged_since";

  final String type;
  final String field;
  final T value;

  public SingleCondition(String type, String field, T value) {
    this.type = type;
    this.field = field;
    this.value = value;
  }

  public String getType() {
    return type;
  }

  public String getField() {
    return field;
  }

  public T getValue() {
    return value;
  }

  @Override
  public Condition clone() {
    return new SingleCondition<T>(type, field, value);
  }
}
