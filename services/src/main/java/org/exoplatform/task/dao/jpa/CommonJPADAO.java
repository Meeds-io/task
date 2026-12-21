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

import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaBuilder.Case;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Selection;
import jakarta.persistence.criteria.Subquery;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.exoplatform.commons.persistence.impl.GenericDAOJPAImpl;
import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.task.dao.OrderBy;
import org.exoplatform.task.dao.Query;
import org.exoplatform.task.dao.condition.AggregateCondition;
import org.exoplatform.task.dao.condition.Condition;
import org.exoplatform.task.dao.condition.PredicateCondition;
import org.exoplatform.task.dao.condition.SingleCondition;
import org.exoplatform.task.domain.ChangeLog;
import org.exoplatform.task.domain.Comment;
import org.exoplatform.task.domain.Task;

public abstract class CommonJPADAO<E, K extends Serializable> extends GenericDAOJPAImpl<E, K> {  

  /**
   * The escape character of a {@link SingleCondition#CONTAINS} pattern: not
   * a backslash, which MySQL reads as an escape inside the string literal of
   * the {@code ESCAPE} clause too.
   */
  static final char LIKE_ESCAPE = '!';

  /** The largest number of values of one {@code IN} list. */
  protected static final int IN_BATCH_SIZE = 1000;
  
  public Map<String, Class> clz = new ConcurrentHashMap<String, Class>();
  
  protected <E> List<E> cloneEntities(List<E> list) {
    if (list == null || list.isEmpty()) return list;

    List<E> result = new ArrayList<E>(list.size());
    for (E e : list) {
      E cloned = cloneEntity(e);
      result.add(cloned);
    }
    return result;
  }

  /**
   * Does nothing by default; a DAO overrides it to load what its clones read.
   *
   * @param entities the entities of the list, not cloned yet
   */
  protected void prefetch(List<E> entities) {
    // Nothing by default
  }

  /**
   * Creates the query that reads one batch of identifiers. {@code jpql} holds
   * {@code %s} where the identifiers are compared: with {@code = :ids} for one
   * identifier, whose translation Hibernate keeps for the next calls, with
   * {@code IN (:ids)} for more, which it translates again at each call.
   *
   * @param <T> the type of the rows
   * @param jpql the query, {@code %s} where the identifiers are compared
   * @param resultType the class of the rows
   * @param ids the identifiers of the batch, at least one
   * @return the query, its identifiers bound
   */
  protected <T> TypedQuery<T> createQueryByIds(String jpql, Class<T> resultType, List<Long> ids) {
    boolean one = ids.size() == 1;
    return getEntityManager().createQuery(jpql.formatted(one ? "= :ids" : "IN (:ids)"), resultType)
                             .setParameter("ids", one ? ids.get(0) : ids);
  }

  protected <E> E cloneEntity(E e) {
    return DAOHandlerJPAImpl.clone(e);
  }

  @Override
  public E find(K id) {
    return cloneEntity(super.find(id));
  }

  @Override
  public E create(E entity) {
    return cloneEntity(super.create(entity));
  }

