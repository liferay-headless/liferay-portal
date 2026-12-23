/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.object.internal.exportimport.content.processor.test;

import com.liferay.arquillian.extension.junit.bridge.junit.Arquillian;
import com.liferay.exportimport.content.processor.ExportImportContentProcessor;
import com.liferay.exportimport.kernel.lar.PortletDataContext;
import com.liferay.exportimport.kernel.lar.PortletDataContextFactoryUtil;
import com.liferay.petra.string.CharPool;
import com.liferay.petra.string.StringBundler;
import com.liferay.petra.string.StringPool;
import com.liferay.portal.kernel.model.Group;
import com.liferay.portal.kernel.service.GroupLocalService;
import com.liferay.portal.kernel.test.util.GroupTestUtil;
import com.liferay.portal.kernel.test.util.RandomTestUtil;
import com.liferay.portal.kernel.test.util.TestPropsValues;
import com.liferay.portal.kernel.util.HttpComponentsUtil;
import com.liferay.portal.kernel.util.StringUtil;
import com.liferay.portal.test.rule.Inject;
import com.liferay.portal.test.rule.LiferayIntegrationTestRule;

import java.util.Map;

import org.junit.Assert;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * @author Daniel Sanz
 */
@RunWith(Arquillian.class)
public class ObjectEntryAttachmentReferencesExportImportContentProcessorTest {

	@ClassRule
	@Rule
	public static final LiferayIntegrationTestRule liferayIntegrationTestRule =
		new LiferayIntegrationTestRule();

	@Test
	public void testReplaceImportContentReferences() throws Exception {
		Group sourceGroup = _addGroup();

		Group targetGroup = _addGroup();

		// Group ID

		PortletDataContext portletDataContext = _getPortletDataContext(
			targetGroup);

		Map<Long, Long> groupIds =
			(Map<Long, Long>)portletDataContext.getNewPrimaryKeysMap(
				Group.class);

		groupIds.put(sourceGroup.getGroupId(), targetGroup.getGroupId());

		String text =
			"groupExternalReferenceCode=" +
				sourceGroup.getExternalReferenceCode();

		Assert.assertEquals(
			_getContent(targetGroup.getExternalReferenceCode(), text),
			_replaceExportImportContentReferences(
				_getContent(sourceGroup.getExternalReferenceCode(), text),
				portletDataContext));

		// Group external reference code

		portletDataContext = _getPortletDataContext(targetGroup);

		Map<String, String> groupExternalReferenceCodes =
			(Map<String, String>)portletDataContext.getNewPrimaryKeysMap(
				Group.class + ".externalReferenceCode");

		groupExternalReferenceCodes.put(
			sourceGroup.getExternalReferenceCode(),
			targetGroup.getExternalReferenceCode());

		Assert.assertEquals(
			_getContent(targetGroup.getExternalReferenceCode(), text),
			_replaceExportImportContentReferences(
				_getContent(sourceGroup.getExternalReferenceCode(), text),
				portletDataContext));

		// Group external reference code with a comma

		sourceGroup.setExternalReferenceCode(
			StringBundler.concat(
				RandomTestUtil.randomString(), StringPool.COMMA,
				RandomTestUtil.randomString()));

		sourceGroup = _groupLocalService.updateGroup(sourceGroup);

		groupExternalReferenceCodes.put(
			sourceGroup.getExternalReferenceCode(),
			targetGroup.getExternalReferenceCode());

		Assert.assertEquals(
			_getContent(targetGroup.getExternalReferenceCode(), text),
			_replaceExportImportContentReferences(
				StringUtil.replace(
					_getContent(sourceGroup.getExternalReferenceCode(), text),
					"%2C", StringPool.COMMA),
				portletDataContext));

		// Missing group

		String content = _getContent(RandomTestUtil.randomString(), text);

		Assert.assertEquals(
			content,
			_replaceExportImportContentReferences(content, portletDataContext));
	}

	private Group _addGroup() throws Exception {
		Group group = GroupTestUtil.addGroup();

		group.setExternalReferenceCode(
			StringBundler.concat(
				RandomTestUtil.randomString(), " ",
				RandomTestUtil.randomString()));

		return _groupLocalService.updateGroup(group);
	}

	private String _getContent(String groupExternalReferenceCode, String text) {
		String url = HttpComponentsUtil.addParameter(
			"/documents/" + _FILE_ENTRY_ID + "/0/file.pdf", "download", true);

		url = HttpComponentsUtil.addParameter(
			url, "groupExternalReferenceCode", groupExternalReferenceCode);
		url = HttpComponentsUtil.addParameter(
			url, "objectDefinitionExternalReferenceCode",
			_OBJECT_DEFINITION_EXTERNAL_REFERENCE_CODE);

		return StringBundler.concat(
			"<p><a href=\"", url, "\">file.pdf</a><a href=\"",
			StringUtil.replace(
				url, CharPool.AMPERSAND, StringPool.AMPERSAND_ENCODED),
			"\">file.pdf</a></p><p>", text, "</p>");
	}

	private PortletDataContext _getPortletDataContext(Group group)
		throws Exception {

		return PortletDataContextFactoryUtil.createPreparePortletDataContext(
			TestPropsValues.getCompanyId(), group.getGroupId(), null, null);
	}

	private String _replaceExportImportContentReferences(
			String content, PortletDataContext portletDataContext)
		throws Exception {

		return _exportImportContentProcessor.replaceImportContentReferences(
			_exportImportContentProcessor.replaceExportContentReferences(
				content, portletDataContext),
			portletDataContext);
	}

	private static final long _FILE_ENTRY_ID = RandomTestUtil.randomLong();

	private static final String _OBJECT_DEFINITION_EXTERNAL_REFERENCE_CODE =
		RandomTestUtil.randomString();

	@Inject(filter = "content.processor.type=ObjectEntryAttachmentReferences")
	private ExportImportContentProcessor<String> _exportImportContentProcessor;

	@Inject
	private GroupLocalService _groupLocalService;

}