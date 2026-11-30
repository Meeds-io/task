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
package org.exoplatform.task.service.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.services.security.Identity;
import org.exoplatform.task.dao.DAOHandler;
import org.exoplatform.task.dto.TaskDto;
import org.exoplatform.task.model.TaskKeywordSearchPage;
import org.exoplatform.task.model.TaskSearchFilter;
import org.exoplatform.task.storage.TaskStorage;

import io.meeds.social.search.model.SearchFieldMatch;
import io.meeds.social.search.model.SearchFieldMatches;
import io.meeds.social.search.model.SearchMatchRequest;
import io.meeds.social.search.model.SearchMatches;
import io.meeds.social.search.plugin.SearchMatchPlugin;
import io.meeds.social.search.service.SearchMatchService;
import io.meeds.task.search.model.TaskSearchMatchRequest;
import io.meeds.task.search.model.TaskSearchMatches;
import io.meeds.task.search.plugin.TaskSearchMatchPlugin;

/**
 * Unified search's keyword search of tasks with contributors
 * ({@link TaskServiceImpl#searchTasksByKeyword}): the merge is social's
 * {@link SearchMatchService#collect}, asked once for the {@code task} content
 * type with the deprecated contributors wrapped as legacy ones; the host keeps
 * only numeric ids and runs its page and count on them.
 */
@RunWith(MockitoJUnitRunner.class)
@SuppressWarnings({ "deprecation", "removal" })
public class TaskKeywordSearchTest {

  @Mock
  private TaskStorage        taskStorage;

  @Mock
  private DAOHandler         daoHandler;

  @Mock
  private ListenerService    listenerService;

  @Mock
  private SearchMatchService searchMatchService;

  private TaskServiceImpl    taskService;

  /**
   * A service on a mocked storage and a mocked search-match service, its
   * deprecated contributors set per test.
   */
  @Before
  public void setUp() {
    taskService = spy(new TaskServiceImpl(taskStorage, daoHandler, listenerService));
    lenient().doReturn(searchMatchService).when(taskService).getSearchMatchService();
  }

  /**
   * The search-match service is asked once per search, for the {@code task}
   * content type, with the viewer, the term, the spaces, the offset plus the
   * limit and the locale, and the deprecated contributors as legacy ones; the
   * page and its count run on the numeric ids it returns, and the lines come
   * back per task id. Mutants: the count re-asking, the ids not set before the
   * find, the count run before the find (it resets the offset and limit).
   */
  @Test
  public void testCollectAskedOnceAndPageAndCountUseItsNumericIds() {
    Identity viewer = new Identity("user1");
    SearchFieldMatches line = new SearchFieldMatches("icon", "tip", List.of(new SearchFieldMatch("Account", "<mark>Northwind</mark>")), 1, "+1 more");
    TaskSearchMatchPlugin legacy = mock(TaskSearchMatchPlugin.class);
    doReturn(List.of(new TaskSearchMatchPluginAdapter(legacy))).when(taskService).getLegacyContributors();
    when(searchMatchService.collect(eq("task"), any(), any())).thenReturn(new SearchMatches(List.of("7", "draft-3", "8"),
                                                                                           Map.of("7", line, "draft-3", line)));
    TaskDto task = new TaskDto();
    task.setId(7L);
    List<List<Long>> idsAtFind = new ArrayList<>();
    when(taskStorage.findTasks(any(TaskSearchFilter.class))).thenAnswer(invocation -> {
      idsAtFind.add(((TaskSearchFilter) invocation.getArgument(0)).getContributedIds());
      return List.of(task);
    });
    when(taskStorage.countTasks(any(TaskSearchFilter.class))).thenReturn(5L);

    TaskSearchFilter filter = new TaskSearchFilter("user1", "Northwind", List.of("user1"), null, null, 10, 20);
    TaskKeywordSearchPage page = taskService.searchTasksByKeyword(filter, viewer, List.of(3L), Locale.FRENCH);

    ArgumentCaptor<SearchMatchRequest> request = ArgumentCaptor.forClass(SearchMatchRequest.class);
    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<SearchMatchPlugin>> legacyContributors = ArgumentCaptor.forClass(List.class);
    verify(searchMatchService, times(1)).collect(eq("task"), request.capture(), legacyContributors.capture());
    assertSame(viewer, request.getValue().viewer());
    assertEquals("Northwind", request.getValue().term());
    assertEquals(List.of(3L), request.getValue().spaceIds());
    assertEquals(30, request.getValue().limit());
    assertEquals(Locale.FRENCH, request.getValue().locale());
    assertEquals(1, legacyContributors.getValue().size());
    assertSame(legacy, ((TaskSearchMatchPluginAdapter) legacyContributors.getValue().get(0)).getPlugin());
    assertEquals(List.of(List.of(7L, 8L)), idsAtFind);
    InOrder order = inOrder(taskStorage);
    order.verify(taskStorage).findTasks(filter);
    order.verify(taskStorage).countTasks(filter);
    assertEquals(List.of(7L, 8L), filter.getContributedIds());
    assertEquals(List.of(task), page.tasks());
    assertEquals(5L, page.size());
    assertSame(line, page.matches().get(7L));
    assertNull(page.matches().get(8L));
    assertEquals(1, page.matches().size());
  }

