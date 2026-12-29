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

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import jakarta.persistence.Tuple;
import jakarta.persistence.TypedQuery;

import org.exoplatform.commons.utils.ListAccess;

public class JPAQueryListAccess<E> implements ListAccess<E> {
  private final Class<E> clazz;
  private final TypedQuery<Long> countQuery;
  private final TypedQuery<?> selectQuery;
  private final Consumer<List<E>> prefetch;

  private long size = -1;

  public JPAQueryListAccess(Class<E> clazz, TypedQuery<Long> countQuery, TypedQuery<?> selectQuery) {
    this(clazz, countQuery, selectQuery, entities -> {
    });
  }

  JPAQueryListAccess(Class<E> clazz, TypedQuery<Long> countQuery, TypedQuery<?> selectQuery, Consumer<List<E>> prefetch) {
    this.clazz = clazz;
    this.countQuery = countQuery;
    this.selectQuery = selectQuery;
    this.prefetch = prefetch;
  }

  @Override
  public E[] load(int index, int length) throws Exception, IllegalArgumentException {
    if (length > 0) {
      selectQuery.setFirstResult(index).setMaxResults(length);
    } else {
      // Load all
      selectQuery.setFirstResult(0).setMaxResults(Integer.MAX_VALUE);
    }
    List<?> list = selectQuery.getResultList();

    List<E> entities = new ArrayList<>(list.size());
    for (Object obj : list) {
      E entity = null;
      if (clazz.isInstance(obj)) {
        entity = (E) obj;
      } else if (obj instanceof Tuple tuple){
        entity = (E) tuple.get(0);
      } else if (obj instanceof Object[]){
        for (Object o : (Object[])obj) {
          if (clazz.isInstance(o)) {
            entity = (E)o;
            break;
          }
        }
      }
      entities.add(entity);
    }
    prefetch.accept(entities);

    E[] e = (E[])Array.newInstance(clazz, entities.size());
    for (int i = 0; i < e.length; i++) {
      E entity = entities.get(i);
      E clone = DAOHandlerJPAImpl.clone(entity);
      e[i] = clone != null ? clone : entity;
    }
    return e;
  }

  @Override
  public int getSize() throws Exception {
    if (size == -1) {
      size = countQuery.getSingleResult();
    }
    return (int)size;
  }
}
