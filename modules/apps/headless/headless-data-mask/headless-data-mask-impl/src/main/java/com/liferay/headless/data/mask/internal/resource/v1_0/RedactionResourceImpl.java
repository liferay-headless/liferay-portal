/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.headless.data.mask.internal.resource.v1_0;

import com.liferay.headless.data.mask.dto.v1_0.Redaction;
import com.liferay.headless.data.mask.internal.engine.RedactUtil;
import com.liferay.headless.data.mask.resource.v1_0.RedactionResource;
import com.liferay.object.constants.ObjectActionKeys;
import com.liferay.object.definition.security.permission.resource.ObjectDefinitionPortletResourcePermissionRegistryUtil;
import com.liferay.object.model.ObjectDefinition;
import com.liferay.object.service.ObjectDefinitionLocalService;
import com.liferay.portal.kernel.security.permission.PermissionThreadLocal;
import com.liferay.portal.kernel.security.permission.resource.PortletResourcePermission;

import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.osgi.service.component.annotations.ServiceScope;

/**
 * @author Jose Luis Navarro
 */
@Component(
	properties = "OSGI-INF/liferay/rest/v1_0/redaction.properties",
	scope = ServiceScope.PROTOTYPE, service = RedactionResource.class
)
public class RedactionResourceImpl extends BaseRedactionResourceImpl {

	@Override
	public Redaction getRedaction(
			String detectionRegex, String replacementRegex,
			String replacementValue, String text)
		throws Exception {

		Redaction redaction = new Redaction();

		ObjectDefinition objectDefinition =
			_objectDefinitionLocalService.
				getObjectDefinitionByExternalReferenceCode(
					"L_DATA_MASK", contextCompany.getCompanyId());

		PortletResourcePermission portletResourcePermission =
			ObjectDefinitionPortletResourcePermissionRegistryUtil.getService(
				objectDefinition.getResourceName());

		portletResourcePermission.check(
			PermissionThreadLocal.getPermissionChecker(), 0,
			ObjectActionKeys.ADD_OBJECT_ENTRY);

		try {
			String output = RedactUtil.redactWithoutCaching(
				detectionRegex, replacementRegex, replacementValue, text);

			redaction.setOutput(() -> output);
		}
		catch (RuntimeException runtimeException) {
			redaction.setError(runtimeException::getMessage);
			redaction.setOutput(() -> text);
		}

		return redaction;
	}

	@Reference
	private ObjectDefinitionLocalService _objectDefinitionLocalService;

}