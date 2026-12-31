/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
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
package io.meeds.task.mcp.util;

import java.time.DayOfWeek;
import java.time.LocalDate;

/**
 * Counts working days, Monday to Friday; public holidays count as working
 * days.
 */
public final class WorkingDays {

  /**
   * Utility class.
   */
  private WorkingDays() {
  }

  /**
   * Tells the first of the latest working days: with 5, on a Monday, the
   * Tuesday before; on a Saturday or a Sunday, the Monday before.
   *
   * @param today the day counted from, itself counted when it is a working
   *          day
   * @param count the number of working days, 1 or more
   * @return the first day of those working days
   */
  public static LocalDate firstOfLatest(LocalDate today, int count) {
    LocalDate day = today;
    int remaining = isWorkingDay(day) ? count - 1 : count;
    while (remaining > 0) {
      day = day.minusDays(1);
      if (isWorkingDay(day)) {
        remaining--;
      }
    }
    return day;
  }

  /**
   * @param day a day
   * @return whether it is a Monday, a Tuesday, a Wednesday, a Thursday or a
   *         Friday
   */
  private static boolean isWorkingDay(LocalDate day) {
    return day.getDayOfWeek() != DayOfWeek.SATURDAY && day.getDayOfWeek() != DayOfWeek.SUNDAY;
  }

}
