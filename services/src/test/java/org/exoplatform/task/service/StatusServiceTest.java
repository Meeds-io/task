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
package org.exoplatform.task.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.function.ThrowingRunnable;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.container.PortalContainer;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.services.security.Identity;
import org.exoplatform.task.TestDtoUtils;
import org.exoplatform.task.TestUtils;
import org.exoplatform.task.dao.DAOHandler;
import org.exoplatform.task.dao.ProjectHandler;
import org.exoplatform.task.dao.ProjectQuery;
import org.exoplatform.task.dao.StatusHandler;
import org.exoplatform.task.dao.TaskHandler;
import org.exoplatform.task.domain.Project;
import org.exoplatform.task.domain.Status;
import org.exoplatform.task.domain.Task;
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.dto.StatusDto;
import org.exoplatform.task.exception.EntityNotFoundException;
import org.exoplatform.task.exception.NotAllowedOperationOnEntityException;
import org.exoplatform.task.service.impl.StatusServiceImpl;
import org.exoplatform.task.storage.ProjectStorage;
import org.exoplatform.task.storage.StatusStorage;
import org.exoplatform.task.storage.TaskStorage;
import org.exoplatform.task.storage.impl.ProjectStorageImpl;
import org.exoplatform.task.storage.impl.StatusStorageImpl;


@RunWith(MockitoJUnitRunner.Silent.class)
public class StatusServiceTest {

    private static final long OWN_PROJECT_ID   = 1L;

    private static final long OTHER_PROJECT_ID = 2L;

    private final Identity    editor           = new Identity("john");

    MockedStatic<ExoContainerContext> containerContext;

    StatusService statusService;

    StatusStorage statusStorage;

    ProjectStorage projectStorage;

    TaskStorage taskStorage;

    @Mock
    ListenerService listenerService;

    @Mock
    TaskHandler taskHandler;
    @Mock
    StatusHandler statusHandler;
    @Mock
    ProjectHandler projectHandler;
    @Mock
    DAOHandler daoHandler;

    @Captor
    ArgumentCaptor<Status> statusCaptor;

    @Captor
    ArgumentCaptor<Task> taskCaptor;

    @Captor
    ArgumentCaptor<ProjectDto> projectCaptor;

    PortalContainer                 container;

    @Before
    public void setUp() {
        // Make sure the container is started to prevent the ExoTransactional annotation to fail
      container = PortalContainer.getInstance();
      projectStorage = spy(new ProjectStorageImpl(daoHandler));
      taskStorage = container.getComponentInstanceOfType(TaskStorage.class);
        statusStorage = new StatusStorageImpl(daoHandler, taskStorage, projectStorage);
        statusService = new StatusServiceImpl(daoHandler, statusStorage, projectStorage, listenerService);

        containerContext = mockStatic(ExoContainerContext.class);
        containerContext.when(() -> ExoContainerContext.getCurrentContainer()).thenReturn(container);
        containerContext.when(() -> ExoContainerContext.getService(any())).thenAnswer(invocation -> {
          Class<?> clazz = invocation.getArgument(0, Class.class);
          if (clazz.equals(DAOHandler.class)) {
            return daoHandler;
          } else {
            return container.getComponentInstanceOfType(clazz);
          }
        });

        //Mock DAO handler to return Mocked DAO
        when(daoHandler.getTaskHandler()).thenReturn(taskHandler);
        when(daoHandler.getStatusHandler()).thenReturn(statusHandler);
        when(daoHandler.getProjectHandler()).thenReturn(projectHandler);

        //Mock some DAO methods
        when(daoHandler.getStatusHandler().findHighestRankStatusByProject(TestUtils.EXISTING_TASK_ID)).thenReturn(TestUtils.getDefaultStatus());

    }

    @After
    public void tearDown() {
        statusService = null;
        containerContext.close();
        containerContext = null;
    }

    @Test
    public void testCreateDefaultStatusesProject() {
        ProjectDto project = TestDtoUtils.getDefaultProject();
        statusService.createInitialStatuses(project);

        //Default project contains 4 default status so create(status) must be called 4 times
        verify(statusHandler, times(4)).create(any(Status.class));
    }

