/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.object.internal.exportimport.content.processor;

import com.liferay.exportimport.content.processor.ExportImportContentProcessor;
import com.liferay.exportimport.kernel.lar.PortletDataContext;
import com.liferay.petra.string.CharPool;
import com.liferay.petra.string.StringBundler;
import com.liferay.petra.string.StringPool;
import com.liferay.portal.kernel.model.Group;
import com.liferay.portal.kernel.model.StagedModel;
import com.liferay.portal.kernel.service.GroupLocalService;
import com.liferay.portal.kernel.util.GetterUtil;
import com.liferay.portal.kernel.util.StringUtil;
import com.liferay.portal.kernel.util.URLCodec;
import com.liferay.portal.kernel.util.Validator;

import java.util.Map;

import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

/**
 * @author Daniel Sanz
 */
@Component(
	property = "content.processor.type=ObjectEntryAttachmentReferences",
	service = ExportImportContentProcessor.class
)
public class ObjectEntryAttachmentReferencesExportImportContentProcessor
	implements ExportImportContentProcessor<String> {

	@Override
	public String replaceExportContentReferences(
		PortletDataContext portletDataContext, StagedModel stagedModel,
		String content, boolean exportReferencedContent,
		boolean escapeContent) {

		return content;
	}

	@Override
	public String replaceExportContentReferences(
		String content, PortletDataContext portletDataContext) {

		StringBundler sb = new StringBundler();

		int beginIndex = 0;
		int index = _getParameterIndex(content, 0);

		while (index != -1) {
			int valueBeginIndex = index + _PARAMETER_NAME.length();

			int valueEndIndex = _getValueEndIndex(valueBeginIndex, content);

			String groupExternalReferenceCode = content.substring(
				valueBeginIndex, valueEndIndex);

			sb.append(content.substring(beginIndex, valueBeginIndex));

			Group group = null;

			if (Validator.isNotNull(groupExternalReferenceCode)) {
				group = _groupLocalService.fetchGroupByExternalReferenceCode(
					URLCodec.decodeURL(groupExternalReferenceCode),
					portletDataContext.getCompanyId());
			}

			if (group == null) {
				sb.append(groupExternalReferenceCode);
			}
			else {
				sb.append(_REFERENCE_BEGIN);
				sb.append(group.getGroupId());
				sb.append(StringPool.COMMA);
				sb.append(groupExternalReferenceCode);
				sb.append(_REFERENCE_END);
			}

			beginIndex = valueEndIndex;

			index = _getParameterIndex(content, valueEndIndex);
		}

		sb.append(content.substring(beginIndex));

		return sb.toString();
	}

	@Override
	public String replaceImportContentReferences(
		PortletDataContext portletDataContext, StagedModel stagedModel,
		String content) {

		return content;
	}

	@Override
	public String replaceImportContentReferences(
		String content, PortletDataContext portletDataContext) {

		int index = content.indexOf(_REFERENCE_BEGIN);

		while (index != -1) {
			int endIndex = content.indexOf(_REFERENCE_END, index);

			if (endIndex == -1) {
				break;
			}

			String[] parts = StringUtil.split(
				content.substring(index + _REFERENCE_BEGIN.length(), endIndex));

			if (parts.length != 2) {
				break;
			}

			String groupExternalReferenceCode = parts[1];

			Group group = _getGroup(
				URLCodec.decodeURL(groupExternalReferenceCode),
				GetterUtil.getLong(parts[0]), portletDataContext);

			if (group != null) {
				groupExternalReferenceCode = URLCodec.encodeURL(
					group.getExternalReferenceCode());
			}

			content = StringBundler.concat(
				content.substring(0, index), groupExternalReferenceCode,
				content.substring(endIndex + _REFERENCE_END.length()));

			index = content.indexOf(
				_REFERENCE_BEGIN, index + groupExternalReferenceCode.length());
		}

		return content;
	}

	@Override
	public void validateContentReferences(long groupId, String content) {
	}

	private Group _getGroup(
		String groupExternalReferenceCode, long groupId,
		PortletDataContext portletDataContext) {

		Map<Long, Long> groupIds =
			(Map<Long, Long>)portletDataContext.getNewPrimaryKeysMap(
				Group.class);

		Long newGroupId = groupIds.get(groupId);

		if (newGroupId != null) {
			return _groupLocalService.fetchGroup(newGroupId);
		}

		Map<String, String> groupExternalReferenceCodes =
			(Map<String, String>)portletDataContext.getNewPrimaryKeysMap(
				Group.class + ".externalReferenceCode");

		return _groupLocalService.fetchGroupByExternalReferenceCode(
			groupExternalReferenceCodes.getOrDefault(
				groupExternalReferenceCode, groupExternalReferenceCode),
			portletDataContext.getCompanyId());
	}

	private int _getParameterIndex(String content, int fromIndex) {
		int index = content.indexOf(_PARAMETER_NAME, fromIndex);

		while (index > 0) {
			char c = content.charAt(index - 1);

			if ((c == CharPool.AMPERSAND) || (c == CharPool.QUESTION) ||
				content.startsWith(StringPool.AMPERSAND_ENCODED, index - 5)) {

				return index;
			}

			index = content.indexOf(_PARAMETER_NAME, index + 1);
		}

		return -1;
	}

	private int _getValueEndIndex(int beginIndex, String content) {
		for (int i = beginIndex; i < content.length(); i++) {
			if ("\t\n\r \"#&'()<>[\\]{|}".indexOf(content.charAt(i)) != -1) {
				return i;
			}
		}

		return content.length();
	}

	private static final String _PARAMETER_NAME = "groupExternalReferenceCode=";

	private static final String _REFERENCE_BEGIN =
		"[$object-entry-attachment-group=";

	private static final String _REFERENCE_END = "$]";

	@Reference
	private GroupLocalService _groupLocalService;

}