  protected ListAccess<E> findEntities(Query query, Class<E> clazz) {
    final ClassLoader cl = Thread.currentThread().getContextClassLoader();
    try {
      Thread.currentThread().setContextClassLoader(new ClassLoader(cl) {
        @SuppressWarnings("rawtypes")
        @Override
        public Class<?> loadClass(String name) throws ClassNotFoundException {
          Class c = getCache().get(name);
          if (c == null) {
            try {
              c = cl.loadClass(name);
              getCache().put(name, c);
            } catch (Exception e) {
              getCache().put(name, CommentDAOImpl.class);
            }
          }
          if (CommentDAOImpl.class.isAssignableFrom(c)) {
            return null;
          }
          return c;
        }
      });
      EntityManager em = getEntityManager();
      CriteriaBuilder cb = em.getCriteriaBuilder();
      CriteriaQuery<Tuple> q = cb.createTupleQuery();
      Root<E> root = q.from(clazz);
      
      Predicate predicate = buildQuery(query.getCondition(), root, cb, q);
      if (predicate != null) {
        q.where(predicate);
      }
      
      // Some RDBMS only allow sort by selected field
      // So we need multi-selection here to add the selectCase into selection in case we need the null value at last of results
      List<Selection<?>> selections = new ArrayList<>();
      selections.add(root);
      
      List<OrderBy> orderby = query.getOrderBy();
      if(orderby != null && !orderby.isEmpty()) {
        List<Order> orders = new ArrayList<>(orderby.size());
        boolean orderedByLastActivity = false;
        for (OrderBy orderBy : orderby) {
          Order order;
          if (orderBy.getFieldName().equals("lastTaskActivity")) {
            orderedByLastActivity = true;
            Subquery<Date> maxCommentSq = q.subquery(Date.class);
            Root<Comment> c = maxCommentSq.from(Comment.class);

            maxCommentSq.select(cb.greatest(c.<Date> get("createdTime")));
            maxCommentSq.where(cb.equal(c.get("task"), root));

            Subquery<Date> maxLogSq = q.subquery(Date.class);
            Root<ChangeLog> l = maxLogSq.from(ChangeLog.class);

            maxLogSq.select(cb.greatest(l.<Date> get("createdTime")));
            maxLogSq.where(cb.equal(l.get("task"), root));

            Expression<Date> taskCreated = root.get("createdTime");
            // Use the subqueries themselves as scalar expressions: their selection
            // belongs to the subquery tree and cannot be spliced into the outer query
            // (Hibernate 7.4 rejects it, see SqmCriteriaRootValidator)
            Expression<Date> maxCommentTime = cb.coalesce(maxCommentSq, taskCreated);
            Expression<Date> maxLogTime = cb.coalesce(maxLogSq, taskCreated);

            Case<Date> tmpSelectCase = cb.selectCase();
            Expression<Date> tmpMax = tmpSelectCase.when(cb.greaterThan(taskCreated, maxCommentTime), taskCreated)
                                                   .otherwise(maxCommentTime);

            tmpSelectCase = cb.selectCase();
            Expression<Date> lastActivity = tmpSelectCase.when(cb.greaterThan(tmpMax, maxLogTime), tmpMax)
                                                         .otherwise(maxLogTime);

            selections.add(lastActivity);

            order = orderBy.isAscending() ? cb.asc(lastActivity) : cb.desc(lastActivity);
          } else if (orderBy.isAscending()) {
            Expression<?> p = root.get(orderBy.getFieldName());
            // NULL value should be at last when order by
            Expression<?> nullCase = cb.selectCase().when(p.isNull(), 1).otherwise(0);
            selections.add(nullCase);
            orders.add(cb.asc(nullCase));
            order = cb.asc(p);
          } else {
            Expression<?> p = root.get(orderBy.getFieldName());
            order = cb.desc(p);
          }
          orders.add(order);
        }
        if (orderedByLastActivity) {
          // Tasks sharing the same last activity date must keep a stable relative
          // order, else paging over this query can repeat or skip a row
          orders.add(cb.desc(root.get("id")));
        }
        q.orderBy(orders);
      }

      //
      q.multiselect(selections).distinct(true);
      
      TypedQuery<Tuple> selectQuery = em.createQuery(q);      
      final TypedQuery<Long> countQuery = buildCountQuery(em, query, clazz);
      return new JPAQueryListAccess<>(clazz, countQuery, selectQuery, this::prefetch);
    } finally {
      Thread.currentThread().setContextClassLoader(cl);
    }
  }
  
  protected TypedQuery<Long> buildCountQuery(EntityManager em, Query query, Class<E> clazz) {
    CriteriaBuilder cb = em.getCriteriaBuilder();
    CriteriaQuery<Long> q = cb.createQuery(Long.class);
    Root<E> root = q.from(clazz);
    Predicate predicate = buildQuery(query.getCondition(), root, cb, q);
    if (predicate != null) {
      q.where(predicate);
    }
    q.select(cb.countDistinct(root));
    return em.createQuery(q);
  }
  
