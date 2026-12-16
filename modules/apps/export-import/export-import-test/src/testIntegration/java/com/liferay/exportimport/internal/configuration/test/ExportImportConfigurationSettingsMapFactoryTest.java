/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.exportimport.internal.configuration.test;

import com.liferay.arquillian.extension.junit.bridge.junit.Arquillian;
import com.liferay.exportimport.kernel.configuration.ExportImportConfigurationSettingsMapFactory;
import com.liferay.exportimport.kernel.lar.PortletDataHandlerKeys;
import com.liferay.portal.kernel.test.rule.AggregateTestRule;
import com.liferay.portal.kernel.test.util.RandomTestUtil;
import com.liferay.portal.kernel.test.util.TestPropsValues;
import com.liferay.portal.kernel.util.HashMapBuilder;
import com.liferay.portal.test.rule.Inject;
import com.liferay.portal.test.rule.LiferayIntegrationTestRule;

import java.io.Serializable;

import java.util.Map;

import org.junit.Assert;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * @author Brian Wulbern
 */
@RunWith(Arquillian.class)
public class ExportImportConfigurationSettingsMapFactoryTest {

	@ClassRule
	@Rule
	public static final AggregateTestRule aggregateTestRule =
		new LiferayIntegrationTestRule();

	@Test
	public void testBuildImportLayoutSettingsMap() throws Exception {
		_assertParameterMap(
			_exportImportConfigurationSettingsMapFactory.
				buildImportLayoutSettingsMap(
					TestPropsValues.getUser(), TestPropsValues.getGroupId(),
					false, null, _getParameterMap()));
	}

	@Test
	public void testBuildImportPortletSettingsMap() throws Exception {
		_assertParameterMap(
			_exportImportConfigurationSettingsMapFactory.
				buildImportPortletSettingsMap(
					TestPropsValues.getUser(), TestPropsValues.getPlid(),
					TestPropsValues.getGroupId(), RandomTestUtil.randomString(),
					_getParameterMap()));
	}

	private void _assertParameterMap(Map<String, Serializable> settingsMap) {
		Map<String, String[]> parameterMap =
			(Map<String, String[]>)settingsMap.get("parameterMap");

		Assert.assertFalse(
			parameterMap.containsKey(
				PortletDataHandlerKeys.PERFORM_DIRECT_BINARY_IMPORT));
		Assert.assertTrue(
			parameterMap.containsKey(PortletDataHandlerKeys.PERMISSIONS));
	}

	private Map<String, String[]> _getParameterMap() {
		return HashMapBuilder.put(
			PortletDataHandlerKeys.PERFORM_DIRECT_BINARY_IMPORT,
			new String[] {Boolean.TRUE.toString()}
		).put(
			PortletDataHandlerKeys.PERMISSIONS,
			new String[] {Boolean.TRUE.toString()}
		).build();
	}

	@Inject
	private ExportImportConfigurationSettingsMapFactory
		_exportImportConfigurationSettingsMapFactory;

}