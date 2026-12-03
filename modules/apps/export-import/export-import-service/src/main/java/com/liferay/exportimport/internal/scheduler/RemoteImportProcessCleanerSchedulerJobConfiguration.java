/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.exportimport.internal.scheduler;

import com.liferay.exportimport.internal.constants.RemoteInstanceConstants;
import com.liferay.object.constants.ObjectDefinitionConstants;
import com.liferay.object.entry.util.ObjectEntryThreadLocal;
import com.liferay.object.model.ObjectDefinition;
import com.liferay.object.rest.filter.factory.FilterFactory;
import com.liferay.object.service.ObjectDefinitionLocalService;
import com.liferay.object.service.ObjectEntryLocalService;
import com.liferay.petra.function.UnsafeConsumer;
import com.liferay.petra.function.UnsafeRunnable;
import com.liferay.petra.sql.dsl.expression.Predicate;
import com.liferay.petra.string.StringBundler;
import com.liferay.petra.string.StringPool;
import com.liferay.portal.kernel.feature.flag.FeatureFlagManagerUtil;
import com.liferay.portal.kernel.interval.IntervalActionProcessor;
import com.liferay.portal.kernel.log.Log;
import com.liferay.portal.kernel.log.LogFactoryUtil;
import com.liferay.portal.kernel.scheduler.SchedulerJobConfiguration;
import com.liferay.portal.kernel.scheduler.TimeUnit;
import com.liferay.portal.kernel.scheduler.TriggerConfiguration;
import com.liferay.portal.kernel.service.CompanyLocalService;
import com.liferay.portal.kernel.util.FastDateFormatFactoryUtil;
import com.liferay.portal.kernel.util.StringUtil;
import com.liferay.portal.kernel.util.Time;
import com.liferay.portal.kernel.util.TimeZoneUtil;

import java.text.Format;

import java.util.Date;
import java.util.List;

import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

/**
 * @author Adolfo Pérez
 */
@Component(service = SchedulerJobConfiguration.class)
public class RemoteImportProcessCleanerSchedulerJobConfiguration
	implements SchedulerJobConfiguration {

	@Override
	public UnsafeConsumer<Long, Exception>
		getCompanyJobExecutorUnsafeConsumer() {

		return this::_deleteCompletedRemoteImportProcesses;
	}

	@Override
	public UnsafeRunnable<Exception> getJobExecutorUnsafeRunnable() {
		return () -> _companyLocalService.forEachCompanyId(
			this::_deleteCompletedRemoteImportProcesses);
	}

	@Override
	public TriggerConfiguration getTriggerConfiguration() {
		return TriggerConfiguration.createTriggerConfiguration(1, TimeUnit.DAY);
	}

	private void _deleteCompletedRemoteImportProcesses(long companyId)
		throws Exception {

		if (!FeatureFlagManagerUtil.isEnabled(companyId, "LPD-71352")) {
			return;
		}

		ObjectDefinition objectDefinition =
			_objectDefinitionLocalService.
				fetchObjectDefinitionByExternalReferenceCode(
					RemoteInstanceConstants.
						OBJECT_DEFINITION_EXTERNAL_REFERENCE_CODE_REMOTE_IMPORT_PROCESS,
					companyId);

		if (objectDefinition == null) {
			return;
		}

		boolean skipObjectEntryResourcePermission =
			ObjectEntryThreadLocal.isSkipObjectEntryResourcePermission();

		ObjectEntryThreadLocal.setSkipObjectEntryResourcePermission(true);

		try {
			Predicate predicate = _filterFactory.create(
				_getFilterString(), objectDefinition);

			IntervalActionProcessor<Void> intervalActionProcessor =
				new IntervalActionProcessor<>(
					_objectEntryLocalService.getValuesListCount(
						new Long[] {0L}, companyId,
						objectDefinition.getUserId(),
						objectDefinition.getObjectDefinitionId(), predicate,
						false, null));

			intervalActionProcessor.setPerformIntervalActionMethod(
				(start, end) -> {
					List<Long> objectEntryIds =
						_objectEntryLocalService.getPrimaryKeys(
							new Long[] {0L}, companyId,
							objectDefinition.getUserId(),
							objectDefinition.getObjectDefinitionId(), predicate,
							false, null, start, end, null);

					for (long objectEntryId : objectEntryIds) {
						try {
							_objectEntryLocalService.deleteObjectEntry(
								objectEntryId);
						}
						catch (Exception exception) {
							if (_log.isWarnEnabled()) {
								_log.warn(
									"Unable to delete remote import process " +
										objectEntryId,
									exception);
							}

							intervalActionProcessor.incrementStart();
						}
					}

					return null;
				});

			intervalActionProcessor.performIntervalActions();
		}
		finally {
			ObjectEntryThreadLocal.setSkipObjectEntryResourcePermission(
				skipObjectEntryResourcePermission);
		}
	}

	private String _getFilterString() {
		return StringBundler.concat(
			"importStatus in (",
			StringUtil.merge(
				RemoteInstanceConstants.STATUSES_COMPLETED,
				StringPool.COMMA_AND_SPACE),
			") and dateModified lt ",
			_format.format(new Date(System.currentTimeMillis() - Time.DAY)));
	}

	private static final Log _log = LogFactoryUtil.getLog(
		RemoteImportProcessCleanerSchedulerJobConfiguration.class);

	private static final Format _format =
		FastDateFormatFactoryUtil.getSimpleDateFormat(
			"yyyy-MM-dd'T'HH:mm:ss'Z'", TimeZoneUtil.GMT);

	@Reference
	private CompanyLocalService _companyLocalService;

	@Reference(
		target = "(filter.factory.key=" + ObjectDefinitionConstants.STORAGE_TYPE_DEFAULT + ")"
	)
	private FilterFactory<Predicate> _filterFactory;

	@Reference
	private ObjectDefinitionLocalService _objectDefinitionLocalService;

	@Reference
	private ObjectEntryLocalService _objectEntryLocalService;

}