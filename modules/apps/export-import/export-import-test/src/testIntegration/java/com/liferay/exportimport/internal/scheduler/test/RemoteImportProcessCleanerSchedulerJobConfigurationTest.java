/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.exportimport.internal.scheduler.test;

import com.liferay.arquillian.extension.junit.bridge.junit.Arquillian;
import com.liferay.counter.kernel.service.CounterLocalService;
import com.liferay.exportimport.kernel.background.task.BackgroundTaskExecutorNames;
import com.liferay.object.model.ObjectDefinition;
import com.liferay.object.model.ObjectEntry;
import com.liferay.object.service.ObjectDefinitionLocalService;
import com.liferay.object.service.ObjectEntryLocalService;
import com.liferay.petra.function.UnsafeConsumer;
import com.liferay.portal.background.task.model.BackgroundTask;
import com.liferay.portal.background.task.service.BackgroundTaskLocalService;
import com.liferay.portal.kernel.backgroundtask.constants.BackgroundTaskConstants;
import com.liferay.portal.kernel.model.Group;
import com.liferay.portal.kernel.model.GroupConstants;
import com.liferay.portal.kernel.scheduler.SchedulerJobConfiguration;
import com.liferay.portal.kernel.service.GroupLocalService;
import com.liferay.portal.kernel.service.ServiceContext;
import com.liferay.portal.kernel.test.rule.AggregateTestRule;
import com.liferay.portal.kernel.test.rule.SynchronousDestinationTestRule;
import com.liferay.portal.kernel.test.util.RandomTestUtil;
import com.liferay.portal.kernel.test.util.ServiceContextTestUtil;
import com.liferay.portal.kernel.test.util.TestPropsValues;
import com.liferay.portal.kernel.util.HashMapBuilder;
import com.liferay.portal.kernel.util.Time;
import com.liferay.portal.test.rule.FeatureFlag;
import com.liferay.portal.test.rule.Inject;
import com.liferay.portal.test.rule.LiferayIntegrationTestRule;
import com.liferay.portal.test.rule.PermissionCheckerMethodTestRule;

import java.io.Serializable;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * @author Adolfo Pérez
 */
@FeatureFlag("LPD-71352")
@RunWith(Arquillian.class)
public class RemoteImportProcessCleanerSchedulerJobConfigurationTest {

	@ClassRule
	@Rule
	public static final AggregateTestRule aggregateTestRule =
		new AggregateTestRule(
			new LiferayIntegrationTestRule(),
			PermissionCheckerMethodTestRule.INSTANCE,
			SynchronousDestinationTestRule.INSTANCE);

	@Before
	public void setUp() throws Exception {
		Group group = _groupLocalService.getGroup(
			TestPropsValues.getCompanyId(), GroupConstants.CONTROL_PANEL);

		_backgroundTask = _backgroundTaskLocalService.createBackgroundTask(
			_counterLocalService.increment());

		_backgroundTask.setGroupId(group.getGroupId());
		_backgroundTask.setCompanyId(TestPropsValues.getCompanyId());
		_backgroundTask.setUserId(TestPropsValues.getUserId());
		_backgroundTask.setName(RandomTestUtil.randomString());
		_backgroundTask.setTaskExecutorClassName(
			BackgroundTaskExecutorNames.LAYOUT_EXPORT_BACKGROUND_TASK_EXECUTOR);
		_backgroundTask.setTaskContextMap(new HashMap<>());
		_backgroundTask.setCompleted(true);
		_backgroundTask.setStatus(BackgroundTaskConstants.STATUS_SUCCESSFUL);

		_backgroundTask = _backgroundTaskLocalService.updateBackgroundTask(
			_backgroundTask);

		ObjectDefinition objectDefinition =
			_objectDefinitionLocalService.getObjectDefinition(
				TestPropsValues.getCompanyId(), "RemoteInstance");

		_remoteInstanceObjectEntry = _objectEntryLocalService.addObjectEntry(
			0, TestPropsValues.getUserId(),
			objectDefinition.getObjectDefinitionId(), 0, null,
			HashMapBuilder.<String, Serializable>put(
				"clientId", RandomTestUtil.randomString()
			).put(
				"clientSecret", RandomTestUtil.randomString()
			).put(
				"hostname", RandomTestUtil.randomString()
			).put(
				"name", RandomTestUtil.randomString()
			).build(),
			ServiceContextTestUtil.getServiceContext());
	}

