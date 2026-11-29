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
package io.meeds.task.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.ToLongFunction;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.security.Identity;
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.exception.EntityNotFoundException;
import org.exoplatform.task.model.GroupKey;
import org.exoplatform.task.service.ProjectService;

import io.meeds.task.model.TaskGroup;
import io.meeds.task.model.TaskGroupOption;
import io.meeds.task.model.TaskGroupingKey;
import io.meeds.task.model.TaskGroups;
import io.meeds.task.plugin.TaskGroupPlugin;

/**
 * Registry of the {@link TaskGroupPlugin}s other add-ons contribute to a
 * project board's « Group by », and builder of the groups a contributed
 * grouping key, {@code ext:<pluginId>:<optionKey>}, gives a page of tasks.
 * Every plugin call is made only once the viewer is known to view the
 * project, and only with the tasks the viewer's own query returned.
 */
@Service
public class TaskGroupExtensionService {

  /** The prefix of a contributed grouping key. */
  public static final String                 EXTENSION_PREFIX   = "ext:";

  /** The value of the « No value » group, which task appends last. */
  public static final String                 NO_VALUE_KEY       = EXTENSION_PREFIX + "none";

  /**
   * The name of the « No value » group: the message key of its label, never
   * a text, so every reader shows it through its translation (the board
   * reads the group by its value, {@link #NO_VALUE_KEY}, and that key).
   */
  public static final String                 NO_VALUE_NAME      = "label.task.group.noValue";

  private static final Log                   LOG                = ExoLogger.getLogger(TaskGroupExtensionService.class);

  /**
   * A plugin id: no {@code :}, which would make a grouping key ambiguous, and
   * nothing the board's unencoded query string would corrupt.
   */
  private static final Pattern               PLUGIN_ID_PATTERN  = Pattern.compile("[A-Za-z0-9._-]+");

  /** An option key: nothing the board's unencoded query string would corrupt. */
  private static final Pattern               OPTION_KEY_PATTERN = Pattern.compile("[A-Za-z0-9._:-]+");

  private final Map<String, TaskGroupPlugin> plugins            = new ConcurrentHashMap<>();

  private final ProjectService               projectService;

  /**
   * Creates the service.
   *
   * @param projectService reads the project whose view permission is checked
   */
  @Autowired
  public TaskGroupExtensionService(ProjectService projectService) {
    this.projectService = projectService;
  }

  /**
   * Registers a plugin under its id.
   *
   * @param plugin the plugin to register
   * @throws IllegalArgumentException when the plugin is null, its id blank or
   *           outside {@code [A-Za-z0-9._-]}, or another plugin holds the same
   *           id
   */
  public void addPlugin(TaskGroupPlugin plugin) {
    if (plugin == null || StringUtils.isBlank(plugin.getId())) {
      throw new IllegalArgumentException("A task group plugin needs an id");
    }
    if (!PLUGIN_ID_PATTERN.matcher(plugin.getId()).matches()) {
      throw new IllegalArgumentException("A task group plugin id holds only letters, digits, '.', '_' and '-': "
          + plugin.getId());
    }
    TaskGroupPlugin previous = plugins.putIfAbsent(plugin.getId(), plugin);
    if (previous != null && previous != plugin) {
      throw new IllegalArgumentException("A task group plugin is already registered with id " + plugin.getId());
    }
  }

  /**
   * Tells whether a grouping key is a contributed one.
   *
   * @param groupBy the grouping key
   * @return true when it starts with {@link #EXTENSION_PREFIX}
   */
  public boolean isExtensionKey(String groupBy) {
    return groupBy != null && groupBy.startsWith(EXTENSION_PREFIX);
  }

  /**
   * Tells whether the plugin a contributed grouping key names is registered.
   *
   * @param groupBy the grouping key
   * @return true when it is a contributed key whose plugin is registered
   */
  public boolean hasPlugin(String groupBy) {
    TaskGroupingKey key = parse(groupBy);
    return key != null && plugins.containsKey(key.pluginId());
  }