    @Test
    public void testCreateStatus() {
        ProjectDto project = TestDtoUtils.getDefaultProject();
        Status currStatus = new Status(1L, "oldStatus");
        //project.getStatus().add(currStatus);
        when(statusHandler.findHighestRankStatusByProject(project.getId())).thenReturn(currStatus);

        statusService.createStatus(project, "newStatus");
        //
        verify(statusHandler, times(1)).create(statusCaptor.capture());
        Status result = statusCaptor.getValue();
        int currRank = currStatus.getRank() != null ? currStatus.getRank() : -1;
        assertEquals(currRank + 1, result.getRank().intValue());
        assertEquals("newStatus", result.getName());
        //assertEquals(project, result.getProject());
    }

    @Test
    public void testDeleteLastStatus() throws EntityNotFoundException, NotAllowedOperationOnEntityException, Exception {
        Project project = TestUtils.getDefaultProject();

        Status s1 = TestUtils.getDefaultStatus();
        s1.setProject(project);

        Status s2 = TestUtils.getDefaultStatus();
        s2.setId(2L);
        s2.setProject(project);

        Task t = TestUtils.getDefaultTask();
        t.setStatus(s2);

        Set<String> participator = new HashSet<String>();
        participator.add("Tib");
        ProjectQuery query = new ProjectQuery();
        query.setId(project.getId());
        when(statusHandler.find(s2.getId())).thenReturn(s2);
        when(statusHandler.getStatuses(project.getId())).thenReturn(Arrays.asList(s1, s2)).thenReturn(Arrays.asList(s1));
        doReturn(Set.of(editor.getUserId())).when(projectStorage).getManager(project.getId());

        statusService.removeStatus(s2.getId(), editor);

        verify(statusHandler, times(1)).delete(statusCaptor.capture());
    }

    @Test
    public void theOnlyStatusOfAProjectIsNotDeleted() {
        givenTwoProjects();

        assertThrows(NotAllowedOperationOnEntityException.class,
                     () -> statusService.removeStatus(20L, new Identity("mary")));
        verifyNothingWritten();
    }

    @Test
    public void testUpdateStatus() throws Exception {
        Project project = TestUtils.getDefaultProject();
        Status s1 = TestUtils.getDefaultStatus();
        Status s2 = TestUtils.getDefaultStatus();
        Status s3 = TestUtils.getDefaultStatus();
        s2.setId(2L);
        s2.setName("s3");
        s2.setProject(project);
        s3.setId(2L);
        s3.setName("s3");
        s3.setProject(project);
        List<Status> sts=new ArrayList<>();
        sts.add(s1);
        sts.add(s2);
        when(statusHandler.find(s2.getId())).thenReturn(s2);
        when(statusHandler.getStatuses(project.getId())).thenReturn(sts);
        doReturn(Set.of(editor.getUserId())).when(projectStorage).getManager(project.getId());
        try {
            statusService.updateStatus(s2.getId(), s1.getName(), editor);
            Assert.fail("should raise exception for duplicating name");
        } catch (NotAllowedOperationOnEntityException ex) {
        }
        when(daoHandler.getStatusHandler().update(s2)).thenReturn(s2);
        statusService.updateStatus(s2.getId(), "s3", editor);
        verify(statusHandler, times(1)).update(statusCaptor.capture());
        assertEquals(s2.getId(), statusCaptor.getValue().getId());
        assertEquals("s3", statusCaptor.getValue().getName());
    }

    @Test
    public void statusesAreAddedByAUserWhoCanEditTheProject() throws Exception {
        givenTwoProjects();

        statusService.addStatuses(Arrays.asList(entry(10L, "ToDo", 0, OWN_PROJECT_ID),
                                                entry(null, "Review", 1, OWN_PROJECT_ID),
                                                entry(11L, "Done", 2, OWN_PROJECT_ID)),
                                  editor);

        verify(statusHandler).create(statusCaptor.capture());
        assertStatus(statusCaptor.getValue(), "Review", 1, OWN_PROJECT_ID);
        verify(statusHandler).update(statusCaptor.capture());
        assertStatus(statusCaptor.getValue(), "Done", 2, OWN_PROJECT_ID);
        assertEquals(11L, statusCaptor.getValue().getId());
    }

