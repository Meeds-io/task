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

import static org.junit.Assert.assertEquals;

import java.time.LocalDate;

import org.junit.Test;

/**
 * The first of the latest working days, Monday to Friday.
 */
public class WorkingDaysTest {

  /**
   * October 2026: Monday 12, Friday 9, Saturday 10, Sunday 11. Today counts
   * when it is a working day. Mutants: today never or always counted; Saturday
   * or Sunday counted; one day more or less.
   */
  @Test
  public void weekendsAreNotCounted() {
    LocalDate monday = LocalDate.of(2026, 10, 12);

    assertEquals(monday, WorkingDays.firstOfLatest(monday, 1));
    assertEquals(LocalDate.of(2026, 10, 9), WorkingDays.firstOfLatest(monday, 2));
    assertEquals(LocalDate.of(2026, 10, 6), WorkingDays.firstOfLatest(monday, 5));
    assertEquals(LocalDate.of(2026, 9, 29), WorkingDays.firstOfLatest(monday, 10));
    assertEquals(LocalDate.of(2026, 10, 9), WorkingDays.firstOfLatest(LocalDate.of(2026, 10, 10), 1));
    assertEquals(LocalDate.of(2026, 10, 5), WorkingDays.firstOfLatest(LocalDate.of(2026, 10, 11), 5));
    assertEquals(LocalDate.of(2026, 10, 9), WorkingDays.firstOfLatest(LocalDate.of(2026, 10, 13), 3));
  }

}
