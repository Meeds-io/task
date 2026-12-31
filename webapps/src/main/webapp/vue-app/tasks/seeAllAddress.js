/**
 * This file is part of the Meeds project (https://meeds.io/).
 * Copyright (C) 2026 Meeds Association
 * contact@meeds.io
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */

/**
 * The tasks page of the site, where "See all" leads by default.
 *
 * @returns {string} the address of the page
 */
export function getTasksPageUrl() {
  return `/${eXo.env.portal.containerName}/${eXo.env.portal.metaPortalName}/tasks`;
}

/**
 * Whether "See all" opens an address: an address of the site or an http(s)
 * address, resolved as the browser resolves it, so that an address of the site
 * takes the protocol of the page.
 *
 * @param {string} url the address
 * @returns {boolean} true for such an address
 */
export function isWebAddress(url) {
  try {
    return /^https?:$/.test(new URL(url, window.location.href).protocol);
  } catch (e) {
    return false;
  }
}
