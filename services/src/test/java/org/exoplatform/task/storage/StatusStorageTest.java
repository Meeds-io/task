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
package org.exoplatform.task.storage;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import org.exoplatform.task.dao.DAOHandler;
import org.exoplatform.task.dao.StatusHandler;
import org.exoplatform.task.dto.StatusDto;
import org.exoplatform.task.storage.impl.StatusStorageImpl;

public class StatusStorageTest {

  /**
   * Statuses sharing a rank are ranked in the answer as a single project's read
   * ranks them, the latest one first among equals, and nothing is stored.
   * Statuses with distinct ranks keep theirs.
   */
  @Test
  public void testGetStatusesByProjectIdsRanksDuplicatesWithoutStoringThem() {
    DAOHandler daoHandler = mock(DAOHandler.class);
    StatusHandler statusHandler = mock(StatusHandler.class);
    when(daoHandler.getStatusHandler()).thenReturn(statusHandler);
    List<Long> projectIds = Arrays.asList(1L, 2L);
    when(statusHandler.findStatusesByProjects(projectIds)).thenReturn(Arrays.asList(new Object[] { 1L, 10L, "older", 1 },
                                                                                    new Object[] { 2L, 20L, "first", 3 },
                                                                                    new Object[] { 1L, 11L, "newer", 1 },
                                                                                    new Object[] { 1L, 12L, "last", 2 },
                                                                                    new Object[] { 2L, 21L, "second", 7 }));
    StatusStorageImpl statusStorage = new StatusStorageImpl(daoHandler, mock(TaskStorage.class), mock(ProjectStorage.class));

    Map<Long, List<StatusDto>> statuses = statusStorage.getStatusesByProjectIds(projectIds);

    assertEquals(List.of("newer:0", "older:1", "last:2"), namesAndRanks(statuses.get(1L)));
    assertEquals(List.of("first:3", "second:7"), namesAndRanks(statuses.get(2L)));
    verify(statusHandler, never()).updateAll(any());
  }

  private List<String> namesAndRanks(List<StatusDto> statuses) {
    return statuses.stream().map(status -> status.getName() + ":" + status.getRank()).toList();
  }

}
