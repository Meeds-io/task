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
package org.exoplatform.task.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.function.Consumer;

import org.junit.Test;
import org.mockito.MockedStatic;

import org.exoplatform.commons.utils.HTMLSanitizer;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.task.dao.DAOHandler;
import org.exoplatform.task.dao.ProjectHandler;
import org.exoplatform.task.dao.StatusHandler;
import org.exoplatform.task.domain.Project;
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.storage.ProjectStorage;

public class StorageUtilTest {

  private static final String WITH_UNKNOWN_ELEMENT = "<p><q>Hello</q></p>";

  private static final String CLEANED              = "<p>Hello</p>";

  private static final String STORED               = "<p>Tom & Jerry</p>";

  private static final String ORDINARY             = """
      <p>Caf\u00e9 <strong>bold</strong> and <em>italic</em>, it&#39;s here</p>

      <ul><li>one</li><li>two</li></ul>

      <blockquote>
      <p>quoted</p>
      </blockquote>

      <p><a href="https://www.meeds.io" rel="nofollow">link</a><br />next line</p>
      """;

  private final ProjectStorage projectStorage      = mock(ProjectStorage.class);

  @Test
  public void projectDescriptionIsCleanedWhenReadWithItsParent() {
    Project parent = project(1, WITH_UNKNOWN_ELEMENT);
    Project child = project(2, WITH_UNKNOWN_ELEMENT);
    child.setParent(parent);

    ProjectDto read = StorageUtil.projectToDto(child, projectStorage);

    assertEquals(CLEANED, read.getDescription());
    assertEquals(CLEANED, read.getParent().getDescription());
  }

  @Test
  public void projectDescriptionIsCleanedWhenReadWithoutItsMembers() {
    ProjectDto read = StorageUtil.projectToDto(project(1, WITH_UNKNOWN_ELEMENT));

    assertEquals(CLEANED, read.getDescription());
  }

  @Test
  public void ordinaryProjectDescriptionIsUnchangedByAReadAndASave() {
    Project stored = project(0, ORDINARY);

    ProjectDto read = StorageUtil.projectToDto(stored, projectStorage);
    assertEquals(ORDINARY, read.getDescription());
    assertEquals(ORDINARY, StorageUtil.projectToDto(stored).getDescription());

    read.setColor("red");
    assertEquals(ORDINARY, StorageUtil.projectToEntity(read).getDescription());
  }

  @Test
  public void savingAnotherFieldKeepsTheStoredDescription() {
    Project saved = readChangeAndSave(project(1, STORED), read -> read.setColor("red"));

    assertEquals("red", saved.getColor());
    assertEquals(STORED, saved.getDescription());
  }

  @Test
  public void savingAnotherFieldKeepsADescriptionThatCannotBeCleaned() {
    try (MockedStatic<HTMLSanitizer> sanitizer = mockStatic(HTMLSanitizer.class)) {
      sanitizer.when(() -> HTMLSanitizer.sanitize(anyString())).thenThrow(new IllegalStateException());

      Project saved = readChangeAndSave(project(1, STORED), read -> {
        assertNull(read.getDescription());
        read.setColor("red");
      });

      assertEquals("red", saved.getColor());
      assertEquals(STORED, saved.getDescription());
    }
  }

  @Test
  public void changedProjectDescriptionIsSavedAsGiven() {
    Project saved = readChangeAndSave(project(1, STORED), read -> read.setDescription("<p>Spike & Tyke</p>"));

    assertEquals("<p>Spike & Tyke</p>", saved.getDescription());
  }

  @Test
  public void emptiedProjectDescriptionIsSaved() {
    assertEquals("", readChangeAndSave(project(1, STORED), read -> read.setDescription("")).getDescription());
    assertNull(readChangeAndSave(project(1, STORED), read -> read.setDescription(null)).getDescription());
  }

  @Test
  public void absentProjectDescriptionStaysAsItIs() {
    assertNull(StorageUtil.projectToDto(project(1, null), projectStorage).getDescription());
    assertNull(StorageUtil.projectToDto(project(1, null)).getDescription());
    assertEquals("", StorageUtil.projectToDto(project(1, ""), projectStorage).getDescription());
    assertEquals("", StorageUtil.projectToDto(project(1, "")).getDescription());
  }

  private Project readChangeAndSave(Project stored, Consumer<ProjectDto> change) {
    ProjectHandler projectHandler = mock(ProjectHandler.class);
    when(projectHandler.find(stored.getId())).thenReturn(stored);
    DAOHandler daoHandler = mock(DAOHandler.class);
    when(daoHandler.getProjectHandler()).thenReturn(projectHandler);
    when(daoHandler.getStatusHandler()).thenReturn(mock(StatusHandler.class));
    try (MockedStatic<ExoContainerContext> containerContext = mockStatic(ExoContainerContext.class)) {
      containerContext.when(() -> ExoContainerContext.getService(DAOHandler.class)).thenReturn(daoHandler);

      ProjectDto read = StorageUtil.projectToDto(stored, projectStorage);
      change.accept(read);
      return StorageUtil.projectToEntity(read);
    }
  }

  private Project project(long id, String description) {
    Project project = new Project();
    project.setId(id);
    project.setDescription(description);
    return project;
  }

}