  /**
   * Tells whether a contributed grouping key is well formed: its plugin is
   * registered, its option key holds only {@code [A-Za-z0-9._:-]} and the
   * plugin accepts its syntax. It does not tell whether the option is offered
   * now. A plugin whose syntax check fails is answered as not accepting the
   * key (logged), so a failing contributor never fails the board.
   *
   * @param groupBy the grouping key
   * @return true when the key is well formed
   */
  public boolean isWellFormed(String groupBy) {
    TaskGroupingKey key = parse(groupBy);
    TaskGroupPlugin plugin = key == null ? null : plugins.get(key.pluginId());
    if (plugin == null || !isOptionKeyAllowed(key.optionKey())) {
      return false;
    }
    try {
      return plugin.isWellFormed(key.optionKey());
    } catch (RuntimeException e) {
      LOG.warn("Task group plugin {} failed to check the option key {}, taken as not well formed", plugin.getId(), key.optionKey(), e);
      return false;
    }
  }

  /**
   * Lists the contributed groupings the viewer is offered on a project board,
   * each with its full grouping key. An option whose key holds a character
   * outside {@code [A-Za-z0-9._:-]} is dropped and logged.
   *
   * @param projectId the board's project
   * @param viewer the user who opens the board's « Group by »
   * @param locale the viewer's locale
   * @return the options, by plugin id then in each plugin's order
   * @throws ObjectNotFoundException when the project does not exist, the
   *           viewer may not view it or there is no viewer
   */
  public List<TaskGroupOption> getGroupOptions(long projectId, Identity viewer, Locale locale) throws ObjectNotFoundException {
    checkProjectView(projectId, viewer);
    List<TaskGroupOption> options = new ArrayList<>();
    plugins.values().stream().sorted(Comparator.comparing(TaskGroupPlugin::getId)).forEach(plugin -> {
      List<TaskGroupOption> pluginOptions = plugin.getGroupOptions(projectId, viewer, locale);
      if (pluginOptions == null) {
        return;
      }
      for (TaskGroupOption option : pluginOptions) {
        if (option == null || !isOptionKeyAllowed(option.key())) {
          LOG.warn("Task group plugin {} offers an option with a key outside [A-Za-z0-9._:-], dropped: {}",
                   plugin.getId(),
                   option == null ? null : option.key());
        } else {
          options.add(new TaskGroupOption(EXTENSION_PREFIX + plugin.getId() + ":" + option.key(), option.label()));
        }
      }
    });
    return options;
  }

