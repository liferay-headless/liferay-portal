/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.mcp.server.rest.internal.upgrade.registry.test;

import com.liferay.arquillian.extension.junit.bridge.junit.Arquillian;
import com.liferay.mcp.server.rest.test.util.MCPServerTestUtil;
import com.liferay.portal.kernel.model.Release;
import com.liferay.portal.kernel.service.ReleaseLocalService;
import com.liferay.portal.kernel.test.rule.AggregateTestRule;
import com.liferay.portal.kernel.upgrade.UpgradeStep;
import com.liferay.portal.test.rule.FeatureFlag;
import com.liferay.portal.test.rule.FeatureFlags;
import com.liferay.portal.test.rule.Inject;
import com.liferay.portal.test.rule.LiferayIntegrationTestRule;
import com.liferay.portal.upgrade.registry.UpgradeStepRegistrator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * @author Alejandro Tardín
 */
@FeatureFlags(featureFlags = @FeatureFlag("LPD-63311"))
@RunWith(Arquillian.class)
public class MCPServerRestUpgradeStepRegistratorTest {

	@ClassRule
	@Rule
	public static final AggregateTestRule aggregateTestRule =
		new LiferayIntegrationTestRule();

	@Before
	public void setUp() {
		MCPServerTestUtil.processBatchEngineUnits();

		_release = _releaseLocalService.fetchRelease(_BUNDLE_SYMBOLIC_NAME);
	}

	@After
	public void tearDown() {
		Release release = _releaseLocalService.fetchRelease(
			_BUNDLE_SYMBOLIC_NAME);

		if (release != null) {
			_releaseLocalService.deleteRelease(release);
		}

		_releaseLocalService.addRelease(_release);
	}

	@Test
	public void testRegister() throws Exception {
		String schemaVersion = _release.getSchemaVersion();

		Assert.assertNotEquals("0.0.1", schemaVersion);

		UpgradeStep upgradeStep = _getReleaseCreationUpgradeStep();

		upgradeStep.upgrade();

		Release release = _releaseLocalService.fetchRelease(
			_BUNDLE_SYMBOLIC_NAME);

		Assert.assertEquals(schemaVersion, release.getSchemaVersion());

		_releaseLocalService.deleteRelease(release);

		Assert.assertNull(
			_releaseLocalService.fetchRelease(_BUNDLE_SYMBOLIC_NAME));

		upgradeStep.upgrade();

		release = _releaseLocalService.fetchRelease(_BUNDLE_SYMBOLIC_NAME);

		Assert.assertEquals("0.0.1", release.getSchemaVersion());
	}

	private UpgradeStep _getReleaseCreationUpgradeStep() {
		List<UpgradeStep> releaseCreationUpgradeSteps = new ArrayList<>();

		_upgradeStepRegistrator.register(
			new UpgradeStepRegistrator.Registry() {

				@Override
				public void register(
					String fromSchemaVersionString,
					String toSchemaVersionString, UpgradeStep... upgradeSteps) {
				}

				@Override
				public void registerReleaseCreationUpgradeSteps(
					UpgradeStep... upgradeSteps) {

					Collections.addAll(
						releaseCreationUpgradeSteps, upgradeSteps);
				}

			});

		return releaseCreationUpgradeSteps.get(0);
	}

	private static final String _BUNDLE_SYMBOLIC_NAME =
		"com.liferay.mcp.server.rest.impl";

	private Release _release;

	@Inject
	private ReleaseLocalService _releaseLocalService;

	@Inject(
		filter = "component.name=com.liferay.mcp.server.rest.internal.upgrade.registry.MCPServerRestUpgradeStepRegistrator"
	)
	private UpgradeStepRegistrator _upgradeStepRegistrator;

}