    @Test
    public void statusesAreMovedByAUserWhoCanEditTheProject() throws Exception {
        givenTwoProjects();

        statusService.moveStatuses(Arrays.asList(entry(11L, "Done", 0, OWN_PROJECT_ID),
                                                 entry(10L, "ToDo", 1, OWN_PROJECT_ID)),
                                   editor);

        verify(statusHandler, times(2)).update(statusCaptor.capture());
        assertStatus(statusCaptor.getAllValues().get(0), "Done", 0, OWN_PROJECT_ID);
        assertStatus(statusCaptor.getAllValues().get(1), "ToDo", 1, OWN_PROJECT_ID);
    }

    @Test
    public void onlyTheNameAndTheRankOfAnExistingStatusAreWritten() throws Exception {
        givenTwoProjects();

        statusService.moveStatuses(Arrays.asList(entry(10L, "ToDo", 0, OWN_PROJECT_ID),
                                                 entry(11L, "Closed", 2, OTHER_PROJECT_ID)),
                                   editor);

        verify(statusHandler).update(statusCaptor.capture());
        assertStatus(statusCaptor.getValue(), "Closed", 2, OWN_PROJECT_ID);
    }

    @Test
    public void statusesOfAProjectAreNotWrittenWithoutTheRightToEditIt() {
        givenTwoProjects();
        List<StatusDto> entries = Arrays.asList(entry(20L, "Backlog", 1, OTHER_PROJECT_ID),
                                                entry(null, "Review", 0, OTHER_PROJECT_ID));

        assertThrows(IllegalAccessException.class, () -> statusService.addStatuses(entries, editor));
        assertThrows(IllegalAccessException.class, () -> statusService.moveStatuses(entries, editor));
        assertThrows(IllegalAccessException.class, () -> statusService.updateStatus(20L, "Closed", editor));
        assertThrows(IllegalAccessException.class, () -> statusService.createStatus(OTHER_PROJECT_ID, "Review", editor));
        assertThrows(IllegalAccessException.class, () -> statusService.removeStatus(20L, editor));
        verifyNothingWritten();
    }

    @Test
    public void aListOfStatusesHoldsTheStatusesOfOneProject() {
        givenTwoProjects();
        List<StatusDto> entries = Arrays.asList(entry(10L, "ToDo", 1, OWN_PROJECT_ID),
                                                entry(20L, "Backlog", 0, OWN_PROJECT_ID));

        assertInvalid("task.status.list.severalProjects", () -> statusService.moveStatuses(entries, editor));
        assertInvalid("task.status.list.severalProjects", () -> statusService.addStatuses(entries, editor));
        verifyNothingWritten();
    }

    @Test
    public void aListWithAMissingStatusWritesNothing() {
        givenTwoProjects();
        List<StatusDto> entries = Arrays.asList(entry(10L, "ToDo", 1, OWN_PROJECT_ID),
                                                entry(99L, "Gone", 0, OWN_PROJECT_ID));

        assertThrows(ObjectNotFoundException.class, () -> statusService.moveStatuses(entries, editor));
        assertThrows(ObjectNotFoundException.class, () -> statusService.addStatuses(entries, editor));
        verifyNothingWritten();
    }

    @Test
    public void anInvalidListWritesNothing() {
        givenTwoProjects();
        StatusDto moved = entry(10L, "ToDo", 1, OWN_PROJECT_ID);
        StatusDto withoutName = entry(null, " ", 0, OWN_PROJECT_ID);
        StatusDto withoutRank = entry(null, "Review", null, OWN_PROJECT_ID);
        StatusDto newStatus = entry(null, "Review", 0, OWN_PROJECT_ID);
        StatusDto withoutProject = new StatusDto();

        String mandatory = "task.status.list.mandatory";
        String incomplete = "task.status.nameAndRank.mandatory";

        assertInvalid(incomplete, () -> statusService.addStatuses(Arrays.asList(moved, withoutName), editor));
        assertInvalid(incomplete, () -> statusService.addStatuses(Arrays.asList(moved, withoutRank), editor));
        assertInvalid("task.status.list.newNotAllowed",
                      () -> statusService.moveStatuses(Arrays.asList(moved, newStatus), editor));
        assertInvalid(mandatory, () -> statusService.moveStatuses(Arrays.asList(moved, null), editor));
        assertInvalid(mandatory, () -> statusService.moveStatuses(Arrays.asList(withoutProject, moved), editor));
        assertInvalid(mandatory, () -> statusService.moveStatuses(new ArrayList<>(), editor));
        assertInvalid(mandatory, () -> statusService.addStatuses(null, editor));
        verifyNothingWritten();
    }

