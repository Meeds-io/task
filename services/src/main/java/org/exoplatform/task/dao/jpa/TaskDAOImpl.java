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
package org.exoplatform.task.dao.jpa;

import static org.exoplatform.task.dao.condition.Conditions.TASK_COWORKER;
import static org.exoplatform.task.dao.condition.Conditions.TASK_MANAGER;
import static org.exoplatform.task.dao.condition.Conditions.TASK_MENTIONED_USERS;
import static org.exoplatform.task.dao.condition.Conditions.TASK_PARTICIPATOR;
import static org.exoplatform.task.dao.condition.Conditions.TASK_PROJECT;

import java.util.*;

import org.apache.commons.collections4.ListUtils;

import jakarta.persistence.*;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

import org.exoplatform.commons.api.persistence.ExoTransactional;
import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.security.Identity;
import org.exoplatform.task.dao.OrderBy;
import org.exoplatform.task.dao.TaskGrouping;
import org.exoplatform.task.dao.TaskHandler;
import org.exoplatform.task.dao.TaskQuery;
import org.exoplatform.task.dao.condition.CardConditions;
import org.exoplatform.task.dao.condition.LoggedSince;
import org.exoplatform.task.dao.condition.SingleCondition;
import org.exoplatform.task.domain.ChangeLog;
import org.exoplatform.task.domain.Status;
import org.exoplatform.task.domain.Task;
import org.exoplatform.task.dto.ProjectTaskCountDto;
import org.exoplatform.task.dto.TaskGroupCountDto;

public class TaskDAOImpl extends CommonJPADAO<Task, Long> implements TaskHandler {

  private static final Log    log                     = ExoLogger.getExoLogger(TaskDAOImpl.class);

  private static final String COWORKER_TASK_IDS       =
                                                "SELECT t.id FROM TaskTask t JOIN t.coworker c WHERE c = :userName";

  private static final String OPEN_COWORKER_TASK_IDS  = COWORKER_TASK_IDS + " AND t.completed = false";

  private static final String TASKS_BY_IDS            = "SELECT t FROM TaskTask t WHERE t.id %s";

  private static final String STATUSES_WITH_PROJECT   =
                                                    "SELECT s FROM TaskStatus s LEFT JOIN FETCH s.project p"
                                                        + " LEFT JOIN FETCH p.parent WHERE s.id %s";

  public TaskDAOImpl() {
  }

  @Override
  public List<Task> findTasksByIds(Collection<Long> taskIds) {
    List<Task> tasks = new ArrayList<>();
    for (List<Long> batch : ListUtils.partition(taskIds.stream().distinct().toList(), IN_BATCH_SIZE)) {
      tasks.addAll(createQueryByIds(TASKS_BY_IDS, Task.class, batch).getResultList());
    }
    return cloneEntities(tasks);
  }

  @Override
  protected <E> List<E> cloneEntities(List<E> list) {
    if (list != null && !list.isEmpty()) {
      prefetch(list.stream().filter(Task.class::isInstance).map(Task.class::cast).toList());
    }
    return super.cloneEntities(list);
  }

  /**
   * Loads in one query the statuses of the tasks with their project and parent
   * project, which the clones would read status by status. The identifiers of
   * the statuses are read without loading them. The coworkers and watchers are
   * loaded in batches when the clones read them.
   */
  @Override
  protected void prefetch(List<Task> tasks) {
    if (tasks.isEmpty()) {
      return;
    }
    PersistenceUnitUtil persistenceUnit = getEntityManager().getEntityManagerFactory().getPersistenceUnitUtil();
    List<Long> statusIds = tasks.stream()
                                .filter(Objects::nonNull)
                                .map(Task::getStatus)
                                .filter(Objects::nonNull)
                                .map(status -> (Long) persistenceUnit.getIdentifier(status))
                                .distinct()
                                .toList();
    for (List<Long> batch : ListUtils.partition(statusIds, IN_BATCH_SIZE)) {
      createQueryByIds(STATUSES_WITH_PROJECT, Status.class, batch).getResultList();
    }
  }

