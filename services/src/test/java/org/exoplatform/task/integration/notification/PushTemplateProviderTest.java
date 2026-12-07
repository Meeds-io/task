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

import junit.framework.TestCase;
import org.exoplatform.commons.api.notification.NotificationContext;
import org.exoplatform.commons.api.notification.channel.template.AbstractTemplateBuilder;
import org.exoplatform.commons.api.notification.channel.template.TemplateProvider;
import org.exoplatform.commons.api.notification.model.MessageInfo;
import org.exoplatform.commons.api.notification.model.NotificationInfo;
import org.exoplatform.commons.api.notification.model.PluginKey;
import org.exoplatform.commons.api.notification.plugin.NotificationPluginUtils;
import org.exoplatform.commons.api.notification.service.template.TemplateContext;
import org.exoplatform.commons.notification.impl.NotificationContextImpl;
import org.exoplatform.commons.notification.template.TemplateUtils;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.commons.utils.TimeConvertUtils;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.container.xml.ValueParam;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.notification.LinkProviderUtils;
import org.exoplatform.task.service.UserService;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PushTemplateProviderTest extends TestCase {

  private static final Log LOG = ExoLogger.getLogger(PushTemplateProviderTest.class);

  /**
   * The key the content transformer of social reads the recipient from. It is
   * spelled out here on purpose: the test pins the contract between the two
   * modules, not this module's own constant.
   */
  private static final String RECIPIENT_KEY = "RECIPIENT";

  private static final String RECIPIENT     = "recipient";

  private static final String CREATOR       = "task-creator";

  private static final String LANGUAGE      = "fr";
  
  public void testMakeMessage() {
    NotificationInfo notificationInfo1 = createNotification();

    assertNotNull(notificationInfo1);

    InitParams initParams = new InitParams();
    ValueParam channel = new ValueParam();
    channel.setValue("push.channel");
    channel.setName("channel-id");
    initParams.addParam(channel);
    NotificationContext context = NotificationContextImpl.cloneInstance();
    Map<String, String> ownerParameter = new HashMap<>();

    PushTemplateProvider pushTemplateProvider = new PushTemplateProvider(initParams);
    notificationInfo1.setTo("root");
    notificationInfo1.setId(TaskMentionPlugin.ID);
    notificationInfo1.key(TaskMentionPlugin.ID);
    ownerParameter.put(NotificationUtils.TASK_CREATOR, "user1");
    ownerParameter.put(NotificationUtils.TASK_ASSIGNEE, "user2");
    ownerParameter.put(NotificationUtils.ADDED_COWORKER, "user3");
    ownerParameter.put(NotificationUtils.MENTIONED_USERS, "user4");
    notificationInfo1.setOwnerParameter(ownerParameter);
    context.setNotificationInfo(notificationInfo1);
    AbstractTemplateBuilder builder = pushTemplateProvider.getTemplateBuilder().get(PluginKey.key(TaskMentionPlugin.ID));
    try {
      MessageInfo message = builder.buildMessage(context);
    } catch (StackOverflowError e) {
      LOG.error("Error when building message",e);
      fail("StackOverflowError when building notification message");
    }


  }

  /**
   * The push of every task plugin renders its context through the same two
   * builders, so the context each one renders with must name the receiver of
   * the notification, never its creator.
   */
  public void testTemplateContextNamesTheRecipient() {
    String[] pluginIds = { TaskAssignPlugin.ID, TaskCoworkerPlugin.ID, TaskDueDatePlugin.ID, TaskCompletedPlugin.ID,
        TaskCommentPlugin.ID, TaskMentionPlugin.ID, TaskEditionPlugin.ID };
    List<TemplateContext> renderedContexts = new ArrayList<>();
    Identity creatorIdentity = identity(CREATOR);
    IdentityManager identityManager = mock(IdentityManager.class);
    when(identityManager.getOrCreateIdentity(eq(OrganizationIdentityProvider.NAME), eq(CREATOR), eq(true))).thenReturn(creatorIdentity);
    try (MockedStatic<NotificationPluginUtils> notificationPluginUtils = mockStatic(NotificationPluginUtils.class);
        MockedStatic<CommonsUtils> commonsUtils = mockStatic(CommonsUtils.class);
        MockedStatic<LinkProviderUtils> linkProviderUtils = mockStatic(LinkProviderUtils.class);
        MockedStatic<TimeConvertUtils> timeConvertUtils = mockStatic(TimeConvertUtils.class);
        MockedStatic<TemplateUtils> templateUtils = mockStatic(TemplateUtils.class)) {
      notificationPluginUtils.when(() -> NotificationPluginUtils.getLanguage(any())).thenReturn(LANGUAGE);
      commonsUtils.when(() -> CommonsUtils.getService(IdentityManager.class)).thenReturn(identityManager);
      commonsUtils.when(() -> CommonsUtils.getService(UserService.class)).thenReturn(mock(UserService.class));
      templateUtils.when(() -> TemplateUtils.processGroovy(any(TemplateContext.class))).thenAnswer(invocation -> {
        renderedContexts.add(invocation.getArgument(0));
        return "body";
      });

      InitParams initParams = new InitParams();
      ValueParam channel = new ValueParam();
      channel.setName(TemplateProvider.CHANNEL_ID_KEY);
      channel.setValue("push.channel");
      initParams.addParam(channel);
      PushTemplateProvider provider = new PushTemplateProvider(initParams);
      for (String pluginId : pluginIds) {
        NotificationInfo notification = NotificationInfo.instance().key(pluginId).setId("1");
        notification.setFrom(CREATOR);
        notification.setTo(RECIPIENT);
        notification.with(NotificationUtils.CREATOR.getKey(), CREATOR);
        notification.with(NotificationUtils.PROJECT_NAME, "project");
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
        assertEquals(LANGUAGE, templateContext.getLanguage());
      }
    }
  }

  private static Identity identity(String remoteId) {
    Profile profile = mock(Profile.class);
    when(profile.getFullName()).thenReturn(remoteId + " name");
    Identity identity = mock(Identity.class);
    when(identity.getProfile()).thenReturn(profile);
    when(identity.getRemoteId()).thenReturn(remoteId);
    return identity;
  }

  private NotificationInfo createNotification() {
    try {
      return NotificationInfo.instance();
    } catch (Exception e) {
      LOG.error("Error getting notification", e);
      fail("Error getting notification instance: " + e.getMessage());
    }
    return null;
  }
}
