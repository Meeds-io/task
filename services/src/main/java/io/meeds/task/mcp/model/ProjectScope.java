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
package io.meeds.task.mcp.model;

import java.util.List;

import org.exoplatform.task.dao.OrderBy;
import org.exoplatform.task.dao.ProjectQuery;

/**
 * The projects a listing of the assistant selects, read once for every query
 * it builds.
 *
 * @param spaceMemberships the roles of the space group whose projects are
 *          listed, null outside a space
 * @param userMemberships the current user's memberships, without the user's
 *          id
 * @param projectIdsNamingUser the projects naming the user by id that grant
 *          the user a right
 */
public record ProjectScope(List<String> spaceMemberships, List<String> userMemberships, List<Long> projectIdsNamingUser) {

  /**
   * @return a new query of the projects of the scope, the most recently
   *         modified first; each condition on the managers or participants of
   *         a project multiplies no rows, so a list and its count see each
   *         project once
   */
  public ProjectQuery newQuery() {
    ProjectQuery query = new ProjectQuery();
    if (spaceMemberships != null) {
      query.setMembership(spaceMemberships);
    }
    query.setMembershipOrProjects(userMemberships, projectIdsNamingUser);
    query.setOrderBy(List.of(new OrderBy.DESC("lastModifiedDate")));
    return query;
  }
}