  @Override
  @ExoTransactional
  public void updateStatus(Status stOld, Status stNew) {
    Query query = getEntityManager().createNamedQuery("Task.updateStatus");
    query.setParameter("status_old", stOld);
    query.setParameter("status_new", stNew);
    query.executeUpdate();
  }

  @Override
  public void markCompleted(Collection<Long> taskIds) {
    EntityManager em = getEntityManager();
    em.createNamedQuery("Task.markCompleted").setParameter("taskIds", taskIds).executeUpdate();
    PersistenceUnitUtil unit = em.getEntityManagerFactory().getPersistenceUnitUtil();
    for (Long taskId : taskIds) {
      Task task = em.getReference(Task.class, taskId);
      if (unit.isLoaded(task)) {
        em.refresh(task);
      }
    }
  }

  @Override
  public List<Task> findByUser(String user) {

    List<String> memberships = new ArrayList<String>();
    memberships.add(user);

    return  findAllByMembership(user, memberships);
  }

    @Override
  public List<Task> findAllByMembership(String user, List<String> memberships) {

    Query query = getEntityManager().createNamedQuery("Task.findByMemberships", Task.class);
    query.setParameter("userName", user);
    query.setParameter("memberships", memberships);

    return cloneEntities(query.getResultList());
  }

  @Override
  public ListAccess<Task> findTasks(TaskQuery query) {
    return findEntities(query, Task.class);
  }

  @Override
  public ListAccess<Task> findLastUpdatedTasks(TaskQuery query) {
    query.setOrderBy(List.of(new OrderBy("lastTaskActivity", false)));
    return findEntities(query, Task.class);
  }

  @Override
  public <T> List<T> selectTaskField(TaskQuery query, String fieldName) {
    EntityManager em = getEntityManager();
    CriteriaBuilder cb = em.getCriteriaBuilder();
    CriteriaQuery q = cb.createQuery();

    Root<Task> task = q.from(Task.class);

    //List<Predicate> predicates = this.buildPredicate(query, task, cb);
    Predicate predicate = this.buildQuery(query.getCondition(), task, cb, q);

    if(predicate != null) {
      q.where(predicate);
    }

    //
    Path path = null;
    if (fieldName.indexOf('.') != -1) {
      String[] strs = fieldName.split("\\.");
      Join join = null;
      for (int i = 0; i < strs.length - 1; i++) {
        String s = strs[i];
        if (join == null) {
          join = task.join(s);
        } else {
          join = join.join(s);
        }
      }
      path = join.get(strs[strs.length - 1]);
    } else {
      path = task.get(fieldName);
    }
    if ("coworker".equals(fieldName)) {
      path = task.join(fieldName);
    }
    q.select(path).distinct(true);

    if(query.getOrderBy() != null && !query.getOrderBy().isEmpty()) {
      List<OrderBy> orderBies = query.getOrderBy();
      List<Order> orders = new ArrayList<Order>();
      for(OrderBy orderBy : orderBies) {
        if (!orderBy.getFieldName().equals(fieldName)) {
          continue;
        }
        Path p = task.get(orderBy.getFieldName());
        orders.add(orderBy.isAscending() ? cb.asc(p) : cb.desc(p));
      }
      if (!orders.isEmpty()) {
        q.orderBy(orders);
      }
    }

    final TypedQuery<T> selectQuery = em.createQuery(q);
    return cloneEntities(selectQuery.getResultList());
  }

