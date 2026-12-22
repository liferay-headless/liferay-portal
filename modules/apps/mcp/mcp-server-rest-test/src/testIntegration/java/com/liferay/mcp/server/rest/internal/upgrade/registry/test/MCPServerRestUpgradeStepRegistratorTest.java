/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.mcp.server.rest.internal.upgrade.registry.test;

import com.liferay.arquillian.extension.junit.bridge.junit.Arquillian;
import com.liferay.mcp.server.rest.test.util.MCPServerTestUtil;
import com.liferay.object.constants.ObjectEntryFolderConstants;
import com.liferay.object.model.ObjectDefinition;
import com.liferay.object.model.ObjectEntry;
import com.liferay.object.service.ObjectDefinitionLocalService;
import com.liferay.object.service.ObjectEntryLocalService;
import com.liferay.object.service.ObjectFieldLocalService;
import com.liferay.portal.kernel.cache.CacheRegistryUtil;
import com.liferay.portal.kernel.test.rule.AggregateTestRule;
import com.liferay.portal.kernel.test.rule.DataGuard;
import com.liferay.portal.kernel.test.util.RandomTestUtil;
import com.liferay.portal.kernel.test.util.ServiceContextTestUtil;
import com.liferay.portal.kernel.test.util.TestPropsValues;
import com.liferay.portal.kernel.upgrade.UpgradeProcess;
import com.liferay.portal.kernel.util.HashMapBuilder;
import com.liferay.portal.kernel.util.Validator;
import com.liferay.portal.kernel.version.Version;
import com.liferay.portal.test.log.LogCapture;
import com.liferay.portal.test.log.LoggerTestUtil;
import com.liferay.portal.test.rule.FeatureFlag;
import com.liferay.portal.test.rule.FeatureFlags;
import com.liferay.portal.test.rule.Inject;
import com.liferay.portal.test.rule.LiferayIntegrationTestRule;
import com.liferay.portal.test.rule.PermissionCheckerMethodTestRule;
import com.liferay.portal.upgrade.registry.UpgradeStepRegistrator;
import com.liferay.portal.upgrade.test.util.UpgradeTestUtil;

import java.io.Serializable;

import java.util.Collections;
import java.util.Map;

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
@DataGuard(scope = DataGuard.Scope.NONE)
@FeatureFlags(featureFlags = @FeatureFlag("LPD-63311"))
@RunWith(Arquillian.class)
public class MCPServerRestUpgradeStepRegistratorTest {

	@ClassRule
	@Rule
	public static final AggregateTestRule aggregateTestRule =
		new AggregateTestRule(
			new LiferayIntegrationTestRule(),
			PermissionCheckerMethodTestRule.INSTANCE);

	@Before
	public void setUp() throws Exception {
		MCPServerTestUtil.deleteObjectDefinition("L_MCP_SERVER_PROFILE_TOOL");

		MCPServerTestUtil.deleteObjectDefinition("L_MCP_SERVER_PROFILE");
		MCPServerTestUtil.deleteObjectDefinition("L_MCP_SERVER_PROMPT");

		MCPServerTestUtil.processBatchEngineUnits("batch");
		MCPServerTestUtil.processBatchEngineUnits("profile");
	}

	@After
	public void tearDown() throws Exception {
		for (ObjectEntry objectEntry :
				new ObjectEntry[] {_profileObjectEntry, _promptObjectEntry}) {

			if (objectEntry == null) {
				continue;
			}

			_objectEntryLocalService.deleteObjectEntry(
				objectEntry.getObjectEntryId());
		}

		MCPServerTestUtil.processBatchEngineUnits();
	}