  /**
   * A client-chosen offset never sizes the contributors' search: they are
   * asked for at most social's MAX_CONTRIBUTED results.
   */
  @Test
  public void testALargeOffsetNeverSizesTheContributorsSearch() {
    when(searchMatchService.collect(eq("task"), any(), any())).thenReturn(SearchMatches.EMPTY);
    TaskSearchFilter filter = new TaskSearchFilter("user1", "Northwind", List.of("user1"), null, null, 2000000000, 20);

    taskService.searchTasksByKeyword(filter, new Identity("user1"), List.of(), Locale.ENGLISH);

    ArgumentCaptor<SearchMatchRequest> request = ArgumentCaptor.forClass(SearchMatchRequest.class);
    verify(searchMatchService).collect(eq("task"), request.capture(), any());
    assertEquals(SearchMatchService.MAX_CONTRIBUTED, request.getValue().limit());
  }

  /**
   * Only an id in canonical numeric form names a task: an id the search-match
   * grammar lets through but that is not a number, or not written as one
   * ("07", "+7"), is dropped.
   */
  @Test
  public void testNonNumericIdsAreDropped() {
    assertEquals(Long.valueOf(12L), TaskServiceImpl.parseTaskId("12"));
    for (String id : Arrays.asList(null, "", "abc", "draft-12", "1-2", "99999999999999999999", "07", "+7", "-0")) {
      assertNull(id, TaskServiceImpl.parseTaskId(id));
    }
  }

  /**
   * With no search-match service in the container, the search runs with no
   * contributed id, and no contributor is asked.
   */
  @Test
  public void testWithoutSearchMatchServiceNoContributorIsAsked() {
    doReturn(null).when(taskService).getSearchMatchService();
    when(taskStorage.findTasks(any(TaskSearchFilter.class))).thenReturn(List.of());
    TaskSearchFilter filter = new TaskSearchFilter("user1", "x", List.of("user1"), null, null, 0, 10);

    TaskKeywordSearchPage page = taskService.searchTasksByKeyword(filter, new Identity("user1"), null, Locale.ENGLISH);

    assertTrue(filter.getContributedIds().isEmpty());
    assertTrue(page.matches().isEmpty());
    verify(taskService, never()).getLegacyContributors();
  }

  /**
   * The guards kept before the collect: a blank term or user asks nothing.
   */
  @Test
  public void testBlankTermOrUserAsksNothing() {
    assertThrows(IllegalArgumentException.class,
                 () -> taskService.searchTasksByKeyword(new TaskSearchFilter("user1", " ", List.of(), null, null, 0, 10),
                                                        new Identity("user1"),
                                                        null,
                                                        Locale.ENGLISH));
    assertThrows(IllegalArgumentException.class,
                 () -> taskService.searchTasksByKeyword(new TaskSearchFilter(" ", "x", List.of(), null, null, 0, 10),
                                                        new Identity("user1"),
                                                        null,
                                                        Locale.ENGLISH));
    verify(searchMatchService, never()).collect(anyString(), any(), any());
  }

  /**
   * The adapter asks the deprecated contributor with the same request and
   * converts its answer to the social shape: task ids as strings, each line
   * item by item, a null answer empty.
   */
  @Test
  public void testAdapterConvertsTheDeprecatedContributor() {
    TaskSearchMatchPlugin legacy = mock(TaskSearchMatchPlugin.class);
    io.meeds.task.search.model.SearchFieldMatches oldLine =
                                                          new io.meeds.task.search.model.SearchFieldMatches("icon",
                                                                                                            "tip",
                                                                                                            List.of(new io.meeds.task.search.model.SearchFieldMatch("Account",
                                                                                                                                                                      "<mark>N</mark>")),
                                                                                                            2,
                                                                                                            "+2");
    when(legacy.search(any())).thenReturn(new TaskSearchMatches(Arrays.asList(7L, null, 8L), Map.of(7L, oldLine)));
    TaskSearchMatchPluginAdapter adapter = new TaskSearchMatchPluginAdapter(legacy);
    Identity viewer = new Identity("user1");

    SearchMatches answer = adapter.search(new SearchMatchRequest(viewer, "N", List.of(3L), 30, Locale.FRENCH));

    assertEquals("task", adapter.getContentType());
    ArgumentCaptor<TaskSearchMatchRequest> request = ArgumentCaptor.forClass(TaskSearchMatchRequest.class);
    verify(legacy).search(request.capture());
    assertSame(viewer, request.getValue().viewer());
    assertEquals("N", request.getValue().term());
    assertEquals(List.of(3L), request.getValue().spaceIds());
    assertEquals(30, request.getValue().limit());
    assertEquals(Locale.FRENCH, request.getValue().locale());
    assertEquals(List.of("7", "8"), answer.ids());
    SearchFieldMatches line = answer.matches().get("7");
    assertEquals("icon", line.getIcon());
    assertEquals("tip", line.getTooltip());
    assertEquals("Account", line.getItems().get(0).getLabel());
    assertEquals("<mark>N</mark>", line.getItems().get(0).getValueHtml());
    assertEquals(2, line.getMore());
    assertEquals("+2", line.getMoreLabel());
    assertNull(answer.matches().get("8"));

    when(legacy.search(any())).thenReturn(null);
    assertSame(SearchMatches.EMPTY, adapter.search(new SearchMatchRequest(viewer, "N", List.of(), 10, Locale.ENGLISH)));
  }

  @Test
  public void testAdapterAnswersEmptyWhenTheDeprecatedContributorFails() {
    TaskSearchMatchPlugin legacy = mock(TaskSearchMatchPlugin.class);
    when(legacy.search(any())).thenThrow(new IllegalStateException("down"));
    TaskSearchMatchPluginAdapter adapter = new TaskSearchMatchPluginAdapter(legacy);

    assertSame(SearchMatches.EMPTY,
               adapter.search(new SearchMatchRequest(new Identity("user1"), "N", List.of(), 10, Locale.ENGLISH)));
  }

}