  /**
   * {@inheritDoc} The query's conditions are built as for its listing, so
   * the counts select exactly the tasks the listing would return; the project
   * comes from the task's status, so a personal task, with no status, is left
   * out of every count.
   */
  @Override
  public List<ProjectTaskCountDto> countTasksByProject(TaskQuery query) {
    EntityManager em = getEntityManager();
    CriteriaBuilder cb = em.getCriteriaBuilder();
    CriteriaQuery<Tuple> q = cb.createTupleQuery();
    Root<Task> task = q.from(Task.class);
    Predicate predicate = buildQuery(query.getCondition(), task, cb, q);
    if (predicate != null) {
      q.where(predicate);
    }
    Join<Object, Object> project = task.join("status", JoinType.INNER).join("project", JoinType.INNER);
    Path<Long> projectId = project.get("id");
    Path<String> projectName = project.get("name");
    q.multiselect(projectId, projectName, cb.countDistinct(task)).groupBy(projectId, projectName);
    return em.createQuery(q)
             .getResultList()
             .stream()
             .map(row -> new ProjectTaskCountDto(row.get(0, Long.class), row.get(1, String.class), row.get(2, Long.class)))
             .toList();
  }

  /**
   * {@inheritDoc} The query's conditions are built as for its listing, so the
   * counts select exactly the tasks the listing would return. A status and a
   * project status come from the task's status, so a personal task is in no
   * group; a label comes from the task's labels, among the labels of the
   * task's own board only, those its card shows: a personal label, another
   * user's included, and a label of another board count in no group.
   */
  @Override
  public List<TaskGroupCountDto> countTasksByGroup(TaskQuery query, TaskGrouping grouping) {
    EntityManager em = getEntityManager();
    CriteriaBuilder cb = em.getCriteriaBuilder();
    CriteriaQuery<Tuple> q = cb.createTupleQuery();
    Root<Task> task = q.from(Task.class);
    Predicate predicate = buildQuery(query.getCondition(), task, cb, q);
    if (predicate != null) {
      q.where(predicate);
    }
    switch (grouping) {
    case STATUS -> {
      Path<String> name = task.join("status", JoinType.INNER).get("name");
      q.multiselect(name, cb.countDistinct(task)).groupBy(name);
      return em.createQuery(q)
               .getResultList()
               .stream()
               .map(row -> new TaskGroupCountDto(row.get(0, String.class),
                                                 row.get(0, String.class),
                                                 null,
                                                 null,
                                                 row.get(1, Long.class)))
               .toList();
    }
    case PROJECT_STATUS -> {
      Join<Object, Object> status = task.join("status", JoinType.INNER);
      Join<Object, Object> project = status.join("project", JoinType.INNER);
      Path<Long> statusId = status.get("id");
      Path<String> statusName = status.get("name");
      Path<Integer> rank = status.get("rank");
      Path<Long> projectId = project.get("id");
      Path<String> projectName = project.get("name");
      q.multiselect(statusId, statusName, projectId, projectName, cb.countDistinct(task))
       .groupBy(projectId, projectName, statusId, statusName, rank)
       .orderBy(cb.asc(projectId), cb.asc(cb.coalesce(rank, 0)), cb.asc(statusId));
      return em.createQuery(q)
               .getResultList()
               .stream()
               .map(row -> new TaskGroupCountDto(String.valueOf(row.get(0, Long.class)),
                                                 row.get(1, String.class),
                                                 row.get(2, Long.class),
                                                 row.get(3, String.class),
                                                 row.get(4, Long.class)))
               .toList();
    }
    case ASSIGNEE -> {
      Path<String> assignee = task.get("assignee");
      q.multiselect(assignee, cb.countDistinct(task)).groupBy(assignee);
      return em.createQuery(q)
               .getResultList()
               .stream()
               .map(row -> new TaskGroupCountDto(row.get(0, String.class),
                                                 row.get(0, String.class),
                                                 null,
                                                 null,
                                                 row.get(1, Long.class)))
               .toList();
    }
    case LABEL -> {
      Join<Object, Object> label = task.join("labels", JoinType.INNER).join("label", JoinType.INNER);
      Join<Object, Object> project = label.join("project", JoinType.INNER);
      Join<Object, Object> taskProject = task.join("status", JoinType.INNER).join("project", JoinType.INNER);
      // only the labels of the task's own board, those its card shows
      Predicate boardLabel = cb.equal(project.get("id"), taskProject.get("id"));
      q.where(predicate == null ? boardLabel : cb.and(predicate, boardLabel));
      Path<Long> labelId = label.get("id");
      Path<String> labelName = label.get("name");
      Path<Long> projectId = project.get("id");
      Path<String> projectName = project.get("name");
      q.multiselect(labelId, labelName, projectId, projectName, cb.countDistinct(task))
       .groupBy(labelId, labelName, projectId, projectName);
      return em.createQuery(q)
               .getResultList()
               .stream()
               .map(row -> new TaskGroupCountDto(String.valueOf(row.get(0, Long.class)),
                                                 row.get(1, String.class),
                                                 row.get(2, Long.class),
                                                 row.get(3, String.class),
                                                 row.get(4, Long.class)))
               .toList();
    }
    default -> throw new IllegalArgumentException("Unknown task grouping " + grouping);
    }
  }