	@Test
	public void testRegister() throws Exception {
		_profileObjectEntry = _addObjectEntry(
			"L_MCP_SERVER_PROFILE", RandomTestUtil.randomString(),
			HashMapBuilder.<String, Serializable>put(
				"tools", "mcp-server-v1.0 getToolSetsPage"
			).build());
		_promptObjectEntry = _addObjectEntry(
			"L_MCP_SERVER_PROMPT", "My Prompt",
			HashMapBuilder.<String, Serializable>put(
				"prompt", RandomTestUtil.randomString()
			).build());

		// The batch files fail while the profile tools are not migrated

		try (LogCapture logCapture = LoggerTestUtil.configureLog4JLogger(
				"com.liferay.batch.engine.internal." +
					"BatchEngineImportTaskExecutorImpl",
				LoggerTestUtil.ERROR)) {

			MCPServerTestUtil.processBatchEngineUnits();

			Assert.fail();
		}
		catch (Exception exception) {
			String message = exception.getMessage();

			Assert.assertTrue(
				message.contains(
					"02-object-definition.batch-engine-data.json"));
		}

		CacheRegistryUtil.clear();

		_upgrade(new Version(1, 5, 1));
		_upgrade(new Version(1, 5, 2));

		_assertUpgrade();

		MCPServerTestUtil.processBatchEngineUnits();

		_assertUpgrade();
	}

	private ObjectEntry _addObjectEntry(
			String externalReferenceCode, String name,
			Map<String, Serializable> values)
		throws Exception {

		ObjectDefinition objectDefinition = _getObjectDefinition(
			externalReferenceCode);

		return _objectEntryLocalService.addObjectEntry(
			0, TestPropsValues.getUserId(),
			objectDefinition.getObjectDefinitionId(),
			ObjectEntryFolderConstants.PARENT_OBJECT_ENTRY_FOLDER_ID_DEFAULT,
			null,
			HashMapBuilder.<String, Serializable>put(
				"description", RandomTestUtil.randomString()
			).put(
				"name", name
			).putAll(
				values
			).build(),
			ServiceContextTestUtil.getServiceContext());
	}

	private void _assertUpgrade() throws Exception {
		ObjectDefinition profileObjectDefinition = _getObjectDefinition(
			"L_MCP_SERVER_PROFILE");

		Assert.assertNull(
			_objectFieldLocalService.fetchObjectField(
				profileObjectDefinition.getObjectDefinitionId(), "tools"));

		ObjectDefinition profileToolObjectDefinition = _getObjectDefinition(
			"L_MCP_SERVER_PROFILE_TOOL");

		Assert.assertTrue(
			Validator.isNull(
				profileToolObjectDefinition.getPanelCategoryKey()));

		Assert.assertEquals(
			Collections.singletonList("getToolSetsPage"),
			MCPServerTestUtil.getMCPServerProfileToolNames(
				_profileObjectEntry));

		Map<String, Serializable> values = _objectEntryLocalService.getValues(
			_profileObjectEntry.getObjectEntryId());

		Assert.assertEquals("active", values.get("profileStatus"));

		values = _objectEntryLocalService.getValues(
			_promptObjectEntry.getObjectEntryId());

		Assert.assertEquals("my-prompt", values.get("identifier"));
		Assert.assertEquals("active", values.get("promptStatus"));
	}

	private ObjectDefinition _getObjectDefinition(String externalReferenceCode)
		throws Exception {

		return _objectDefinitionLocalService.
			getObjectDefinitionByExternalReferenceCode(
				externalReferenceCode, TestPropsValues.getCompanyId());
	}

	private void _upgrade(Version toSchemaVersion) throws Exception {
		for (UpgradeProcess upgradeProcess :
				UpgradeTestUtil.getUpgradeSteps(
					_upgradeStepRegistrator, toSchemaVersion)) {

			upgradeProcess.upgrade();
		}
	}

	@Inject
	private ObjectDefinitionLocalService _objectDefinitionLocalService;

	@Inject
	private ObjectEntryLocalService _objectEntryLocalService;

	@Inject
	private ObjectFieldLocalService _objectFieldLocalService;

	private ObjectEntry _profileObjectEntry;
	private ObjectEntry _promptObjectEntry;

	@Inject(
		filter = "component.name=com.liferay.mcp.server.rest.internal.upgrade.registry.MCPServerRestUpgradeStepRegistrator"
	)
	private UpgradeStepRegistrator _upgradeStepRegistrator;

}