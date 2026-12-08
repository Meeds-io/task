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
package org.exoplatform.task.integration.notification;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.mockito.MockedStatic;
import org.mockito.Mockito;

import org.exoplatform.commons.api.notification.NotificationContext;
import org.exoplatform.commons.api.notification.channel.template.TemplateProvider;
import org.exoplatform.commons.api.notification.model.NotificationInfo;
import org.exoplatform.commons.api.notification.model.PluginKey;
import org.exoplatform.commons.api.notification.plugin.NotificationPluginUtils;
import org.exoplatform.commons.api.notification.service.template.TemplateContext;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.container.xml.ValueParam;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.notification.LinkProviderUtils;
import org.exoplatform.social.notification.plugin.SocialNotificationUtils;
import org.exoplatform.task.service.UserService;

import junit.framework.TestCase;

public class MailTemplateProviderTest extends TestCase {

  /**
   * The key the content transformer of social reads the recipient from. It is
   * spelled out here on purpose: the test pins the contract between the two
   * modules, not this module's own constant.
   */
  private static final String RECIPIENT_KEY = "RECIPIENT";

  private static final String RECIPIENT     = "recipient";

  private static final String CREATOR       = "task-creator";

  /**
   * The mail of every task plugin renders the task's description or the
   * comment's rich text, so the context each one renders with must name the
   * receiver of the notification, never its creator.
   */
  public void testTemplateContextNamesTheRecipient() {
    String[] pluginIds = { TaskAssignPlugin.ID, TaskCoworkerPlugin.ID, TaskDueDatePlugin.ID, TaskCompletedPlugin.ID,
        TaskCommentPlugin.ID, TaskMentionPlugin.ID, TaskEditionPlugin.ID };
    List<TemplateContext> renderedContexts = new ArrayList<>();
    Identity creatorIdentity = identity(CREATOR);
    Identity recipientIdentity = identity(RECIPIENT);
    IdentityManager identityManager = mock(IdentityManager.class);
    when(identityManager.getOrCreateIdentity(eq(OrganizationIdentityProvider.NAME), eq(CREATOR), eq(true))).thenReturn(creatorIdentity);
    when(identityManager.getOrCreateIdentity(eq(OrganizationIdentityProvider.NAME), eq(RECIPIENT), eq(true))).thenReturn(recipientIdentity);
    try (MockedStatic<NotificationPluginUtils> notificationPluginUtils = mockStatic(NotificationPluginUtils.class);
        MockedStatic<CommonsUtils> commonsUtils = mockStatic(CommonsUtils.class);
        MockedStatic<LinkProviderUtils> linkProviderUtils = mockStatic(LinkProviderUtils.class);
        MockedStatic<SocialNotificationUtils> socialNotificationUtils = mockStatic(SocialNotificationUtils.class);
        MockedStatic<org.exoplatform.commons.notification.template.TemplateUtils> templateUtils =
                                                                                                mockStatic(org.exoplatform.commons.notification.template.TemplateUtils.class)) {
      notificationPluginUtils.when(() -> NotificationPluginUtils.getLanguage(any())).thenReturn("en");
      commonsUtils.when(() -> CommonsUtils.getService(IdentityManager.class)).thenReturn(identityManager);
      templateUtils.when(() -> org.exoplatform.commons.notification.template.TemplateUtils.processGroovy(any(TemplateContext.class)))
                   .thenAnswer(invocation -> {
                     renderedContexts.add(invocation.getArgument(0));
                     return "body";
                   });

      InitParams initParams = new InitParams();
      ValueParam channelId = new ValueParam();
      channelId.setName(TemplateProvider.CHANNEL_ID_KEY);
      channelId.setValue("MAIL_CHANNEL");
      initParams.addParam(channelId);
      MailTemplateProvider provider = new MailTemplateProvider(initParams, mock(UserService.class));
      for (String pluginId : pluginIds) {
        NotificationInfo notification = NotificationInfo.instance().key(pluginId).setId("1");
        notification.setFrom(CREATOR);
        notification.setTo(RECIPIENT);
        notification.with(NotificationUtils.CREATOR.getKey(), CREATOR);
        notification.with(NotificationUtils.TASK_TITLE, "title");
        notification.with(NotificationUtils.ACTION_NAME.getKey(), "action");
        NotificationContext notificationContext = mock(NotificationContext.class);
        when(notificationContext.getNotificationInfo()).thenReturn(notification);

        renderedContexts.clear();
        provider.getTemplateBuilder().get(PluginKey.key(pluginId)).buildMessage(notificationContext);

        assertEquals(pluginId, 1, renderedContexts.size());
        TemplateContext templateContext = renderedContexts.get(0);
        assertEquals("The template context of " + pluginId + " must name the receiver of the notification",
                     RECIPIENT,
                     templateContext.get(RECIPIENT_KEY));
        assertEquals(pluginId, templateContext.getPluginId());
        assertEquals("en", templateContext.getLanguage());
      }
    }
  }

  public void testGetExcerptPreserveHtmlWithMentions() throws Exception {
    UserService userService = Mockito.mock(UserService.class);
    InitParams initParams = new InitParams();
    MailTemplateProvider provider = new MailTemplateProvider(initParams, userService);

    java.lang.reflect.Method method =
            MailTemplateProvider.class.getDeclaredMethod("getExcerptPreserveHtml", String.class, int.class);
    method.setAccessible(true);

    String htmlComment =
            "Hello <a class=\"mention\" data-user=\"userX\">@userX</a>, " +
                    "this is a <b>test</b> comment for email notification.";

    String excerpt = (String) method.invoke(provider, htmlComment, 18);

    assertNotNull(excerpt);

    assertTrue(excerpt.contains("Hello"));
    assertTrue(excerpt.contains("<a class=\"mention\" data-user=\"userX\">@userX</a>"));

    assertTrue(excerpt.endsWith("..."));
  }

  private static Identity identity(String remoteId) {
    Profile profile = mock(Profile.class);
    when(profile.getFullName()).thenReturn(remoteId + " name");
    when(profile.getProperty(Profile.FIRST_NAME)).thenReturn(remoteId + " first name");
    Identity identity = mock(Identity.class);
    when(identity.getProfile()).thenReturn(profile);
    when(identity.getRemoteId()).thenReturn(remoteId);
    return identity;
  }
}
