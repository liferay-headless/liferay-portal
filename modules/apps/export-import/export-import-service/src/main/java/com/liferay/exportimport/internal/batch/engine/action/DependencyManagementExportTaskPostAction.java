/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.exportimport.internal.batch.engine.action;

import com.liferay.batch.engine.BatchEngineTaskItemDelegate;
import com.liferay.batch.engine.action.ExportTaskPostAction;
import com.liferay.batch.engine.model.BatchEngineExportTask;
import com.liferay.exportimport.content.processor.ExportImportContentProcessor;
import com.liferay.exportimport.content.processor.ExportImportContentProcessorRegistryUtil;
import com.liferay.exportimport.internal.lar.ExportImportDescriptorThreadLocal;
import com.liferay.exportimport.internal.lar.PortletDataContextThreadLocal;
import com.liferay.exportimport.kernel.lar.ExportImportThreadLocal;
import com.liferay.exportimport.kernel.lar.PortletDataContext;
import com.liferay.exportimport.vulcan.batch.engine.ExportImportVulcanBatchEngineTaskItemDelegate;
import com.liferay.petra.function.UnsafeFunction;
import com.liferay.petra.function.UnsafeSupplier;
import com.liferay.petra.string.StringBundler;
import com.liferay.portal.kernel.log.Log;
import com.liferay.portal.kernel.log.LogFactoryUtil;
import com.liferay.portal.kernel.util.MapUtil;
import com.liferay.portal.kernel.util.StringUtil;

import java.lang.reflect.Method;

import java.util.Map;

import org.osgi.service.component.annotations.Component;

/**
 * @author Carlos Correa
 */
@Component(service = ExportTaskPostAction.class)
public class DependencyManagementExportTaskPostAction
	extends BaseDependencyManagementTaskAction implements ExportTaskPostAction {

	@Override
	public void run(
			BatchEngineExportTask batchEngineExportTask,
			BatchEngineTaskItemDelegate<?> batchEngineTaskItemDelegate,
			Object item)
		throws Exception {

		if (!ExportImportThreadLocal.isExportInProcess()) {
			return;
		}

		ExportImportVulcanBatchEngineTaskItemDelegate.ExportImportDescriptor
			exportImportDescriptor =
				ExportImportDescriptorThreadLocal.getExportImportDescriptor();

		if (exportImportDescriptor == null) {
			if (_log.isDebugEnabled()) {
				_log.debug("Unable to get the export import descriptor");
			}

			return;
		}

		Map<String, String[]> references =
			exportImportDescriptor.getReferences();

		if (MapUtil.isEmpty(references)) {
			return;
		}

		PortletDataContext portletDataContext =
			PortletDataContextThreadLocal.getPortletDataContext();

		if (portletDataContext == null) {
			if (_log.isDebugEnabled()) {
				_log.debug("Unable to get the portlet data context");
			}

			return;
		}

		Method getPropertyValueMethod = null;
		Method setPropertyValueMethod = null;

		for (Map.Entry<String, String[]> entry : references.entrySet()) {
			String fieldName = entry.getKey();

			Class<?> itemClass = item.getClass();

			Method getMethod = fetchDeclaredMethod(
				itemClass, "get" + StringUtil.upperCaseFirstLetter(fieldName));

			if ((getMethod == null) && (getPropertyValueMethod == null)) {
				getPropertyValueMethod = fetchDeclaredMethod(
					itemClass, "getPropertyValue", String.class);
			}

			if ((getMethod == null) && (getPropertyValueMethod == null)) {
				if (_log.isDebugEnabled()) {
					_log.debug(
						"Unable to find the get method for the field \"" +
							fieldName + "\"");
				}

				continue;
			}

			Method setMethod = fetchDeclaredMethod(
				itemClass, "set" + StringUtil.upperCaseFirstLetter(fieldName),
				UnsafeSupplier.class);

			if ((setMethod == null) && (setPropertyValueMethod == null)) {
				setPropertyValueMethod = fetchDeclaredMethod(
					itemClass, "setPropertyValue", String.class, Object.class);
			}

			if ((setMethod == null) && (setPropertyValueMethod == null)) {
				if (_log.isDebugEnabled()) {
					_log.debug(
						"Unable to find the set method for the field \"" +
							fieldName + "\"");
				}

				continue;
			}

			for (String contentProcessorType : entry.getValue()) {
				ExportImportContentProcessor<?> exportImportContentProcessor =
					ExportImportContentProcessorRegistryUtil.
						getExportImportContentProcessorByContentProcessorType(
							contentProcessorType);

				if (exportImportContentProcessor == null) {
					if (_log.isDebugEnabled()) {
						_log.debug(
							StringBundler.concat(
								"Unable to get the export import content ",
								"processor for the content processor type \"",
								contentProcessorType, "\""));
					}

					continue;
				}

				Object value;

				if (getMethod != null) {
					value = getMethod.invoke(item);
				}
				else {
					value = getPropertyValueMethod.invoke(item, fieldName);
				}

				UnsafeFunction<String, String, Exception> unsafeFunction =
					content ->
						exportImportContentProcessor.
							replaceExportContentReferences(
								content, portletDataContext);

				if (setMethod != null) {
					setMethod.invoke(
						item,
						(UnsafeSupplier)() -> apply(unsafeFunction, value));
				}
				else {
					setPropertyValueMethod.invoke(
						item, fieldName, apply(unsafeFunction, value));
				}
			}
		}
	}

	private static final Log _log = LogFactoryUtil.getLog(
		DependencyManagementExportTaskPostAction.class);

}