  /**
   * Groups a page of a project's tasks by a contributed grouping key. A task
   * the plugin left out goes to the « No value » group, appended last; groups
   * no task holds are left out; the plugin's order is kept, and a task in
   * several groups is listed in each.
   *
   * @param <T> the type of a task of the page
   * @param projectId the board's project
   * @param groupBy the contributed grouping key
   * @param tasks the page, as the viewer's query returned it
   * @param idOf reads a task's id
   * @param viewer the user who views the board
   * @param locale the viewer's locale
   * @return the groups, in order, each with its tasks; empty when the page is
   *         to be shown ungrouped: no project, a key that is not well formed,
   *         a project missing or hidden, no viewer, an option the plugin does
   *         not group by, or a plugin failure (logged)
   */
  public <T> Optional<Map<GroupKey, List<T>>> group(long projectId,
                                                    String groupBy,
                                                    List<T> tasks,
                                                    ToLongFunction<T> idOf,
                                                    Identity viewer,
                                                    Locale locale) {
    if (projectId <= 0 || !isWellFormed(groupBy)) {
      return Optional.empty();
    }
    try {
      checkProjectView(projectId, viewer);
    } catch (ObjectNotFoundException e) {
      LOG.debug("Tasks of project {} not grouped by {}: {}", projectId, groupBy, e.getMessage());
      return Optional.empty();
    }
    TaskGroupingKey key = parse(groupBy);
    TaskGroupPlugin plugin = plugins.get(key.pluginId());
    List<Long> taskIds = tasks.stream().map(idOf::applyAsLong).toList();
    Optional<TaskGroups> answer;
    try {
      answer = plugin.group(projectId, key.optionKey(), taskIds, viewer, locale);
    } catch (RuntimeException e) {
      LOG.warn("Task group plugin {} failed to group the tasks of project {}, shown ungrouped", plugin.getId(), projectId, e);
      return Optional.empty();
    }
    if (answer == null || answer.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(toGroups(plugin.getId(), answer.get(), tasks, idOf));
  }

  /**
   * Builds the ordered groups of a page from a plugin's answer.
   *
   * @param <T> the type of a task of the page
   * @param pluginId the plugin's id
   * @param groups the plugin's answer
   * @param tasks the page
   * @param idOf reads a task's id
   * @return the groups no task leaves empty, in the plugin's order, then « No
   *         value », with ranks following that order
   */
  private <T> Map<GroupKey, List<T>> toGroups(String pluginId, TaskGroups groups, List<T> tasks, ToLongFunction<T> idOf) {
    Map<String, TaskGroup> declared = new LinkedHashMap<>();
    if (groups.groups() != null) {
      groups.groups().stream().filter(group -> group != null && group.key() != null).forEach(group -> declared.putIfAbsent(group.key(), group));
    }
    Map<Long, List<String>> taskGroups = groups.taskGroups() == null ? Collections.emptyMap() : groups.taskGroups();
    Map<String, List<T>> members = new LinkedHashMap<>();
    declared.keySet().forEach(groupKey -> members.put(groupKey, new ArrayList<>()));
    List<T> noValue = new ArrayList<>();
    for (T task : tasks) {
      List<String> keys = taskGroups.get(idOf.applyAsLong(task));
      boolean grouped = false;
      if (keys != null) {
        for (String groupKey : keys.stream().distinct().toList()) {
          List<T> list = members.get(groupKey);
          if (list != null) {
            list.add(task);
            grouped = true;
          }
        }
      }
      if (!grouped) {
        noValue.add(task);
      }
    }
    Map<GroupKey, List<T>> result = new LinkedHashMap<>();
    for (TaskGroup group : declared.values()) {
      List<T> list = members.get(group.key());
      if (!list.isEmpty()) {
        result.put(new GroupKey(group.label(), EXTENSION_PREFIX + pluginId + ":" + group.key(), result.size()), list);
      }
    }
    if (!noValue.isEmpty()) {
      result.put(new GroupKey(NO_VALUE_NAME, NO_VALUE_KEY, result.size()), noValue);
    }
    return result;
  }

  /**
   * Splits a contributed grouping key on its first two {@code :}.
   *
   * @param groupBy the grouping key
   * @return the plugin id and the option key, or {@code null} when the key is
   *         not a contributed one or names no plugin id
   */
  private TaskGroupingKey parse(String groupBy) {
    if (!isExtensionKey(groupBy)) {
      return null;
    }
    String rest = groupBy.substring(EXTENSION_PREFIX.length());
    int separator = rest.indexOf(':');
    String pluginId = separator < 0 ? rest : rest.substring(0, separator);
    String optionKey = separator < 0 ? "" : rest.substring(separator + 1);
    if (!PLUGIN_ID_PATTERN.matcher(pluginId).matches()) {
      return null;
    }
    return new TaskGroupingKey(pluginId, optionKey);
  }

  /**
   * @param optionKey an option key
   * @return true when it is not blank and holds only {@code [A-Za-z0-9._:-]}
   */
  private boolean isOptionKeyAllowed(String optionKey) {
    return optionKey != null && OPTION_KEY_PATTERN.matcher(optionKey).matches();
  }

  /**
   * Checks that the viewer views the project. A hidden project and a missing
   * viewer are refused as a missing project, so no answer tells them apart.
   *
   * @param projectId the project
   * @param viewer the user
   * @throws ObjectNotFoundException when the project does not exist, the
   *           viewer may not view it or there is no viewer
   */
  private void checkProjectView(long projectId, Identity viewer) throws ObjectNotFoundException {
    ProjectDto project;
    try {
      project = projectService.getProject(projectId);
    } catch (EntityNotFoundException e) {
      project = null;
    }
    if (project == null || viewer == null || !project.canView(viewer)) {
      throw new ObjectNotFoundException("Project " + projectId + " not found");
    }
  }

}