    @Test
    public void aMissingProjectOrStatusIsNotFound() {
        givenTwoProjects();

        assertThrows(ObjectNotFoundException.class, () -> statusService.createStatus(99L, "Review", editor));
        assertThrows(ObjectNotFoundException.class,
                     () -> statusService.addStatuses(Arrays.asList(entry(null, "Review", 0, 99L)), editor));
        assertThrows(ObjectNotFoundException.class, () -> statusService.updateStatus(99L, "Closed", editor));
        assertThrows(ObjectNotFoundException.class, () -> statusService.removeStatus(99L, editor));
        assertThrows(ObjectNotFoundException.class, () -> statusService.getStatus(99L, editor));
        verifyNothingWritten();
    }

    @Test
    public void aStatusIsRenamedByAUserWhoCanEditItsProject() throws Exception {
        givenTwoProjects();

        statusService.updateStatus(11L, "Closed", editor);

        verify(statusHandler).update(statusCaptor.capture());
        assertStatus(statusCaptor.getValue(), "Closed", 1, OWN_PROJECT_ID);
        assertEquals(11L, statusCaptor.getValue().getId());
    }

    @Test
    public void aStatusIsCreatedByAUserWhoCanEditTheProject() throws Exception {
        givenTwoProjects();

        statusService.createStatus(OWN_PROJECT_ID, "Review", editor);

        verify(statusHandler).create(statusCaptor.capture());
        assertEquals("Review", statusCaptor.getValue().getName());
        assertEquals(OWN_PROJECT_ID, statusCaptor.getValue().getProject().getId());
    }

    @Test
    public void statusesOfASubProjectAskTheRightToEditItsParentToo() {
        Project parent = givenProject(3L, "mary");
        Project subProject = givenProject(4L, editor.getUserId());
        subProject.setParent(parent);
        givenStatus(40L, "ToDo", 0, subProject);

        assertThrows(IllegalAccessException.class, () -> statusService.createStatus(4L, "Review", editor));
        assertThrows(IllegalAccessException.class, () -> statusService.updateStatus(40L, "Closed", editor));
        assertThrows(IllegalAccessException.class,
                     () -> statusService.addStatuses(Arrays.asList(entry(null, "Review", 1, 4L)), editor));
        assertThrows(IllegalAccessException.class,
                     () -> statusService.moveStatuses(Arrays.asList(entry(40L, "ToDo", 1, 4L)), editor));
        verifyNothingWritten();
    }

    @Test
    public void aStatusOfASubProjectIsDeletedByAUserWhoCanEditItButNotItsParent() throws Exception {
        Project parent = givenProject(3L, "mary");
        Project subProject = givenProject(4L, editor.getUserId());
        subProject.setParent(parent);
        givenStatus(40L, "ToDo", 0, subProject);
        givenStatus(41L, "Done", 1, subProject);
        List<Status> columns = Arrays.asList(statusHandler.find(40L), statusHandler.find(41L));
        when(statusHandler.getStatuses(4L)).thenReturn(columns);

        statusService.removeStatus(41L, editor);

        verify(statusHandler).delete(statusCaptor.capture());
        assertEquals(41L, statusCaptor.getValue().getId());
    }

    @Test
    public void theDeletionOfAStatusIsBroadcastOnceItIsDone() throws Exception {
        givenTwoProjects();
        List<Status> columns = Arrays.asList(statusHandler.find(10L), statusHandler.find(11L));
        when(statusHandler.getStatuses(OWN_PROJECT_ID)).thenReturn(columns);

        statusService.removeStatus(11L, editor);

        InOrder deletionThenEvent = inOrder(statusHandler, listenerService);
        deletionThenEvent.verify(statusHandler).delete(any(Status.class));
        deletionThenEvent.verify(listenerService)
                         .broadcast(eq("exo.project.projectModified"), isNull(), projectCaptor.capture());
        assertEquals(OWN_PROJECT_ID, projectCaptor.getValue().getId());
    }

    @Test
    public void theNameOfAMovedStatusIsTrimmed() throws Exception {
        givenTwoProjects();

        statusService.moveStatuses(Arrays.asList(entry(11L, " Closed ", 0, OWN_PROJECT_ID)), editor);

        verify(statusHandler).update(statusCaptor.capture());
        assertStatus(statusCaptor.getValue(), "Closed", 0, OWN_PROJECT_ID);
    }

