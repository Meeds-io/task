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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;

import io.meeds.social.search.model.SearchFieldMatch;
import io.meeds.social.search.model.SearchFieldMatches;
import io.meeds.social.search.model.SearchMatchRequest;
import io.meeds.social.search.model.SearchMatches;
import io.meeds.social.search.plugin.SearchMatchPlugin;
import io.meeds.task.search.model.TaskSearchMatchRequest;
import io.meeds.task.search.model.TaskSearchMatches;
import io.meeds.task.search.plugin.TaskSearchMatchPlugin;

/**
 * A deprecated task search contributor seen as a social
 * {@link SearchMatchPlugin} of the {@value #TASK_CONTENT_TYPE} content type,
 * so that social's search-match service merges it after the new contributors
 * while the deprecation window lasts. It is never registered in a container:
 * the task service builds one per deprecated contributor at each search.
 */
@SuppressWarnings({ "deprecation", "removal" })
class TaskSearchMatchPluginAdapter implements SearchMatchPlugin {

  /** The unified-search content type of tasks, as the Tasks connector declares it. */
  static final String                 TASK_CONTENT_TYPE = "task";

  private static final Log            LOG               = ExoLogger.getExoLogger(TaskSearchMatchPluginAdapter.class);

  private final TaskSearchMatchPlugin plugin;

  /**
   * Wraps a deprecated contributor.
   *
   * @param plugin the deprecated contributor
   */
  TaskSearchMatchPluginAdapter(TaskSearchMatchPlugin plugin) {
    this.plugin = Objects.requireNonNull(plugin);
  }

  /**
   * The wrapped contributor.
   *
   * @return the deprecated contributor
   */
  TaskSearchMatchPlugin getPlugin() {
    return plugin;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public String getContentType() {
    return TASK_CONTENT_TYPE;
  }

  /**
   * Asks the deprecated contributor with the same request, and converts its
   * task ids and match lines to the social shape; a null answer is empty.
   * A contributor that fails is logged under its own class name, which the
   * search-match service cannot see behind this adapter, and answers empty.
   *
   * @param request the viewer, the keyword, the spaces, the limit and the locale
   * @return the answer, never null
   */
  @Override
  public SearchMatches search(SearchMatchRequest request) {
    TaskSearchMatches answer;
    try {
      answer = plugin.search(new TaskSearchMatchRequest(request.viewer(),
                                                        request.term(),
                                                        request.spaceIds(),
                                                        request.limit(),
                                                        request.locale()));
    } catch (RuntimeException e) {
      LOG.warn("Task search contributor {} failed, skipped: {}", plugin.getClass().getName(), e.getMessage());
      return SearchMatches.EMPTY;
    }
    if (answer == null || answer.taskIds() == null) {
      return SearchMatches.EMPTY;
    }
    List<String> ids = answer.taskIds().stream().filter(Objects::nonNull).map(String::valueOf).toList();
    Map<String, SearchFieldMatches> matches = new HashMap<>();
    if (answer.matches() != null) {
      answer.matches().forEach((taskId, line) -> {
        if (taskId != null && line != null) {
          matches.put(String.valueOf(taskId), toSocial(line));
        }
      });
    }
    return new SearchMatches(ids, matches);
  }

  /**
   * A deprecated match line in the social shape, item by item.
   *
   * @param line the deprecated line
   * @return the social line
   */
  static SearchFieldMatches toSocial(io.meeds.task.search.model.SearchFieldMatches line) {
    List<SearchFieldMatch> items = line.getItems() == null ? List.of()
                                                           : line.getItems()
                                                                 .stream()
                                                                 .filter(Objects::nonNull)
                                                                 .map(item -> new SearchFieldMatch(item.getLabel(),
                                                                                                   item.getValueHtml()))
                                                                 .toList();
    return new SearchFieldMatches(line.getIcon(), line.getTooltip(), items, line.getMore(), line.getMoreLabel());
  }

}
