/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.launch.web.internal.struts;

import com.liferay.launch.entry.manager.LaunchEntryManager;
import com.liferay.launch.entry.manager.LaunchEntryManagerRegistry;
import com.liferay.launch.url.provider.LaunchSetEditURLProvider;
import com.liferay.portal.kernel.json.JSONObject;
import com.liferay.portal.kernel.json.JSONUtil;
import com.liferay.portal.kernel.portlet.RequestBackedPortletURLFactoryUtil;
import com.liferay.portal.kernel.servlet.ServletResponseUtil;
import com.liferay.portal.kernel.struts.StrutsAction;
import com.liferay.portal.kernel.util.ContentTypes;
import com.liferay.portal.kernel.util.ParamUtil;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

/**
 * @author Lourdes Fernández Besada
 */
@Component(
	property = "path=/launch/get_launch_entry_edit_url",
	service = StrutsAction.class
)
public class GetLaunchEntryEditURLStrutsAction implements StrutsAction {

	@Override
	public String execute(
			HttpServletRequest httpServletRequest,
			HttpServletResponse httpServletResponse)
		throws Exception {

		LaunchEntryManager launchEntryManager =
			_launchEntryManagerRegistry.getLaunchEntryManager(
				ParamUtil.getString(httpServletRequest, "className"));

		if (launchEntryManager == null) {
			httpServletResponse.sendError(HttpServletResponse.SC_NOT_FOUND);

			return null;
		}

		LaunchEntryManager.Draft draft = launchEntryManager.fetchDraft(
			ParamUtil.getLong(httpServletRequest, "classPK"),
			ParamUtil.getLong(httpServletRequest, "draftId"));

		if (draft == null) {
			httpServletResponse.sendError(HttpServletResponse.SC_NOT_FOUND);

			return null;
		}

		httpServletResponse.setContentType(ContentTypes.APPLICATION_JSON);

		JSONObject jsonObject = JSONUtil.put(
			"editURL",
			_launchSetEditURLProvider.getEditURL(
				ParamUtil.getLong(httpServletRequest, "launchSetId"),
				draft.getEditURL(
					ParamUtil.getString(httpServletRequest, "redirect"),
					RequestBackedPortletURLFactoryUtil.create(
						httpServletRequest))));

		ServletResponseUtil.write(httpServletResponse, jsonObject.toString());

		return null;
	}

	@Reference
	private LaunchEntryManagerRegistry _launchEntryManagerRegistry;

	@Reference
	private LaunchSetEditURLProvider _launchSetEditURLProvider;

}