    @Test
    public void aNameAnotherStatusCarriesIsRefusedWhateverItsCase() {
        givenTwoProjects();
        givenColumnsOfTheOwnProject(10L, 11L);

        assertThrows(NotAllowedOperationOnEntityException.class, () -> statusService.updateStatus(11L, "TODO", editor));
        assertThrows(NotAllowedOperationOnEntityException.class,
                     () -> statusService.moveStatuses(Arrays.asList(entry(11L, "todo ", 0, OWN_PROJECT_ID)), editor));
        verifyNothingWritten();
    }

    @Test
    public void aStatusIsRenamedToItsOwnNameInAnotherCase() throws Exception {
        givenTwoProjects();
        givenColumnsOfTheOwnProject(10L, 11L);

        statusService.updateStatus(11L, "DONE", editor);

        verify(statusHandler).update(statusCaptor.capture());
        assertStatus(statusCaptor.getValue(), "DONE", 1, OWN_PROJECT_ID);
    }

    @Test
    public void statusesWhoseNamesDifferByTheirCaseAreStillMoved() throws Exception {
        givenTwoProjects();
        Project own = statusHandler.find(10L).getProject();
        givenStatus(12L, "todo", 2, own);
        givenColumnsOfTheOwnProject(10L, 11L, 12L);

        statusService.moveStatuses(Arrays.asList(entry(10L, "ToDo", 2, OWN_PROJECT_ID),
                                                 entry(12L, "todo", 0, OWN_PROJECT_ID)),
                                   editor);

        verify(statusHandler, times(2)).update(statusCaptor.capture());
        assertStatus(statusCaptor.getAllValues().get(0), "ToDo", 2, OWN_PROJECT_ID);
        assertStatus(statusCaptor.getAllValues().get(1), "todo", 0, OWN_PROJECT_ID);
        // The exact name of the other one is still refused
        assertThrows(NotAllowedOperationOnEntityException.class, () -> statusService.updateStatus(12L, "ToDo", editor));
    }

    @Test
    public void aStatusIsReadByAUserWhoCanViewItsProject() throws Exception {
        givenTwoProjects();
        Identity participant = new Identity("paul");
        doReturn(Set.of(participant.getUserId())).when(projectStorage).getParticipator(OWN_PROJECT_ID);

        assertEquals("ToDo", statusService.getStatus(10L, participant).getName());
        assertEquals("ToDo", statusService.getStatus(10L, editor).getName());
        assertThrows(ObjectNotFoundException.class, () -> statusService.getStatus(20L, participant));
    }

    @Test
    public void statusesOfASubProjectAreChangedByAUserWhoCanEditItAndItsParent() throws Exception {
        Project parent = givenProject(3L, editor.getUserId());
        Project subProject = givenProject(4L, editor.getUserId());
        subProject.setParent(parent);
        givenStatus(40L, "ToDo", 0, subProject);
        when(statusHandler.update(any(Status.class))).thenAnswer(returnsFirstArg());

        statusService.addStatuses(Arrays.asList(entry(40L, "ToDo", 1, 4L), entry(null, "Review", 0, 4L)), editor);
        statusService.moveStatuses(Arrays.asList(entry(40L, "ToDo", 2, 4L)), editor);
        statusService.updateStatus(40L, "Closed", editor);

        verify(statusHandler).create(statusCaptor.capture());
        assertStatus(statusCaptor.getValue(), "Review", 0, 4L);
        verify(statusHandler, times(3)).update(statusCaptor.capture());
        assertEquals("Closed", statusCaptor.getValue().getName());
    }

    @Test
    public void aStatusIsNotReadWithoutAUser() {
        givenTwoProjects();

        assertThrows(ObjectNotFoundException.class, () -> statusService.getStatus(10L, null));
    }

    @Test
    public void statusesAreNotWrittenWithoutAUser() {
        givenTwoProjects();
        List<StatusDto> entries = Arrays.asList(entry(10L, "ToDo", 1, OWN_PROJECT_ID));

        assertThrows(IllegalAccessException.class, () -> statusService.addStatuses(entries, null));
        assertThrows(IllegalAccessException.class, () -> statusService.moveStatuses(entries, null));
        assertThrows(IllegalAccessException.class, () -> statusService.updateStatus(10L, "Closed", null));
        assertThrows(IllegalAccessException.class, () -> statusService.createStatus(OWN_PROJECT_ID, "Review", null));
        assertThrows(IllegalAccessException.class, () -> statusService.removeStatus(10L, null));
        verifyNothingWritten();
    }

