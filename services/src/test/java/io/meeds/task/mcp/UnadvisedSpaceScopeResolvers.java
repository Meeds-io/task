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
package io.meeds.task.mcp;

/**
 * The task add-on's space scope resolvers with their lookup only, outside the
 * persistence context their {@code spaceOf} opens: a direct call of the
 * advised method would build a Kernel container from the test classpath, so
 * the unit tests that wire the resolvers with mocks use these, and
 * {@link SpaceScopeResolverPersistenceTest} pins the advised method itself.
 */
final class UnadvisedSpaceScopeResolvers {

  private UnadvisedSpaceScopeResolvers() {
  }

  /** The task resolver, read through its un-advised lookup. */
  static class UnadvisedTaskResolver extends TaskSpaceScopeResolver {
    @Override
    public Long spaceOf(String objectId) {
      return readSpaceOf(objectId);
    }
  }

  /** The project resolver, read through its un-advised lookup. */
  static class UnadvisedProjectResolver extends ProjectSpaceScopeResolver {
    @Override
    public Long spaceOf(String objectId) {
      return readSpaceOf(objectId);
    }
  }

  /** The task comment resolver, read through its un-advised lookup. */
  static class UnadvisedCommentResolver extends TaskCommentSpaceScopeResolver {
    @Override
    public Long spaceOf(String objectId) {
      return readSpaceOf(objectId);
    }
  }

}
