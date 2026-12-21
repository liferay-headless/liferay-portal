/**
 * SPDX-FileCopyrightText: (c) 2000 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.batch.engine.service.impl;

import com.liferay.batch.engine.BatchEngineTaskItemDelegate;
import com.liferay.batch.engine.configuration.BatchEngineTaskConfiguration;
import com.liferay.batch.engine.internal.util.PendingBatchEngineImportTaskUtil;
import com.liferay.batch.engine.model.BatchEngineImportTask;
import com.liferay.batch.engine.service.base.BatchEngineImportTaskServiceBaseImpl;
import com.liferay.batch.engine.thread.local.BatchEngineThreadLocal;
import com.liferay.petra.function.UnsafeSupplier;
import com.liferay.petra.function.transform.TransformUtil;
import com.liferay.portal.aop.AopService;
import com.liferay.portal.configuration.module.configuration.ConfigurationProvider;
import com.liferay.portal.kernel.change.tracking.CTAware;
import com.liferay.portal.kernel.dao.orm.QueryUtil;
import com.liferay.portal.kernel.exception.PortalException;
import com.liferay.portal.kernel.security.auth.PrincipalException;
import com.liferay.portal.kernel.security.permission.PermissionChecker;
import com.liferay.portal.kernel.transaction.TransactionCallbackUtil;
import com.liferay.portal.kernel.util.OrderByComparator;

import java.io.InputStream;
import java.io.Serializable;

import java.util.List;
import java.util.Map;

import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

/**
 * @author Shuyang Zhou
 */