    @Test
    @SuppressWarnings("removal")
    public void theDeprecatedUpdateOfAStatusWritesItsNameAndRankOnly() throws Exception {
        givenTwoProjects();

        statusService.updateStatus(entry(10L, "Closed", 3, OTHER_PROJECT_ID));

        verify(statusHandler).update(statusCaptor.capture());
        assertStatus(statusCaptor.getValue(), "Closed", 3, OWN_PROJECT_ID);
        assertEquals(10L, statusCaptor.getValue().getId());
        assertThrows(EntityNotFoundException.class,
                     () -> statusService.updateStatus(entry(99L, "Closed", 3, OWN_PROJECT_ID)));
        assertThrows(IllegalArgumentException.class,
                     () -> statusService.updateStatus(entry(10L, " ", 3, OWN_PROJECT_ID)));
    }

    @Test
    @SuppressWarnings("removal")
    public void theDeprecatedWritesTakeNoUser() throws Exception {
        givenTwoProjects();
        Status toDo = statusHandler.find(10L);
        Status done = statusHandler.find(11L);
        when(statusHandler.getStatuses(OWN_PROJECT_ID)).thenReturn(Arrays.asList(toDo, done));
        ProjectDto own = entry(null, "Review", 2, OWN_PROJECT_ID).getProject();

        statusService.createStatus(own, "Review", 2);
        statusService.updateStatus(11L, "Closed");
        statusService.removeStatus(11L);

        verify(statusHandler).create(statusCaptor.capture());
        assertStatus(statusCaptor.getValue(), "Review", 2, OWN_PROJECT_ID);
        verify(statusHandler).update(statusCaptor.capture());
        assertEquals("Closed", statusCaptor.getValue().getName());
        verify(statusHandler).delete(statusCaptor.capture());
        assertEquals(11L, statusCaptor.getValue().getId());
    }

    /** john manages the first project, mary the second one. */
    private void givenTwoProjects() {
        Project own = givenProject(OWN_PROJECT_ID, editor.getUserId());
        Project other = givenProject(OTHER_PROJECT_ID, "mary");
        givenStatus(10L, "ToDo", 0, own);
        givenStatus(11L, "Done", 1, own);
        givenStatus(20L, "Backlog", 0, other);
        when(statusHandler.update(any(Status.class))).thenAnswer(returnsFirstArg());
    }

    private Project givenProject(long id, String manager) {
        Project project = new Project();
        project.setId(id);
        when(projectHandler.find(id)).thenReturn(project);
        doReturn(Set.of(manager)).when(projectStorage).getManager(id);
        return project;
    }

    private void givenStatus(long id, String name, int rank, Project project) {
        when(statusHandler.find(id)).thenReturn(new Status(id, name, rank, project));
    }

    private void givenColumnsOfTheOwnProject(long... ids) {
        List<Status> columns = Arrays.stream(ids).mapToObj(statusHandler::find).toList();
        when(statusHandler.getStatuses(OWN_PROJECT_ID)).thenReturn(columns);
    }

    private StatusDto entry(Long id, String name, Integer rank, long projectId) {
        ProjectDto project = new ProjectDto();
        project.setId(projectId);
        StatusDto status = new StatusDto();
        status.setId(id);
        status.setName(name);
        status.setRank(rank);
        status.setProject(project);
        return status;
    }

    private void assertStatus(Status status, String name, int rank, long projectId) {
        assertEquals(name, status.getName());
        assertEquals(Integer.valueOf(rank), status.getRank());
        assertEquals(projectId, status.getProject().getId());
    }

    private static void assertInvalid(String messageCode, ThrowingRunnable write) {
        assertEquals(messageCode, assertThrows(IllegalArgumentException.class, write).getMessage());
    }

    private void verifyNothingWritten() {
        verify(statusHandler, never()).create(any(Status.class));
        verify(statusHandler, never()).update(any(Status.class));
        verify(statusHandler, never()).updateAll(any());
        verify(statusHandler, never()).delete(any(Status.class));
    }

}