  @Override
  public Task findTaskByActivityId(String activityId) {
    if (activityId == null || activityId.isEmpty()) {
      return null;
    }
    EntityManager em = getEntityManager();
    Query query = em.createNamedQuery("Task.findTaskByActivityId", Task.class);
    query.setParameter("activityId", activityId);
    try {
      return cloneEntity((Task) query.getSingleResult());
    } catch (PersistenceException e) {
      return null;
    }
  }

  @Override
  public void updateTaskOrder(long currentTaskId, Status newStatus, long[] orders) {
      int currentTaskIndex = -1;
      for (int i = 0; i < orders.length; i++) {
          if (orders[i] == currentTaskId) {
              currentTaskIndex = i;
              break;
          }
      }
      if (currentTaskIndex == -1) {
          return;
      }

      Task currentTask = find(currentTaskId);
      // Load coworker to avoid they will be deleted when save task
      currentTask.getCoworker();

      Task prevTask = null;
      Task nextTask = null;
      if (currentTaskIndex < orders.length - 1) {
          prevTask = find(orders[currentTaskIndex + 1]);
      }
      if (currentTaskIndex > 0) {
          nextTask = find(orders[currentTaskIndex - 1]);
      }

      int oldRank = currentTask.getRank();
      int prevRank = prevTask != null ? prevTask.getRank() : 0;
      int nextRank = nextTask != null ? nextTask.getRank() : 0;
      int newRank = prevRank + 1;
      if (newStatus != null && currentTask.getStatus().getId() != newStatus.getId()) {
          oldRank = 0;
          currentTask.setStatus(newStatus);
      }

      EntityManager em = getEntityManager();
      StringBuilder sql = null;

      if (newRank == 1 || oldRank == 0) {
          int increment = 1;
          StringBuilder exclude = new StringBuilder();
          if (nextRank == 0) {
              for (int i = currentTaskIndex - 1; i >= 0; i--) {
                  Task task = find(orders[i]);
                  if (task.getRank() > 0) {
                    break;
                  }
                  // Load coworker to avoid they will be deleted when save task
                  task.getCoworker();

                  task.setRank(newRank + currentTaskIndex - i);
                  update(task);
                  if (exclude.length() > 0) {
                      exclude.append(',');
                  }
                  exclude.append(task.getId());
                  increment++;
              }
          }
          //Update rank of tasks have rank >= newRank with rank := rank + increment
          sql = new StringBuilder("UPDATE TaskTask as ta SET ta.rank = ta.rank + ").append(increment)
                                .append(" WHERE ta.rank >= ").append(newRank);
          if (exclude.length() > 0) {
              sql.append(" AND ta.id NOT IN (").append(exclude.toString()).append(")");
          }

      } else if (oldRank < newRank) {
          //Update all task where oldRank < rank < newRank: rank = rank - 1
          sql = new StringBuilder("UPDATE TaskTask as ta SET ta.rank = ta.rank - 1")
                                .append(" WHERE ta.rank > ").append(oldRank)
                                .append(" AND ta.rank < ").append(newRank);
          newRank --;
      } else if (oldRank > newRank) {
          //Update all task where newRank <= rank < oldRank: rank = rank + 1
          sql = new StringBuilder("UPDATE TaskTask as ta SET ta.rank = ta.rank + 1")
                  .append(" WHERE ta.rank >= ").append(newRank)
                  .append(" AND ta.rank < ").append(oldRank);
          newRank ++;
      }

      if (sql != null && sql.length() > 0) {
          // Add common condition
          sql.append(" AND ta.completed = FALSE AND ta.status.id = ").append(currentTask.getStatus().getId());

          //TODO: This block code is temporary workaround because the update is require transaction
          EntityTransaction trans = em.getTransaction();
          boolean active = false;
          if (!trans.isActive()) {
            trans.begin();
            active = true;
          }

          em.createQuery(sql.toString()).executeUpdate();

          if (active) {
            trans.commit();
          }
      }
      currentTask.setRank(newRank);
      update(currentTask);
  }