@Component(
	property = {
		"json.web.service.context.name=batchengine",
		"json.web.service.context.path=BatchEngineImportTask"
	},
	service = AopService.class
)
@CTAware
public class BatchEngineImportTaskServiceImpl
	extends BatchEngineImportTaskServiceBaseImpl {

	@Override
	public BatchEngineImportTask addBatchEngineImportTask(
			String externalReferenceCode, long companyId, long userId,
			long batchSize, String callbackURL, String className,
			byte[] content, String contentType, String executeStatus,
			Map<String, String> fieldNameMappingMap, int importStrategy,
			String operation, Map<String, Serializable> parameters,
			String taskItemDelegateName)
		throws PortalException {

		_checkPermission(companyId, userId);

		return _addBatchEngineImportTask(
			() -> batchEngineImportTaskLocalService.addBatchEngineImportTask(
				externalReferenceCode, companyId, userId, batchSize,
				callbackURL, className, content, contentType, executeStatus,
				fieldNameMappingMap, importStrategy, operation, parameters,
				taskItemDelegateName),
			userId);
	}

	@Override
	public BatchEngineImportTask addBatchEngineImportTask(
			String externalReferenceCode, long companyId, long userId,
			long batchSize, String callbackURL, String className,
			byte[] content, String contentType, String executeStatus,
			Map<String, String> fieldNameMappingMap, int importStrategy,
			String operation, Map<String, Serializable> parameters,
			String taskItemDelegateName,
			BatchEngineTaskItemDelegate<?> batchEngineTaskItemDelegate)
		throws PortalException {

		_checkPermission(companyId, userId);

		return _addBatchEngineImportTask(
			() -> batchEngineImportTaskLocalService.addBatchEngineImportTask(
				externalReferenceCode, companyId, userId, batchSize,
				callbackURL, className, content, contentType, executeStatus,
				fieldNameMappingMap, importStrategy, operation, parameters,
				taskItemDelegateName, batchEngineTaskItemDelegate),
			userId);
	}

	@Override
	public BatchEngineImportTask getBatchEngineImportTask(
			long batchEngineImportTaskId)
		throws PortalException {

		BatchEngineImportTask batchEngineImportTask =
			batchEngineImportTaskPersistence.findByPrimaryKey(
				batchEngineImportTaskId);

		_checkPermission(batchEngineImportTask);

		return batchEngineImportTask;
	}

	@Override
	public BatchEngineImportTask
			getBatchEngineImportTaskByExternalReferenceCode(
				String externalReferenceCode, long companyId)
		throws PortalException {

		_checkPermission(companyId);

		BatchEngineImportTask batchEngineImportTask =
			batchEngineImportTaskPersistence.findByERC_C(
				externalReferenceCode, companyId);

		_checkPermission(batchEngineImportTask);

		return batchEngineImportTask;
	}

	@Override
	public List<BatchEngineImportTask> getBatchEngineImportTasks(
			long companyId, int start, int end)
		throws PortalException {

		_checkPermission(companyId);

		return _filterBatchEngineImportTasks(
			batchEngineImportTaskPersistence.findByCompanyId(
				companyId, start, end));
	}

	@Override
	public List<BatchEngineImportTask> getBatchEngineImportTasks(
			long companyId, int start, int end,
			OrderByComparator<BatchEngineImportTask> orderByComparator)
		throws PortalException {

		_checkPermission(companyId);

		return _filterBatchEngineImportTasks(
			batchEngineImportTaskPersistence.findByCompanyId(
				companyId, start, end, orderByComparator));
	}

	@Override
	public int getBatchEngineImportTasksCount(long companyId)
		throws PortalException {

		_checkPermission(companyId);

		List<BatchEngineImportTask> filteredBatchEngineImportTasks =
			_filterBatchEngineImportTasks(
				batchEngineImportTaskPersistence.findByCompanyId(
					companyId, QueryUtil.ALL_POS, QueryUtil.ALL_POS));

		return filteredBatchEngineImportTasks.size();
	}

	@Override
	public InputStream openContentInputStream(long batchEngineImportTaskId)
		throws PortalException {

		_checkPermission(
			batchEngineImportTaskPersistence.findByPrimaryKey(
				batchEngineImportTaskId));

		return batchEngineImportTaskLocalService.openContentInputStream(
			batchEngineImportTaskId);
	}

	private BatchEngineImportTask _addBatchEngineImportTask(
			UnsafeSupplier<BatchEngineImportTask, PortalException>
				unsafeSupplier,
			long userId)
		throws PortalException {

		BatchEngineTaskConfiguration batchEngineTaskConfiguration =
			_configurationProvider.getSystemConfiguration(
				BatchEngineTaskConfiguration.class);

		int maxPendingImportTasks =
			batchEngineTaskConfiguration.maxPendingImportTasks();
		int maxPendingImportTasksPerUser =
			batchEngineTaskConfiguration.maxPendingImportTasksPerUser();

		if (!BatchEngineThreadLocal.isImportTaskLimitEnabled() ||
			((maxPendingImportTasks <= 0) &&
			 (maxPendingImportTasksPerUser <= 0))) {

			return unsafeSupplier.get();
		}

		String tempKey = PendingBatchEngineImportTaskUtil.add(
			maxPendingImportTasks, maxPendingImportTasksPerUser, userId);

		try {
			BatchEngineImportTask batchEngineImportTask = unsafeSupplier.get();

			long batchEngineImportTaskId =
				batchEngineImportTask.getBatchEngineImportTaskId();

			PendingBatchEngineImportTaskUtil.replace(
				batchEngineImportTaskId, tempKey);

			TransactionCallbackUtil.registerRollbackCallback(
				() -> {
					PendingBatchEngineImportTaskUtil.remove(
						batchEngineImportTaskId);

					return null;
				});

			return batchEngineImportTask;
		}
		catch (Throwable throwable) {
			PendingBatchEngineImportTaskUtil.remove(tempKey);

			throw throwable;
		}
	}

	private void _checkPermission(BatchEngineImportTask batchEngineImportTask)
		throws PrincipalException {

		if (!_hasPermission(batchEngineImportTask, getPermissionChecker())) {
			throw new PrincipalException();
		}
	}

	private void _checkPermission(long companyId) throws PrincipalException {
		PermissionChecker permissionChecker = getPermissionChecker();

		if ((companyId != permissionChecker.getCompanyId()) &&
			!permissionChecker.isOmniadmin()) {

			throw new PrincipalException();
		}
	}

	private void _checkPermission(long companyId, long userId)
		throws PrincipalException {

		_checkPermission(companyId);

		PermissionChecker permissionChecker = getPermissionChecker();

		if (userId != permissionChecker.getUserId()) {
			throw new PrincipalException();
		}
	}

	private List<BatchEngineImportTask> _filterBatchEngineImportTasks(
			List<BatchEngineImportTask> batchEngineImportTasks)
		throws PrincipalException {

		PermissionChecker permissionChecker = getPermissionChecker();

		return TransformUtil.transform(
			batchEngineImportTasks,
			batchEngineImportTask -> {
				if (_hasPermission(batchEngineImportTask, permissionChecker)) {
					return batchEngineImportTask;
				}

				return null;
			});
	}

	private boolean _hasPermission(
		BatchEngineImportTask batchEngineImportTask,
		PermissionChecker permissionChecker) {

		if (permissionChecker.isCompanyAdmin(
				batchEngineImportTask.getCompanyId()) ||
			(batchEngineImportTask.getUserId() ==
				permissionChecker.getUserId())) {

			return true;
		}

		return false;
	}

	@Reference
	private ConfigurationProvider _configurationProvider;

}