	@After
	public void tearDown() throws Exception {
		for (long objectEntryId : _remoteImportProcessObjectEntryIds) {
			ObjectEntry objectEntry = _objectEntryLocalService.fetchObjectEntry(
				objectEntryId);

			if (objectEntry == null) {
				continue;
			}

			_objectEntryLocalService.deleteObjectEntry(objectEntry);
		}

		_objectEntryLocalService.deleteObjectEntry(_remoteInstanceObjectEntry);

		for (BackgroundTask backgroundTask :
				_backgroundTaskLocalService.getBackgroundTasks(
					_backgroundTask.getGroupId(),
					"com.liferay.exportimport.internal.background.task." +
						"RemoteImportBackgroundTaskExecutor")) {

			_backgroundTaskLocalService.deleteBackgroundTask(backgroundTask);
		}

		_backgroundTaskLocalService.deleteBackgroundTask(_backgroundTask);
	}

	@Test
	public void testGetCompanyJobExecutorUnsafeConsumer() throws Exception {
		ObjectEntry completedObjectEntry = _addRemoteImportProcessObjectEntry(
			BackgroundTaskConstants.STATUS_SUCCESSFUL,
			new Date(System.currentTimeMillis() - (2 * Time.DAY)));
		ObjectEntry inProgressObjectEntry = _addRemoteImportProcessObjectEntry(
			BackgroundTaskConstants.STATUS_IN_PROGRESS,
			new Date(System.currentTimeMillis() - (2 * Time.DAY)));
		ObjectEntry recentlyCompletedObjectEntry =
			_addRemoteImportProcessObjectEntry(
				BackgroundTaskConstants.STATUS_FAILED, new Date());

		UnsafeConsumer<Long, Exception> unsafeConsumer =
			_schedulerJobConfiguration.getCompanyJobExecutorUnsafeConsumer();

		unsafeConsumer.accept(TestPropsValues.getCompanyId());

		Assert.assertNull(
			_objectEntryLocalService.fetchObjectEntry(
				completedObjectEntry.getObjectEntryId()));
		Assert.assertNotNull(
			_objectEntryLocalService.fetchObjectEntry(
				inProgressObjectEntry.getObjectEntryId()));
		Assert.assertNotNull(
			_objectEntryLocalService.fetchObjectEntry(
				recentlyCompletedObjectEntry.getObjectEntryId()));
	}

	private ObjectEntry _addRemoteImportProcessObjectEntry(
			int importStatus, Date modifiedDate)
		throws Exception {

		ObjectDefinition objectDefinition =
			_objectDefinitionLocalService.getObjectDefinition(
				TestPropsValues.getCompanyId(), "RemoteImportProcess");

		ObjectEntry objectEntry = _objectEntryLocalService.addObjectEntry(
			0, TestPropsValues.getUserId(),
			objectDefinition.getObjectDefinitionId(), 0, null,
			HashMapBuilder.<String, Serializable>put(
				"exportProcessId", _backgroundTask.getBackgroundTaskId()
			).put(
				"r_remoteInstanceToRemoteImportProcesses_c_remoteInstanceId",
				_remoteInstanceObjectEntry.getObjectEntryId()
			).build(),
			ServiceContextTestUtil.getServiceContext());

		_remoteImportProcessObjectEntryIds.add(objectEntry.getObjectEntryId());

		ServiceContext serviceContext =
			ServiceContextTestUtil.getServiceContext();

		serviceContext.setModifiedDate(modifiedDate);

		return _objectEntryLocalService.partialUpdateObjectEntry(
			TestPropsValues.getUserId(), objectEntry.getObjectEntryId(), 0,
			HashMapBuilder.<String, Serializable>put(
				"importStatus", importStatus
			).build(),
			serviceContext);
	}

	private BackgroundTask _backgroundTask;

	@Inject
	private BackgroundTaskLocalService _backgroundTaskLocalService;

	@Inject
	private CounterLocalService _counterLocalService;

	@Inject
	private GroupLocalService _groupLocalService;

	@Inject
	private ObjectDefinitionLocalService _objectDefinitionLocalService;

	@Inject
	private ObjectEntryLocalService _objectEntryLocalService;

	private final List<Long> _remoteImportProcessObjectEntryIds =
		new ArrayList<>();
	private ObjectEntry _remoteInstanceObjectEntry;

	@Inject(
		filter = "component.name=com.liferay.exportimport.internal.scheduler.RemoteImportProcessCleanerSchedulerJobConfiguration"
	)
	private SchedulerJobConfiguration _schedulerJobConfiguration;

}