  @Override
  public ListAccess<Task> findTasksByLabel(long labelId, List<Long> projectIds, String username, OrderBy orderBy) {
    TaskQuery query = new TaskQuery();
    if (projectIds != null) {
      query.setProjectIds(projectIds);      
    }
    if (orderBy != null) {
      query.setOrderBy(Arrays.asList(orderBy));      
    }
    if (labelId > 0) {
      query.setLabelIds(Arrays.asList(labelId));
    } else {
      query.setIsLabelOf(username);
    }
    return findTasks(query);
  }

  @Override
  public Set<String> getCoworker(long taskid) {
    TypedQuery<String> query = getEntityManager().createNamedQuery("Task.getCoworker", String.class);
    query.setParameter("taskid", taskid);
    List<String> tags = query.getResultList();
    return new HashSet<String>(tags);
  }

  @Override
  public List<Long> findCoworkerTaskIds(String username, boolean openOnly, int limit) {
    TypedQuery<Long> query = getEntityManager().createQuery(openOnly ? OPEN_COWORKER_TASK_IDS : COWORKER_TASK_IDS, Long.class);
    query.setParameter("userName", username);
    query.setMaxResults(limit);
    return query.getResultList();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public List<Long> findCreatedTaskIdsOutsideSpaces(Identity user, int limit) {
    CriteriaBuilder cb = getEntityManager().getCriteriaBuilder();
    CriteriaQuery<Long> query = cb.createQuery(Long.class);
    Root<Task> task = query.from(Task.class);
    query.select(task.get("id"))
         .where(buildQuery(CardConditions.creator(user, false), task, cb, query))
         .orderBy(cb.desc(task.get("id")));
    return getEntityManager().createQuery(query).setMaxResults(limit).getResultList();
  }

  @Override
  public Task getTaskWithCoworkers(long id) {
    TypedQuery<Task> query = getEntityManager().createNamedQuery("Task.getTaskWithCoworkers", Task.class);
    query.setParameter("taskid", id);
    try {
      return cloneEntity((Task)query.getSingleResult());
    } catch (PersistenceException e) {
      log.error("Error when fetching task " + id + " with coworkers", e);
      return null;
    }
  }

  /**
   * Builds a {@link SingleCondition#LOGGED_SINCE} condition as an
   * {@code EXISTS} subquery on the task's change log, so that one entry
   * matches both the action and the date, and a
   * {@link SingleCondition#NOT_LOGGED_SINCE} one as its negation; any other
   * condition as
   * {@link CommonJPADAO} does.
   *
   * @param condition the condition
   * @param root the task root
   * @param cb the criteria builder
   * @param query the query the condition belongs to, the select or the count
   * @return the predicate
   */
  @Override
  protected <T> Predicate buildSingleCondition(SingleCondition<T> condition,
                                               Root<Task> root,
                                               CriteriaBuilder cb,
                                               CriteriaQuery query) {
    boolean notLogged = SingleCondition.NOT_LOGGED_SINCE.equals(condition.getType());
    if ((notLogged || SingleCondition.LOGGED_SINCE.equals(condition.getType()))
        && condition.getValue() instanceof LoggedSince loggedSince) {
      Subquery<Long> logs = query.subquery(Long.class);
      Root<ChangeLog> log = logs.from(ChangeLog.class);
      logs.select(log.get("id"));
      logs.where(cb.equal(log.get("task"), root),
                 log.get("actionName").in(loggedSince.actionNames()),
                 cb.greaterThanOrEqualTo(log.<Date> get("createdTime"), loggedSince.since()));
      return notLogged ? cb.not(cb.exists(logs)) : cb.exists(logs);
    }
    return super.buildSingleCondition(condition, root, cb, query);
  }

  protected Path buildPath(SingleCondition condition, Root<Task> root) {
    String field = condition.getField();
    
    Join join = null;
    Path path = null;
    if (TASK_PROJECT.equals(condition.getField())) {
      path = root.join("status", JoinType.LEFT).get("project").get("id");
    } else if (TASK_MANAGER.equals(condition.getField())) {
        path = root.join("status", JoinType.LEFT).join("project", JoinType.LEFT).join("manager", JoinType.LEFT);
    } else if (TASK_PARTICIPATOR.equals(condition.getField())) {
        path = root.join("status", JoinType.LEFT).join("project", JoinType.LEFT).join("participator", JoinType.LEFT);
    } else if (TASK_MENTIONED_USERS.equals(condition.getField())) {
        path = root.join("comments", JoinType.LEFT).join("mentionedUsers", JoinType.LEFT);
    } else {
      if (field.indexOf('.') > 0) {
        String[] arr = field.split("\\.");
        for (int i = 0; i < arr.length - 1; i++) {
          String s = arr[i];
          if (join == null) {
            join = root.join(s, JoinType.INNER);
          } else {
            join = join.join(s, JoinType.INNER);
          }
        }
        field = arr[arr.length - 1];
      }    
      
      path = join == null ? root.get(field) : join.get(field);      
    }
    
    if (TASK_COWORKER.equals(field)) {
      path = root.join(field, JoinType.LEFT);
    }
    
    return path;
  }

  private static final ListAccess<Task> EMPTY = new ListAccess<Task>() {
    @Override
    public Task[] load(int index, int length) throws Exception, IllegalArgumentException {
      return new Task[0];
    }

    @Override
    public int getSize() throws Exception {
      return 0;
    }
  };
  
    @Override
    public List<Task> getUncompletedTasks(String user, int limit) {
        Query query = getEntityManager().createNamedQuery("Task.getUncompletedTasks", Task.class);
        query.setParameter("userName", user);
        if (limit > 0) {
          query.setMaxResults(limit);
        }
        return cloneEntities(query.getResultList());
    }

    @Override
    public Long countUncompletedTasks(String user) {
        TypedQuery<Long> query = getEntityManager().createNamedQuery("Task.countUncompletedTasks", Long.class);
        query.setParameter("userName", user);
        Long result = query.getSingleResult();
        return result == null ? 0 : result;
    }


    @Override
    public List<Task> getWatchedTasks(String user, int limit) {
        Query query = getEntityManager().createNamedQuery("Task.getWatchedTasks", Task.class);
        query.setParameter("userName", user);
        if (limit > 0) {
            query.setMaxResults(limit);
        }
        return cloneEntities(query.getResultList());
    }


    @Override
    public Long countWatchedTasks(String user) {
        TypedQuery<Long> query = getEntityManager().createNamedQuery("Task.countWatchedTasks", Long.class);
        query.setParameter("userName", user);
        Long result = query.getSingleResult();
        return result == null ? 0 : result;
    }



    @Override
    public List<Task> getCollaboratedTasks(String user, int limit) {
        Query query = getEntityManager().createNamedQuery("Task.getCollaboratedTasks", Task.class);
        query.setParameter("userName", user);
        if (limit > 0) {
            query.setMaxResults(limit);
        }
        return cloneEntities(query.getResultList());
    }


    @Override
    public Long countCollaboratedTasks(String user) {
        TypedQuery<Long> query = getEntityManager().createNamedQuery("Task.countCollaboratedTasks", Long.class);
        query.setParameter("userName", user);
        Long result = query.getSingleResult();
        return result == null ? 0 : result;
    }



    @Override
    public List<Task> getAssignedTasks(String user, int limit) {
        Query query = getEntityManager().createNamedQuery("Task.getAssignedTasks", Task.class);
        query.setParameter("userName", user);
        if (limit > 0) {
            query.setMaxResults(limit);
        }
        return cloneEntities(query.getResultList());
    }


    @Override
    public Long countAssignedTasks(String user) {
        TypedQuery<Long> query = getEntityManager().createNamedQuery("Task.countAssignedTasks", Long.class);
        query.setParameter("userName", user);
        Long result = query.getSingleResult();
        return result == null ? 0 : result;
    }



    @Override
    public List<Task> getByStatus(long statusid) {
        Query query = getEntityManager().createNamedQuery("Task.getByStatus", Task.class);
        query.setParameter("statusid", statusid);
        return cloneEntities(query.getResultList());
    }


    @Override
    public ListAccess<Task> getIncomingTasks(String user) {
        TaskQuery q = new TaskQuery();
        q.setIsIncomingOf(user);
        q.setCompleted(false);
        return findTasks(q);
    }

    @Override
    public List<Task> getOverdueTasks(String user, int limit) {
        Query query = getEntityManager().createNamedQuery("Task.getOverdueTasks", Task.class);
        query.setParameter("userName", user);
        if (limit > 0) {
          query.setMaxResults(limit);
        }
        return cloneEntities(query.getResultList());    
    }

    @Override
    public Long countOverdueTasks(String user) {
        TypedQuery<Long> query = getEntityManager().createNamedQuery("Task.countOverdueTasks", Long.class);
        query.setParameter("userName", user);
        Long result = query.getSingleResult();
        return result == null ? 0 : result;    
    }

    @Override
    public void addWatcherToTask(String username, Task task) throws Exception {
        Set<String> watchers = getWatchersOfTask(task);
        if (watchers != null && !watchers.contains(username)) {
          watchers.add(username);
          task.setWatcher(watchers);
          update(task);
        }
    }

    @Override
    public void deleteWatcherOfTask(String username, Task task) throws Exception {
        Set<String> watchers = getWatchersOfTask( task) ;
        if (watchers != null && watchers.contains(username)) {
            watchers.remove(username);
            task.setWatcher(watchers);
            update(task);
        } else {
            throw new Exception("Cannot remove watcher " + username +  "of task because watcher does not exist.");
        }
    }

    @Override
    public Set<String> getWatchersOfTask(Task task)  {
        Query query = getEntityManager().createNamedQuery("Task.getWatcher", String.class);
        query.setParameter("taskid", task.getId());
        List<String> watchers =query.getResultList();
        return new HashSet<String> (watchers);
    }

    @Override
    public List<Task> findTasks(String user, List<String> memberships, int limit) {
      Query query = getEntityManager().createNamedQuery("Task.findTasks", Task.class);
      query.setParameter("userName", user);
      query.setParameter("memberships", memberships);
      if (limit > 0) {
        query.setMaxResults(limit);
      }
      return cloneEntities(query.getResultList());
    }

    @Override
    public long countTasks(String user) {
      TypedQuery<Long> query = getEntityManager().createNamedQuery("Task.countTasks", Long.class);
      query.setParameter("userName", user);
      Long result = query.getSingleResult();
      return result == null ? 0 : result;
    }


    @Override
    public List<Object[]> countTaskStatusByProject(long projectId) {
        TypedQuery<Object[]> query = getEntityManager().createNamedQuery("Task.countTaskStatusByProject", Object[].class)
                .setParameter("projectId",projectId);
        try {
            return query.getResultList();
        } catch (NoResultException e) {
            return new ArrayList<Object[]>();
        } catch (Exception e) {
            return new ArrayList<Object[]>();
        }
    }

    @Override
    public List<Long> getAllIds(int offset, int limit) {
      TypedQuery<Long> query = getEntityManager().createNamedQuery("Task.getAllIds", Long.class);
      query.setFirstResult(offset);
      if (limit > 0) {
        query.setMaxResults(limit);
      }
      return query.getResultList();
    }
}