  /**
   * Builds the predicate of a condition tree over the root of a query: a
   * {@link PredicateCondition} by its builder, a {@link SingleCondition} by its
   * field, operator and value, an {@link AggregateCondition} by combining its
   * conditions with AND or OR.
   *
   * @param condition the condition, possibly null
   * @param root the root of the query being built
   * @param cb the criteria builder
   * @param query the query being built
   * @return the predicate, or null when the condition is null or of no known type
   * @throws IllegalStateException when a {@link PredicateCondition}'s builder
   *           returns no predicate, which would otherwise drop the filter
   */
  protected Predicate buildQuery(Condition condition, Root<E> root, CriteriaBuilder cb, CriteriaQuery query) {
    if (condition == null) {
      return null;
    }
    if (condition instanceof PredicateCondition) {
      Predicate predicate = ((PredicateCondition<E>) condition).getBuilder().build(cb, query, root);
      if (predicate == null) {
        throw new IllegalStateException("A predicate condition's builder returned no predicate");
      }
      return predicate;
    } else if (condition instanceof SingleCondition) {
      return buildSingleCondition((SingleCondition)condition, root, cb, query);
    } else if (condition instanceof AggregateCondition) {
      AggregateCondition agg = (AggregateCondition)condition;
      String type = agg.getType();
      List<Condition> cds = agg.getConditions();
      Predicate[] ps = new Predicate[cds.size()];
      for (int i = 0; i < ps.length; i++) {
        ps[i] = buildQuery(cds.get(i), root, cb, query);
      }

      if (ps.length == 1) {
        return ps[0];
      }

      if (AggregateCondition.AND.equals(type)) {
        return cb.and(ps);
      } else if (AggregateCondition.OR.equals(type)) {
        return cb.or(ps);
      }
    }
    return null;
  }

  protected <T> Predicate buildSingleCondition(SingleCondition<T> condition, Root<E> root, CriteriaBuilder cb, CriteriaQuery query) {
    String type = condition.getType();
    T value = condition.getValue();

    Path path = buildPath(condition, root);

    if (SingleCondition.EQ.equals(condition.getType())) {
      return cb.equal(path, value);
    } else if (SingleCondition.NOT_EQ.equals(type)) {
      return cb.notEqual(path, value);
    } else if (SingleCondition.LT.equals(condition.getType())) {
      return cb.lessThan((Path<Comparable>) path, (Comparable) value);
    } else if (SingleCondition.GT.equals(condition.getType())) {
      return cb.greaterThan((Path<Comparable>) path, (Comparable) value);
    } else if (SingleCondition.LTE.equals(condition.getType())) {
      return cb.lessThanOrEqualTo((Path<Comparable>)path, (Comparable)value);
    } else if (SingleCondition.GTE.equals(condition.getType())) {
      return cb.greaterThanOrEqualTo((Path<Comparable>)path, (Comparable) value);
    } else if (SingleCondition.IS_NULL.equals(type)) {
      return path.isNull();
    } else if (SingleCondition.NOT_NULL.equals(type)) {
      return path.isNotNull();
    } else if (SingleCondition.IS_EMPTY.equals(type)) {
        return cb.isEmpty(path);
    } else if (SingleCondition.LIKE.equals(type)) {
      return cb.like(cb.lower(path), String.valueOf(value));
    } else if (SingleCondition.CONTAINS.equals(type)) {
      return cb.like(cb.lower(path), "%" + escapeLikePattern(String.valueOf(value).toLowerCase(Locale.ROOT)) + "%", LIKE_ESCAPE);
    } else if (SingleCondition.IN.equals(type)) {
      return path.in((Collection) value);
    } else if (SingleCondition.IS_TRUE.equals(type)) {
      return cb.isTrue(path);
    } else if (SingleCondition.IS_FALSE.equals(type)) {
      return cb.isFalse(path);
    }

    throw new RuntimeException("Condition type " + type + " is not supported");
  }

  /**
   * @param text a text to find as is in a LIKE pattern
   * @return the text with the escape character, {@code %} and {@code _}
   *         escaped by {@link #LIKE_ESCAPE}
   */
  static String escapeLikePattern(String text) {
    StringBuilder escaped = new StringBuilder(text.length());
    for (char c : text.toCharArray()) {
      if (c == LIKE_ESCAPE || c == '%' || c == '_') {
        escaped.append(LIKE_ESCAPE);
      }
      escaped.append(c);
    }
    return escaped.toString();
  }

  protected Path buildPath(SingleCondition condition, Root<E> root) {
    String field = condition.getField();
    
    Join join = null;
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
    
    return join == null ? root.get(field) : join.get(field);
  }
  
  public Map<String, Class> getCache() {
    return clz;
  }     
}
